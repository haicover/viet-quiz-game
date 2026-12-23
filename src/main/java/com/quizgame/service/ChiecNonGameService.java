package com.quizgame.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.dto.ChiecNonDtos;
import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.RoomPlayer;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.RoomPlayerRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative realtime engine for "Chiếc nón kỳ diệu" (VTV3 format):
 * - Wheel with points (100..1000) & specials (Mất lượt, Mất điểm, May mắn, Thêm lượt, Nhân đôi, Chia đôi)
 * - Guess Vietnamese letters (diacritics reveal automatically for matching base letter)
 * - 3 consecutive errors reset round score & pass the turn
 * - Solve full puzzle anytime to lock in round victory
 */
@Service
public class ChiecNonGameService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public static final List<ChiecNonDtos.WheelSegment> WHEEL_SEGMENTS = List.of(
            new ChiecNonDtos.WheelSegment("500", "POINTS", 500, "#2563eb"),
            new ChiecNonDtos.WheelSegment("200", "POINTS", 200, "#16a34a"),
            new ChiecNonDtos.WheelSegment("Mất lượt", "SKIP", 0, "#dc2626"),
            new ChiecNonDtos.WheelSegment("800", "POINTS", 800, "#7c3aed"),
            new ChiecNonDtos.WheelSegment("300", "POINTS", 300, "#0891b2"),
            new ChiecNonDtos.WheelSegment("May mắn", "LUCKY", 1000, "#f59e0b"),
            new ChiecNonDtos.WheelSegment("100", "POINTS", 100, "#059669"),
            new ChiecNonDtos.WheelSegment("Nhân đôi", "DOUBLE", 0, "#ec4899"),
            new ChiecNonDtos.WheelSegment("400", "POINTS", 400, "#4f46e5"),
            new ChiecNonDtos.WheelSegment("Mất điểm", "BANKRUPT", 0, "#111827"),
            new ChiecNonDtos.WheelSegment("1000", "POINTS", 1000, "#eab308"),
            new ChiecNonDtos.WheelSegment("Thêm lượt", "EXTRA", 300, "#14b8a6"),
            new ChiecNonDtos.WheelSegment("600", "POINTS", 600, "#d97706"),
            new ChiecNonDtos.WheelSegment("Chia đôi", "HALF", 0, "#64748b")
    );

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final QuestionRepository questionRepository;
    private final AnswerNormalizer answerNormalizer;
    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyHistoryService historyService;
    private final Clock clock;

    public ChiecNonGameService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            QuestionRepository questionRepository,
            AnswerNormalizer answerNormalizer,
            ObjectMapper objectMapper,
            SimpMessagingTemplate messagingTemplate,
            FamilyHistoryService historyService,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.questionRepository = questionRepository;
        this.answerNormalizer = answerNormalizer;
        this.objectMapper = objectMapper;
        this.messagingTemplate = messagingTemplate;
        this.historyService = historyService;
        this.clock = clock;
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView startGame(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        if (room.getGameMode() != GameshowMode.CHIEC_NON_KY_DIEU) {
            throw new GameRuleException("Phòng này không phải chế độ Chiếc nón kỳ diệu");
        }

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        for (RoomPlayer p : players) {
            p.setScore(0);
            playerRepository.save(p);
        }

        StoredState state = new StoredState();
        state.phase = "NEED_SPIN";
        state.roundIndex = 0;
        state.deck = buildDeck(room.getVariant() == FamilyRoom.Variant.CLASSIC ? 5 : 3, room.getTopicFilter());
        state.turnPlayerIdx = 0;
        state.roundScores = new HashMap<>();
        state.strikes = new HashMap<>();
        state.guessedLetters = new ArrayList<>();
        state.lastWheelIndex = 0;
        state.lastWheelLabel = "";
        state.bannerText = "Bắt đầu vòng 1! Mời người đầu tiên quay chiếc nón.";

        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional(readOnly = true)
    public ChiecNonDtos.ChiecNonStateView getState(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null) {
            throw new ResourceNotFoundException("Ván Chiếc nón kỳ diệu chưa được khởi tạo");
        }
        return toView(room, state, sessionKey);
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView spin(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null || !"NEED_SPIN".equals(state.phase)) {
            throw new GameRuleException("Hiện chưa đến lúc quay nón");
        }
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer active = requireActiveTurn(players, state, sessionKey);
        String pid = active.getId().toString();

        int idx = RANDOM.nextInt(WHEEL_SEGMENTS.size());
        ChiecNonDtos.WheelSegment seg = WHEEL_SEGMENTS.get(idx);
        state.lastWheelIndex = idx;
        state.lastWheelLabel = seg.label();
        state.luckySpin = false;

        switch (seg.type()) {
            case "SKIP" -> {
                state.bannerText = "Ô Mất lượt! Lượt quay chuyển sang người tiếp theo.";
                advanceTurn(state, players.size());
                state.phase = "NEED_SPIN";
            }
            case "BANKRUPT" -> {
                state.roundScores.put(pid, 0L);
                state.bannerText = "Ô Mất điểm! " + active.getNickname() + " bị về 0 điểm vòng này.";
                advanceTurn(state, players.size());
                state.phase = "NEED_SPIN";
            }
            case "DOUBLE" -> {
                long doubled = state.roundScores.getOrDefault(pid, 0L) * 2;
                state.roundScores.put(pid, doubled);
                state.pendingWheelValue = 300;
                state.phase = "NEED_LETTER";
                state.bannerText = "Ô Nhân đôi! Điểm vòng nhân 2 — mời bạn đoán 1 chữ cái!";
            }
            case "HALF" -> {
                long halved = state.roundScores.getOrDefault(pid, 0L) / 2;
                state.roundScores.put(pid, halved);
                state.pendingWheelValue = 200;
                state.phase = "NEED_LETTER";
                state.bannerText = "Ô Chia đôi! Điểm vòng giảm một nửa — mời bạn đoán 1 chữ cái!";
            }
            case "LUCKY" -> {
                state.luckySpin = true;
                state.pendingWheelValue = seg.value();
                state.phase = "NEED_LETTER";
                state.bannerText = "🌟 Ô May mắn (+1000 điểm)! Hãy chọn 1 chữ cái bất kỳ.";
            }
            case "EXTRA" -> {
                state.pendingWheelValue = seg.value();
                state.phase = "NEED_LETTER";
                state.bannerText = "Ô Thêm lượt (+300 điểm/chữ)! Mời bạn chọn 1 chữ cái.";
            }
            default -> {
                state.pendingWheelValue = seg.value();
                state.phase = "NEED_LETTER";
                state.bannerText = active.getNickname() + " quay vào ô " + seg.value() + " điểm! Chọn 1 chữ cái nhé.";
            }
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView guessLetter(String roomCode, String rawLetter, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null || !"NEED_LETTER".equals(state.phase)) {
            throw new GameRuleException("Vui lòng quay chiếc nón trước khi đoán chữ cái");
        }
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer active = requireActiveTurn(players, state, sessionKey);
        String pid = active.getId().toString();

        String letter = normalizeBaseLetter(rawLetter);
        if (letter.length() != 1 || !Character.isLetter(letter.charAt(0))) {
            throw new GameRuleException("Vui lòng chọn đúng 1 chữ cái");
        }

        if (state.guessedLetters.contains(letter)) {
            handleError(state, players, active, "Chữ '" + letter + "' đã được lật rồi!");
        } else {
            state.guessedLetters.add(letter);
            StoredPuzzle puzzle = state.deck.get(state.roundIndex);
            int hits = countLetterHits(puzzle.answer, letter);
            if (hits > 0) {
                long gained = (long) hits * state.pendingWheelValue;
                if (state.luckySpin) gained += 500;
                state.roundScores.put(pid, state.roundScores.getOrDefault(pid, 0L) + gained);
                state.strikes.put(pid, 0);

                if (isFullyRevealed(puzzle.answer, state.guessedLetters)) {
                    completeRound(room, state, active, "🎉 Tuyệt vời! " + active.getNickname() + " lật mở hết ô chữ!");
                } else {
                    state.phase = "NEED_SPIN";
                    state.bannerText = "✅ Có " + hits + " chữ '" + letter + "'! (+" + gained + " điểm) — Mời quay tiếp hoặc giải ô chữ!";
                }
            } else {
                handleError(state, players, active, "Rất tiếc, không có chữ '" + letter + "'!");
            }
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView solvePuzzle(String roomCode, String rawAnswer, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null || "ROUND_WON".equals(state.phase)) {
            throw new GameRuleException("Vòng chơi hiện không thể giải ô chữ");
        }
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer active = requireActiveTurn(players, state, sessionKey);

        StoredPuzzle puzzle = state.deck.get(state.roundIndex);
        String normGuess = stripDiacritics(answerNormalizer.normalize(rawAnswer));
        String normTarget = stripDiacritics(answerNormalizer.normalize(puzzle.answer));

        if (!normTarget.isEmpty() && normGuess.equals(normTarget)) {
            String pid = active.getId().toString();
            state.roundScores.put(pid, state.roundScores.getOrDefault(pid, 0L) + 1000);
            completeRound(room, state, active, "🏆 " + active.getNickname() + " giải chính xác ô chữ (+1000 thưởng)!");
        } else {
            handleError(state, players, active, "Giải ô chữ chưa đúng rồi!");
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView skipTurn(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        if (state == null || "ROUND_WON".equals(state.phase)) {
            throw new GameRuleException("Không thể bỏ qua lượt ở trạng thái này");
        }
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        advanceTurn(state, players.size());
        state.phase = "NEED_SPIN";
        state.bannerText = "⏭ Chủ phòng đã chuyển lượt cho người tiếp theo.";
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional
    public ChiecNonDtos.ChiecNonStateView nextRound(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        if (state == null || !"ROUND_WON".equals(state.phase)) {
            throw new GameRuleException("Chưa hết vòng hiện tại");
        }
        if (state.roundIndex + 1 >= state.deck.size()) {
            return startGame(roomCode, sessionKey);
        }
        state.roundIndex += 1;
        state.phase = "NEED_SPIN";
        state.guessedLetters = new ArrayList<>();
        state.roundScores = new HashMap<>();
        state.strikes = new HashMap<>();
        state.bannerText = "Bắt đầu vòng " + (state.roundIndex + 1) + "! Mời quay chiếc nón.";
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    private void handleError(StoredState state, List<RoomPlayer> players, RoomPlayer active, String msg) {
        String pid = active.getId().toString();
        int newStrikes = state.strikes.getOrDefault(pid, 0) + 1;
        if (newStrikes >= 3) {
            state.roundScores.put(pid, 0L);
            state.strikes.put(pid, 0);
            state.bannerText = msg + " Đủ 3 lỗi liên tiếp — mất điểm vòng này và chuyển lượt!";
        } else {
            state.strikes.put(pid, newStrikes);
            state.bannerText = msg + " (" + newStrikes + "/3 lỗi) — Chuyển lượt!";
        }
        advanceTurn(state, players.size());
        state.phase = "NEED_SPIN";
    }

    private void completeRound(FamilyRoom room, StoredState state, RoomPlayer winner, String banner) {
        long earned = state.roundScores.getOrDefault(winner.getId().toString(), 0L);
        winner.setScore(winner.getScore() + earned);
        playerRepository.save(winner);
        state.phase = "ROUND_WON";
        state.bannerText = banner;
        if (state.roundIndex + 1 >= state.deck.size()) {
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
        }
    }

    private void advanceTurn(StoredState state, int count) {
        if (count > 0) state.turnPlayerIdx = (state.turnPlayerIdx + 1) % count;
    }

    private int countLetterHits(String puzzle, String baseLetter) {
        int count = 0;
        for (int i = 0; i < puzzle.length(); i++) {
            String ch = normalizeBaseLetter(String.valueOf(puzzle.charAt(i)));
            if (ch.equals(baseLetter)) count++;
        }
        return count;
    }

    private boolean isFullyRevealed(String puzzle, List<String> guessed) {
        for (int i = 0; i < puzzle.length(); i++) {
            char c = puzzle.charAt(i);
            if (Character.isLetter(c) && !guessed.contains(normalizeBaseLetter(String.valueOf(c)))) {
                return false;
            }
        }
        return true;
    }

    private String maskPuzzle(String puzzle, List<String> guessed, boolean revealAll) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < puzzle.length(); i++) {
            char c = puzzle.charAt(i);
            if (Character.isWhitespace(c)) {
                sb.append("   ");
            } else if (!Character.isLetter(c)) {
                sb.append(c).append(' ');
            } else if (revealAll || guessed.contains(normalizeBaseLetter(String.valueOf(c)))) {
                sb.append(Character.toUpperCase(c)).append(' ');
            } else {
                sb.append("▢ ");
            }
        }
        return sb.toString().trim();
    }

    private String normalizeBaseLetter(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String plain = stripDiacritics(raw.trim()).toUpperCase(Locale.ROOT);
        return plain.substring(0, 1);
    }

    private String stripDiacritics(String input) {
        String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private List<StoredPuzzle> buildDeck(int count, String topicFilter) {
        List<StoredPuzzle> pool = new ArrayList<>();
        // Pull suitable Vietnamese phrases from Question DB honoring topicFilter first
        List<Question> dbCandidates = new ArrayList<>();
        if (topicFilter != null && !topicFilter.isBlank() && !"ALL".equalsIgnoreCase(topicFilter)) {
            dbCandidates.addAll(questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.WORD_ARRANGEMENT, topicFilter));
            dbCandidates.addAll(questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.IMAGE_GUESS, topicFilter));
        }
        Collections.shuffle(dbCandidates, RANDOM);
        for (Question q : dbCandidates) {
            String ans = q.getPrimaryAnswer() == null ? "" : q.getPrimaryAnswer().trim().toUpperCase(Locale.ROOT);
            if (ans.length() >= 4 && ans.length() <= 24 && !ans.contains("\n")) {
                String hint = (q.getHintText() != null && !q.getHintText().isBlank())
                        ? q.getHintText()
                        : "Cụm từ tiếng Việt quen thuộc";
                pool.add(new StoredPuzzle(ans, hint));
            }
        }
        List<StoredPuzzle> builtins = new ArrayList<>(List.of(
                new StoredPuzzle("PHỐ CỔ HỘI AN", "Di sản văn hóa thế giới ở Quảng Nam"),
                new StoredPuzzle("BÁNH CHƯNG XANH", "Món ăn truyền thống ngày Tết miền Bắc"),
                new StoredPuzzle("VỊNH HẠ LONG", "Kỳ quan thiên nhiên nổi tiếng ở Quảng Ninh"),
                new StoredPuzzle("UỐNG NƯỚC NHỚ NGUỒN", "Thành ngữ khuyên biết ơn cội nguồn"),
                new StoredPuzzle("CHỢ BẾN THÀNH", "Biểu tượng quen thuộc giữa lòng TP.HCM"),
                new StoredPuzzle("ÁO DÀI VIỆT NAM", "Trang phục truyền thống thanh lịch"),
                new StoredPuzzle("ĐIỆN BIÊN PHỦ", "Chiến thắng lịch sử lừng lẫy năm 1954"),
                new StoredPuzzle("CẦU RỒNG ĐÀ NẴNG", "Cây cầu phun lửa và nước nổi tiếng miền Trung"),
                new StoredPuzzle("LÁ LÀNH ĐÙM LÁ RÁCH", "Tục ngữ về tinh thần tương thân tương ái"),
                new StoredPuzzle("HỒ HOÀN KIẾM", "Hồ nước gắn liền truyền thuyết trả gươm ở Hà Nội"),
                new StoredPuzzle("PHỞ BÒ HÀ NỘI", "Món ăn sáng quốc hồn quốc túy của Việt Nam"),
                new StoredPuzzle("ĐỘNG PHONG NHA", "Di sản thiên nhiên nổi tiếng tại Quảng Bình"),
                new StoredPuzzle("NÓN LÁ HUẾ", "Vật dụng che nắng duyên dáng vùng đất cố đô"),
                new StoredPuzzle("TẾT TRUNG THU", "Ngày hội rước đèn, phá cỗ trông trăng của thiếu nhi"),
                new StoredPuzzle("BÚN BÒ HUẾ", "Đặc sản cay nồng thơm mùi sả và mắm ruốc"),
                new StoredPuzzle("ĐẤT MŨI CÀ MAU", "Vùng đất tận cùng phía Nam trên đất liền Việt Nam"),
                new StoredPuzzle("CÓ CHÍ THÌ NÊN", "Tục ngữ khích lệ tinh thần kiên trì vượt khó"),
                new StoredPuzzle("SÂN MỸ ĐÌNH", "Sân vận động quốc gia nơi diễn ra các trận cầu đỉnh cao"),
                new StoredPuzzle("CHỢ NỔI CÁI RĂNG", "Nét văn hóa sông nước đặc trưng ở Cần Thơ"),
                new StoredPuzzle("BÁNH MÌ SÀI GÒN", "Món ăn đường phố trứ danh của Việt Nam"),
                new StoredPuzzle("THÁP RÙA HỒ GƯƠM", "Biểu tượng cổ kính giữa trung tâm thủ đô"),
                new StoredPuzzle("ĂN QUẢ NHỚ KẺ TRỒNG CÂY", "Thành ngữ nhắc nhở lòng biết ơn"),
                new StoredPuzzle("RỪNG CÚC PHƯƠNG", "Vườn quốc gia đầu tiên của Việt Nam"),
                new StoredPuzzle("ĐÈO HẢI VÂN", "Cung đường đèo hùng vĩ nối Đà Nẵng và Huế"),
                new StoredPuzzle("HOA MAI VÀNG", "Loài hoa đặc trưng ngày Tết miền Nam"),
                new StoredPuzzle("HOA ĐÀO NHẬT TÂN", "Loài hoa rực rỡ báo hiệu mùa xuân miền Bắc"),
                new StoredPuzzle("CÀ PHÊ SỮA ĐÁ", "Thức uống quen thuộc mỗi sáng của người Việt"),
                new StoredPuzzle("ĐÁNH GIẶC ÂN", "Gắn với truyền thuyết cậu bé làng Gióng"),
                new StoredPuzzle("BẾN NHÀ RỒNG", "Di tích lịch sử bên sông Sài Gòn"),
                new StoredPuzzle("GẠO TÁM THƠM", "Đặc sản lúa gạo ngon nổi tiếng miền Bắc")
        ));
        Collections.shuffle(builtins, RANDOM);
        pool.addAll(builtins);
        return pool.subList(0, Math.min(count, pool.size()));
    }

    private ChiecNonDtos.ChiecNonStateView toView(FamilyRoom room, StoredState state, String selfSessionKey) {
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        int activeIdx = players.isEmpty() ? 0 : state.turnPlayerIdx % players.size();
        RoomPlayer active = players.isEmpty() ? null : players.get(activeIdx);

        StoredPuzzle puzzle = state.deck.get(Math.min(state.roundIndex, state.deck.size() - 1));
        boolean won = "ROUND_WON".equals(state.phase);
        boolean isMyTurn = active != null && active.getSessionKey().equals(selfSessionKey);
        boolean isHost = players.stream().anyMatch(p -> p.getSessionKey().equals(selfSessionKey) && p.getId().equals(room.getHostPlayerId()));

        List<ChiecNonDtos.PlayerStatus> statuses = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            RoomPlayer p = players.get(i);
            statuses.add(new ChiecNonDtos.PlayerStatus(
                    p.getId(),
                    p.getNickname(),
                    p.getAvatarEmoji(),
                    state.roundScores.getOrDefault(p.getId().toString(), 0L),
                    state.strikes.getOrDefault(p.getId().toString(), 0),
                    i == activeIdx
            ));
        }

        return new ChiecNonDtos.ChiecNonStateView(
                room.getRoomCode(),
                state.phase,
                state.roundIndex,
                state.deck.size(),
                puzzle.hint,
                maskPuzzle(puzzle.answer, state.guessedLetters, won),
                won ? puzzle.answer : null,
                state.guessedLetters,
                WHEEL_SEGMENTS,
                state.lastWheelIndex,
                state.lastWheelLabel,
                state.pendingWheelValue,
                state.luckySpin,
                state.bannerText,
                active == null ? null : active.getId(),
                active == null ? "" : active.getNickname(),
                statuses,
                isMyTurn,
                isHost
        );
    }

    private RoomPlayer requireActiveTurn(List<RoomPlayer> players, StoredState state, String sessionKey) {
        if (players.isEmpty()) throw new GameRuleException("Chưa có người chơi nào trong phòng");
        RoomPlayer active = players.get(state.turnPlayerIdx % players.size());
        if (!active.getSessionKey().equals(sessionKey)) {
            throw new ForbiddenOperationException("Chưa đến lượt bạn — đang là lượt của " + active.getNickname());
        }
        return active;
    }

    private void broadcast(FamilyRoom room, StoredState state) {
        messagingTemplate.convertAndSend("/topic/room/" + room.getRoomCode() + "/chiec-non", toView(room, state, null));
    }

    private FamilyRoom findRoom(String roomCode) {
        return roomRepository.findByRoomCodeIgnoreCase(roomCode.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phòng mã: " + roomCode));
    }

    private void requireHost(FamilyRoom room, String sessionKey) {
        boolean ok = playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .map(p -> p.getId().equals(room.getHostPlayerId()))
                .orElse(false);
        if (!ok) throw new ForbiddenOperationException("Chỉ chủ phòng (MC) mới thực hiện được thao tác này");
    }

    private void saveState(FamilyRoom room, StoredState state) {
        try {
            room.setStateJson(objectMapper.writeValueAsString(state));
            room.setUpdatedAt(Instant.now(clock));
            roomRepository.save(room);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể lưu trạng thái Chiếc nón kỳ diệu", e);
        }
    }

    private StoredState readState(FamilyRoom room) {
        if (room.getStateJson() == null || room.getStateJson().isBlank()) return null;
        try {
            return objectMapper.readValue(room.getStateJson(), StoredState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể đọc trạng thái Chiếc nón kỳ diệu", e);
        }
    }

    public static class StoredState {
        public String phase;
        public int roundIndex;
        public int turnPlayerIdx;
        public int lastWheelIndex;
        public String lastWheelLabel;
        public int pendingWheelValue;
        public boolean luckySpin;
        public String bannerText;
        public List<String> guessedLetters = new ArrayList<>();
        public Map<String, Long> roundScores = new HashMap<>();
        public Map<String, Integer> strikes = new HashMap<>();
        public List<StoredPuzzle> deck = new ArrayList<>();
    }

    public static class StoredPuzzle {
        public String answer;
        public String hint;

        public StoredPuzzle() {}

        public StoredPuzzle(String answer, String hint) {
            this.answer = answer;
            this.hint = hint;
        }
    }
}
