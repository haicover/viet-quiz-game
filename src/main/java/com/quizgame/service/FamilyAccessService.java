package com.quizgame.service;

import com.quizgame.dto.FamilyEnterRequest;
import com.quizgame.dto.FamilyStatusResponse;
import com.quizgame.entity.FamilySettings;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.TopicCode;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.RateLimitExceededException;
import com.quizgame.repository.FamilySettingsRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles the 3-layer family privacy gate (invite token + PIN + rate limiting).
 */
@Service
public class FamilyAccessService {

    public static final String SESSION_NICKNAME = "FAMILY_NICKNAME";
    public static final String SESSION_AVATAR = "FAMILY_AVATAR";
    public static final String SESSION_KEY = "FAMILY_SESSION_KEY";

    private static final int MAX_ATTEMPTS_PER_MINUTE = 5;
    private static final int MAX_GLOBAL_ATTEMPTS_PER_MINUTE = 25;
    private static final long WINDOW_SECONDS = 60;

    private final FamilySettingsRepository settingsRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityContextRepository securityContextRepository;
    private final Clock clock;
    private final boolean trustForwardedHeaders;

    private final Map<String, Deque<Instant>> attemptsByClient = new ConcurrentHashMap<>();
    private final Deque<Instant> globalAttempts = new ArrayDeque<>();

    public FamilyAccessService(
            FamilySettingsRepository settingsRepository,
            PasswordEncoder passwordEncoder,
            SecurityContextRepository securityContextRepository,
            Clock clock,
            @Value("${app.family.trust-forwarded-headers:false}") boolean trustForwardedHeaders
    ) {
        this.settingsRepository = settingsRepository;
        this.passwordEncoder = passwordEncoder;
        this.securityContextRepository = securityContextRepository;
        this.clock = clock;
        this.trustForwardedHeaders = trustForwardedHeaders;
    }

    public FamilySettings getSettings() {
        return settingsRepository.findById(FamilySettings.SINGLETON_ID)
                .orElseGet(() -> new FamilySettings("Nhà Mình Vui", null, null, false, Instant.now(clock)));
    }

    public FamilyStatusResponse getStatus(HttpServletRequest request, Authentication auth) {
        FamilySettings settings = getSettings();
        boolean isAuthenticated = auth != null && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getPrincipal());
        boolean isAdmin = isAuthenticated && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean isFamily = isAuthenticated && auth.getAuthorities().stream()
                .anyMatch(a -> "ROLE_FAMILY".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));

        HttpSession session = request.getSession(false);
        String nickname = session != null ? (String) session.getAttribute(SESSION_NICKNAME) : null;
        String avatar = session != null ? (String) session.getAttribute(SESSION_AVATAR) : "😀";
        String sessionKey = session != null ? (String) session.getAttribute(SESSION_KEY) : null;

        if (isAdmin && (nickname == null || nickname.isBlank())) {
            nickname = "Quản trị viên";
            avatar = "👑";
        }
        return new FamilyStatusResponse(
                isFamily,
                isAdmin,
                settings.getFamilyTitle(),
                settings.isRequireInviteToken(),
                nickname,
                avatar == null ? "😀" : avatar,
                sessionKey
        );
    }

    public FamilyStatusResponse enter(
            FamilyEnterRequest req,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String clientKey = resolveClientKey(httpRequest);
        checkAndRecordAttempt(clientKey);

        FamilySettings settings = getSettings();

        if (settings.isRequireInviteToken() && settings.getInviteTokenHash() != null) {
            String suppliedToken = req.inviteToken() == null ? "" : req.inviteToken().trim();
            if (suppliedToken.isEmpty() || !passwordEncoder.matches(suppliedToken, settings.getInviteTokenHash())) {
                throw new ForbiddenOperationException("Liên kết mời không hợp lệ hoặc đã được đổi mới");
            }
        }

        if (settings.getPinHash() == null || !passwordEncoder.matches(req.pin().trim(), settings.getPinHash())) {
            throw new ForbiddenOperationException("Mã PIN gia đình không đúng");
        }

        // Clear rate limit window on successful entry
        attemptsByClient.remove(clientKey);

        String nickname = req.nickname().trim();
        String avatar = (req.avatarEmoji() == null || req.avatarEmoji().isBlank()) ? "😀" : req.avatarEmoji().trim();
        HttpSession session = httpRequest.getSession(true);
        String sessionKey = (String) session.getAttribute(SESSION_KEY);
        if (sessionKey == null || sessionKey.isBlank()) {
            sessionKey = UUID.randomUUID().toString();
        }
        session.setAttribute(SESSION_NICKNAME, nickname);
        session.setAttribute(SESSION_AVATAR, avatar);
        session.setAttribute(SESSION_KEY, sessionKey);
        session.setMaxInactiveInterval(30 * 24 * 60 * 60); // 30 days

        UsernamePasswordAuthenticationToken token = new UsernamePasswordAuthenticationToken(
                "family:" + sessionKey,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_FAMILY"))
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(token);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        return new FamilyStatusResponse(
                true,
                false,
                settings.getFamilyTitle(),
                settings.isRequireInviteToken(),
                nickname,
                avatar,
                sessionKey
        );
    }

    public void leave(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    public FamilyStatusResponse.CatalogResponse getCatalog() {
        FamilySettings settings = getSettings();
        List<FamilyStatusResponse.GameCardView> games = Arrays.stream(GameshowMode.values())
                .map(m -> new FamilyStatusResponse.GameCardView(
                        m.name(),
                        m.getTitle(),
                        m.getDescription(),
                        m.getIcon(),
                        m.getBadge(),
                        true
                ))
                .toList();

        List<FamilyStatusResponse.TopicView> topics = Arrays.stream(TopicCode.values())
                .map(t -> new FamilyStatusResponse.TopicView(t.name(), t.getDisplayName(), t.getIcon()))
                .toList();

        return new FamilyStatusResponse.CatalogResponse(settings.getFamilyTitle(), games, topics);
    }

    public String getOrCreateSessionKey(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        String key = (String) session.getAttribute(SESSION_KEY);
        if (key == null || key.isBlank()) {
            key = UUID.randomUUID().toString();
            session.setAttribute(SESSION_KEY, key);
        }
        return key;
    }

    public String getNickname(HttpServletRequest request, String fallback) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            String nick = (String) session.getAttribute(SESSION_NICKNAME);
            if (nick != null && !nick.isBlank()) {
                return nick;
            }
        }
        return (fallback == null || fallback.isBlank()) ? "Thành viên" : fallback.trim();
    }

    public String getAvatar(HttpServletRequest request, String fallback) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            String avatar = (String) session.getAttribute(SESSION_AVATAR);
            if (avatar != null && !avatar.isBlank()) {
                return avatar;
            }
        }
        return (fallback == null || fallback.isBlank()) ? "😀" : fallback.trim();
    }

    private void checkAndRecordAttempt(String clientKey) {
        Instant now = Instant.now(clock);
        Instant cutoff = now.minusSeconds(WINDOW_SECONDS);

        // Global bucket protects against distributed or spoofed-header brute force
        synchronized (globalAttempts) {
            while (!globalAttempts.isEmpty() && globalAttempts.peekFirst().isBefore(cutoff)) {
                globalAttempts.pollFirst();
            }
            if (globalAttempts.size() >= MAX_GLOBAL_ATTEMPTS_PER_MINUTE) {
                throw new RateLimitExceededException("Cổng gia đình đang tạm khóa 1 phút do quá nhiều lượt thử sai.");
            }
            globalAttempts.addLast(now);
        }

        // Periodically prune stale client buckets to prevent unbounded memory growth
        if (attemptsByClient.size() > 500) {
            attemptsByClient.entrySet().removeIf(entry -> {
                Deque<Instant> q = entry.getValue();
                synchronized (q) {
                    while (!q.isEmpty() && q.peekFirst().isBefore(cutoff)) {
                        q.pollFirst();
                    }
                    return q.isEmpty();
                }
            });
        }

        Deque<Instant> deque = attemptsByClient.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                deque.pollFirst();
            }
            if (deque.size() >= MAX_ATTEMPTS_PER_MINUTE) {
                throw new RateLimitExceededException("Bạn nhập sai quá nhiều lần. Vui lòng thử lại sau 1 phút.");
            }
            deque.addLast(now);
        }
    }

    private String resolveClientKey(HttpServletRequest request) {
        if (trustForwardedHeaders) {
            String cfIp = request.getHeader("CF-Connecting-IP");
            if (cfIp != null && !cfIp.isBlank()) {
                return cfIp.trim();
            }
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                return xff.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }
}
