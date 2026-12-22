package com.quizgame.service;

import com.quizgame.dto.AdminQuestionView;
import com.quizgame.dto.AuditLogView;
import com.quizgame.dto.CreateUserRequest;
import com.quizgame.dto.UserProfileResponse;
import com.quizgame.entity.Question;
import com.quizgame.entity.UserAccount;
import com.quizgame.entity.VerificationStatus;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.AdminAuditLogRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Handles administrative user provisioning, question status management, and audit queries.
 */
@Service
public class AdminService {

    private final UserAccountRepository userRepository;
    private final QuestionRepository questionRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final Clock clock;

    public AdminService(
            UserAccountRepository userRepository,
            QuestionRepository questionRepository,
            AdminAuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.questionRepository = questionRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public UserProfileResponse createUser(CreateUserRequest request, String actorUsername) {
        String normalizedUsername = request.username().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new GameRuleException("Username already exists");
        }

        Instant now = Instant.now(clock);
        String hashedPassword = passwordEncoder.encode(request.password());
        UserAccount created = userRepository.save(new UserAccount(
                normalizedUsername,
                request.displayName().trim(),
                hashedPassword,
                request.role(),
                now
        ));

        auditService.record(
                actorUsername,
                "CREATE_USER",
                "USER",
                String.valueOf(created.getId()),
                "username=" + created.getUsername() + ", role=" + created.getRole()
        );

        return toProfile(created);
    }

    @Transactional(readOnly = true)
    public List<UserProfileResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(this::toProfile)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminQuestionView> listQuestions() {
        return questionRepository.findAll().stream()
                .map(q -> new AdminQuestionView(
                        q.getId(),
                        q.getCode(),
                        q.getType(),
                        q.getContent(),
                        q.getDifficulty(),
                        q.getLevel(),
                        q.isActive(),
                        q.getVerificationStatus(),
                        q.getSourceInfo()
                ))
                .toList();
    }

    @Transactional
    public AdminQuestionView updateQuestionStatus(Long questionId, boolean active, String actorUsername) {
        Question question = questionRepository.findById(questionId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found"));

        if (active && question.getVerificationStatus() == VerificationStatus.NEEDS_VERIFICATION) {
            throw new GameRuleException("Cannot activate unverified question");
        }

        question.updateActiveStatus(active, Instant.now(clock));
        auditService.record(
                actorUsername,
                active ? "ENABLE_QUESTION" : "DISABLE_QUESTION",
                "QUESTION",
                question.getCode(),
                "active=" + active
        );

        return new AdminQuestionView(
                question.getId(),
                question.getCode(),
                question.getType(),
                question.getContent(),
                question.getDifficulty(),
                question.getLevel(),
                question.isActive(),
                question.getVerificationStatus(),
                question.getSourceInfo()
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLogView> listRecentAuditLogs() {
        return auditLogRepository.findTop50ByOrderByCreatedAtDesc().stream()
                .map(a -> new AuditLogView(
                        a.getId(),
                        a.getActorUsername(),
                        a.getAction(),
                        a.getTargetType(),
                        a.getTargetId(),
                        a.getDetails(),
                        a.getCreatedAt()
                ))
                .toList();
    }

    private UserProfileResponse toProfile(UserAccount user) {
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt()
        );
    }
}
