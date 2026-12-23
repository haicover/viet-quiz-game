package com.quizgame.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.dto.NhanhNhuChopDtos;
import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionChoice;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.RoomPlayer;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.QuestionChoiceRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.RoomPlayerRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Authoritative realtime engine for "Nhanh như chớp" (HTV7 format):
 * - 2 minutes (120s) continuous rapid-fire questions (no skipping allowed)
 * - Right answer: +1 step up the 10-step slope
 * - Wrong answer: slide straight back to step 0
 * - Score = longest consecutive correct streak (not cumulative sum)
 */
@Service
public class NhanhNhuChopGameService {

    private static final int DURATION_SECONDS = 120;
    private static final int MAX_SLOPE = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final QuestionRepository questionRepository;
    private final QuestionChoiceRepository choiceRepository;
    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyHistoryService historyService;
    private final Clock clock;

    public NhanhNhuChopGameService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            QuestionRepository questionRepository,
            QuestionChoiceRepository choiceRepository,
            ObjectMapper objectMapper,
            SimpMessagingTemplate messagingTemplate,
            FamilyHistoryService historyService,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.questionRepository = questionRepository;
        this.choiceRepository = choiceRepository;
        this.objectMapper = objectMapper;
        this.messagingTemplate = messagingTemplate;
        this.historyService = historyService;
        this.clock = clock;
    }

    @Transactional
    public NhanhNhuChopDtos.NhanhStateView startGame(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        if (room.getGameMode() != GameshowMode.NHANH_NHU_CHOP) {
            throw new GameRuleException("Phòng này không phải chế độ Nhanh như chớp");
        }

        Instant now = Instant.now(clock);
        StoredState state = new StoredState();
        state.phase = "PLAYING";
        state.currentIndex = 0;
        state.currentStep = 0;
        state.bestStreak = 0;
        state.turnPlayerIdx = 0;
        state.deadlineAt = now.plusSeconds(DURATION_SECONDS);
        state.deck = buildDeck(room.getVariant() == FamilyRoom.Variant.CLASSIC ? 30 : 24, room.getTopicFilter());

        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional(readOnly = true)
    public NhanhNhuChopDtos.NhanhStateView getState(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null) {
            throw new ResourceNotFoundException("Ván Nhanh như chớp chưa được khởi tạo");
        }
        return toView(room, state, sessionKey);
    }

    @Transactional
    public NhanhNhuChopDtos.NhanhStateView submitAnswer(String roomCode, String rawChoice, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null || !"PLAYING".equals(state.phase)) {
            throw new GameRuleException("Ván chơi đã kết thúc hoặc chưa bắt đầu");
        }
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer active = players.isEmpty() ? null : players.get(state.turnPlayerIdx % players.size());
        if (active != null && !active.getSessionKey().equals(sessionKey) && !isHost(room, sessionKey)) {
            throw new ForbiddenOperationException("Chưa đến lượt bạn — đang là lượt của " + active.getNickname());
        }

        Instant now = Instant.now(clock);
        if (now.isAfter(state.deadlineAt)) {
            state.phase = "FINISHED";
            state.lastFeedback = "⏰ Hết 2 phút! Chuỗi đúng dài nhất của bạn là " + state.bestStreak + " điểm.";
            saveHostScore(room, state.bestStreak);
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
            saveState(room, state);
            broadcast(room, state);
            return toView(room, state, sessionKey);
        }

        String choice = rawChoice == null ? "" : rawChoice.trim().toUpperCase(Locale.ROOT);
        StoredQuestion current = state.deck.get(state.currentIndex);

        if (choice.equals(current.correctLabel)) {
            state.currentStep = Math.min(MAX_SLOPE, state.currentStep + 1);
            if (state.currentStep > state.bestStreak) {
                state.bestStreak = state.currentStep;
            }
            state.lastCorrect = true;
            state.lastFeedback = "✅ " + (active != null ? active.getNickname() + " đúng! " : "Chính xác! ") + "Leo lên nấc " + state.currentStep + "!";
        } else {
            state.currentStep = 0; // HTV7 signature rule: drop straight back to step 0
            state.lastCorrect = false;
            state.lastFeedback = "❌ Sai rồi! (Đáp án đúng: " + current.correctLabel + ") — Trượt thẳng về nấc 0!";
        }

        if (state.currentIndex + 1 >= state.deck.size() || state.currentStep >= MAX_SLOPE) {
            state.phase = "FINISHED";
            saveHostScore(room, state.bestStreak);
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
        } else {
            state.currentIndex += 1;
            if (!players.isEmpty()) {
                state.turnPlayerIdx = (state.turnPlayerIdx + 1) % players.size();
            }
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, sessionKey);
    }

    @Transactional
    public NhanhNhuChopDtos.NhanhStateView finish(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        if (state != null && "PLAYING".equals(state.phase)) {
            state.phase = "FINISHED";
            state.lastFeedback = "⏰ Hết giờ! Điểm chung cuộc (chuỗi dài nhất): " + state.bestStreak;
            saveHostScore(room, state.bestStreak);
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
            saveState(room, state);
            broadcast(room, state);
        }
        return toView(room, state, sessionKey);
    }

    private void saveHostScore(FamilyRoom room, int streak) {
        if (room.getHostPlayerId() == null) return;
        playerRepository.findById(room.getHostPlayerId()).ifPresent(p -> {
            p.setScore(streak);
            playerRepository.save(p);
        });
    }

    private List<StoredQuestion> buildDeck(int count, String topicFilter) {
        List<StoredQuestion> pool = new ArrayList<>();
        List<Question> preferred = new ArrayList<>();
        List<Question> allActive = new ArrayList<>(questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE));
        if (topicFilter != null && !topicFilter.isBlank() && !"ALL".equalsIgnoreCase(topicFilter)) {
            preferred.addAll(questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE, topicFilter));
            allActive.removeIf(q -> topicFilter.equalsIgnoreCase(q.getTopicCode()));
        }
        Collections.shuffle(preferred, RANDOM);
        Collections.shuffle(allActive, RANDOM);

        List<Question> dbQuestions = new ArrayList<>(preferred);
        dbQuestions.addAll(allActive);

        for (Question q : dbQuestions) {
            List<QuestionChoice> qChoices = choiceRepository.findByQuestionIdOrderByChoiceLabelAsc(q.getId());
            if (qChoices.size() < 4) continue;
            String origCorrect = q.getPrimaryAnswer().trim().toUpperCase(Locale.ROOT);
            String correctText = qChoices.stream()
                    .filter(c -> c.getChoiceLabel().equalsIgnoreCase(origCorrect))
                    .map(QuestionChoice::getChoiceText)
                    .findFirst()
                    .orElse(qChoices.get(0).getChoiceText());
            List<String> shuffledTexts = new ArrayList<>(qChoices.stream().map(QuestionChoice::getChoiceText).toList());
            Collections.shuffle(shuffledTexts, RANDOM);
            List<String> labels = List.of("A", "B", "C", "D");
            List<StoredChoice> choices = new ArrayList<>();
            String newCorrect = "A";
            for (int i = 0; i < 4; i++) {
                choices.add(new StoredChoice(labels.get(i), shuffledTexts.get(i)));
                if (shuffledTexts.get(i).equals(correctText)) newCorrect = labels.get(i);
            }
            pool.add(new StoredQuestion(q.getContent(), choices, newCorrect));
            if (pool.size() >= count) break;
        }

        if (pool.size() < count) {
            List<StoredQuestion> fallback = new ArrayList<>(List.of(
                    q("Con gì đầu dê mình ốc?", "Con dốc", "Con ốc sên", "Con dê núi", "Con lợn"),
                    q("Cái gì càng rửa càng bẩn?", "Nước", "Khăn mặt", "Bàn tay", "Chén bát"),
                    q("Tháng nào ngắn nhất trong năm?", "Tháng 2", "Tháng 1", "Tháng 4", "Tháng 12"),
                    q("Loài cá nào biết bay trên mặt nước?", "Cá chuồn", "Cá chép", "Cá trê", "Cá bống"),
                    q("Bánh nào không có nhân mà nghe tên rất 'đau'?", "Bánh tét", "Bánh giò", "Bánh chưng", "Bánh dày"),
                    q("Cây gì không có lá nhưng lại rất nhiều gai ở văn phòng?", "Xương rồng", "Hoa hồng", "Cây tre", "Cây bàng"),
                    q("Đường nào dài nhất ở Việt Nam nối Bắc – Nam?", "Quốc lộ 1A", "Đường Láng", "Đường Nguyễn Huệ", "Đường Bùi Viện"),
                    q("Vua nào của Việt Nam có tên gắn với truyền thuyết trả gươm?", "Lê Lợi", "Lý Thái Tổ", "Trần Nhân Tông", "Đinh Bộ Lĩnh"),
                    q("Con cua tám cẳng hai càng, hỏi nó bò ngang hay bò dọc?", "Bò ngang", "Bò dọc", "Bò lùi", "Nhảy cóc"),
                    q("Loại quả nào tên nghe rất chua nhưng ăn lại ngọt?", "Quả hồng", "Quả chanh", "Quả me", "Quả khế"),
                    q("Cầu Rồng phun lửa nổi tiếng nằm ở thành phố nào?", "Đà Nẵng", "Huế", "Hải Phòng", "Cần Thơ"),
                    q("Con sông nào chảy qua thủ đô Hà Nội?", "Sông Hồng", "Sông Hương", "Sông Hàn", "Sông Tiền"),
                    q("Con gì đi nằm, đứng nằm, ngủ lại đứng?", "Con ngựa", "Con chó", "Con mèo", "Con gà"),
                    q("Cái gì của bạn mà người khác dùng nhiều hơn bạn?", "Tên của bạn", "Cái ví", "Điện thoại", "Đôi giày"),
                    q("Môn thể thao nào càng thắng càng lùi?", "Kéo co", "Chạy bộ", "Bơi lội", "Cầu lông"),
                    q("Con gì mang được cả ngôi nhà trên lưng?", "Con ốc sên", "Con kiến", "Con rùa", "Cả ốc sên và rùa"),
                    q("Nơi nào có biển mà không có nước?", "Bản đồ", "Sa mạc", "Bờ đê", "Rừng núi"),
                    q("Quả gì nghe tên đã thấy nặng?", "Quả tạ", "Quả dưa", "Quả bưởi", "Quả mít"),
                    q("Bánh nào đi cùng 'cá' nhưng không có cá?", "Bánh cáy", "Bánh đúc", "Bánh trôi", "Bánh rán"),
                    q("Con gì không chân mà leo núi cực giỏi?", "Con rắn", "Con dê", "Con khỉ", "Con hổ"),
                    q("Vật gì càng đập càng lớn tiếng mà không bao giờ khóc?", "Cái trống", "Cái bàn", "Cái ly", "Cái gối"),
                    q("Tháng nào trong năm có 28 ngày?", "Tháng nào cũng có", "Chỉ tháng 2", "Chỉ tháng 12", "Chỉ tháng 6"),
                    q("Đỉnh núi cao nhất Việt Nam nằm ở tỉnh nào?", "Lào Cai", "Nghệ An", "Lâm Đồng", "Quảng Nam"),
                    q("Loài hoa nào là biểu tượng mùa hè của học trò Việt Nam?", "Hoa phượng", "Hoa đào", "Hoa mai", "Hoa cúc"),
                    q("Chữ cái nào đứng giữa 'bánh' và 'mì'?", "Khoảng trắng", "Chữ H", "Chữ N", "Chữ I"),
                    q("Cái gì có cổ nhưng không có đầu?", "Cái áo", "Cái ghế", "Cái chén", "Cái thước"),
                    q("Con gì vừa bay vừa có chữ 'chuồn'?", "Chuồn chuồn", "Cào cào", "Châu chấu", "Bướm đêm"),
                    q("Tỉnh nào nổi tiếng với câu 'đi dễ khó về' vì cảnh đẹp sông nước?", "Miền Tây (Cần Thơ)", "Hà Giang", "Quảng Ninh", "Bắc Ninh")
            ));
            Collections.shuffle(fallback, RANDOM);
            for (StoredQuestion sq : fallback) {
                if (pool.size() >= count) break;
                pool.add(sq);
            }
        }
        return pool;
    }

    private StoredQuestion q(String text, String correct, String w1, String w2, String w3) {
        List<String> opts = new ArrayList<>(List.of(correct, w1, w2, w3));
        Collections.shuffle(opts, RANDOM);
        List<String> labels = List.of("A", "B", "C", "D");
        List<StoredChoice> choices = new ArrayList<>();
        String cLabel = "A";
        for (int i = 0; i < 4; i++) {
            choices.add(new StoredChoice(labels.get(i), opts.get(i)));
            if (opts.get(i).equals(correct)) cLabel = labels.get(i);
        }
        return new StoredQuestion(text, choices, cLabel);
    }

    private NhanhNhuChopDtos.NhanhStateView toView(FamilyRoom room, StoredState state, String selfSessionKey) {
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer active = players.isEmpty() ? null : players.get(state.turnPlayerIdx % players.size());
        boolean isHost = selfSessionKey != null && isHost(room, selfSessionKey);
        boolean isMyTurn = active != null && selfSessionKey != null && active.getSessionKey().equals(selfSessionKey);

        StoredQuestion current = state.deck.get(Math.min(state.currentIndex, state.deck.size() - 1));
        List<NhanhNhuChopDtos.ChoiceView> choices = current.choices.stream()
                .map(c -> new NhanhNhuChopDtos.ChoiceView(c.label, c.text))
                .toList();
        return new NhanhNhuChopDtos.NhanhStateView(
                room.getRoomCode(),
                state.phase,
                state.currentIndex,
                state.deck.size(),
                state.currentStep,
                state.bestStreak,
                state.deadlineAt,
                current.content,
                choices,
                state.lastFeedback,
                state.lastCorrect,
                isHost,
                active == null ? "" : active.getNickname(),
                isMyTurn || isHost
        );
    }

    private void broadcast(FamilyRoom room, StoredState state) {
        messagingTemplate.convertAndSend("/topic/room/" + room.getRoomCode() + "/nhanh-nhu-chop", toView(room, state, null));
    }

    private FamilyRoom findRoom(String roomCode) {
        return roomRepository.findByRoomCodeIgnoreCase(roomCode.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phòng mã: " + roomCode));
    }

    private boolean isHost(FamilyRoom room, String sessionKey) {
        return playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .map(p -> p.getId().equals(room.getHostPlayerId()))
                .orElse(false);
    }

    private void requireHost(FamilyRoom room, String sessionKey) {
        if (!isHost(room, sessionKey)) {
            throw new ForbiddenOperationException("Chỉ người chơi chính (chủ phòng) mới bấm trả lời được");
        }
    }

    private void saveState(FamilyRoom room, StoredState state) {
        try {
            room.setStateJson(objectMapper.writeValueAsString(state));
            room.setUpdatedAt(Instant.now(clock));
            roomRepository.save(room);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể lưu trạng thái Nhanh như chớp", e);
        }
    }

    private StoredState readState(FamilyRoom room) {
        if (room.getStateJson() == null || room.getStateJson().isBlank()) return null;
        try {
            return objectMapper.readValue(room.getStateJson(), StoredState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể đọc trạng thái Nhanh như chớp", e);
        }
    }

    public static class StoredState {
        public String phase;
        public int currentIndex;
        public int currentStep;
        public int bestStreak;
        public int turnPlayerIdx;
        public Instant deadlineAt;
        public String lastFeedback;
        public boolean lastCorrect;
        public List<StoredQuestion> deck = new ArrayList<>();
    }

    public static class StoredQuestion {
        public String content;
        public List<StoredChoice> choices = new ArrayList<>();
        public String correctLabel;

        public StoredQuestion() {}

        public StoredQuestion(String content, List<StoredChoice> choices, String correctLabel) {
            this.content = content;
            this.choices = choices;
            this.correctLabel = correctLabel;
        }
    }

    public static class StoredChoice {
        public String label;
        public String text;

        public StoredChoice() {}

        public StoredChoice(String label, String text) {
            this.label = label;
            this.text = text;
        }
    }
}
