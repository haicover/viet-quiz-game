package com.quizgame.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.dto.MillionaireDtos;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative realtime engine for "Ai là triệu phú" (VTV3 format).
 * Supports both solo hot-seat and family audience live voting over STOMP.
 */
@Service
public class MillionaireGameService {

    // Official VTV3 prize ladder (effective 31/03/2026)
    private static final long[] LADDER_CLASSIC = {
            1_000_000, 2_000_000, 3_000_000, 4_000_000, 5_000_000,
            6_000_000, 8_000_000, 10_000_000, 14_000_000, 22_000_000,
            30_000_000, 60_000_000, 120_000_000, 250_000_000, 500_000_000
    };

    private static final long[] LADDER_QUICK = {
            1_000_000, 2_000_000, 3_000_000, 5_000_000, 10_000_000,
            15_000_000, 25_000_000, 40_000_000, 60_000_000, 100_000_000
    };

    private static final List<Integer> SAFE_CLASSIC = List.of(5, 10);
    private static final List<Integer> SAFE_QUICK = List.of(5);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final QuestionRepository questionRepository;
    private final QuestionChoiceRepository choiceRepository;
    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyHistoryService historyService;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    public MillionaireGameService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            QuestionRepository questionRepository,
            QuestionChoiceRepository choiceRepository,
            ObjectMapper objectMapper,
            SimpMessagingTemplate messagingTemplate,
            FamilyHistoryService historyService,
            JdbcTemplate jdbcTemplate,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.questionRepository = questionRepository;
        this.choiceRepository = choiceRepository;
        this.objectMapper = objectMapper;
        this.messagingTemplate = messagingTemplate;
        this.historyService = historyService;
        this.jdbcTemplate = jdbcTemplate;
        this.clock = clock;
    }

    /**
     * Initializes a new Millionaire match inside the room and broadcasts state.
     */
    @Transactional
    public MillionaireDtos.MillionaireStateView startGame(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        if (room.getGameMode() != GameshowMode.MILLIONAIRE) {
            throw new GameRuleException("Phòng này không phải chế độ Ai là triệu phú");
        }

        int total = room.getVariant() == FamilyRoom.Variant.CLASSIC ? 15 : 10;
        List<StoredQuestion> deck = buildDeck(total, room.getTopicFilter(), sessionKey);

        StoredState state = new StoredState();
        state.phase = "QUESTION";
        state.variant = room.getVariant().name();
        state.currentIndex = 0;
        state.deck = deck;
        state.eliminated = new ArrayList<>();
        state.votes = new HashMap<>();
        state.companionActive = false;

        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        saveState(room, state);

        MillionaireDtos.MillionaireStateView publicView = toView(room, state, null, false);
        broadcast(room.getRoomCode(), publicView);
        return toView(room, state, sessionKey, true);
    }

    @Transactional(readOnly = true)
    public MillionaireDtos.MillionaireStateView getState(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null) {
            throw new ResourceNotFoundException("Ván chơi Ai là triệu phú chưa được khởi tạo");
        }
        boolean isHost = isHost(room, sessionKey);
        return toView(room, state, sessionKey, isHost);
    }

    @Transactional
    public MillionaireDtos.MillionaireStateView submitAnswer(String roomCode, String rawChoice, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "QUESTION");

        String choice = normalizeChoice(rawChoice);
        if (state.eliminated.contains(choice)) {
            throw new GameRuleException("Đáp án " + choice + " đã bị loại bởi quyền 50:50");
        }

        StoredQuestion current = state.deck.get(state.currentIndex);
        state.selectedChoice = choice;
        state.companionActive = false;

        if (choice.equals(current.correctLabel)) {
            long prize = ladder(state.variant)[state.currentIndex];
            state.currentPrize = prize;
            if (isSafeMilestone(state.variant, state.currentIndex + 1)) {
                state.guaranteedPrize = prize;
            }
            if (state.currentIndex + 1 >= state.deck.size()) {
                state.phase = "WON";
                state.finalPrize = prize;
                room.setStatus(FamilyRoom.Status.FINISHED);
                updateHostScore(room, prize);
                historyService.recordMatch(room);
            } else {
                state.phase = "REVEALED";
            }
        } else {
            state.phase = "LOST";
            state.finalPrize = state.guaranteedPrize;
            room.setStatus(FamilyRoom.Status.FINISHED);
            updateHostScore(room, state.finalPrize);
            historyService.recordMatch(room);
        }

        saveState(room, state);
        broadcast(room.getRoomCode(), toView(room, state, null, false));
        return toView(room, state, sessionKey, true);
    }

    @Transactional
    public MillionaireDtos.MillionaireStateView nextQuestion(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "REVEALED");

        state.currentIndex += 1;
        state.phase = "QUESTION";
        state.selectedChoice = null;
        state.hintBanner = null;
        state.eliminated = new ArrayList<>();
        state.votes = new HashMap<>();
        state.companionActive = false;

        saveState(room, state);
        broadcast(room.getRoomCode(), toView(room, state, null, false));
        return toView(room, state, sessionKey, true);
    }

    @Transactional
    public MillionaireDtos.MillionaireStateView walkAway(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "QUESTION");

        state.phase = "WALKED_AWAY";
        state.finalPrize = state.currentPrize;
        state.companionActive = false;
        room.setStatus(FamilyRoom.Status.FINISHED);
        updateHostScore(room, state.finalPrize);
        historyService.recordMatch(room);

        saveState(room, state);
        broadcast(room.getRoomCode(), toView(room, state, null, false));
        return toView(room, state, sessionKey, true);
    }

    @Transactional
    public MillionaireDtos.MillionaireStateView useLifeline(String roomCode, String rawType, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "QUESTION");

        String type = rawType == null ? "" : rawType.trim().toUpperCase(Locale.ROOT);
        StoredQuestion current = state.deck.get(state.currentIndex);

        switch (type) {
            case "FIFTY_FIFTY" -> {
                if (state.fiftyFiftyUsed) throw new GameRuleException("Bạn đã dùng quyền 50:50 rồi");
                state.fiftyFiftyUsed = true;
                state.companionActive = false; // VTV3 rule: companion returns to seat if another lifeline is used
                List<String> wrong = new ArrayList<>();
                for (StoredChoice c : current.choices) {
                    if (!c.label.equals(current.correctLabel)) wrong.add(c.label);
                }
                Collections.shuffle(wrong, RANDOM);
                state.eliminated = new ArrayList<>(wrong.subList(0, Math.min(2, wrong.size())));
                state.hintBanner = "⚡ Máy tính đã loại bỏ 2 phương án sai!";
            }
            case "PHONE_FRIEND" -> {
                if (state.phoneFriendUsed) throw new GameRuleException("Bạn đã dùng quyền Gọi điện thoại rồi");
                state.phoneFriendUsed = true;
                state.companionActive = false; // VTV3 rule: companion returns to seat if another lifeline is used
                String suggested = pickSuggestedLabel(current.correctLabel, state.eliminated, 0.78);
                state.hintBanner = "📞 Người thân gợi ý (30s): \"Mình khá chắc đáp án là " + suggested + "!\"";
            }
            case "COMPANION" -> {
                if (state.companionUsed) throw new GameRuleException("Bạn đã dùng quyền Hỏi người đồng hành rồi");
                state.companionUsed = true;
                state.companionActive = true;
                state.votes = new HashMap<>();
                long audienceCount = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId()).stream()
                        .filter(p -> !p.getId().equals(room.getHostPlayerId()) && p.isConnected())
                        .count();
                if (audienceCount == 0) {
                    // Solo mode: generate realistic simulated family poll
                    Map<String, Integer> simulated = simulateAudienceVotes(current.correctLabel, state.eliminated, state.currentIndex);
                    state.simulatedPercentages = simulated;
                    state.hintBanner = "👥 Kết quả thăm dò từ người đồng hành (mô phỏng chơi đơn).";
                } else {
                    state.simulatedPercentages = null;
                    state.hintBanner = "👥 Mời cả nhà bấm chọn A/B/C/D trên điện thoại để trợ giúp!";
                }
            }
            case "WISE_PANEL" -> {
                if (state.currentIndex + 1 < 6) {
                    throw new GameRuleException("Quyền Hỏi Nhà thông thái chỉ mở từ câu số 6");
                }
                if (state.wisePanelUsed) throw new GameRuleException("Bạn đã dùng quyền Hỏi Nhà thông thái rồi");
                state.wisePanelUsed = true;
                state.companionActive = false; // VTV3 rule: companion returns to seat if another lifeline is used
                String tip = (current.hintText != null && !current.hintText.isBlank())
                        ? current.hintText
                        : "Hãy chú ý dữ kiện cốt lõi của câu hỏi — đáp án nghiêng về "
                        + pickSuggestedLabel(current.correctLabel, state.eliminated, 0.85) + ".";
                state.hintBanner = "🎓 Nhà thông thái tư vấn: " + tip;
            }
            default -> throw new GameRuleException("Quyền trợ giúp không hợp lệ: " + type);
        }

        saveState(room, state);
        broadcast(room.getRoomCode(), toView(room, state, null, false));
        return toView(room, state, sessionKey, true);
    }

    @Transactional
    public MillionaireDtos.MillionaireStateView castVote(String roomCode, String rawChoice, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        requirePhase(state, "QUESTION");
        if (!state.companionActive) {
            throw new GameRuleException("Hiện chưa mở lượt bình chọn khán giả");
        }
        String choice = normalizeChoice(rawChoice);
        if (state.eliminated.contains(choice)) {
            throw new GameRuleException("Đáp án này đã bị loại bởi 50:50");
        }
        state.votes.put(sessionKey, choice);
        saveState(room, state);

        boolean isHost = isHost(room, sessionKey);
        broadcast(room.getRoomCode(), toView(room, state, null, false));
        return toView(room, state, sessionKey, isHost);
    }

    private List<StoredQuestion> buildDeck(int total, String topicFilter, String sessionKey) {
        // Pure anti-repeat random selection (NO table slicing!):
        //   CLASSIC (15): 5 EASY (Q1-5) + 5 MEDIUM (Q6-10) + 5 HARD (Q11-15)
        //   QUICK   (10): 5 EASY (Q1-5) + 3 MEDIUM (Q6-8)  + 2 HARD (Q9-10)
        // Always prefers questions this player (sessionKey) has NEVER seen;
        // once a tier is exhausted after hundreds of games, picks least-recently-seen first!
        String topic = (topicFilter == null || topicFilter.isBlank())
                ? "ALL"
                : topicFilter.trim().toUpperCase(Locale.ROOT);
        List<Question> pool;
        if ("ALL".equals(topic)) {
            pool = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE);
        } else {
            pool = questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE, topic);
            if (pool.isEmpty()) {
                pool = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE);
            }
        }

        // Map questionId -> seen_at timestamp for this player (oldest first)
        String safeSession = (sessionKey == null || sessionKey.isBlank()) ? "anon" : sessionKey;
        Map<Long, Instant> seenAtMap = loadSeenHistory(safeSession);

        List<Question> easyPool = new ArrayList<>();
        List<Question> medPool = new ArrayList<>();
        List<Question> hardPool = new ArrayList<>();

        for (Question q : pool) {
            switch (q.getDifficulty()) {
                case EASY -> easyPool.add(q);
                case MEDIUM -> medPool.add(q);
                case HARD, SPECIAL -> hardPool.add(q);
            }
        }

        int easyNeed = 5;
        int medNeed = total == 15 ? 5 : 3;
        int hardNeed = total - easyNeed - medNeed;

        List<Question> picked = new ArrayList<>();
        picked.addAll(pickAntiRepeatRandom(easyPool, seenAtMap, easyNeed));
        picked.addAll(pickAntiRepeatRandom(medPool, seenAtMap, medNeed));
        picked.addAll(pickAntiRepeatRandom(hardPool, seenAtMap, hardNeed));

        List<StoredQuestion> deck = new ArrayList<>();
        List<Long> pickedIds = new ArrayList<>();
        for (Question q : picked) {
            StoredQuestion sq = toStoredQuestion(q);
            if (sq != null) {
                deck.add(sq);
                pickedIds.add(q.getId());
            }
        }

        // Fill any shortage from remaining pool questions (also avoiding seen questions first)
        if (deck.size() < total) {
            List<Question> leftover = new ArrayList<>(pool);
            leftover.removeAll(picked);
            for (Question q : pickAntiRepeatRandom(leftover, seenAtMap, total - deck.size())) {
                StoredQuestion sq = toStoredQuestion(q);
                if (sq != null) {
                    deck.add(sq);
                    pickedIds.add(q.getId());
                }
            }
        }

        recordSeenQuestions(safeSession, pickedIds);

        // Fallback built-in Vietnamese bank so game never breaks on empty DB
        if (deck.size() < total) {
            for (StoredQuestion fb : builtinVietnameseDeck()) {
                if (deck.size() >= total) break;
                deck.add(fb);
            }
        }
        return deck.subList(0, Math.min(total, deck.size()));
    }

    /**
     * Picks `need` questions prioritizing UNSEEN questions (shuffled uniformly with SecureRandom).
     * If fewer than `need` unseen questions remain, fills the gap using the LEAST-RECENTLY-SEEN
     * questions so consecutive games go as long as possible without repeating.
     */
    private List<Question> pickAntiRepeatRandom(List<Question> tierPool, Map<Long, Instant> seenAtMap, int need) {
        if (tierPool.isEmpty() || need <= 0) return List.of();
        List<Question> unseen = new ArrayList<>();
        List<Question> seen = new ArrayList<>();
        for (Question q : tierPool) {
            if (seenAtMap.containsKey(q.getId())) {
                seen.add(q);
            } else {
                unseen.add(q);
            }
        }
        Collections.shuffle(unseen, RANDOM);
        List<Question> result = new ArrayList<>(Math.min(need, tierPool.size()));
        int takeUnseen = Math.min(need, unseen.size());
        result.addAll(unseen.subList(0, takeUnseen));

        if (result.size() < need && !seen.isEmpty()) {
            // Sort seen oldest-first so repeated questions maximize cooldown distance
            seen.sort((a, b) -> seenAtMap.get(a.getId()).compareTo(seenAtMap.get(b.getId())));
            int stillNeed = need - result.size();
            // Lightly shuffle within the oldest window (2x stillNeed) so order isn't predictable
            int window = Math.min(seen.size(), Math.max(stillNeed * 2, 10));
            List<Question> oldest = new ArrayList<>(seen.subList(0, window));
            Collections.shuffle(oldest, RANDOM);
            result.addAll(oldest.subList(0, Math.min(stillNeed, oldest.size())));
        }
        return result;
    }

    private Map<Long, Instant> loadSeenHistory(String sessionKey) {
        Map<Long, Instant> map = new HashMap<>();
        jdbcTemplate.query(
                "SELECT question_id, seen_at FROM millionaire_seen_questions WHERE session_key = ?",
                rs -> {
                    map.put(rs.getLong("question_id"), rs.getTimestamp("seen_at").toInstant());
                },
                sessionKey
        );
        return map;
    }

    private void recordSeenQuestions(String sessionKey, List<Long> questionIds) {
        if (questionIds.isEmpty()) return;
        Instant now = Instant.now(clock);
        jdbcTemplate.batchUpdate(
                "INSERT INTO millionaire_seen_questions (session_key, question_id, seen_at) VALUES (?, ?, ?) " +
                        "ON CONFLICT (session_key, question_id) DO UPDATE SET seen_at = EXCLUDED.seen_at",
                questionIds,
                questionIds.size(),
                (ps, qid) -> {
                    ps.setString(1, sessionKey);
                    ps.setLong(2, qid);
                    ps.setTimestamp(3, java.sql.Timestamp.from(now));
                }
        );
    }

    private StoredQuestion toStoredQuestion(Question q) {
        List<QuestionChoice> qChoices = choiceRepository.findByQuestionIdOrderByChoiceLabelAsc(q.getId());
        if (qChoices.size() < 4) return null;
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
            if (shuffledTexts.get(i).equals(correctText)) {
                newCorrect = labels.get(i);
            }
        }
        return new StoredQuestion(q.getContent(), choices, newCorrect, q.getHintText(), q.getExplanation());
    }

    private void takeUpTo(List<StoredQuestion> target, List<StoredQuestion> source, int count) {
        int taken = 0;
        while (taken < count && !source.isEmpty()) {
            target.add(source.remove(0));
            taken++;
        }
    }

    private Map<String, Integer> simulateAudienceVotes(String correct, List<String> eliminated, int index) {
        List<String> available = new ArrayList<>(List.of("A", "B", "C", "D"));
        available.removeAll(eliminated);
        int correctPct = Math.max(40, 74 - index * 2);
        Map<String, Integer> result = new LinkedHashMap<>();
        int remaining = 100 - correctPct;
        List<String> wrongs = new ArrayList<>(available);
        wrongs.remove(correct);

        for (String label : List.of("A", "B", "C", "D")) {
            if (eliminated.contains(label)) {
                result.put(label, 0);
            } else if (label.equals(correct)) {
                result.put(label, correctPct);
            } else if (wrongs.size() == 1 || label.equals(wrongs.get(wrongs.size() - 1))) {
                result.put(label, Math.max(0, remaining));
                remaining = 0;
            } else {
                int share = remaining > 0 ? RANDOM.nextInt(remaining + 1) : 0;
                result.put(label, share);
                remaining -= share;
            }
        }
        return result;
    }

    private String pickSuggestedLabel(String correct, List<String> eliminated, double correctChance) {
        if (RANDOM.nextDouble() < correctChance) return correct;
        List<String> candidates = new ArrayList<>(List.of("A", "B", "C", "D"));
        candidates.removeAll(eliminated);
        candidates.remove(correct);
        if (candidates.isEmpty()) return correct;
        return candidates.get(RANDOM.nextInt(candidates.size()));
    }

    private MillionaireDtos.MillionaireStateView toView(
            FamilyRoom room,
            StoredState state,
            String selfSessionKey,
            boolean isHostOrActive
    ) {
        StoredQuestion q = state.deck.get(Math.min(state.currentIndex, state.deck.size() - 1));
        boolean revealAnswer = !"QUESTION".equals(state.phase);
        List<MillionaireDtos.ChoiceOption> choices = q.choices.stream()
                .map(c -> new MillionaireDtos.ChoiceOption(c.label, c.text, state.eliminated.contains(c.label)))
                .toList();

        Map<String, Integer> pct = new LinkedHashMap<>();
        int totalVotes = state.votes.size();
        if (state.simulatedPercentages != null) {
            pct.putAll(state.simulatedPercentages);
            totalVotes = 100;
        } else {
            Map<String, Integer> counts = new HashMap<>();
            for (String v : state.votes.values()) {
                counts.merge(v, 1, Integer::sum);
            }
            for (String label : List.of("A", "B", "C", "D")) {
                pct.put(label, totalVotes == 0 ? 0 : Math.round((counts.getOrDefault(label, 0) * 100f) / totalVotes));
            }
        }

        return new MillionaireDtos.MillionaireStateView(
                room.getRoomCode(),
                state.phase,
                state.variant,
                state.currentIndex,
                state.deck.size(),
                ladder(state.variant),
                safeMilestones(state.variant),
                state.currentPrize,
                state.guaranteedPrize,
                state.finalPrize,
                q.content,
                choices,
                state.selectedChoice,
                revealAnswer ? q.correctLabel : null,
                revealAnswer ? q.explanation : null,
                state.hintBanner,
                new MillionaireDtos.LifelineState(
                        state.fiftyFiftyUsed,
                        state.phoneFriendUsed,
                        state.companionUsed,
                        state.wisePanelUsed,
                        state.currentIndex + 1 >= 6
                ),
                new MillionaireDtos.AudienceVoteSummary(
                        state.companionActive,
                        totalVotes,
                        pct,
                        selfSessionKey == null ? null : state.votes.get(selfSessionKey)
                ),
                isHostOrActive
        );
    }

    private long[] ladder(String variant) {
        return "CLASSIC".equals(variant) ? LADDER_CLASSIC : LADDER_QUICK;
    }

    private List<Integer> safeMilestones(String variant) {
        return "CLASSIC".equals(variant) ? SAFE_CLASSIC : SAFE_QUICK;
    }

    private boolean isSafeMilestone(String variant, int oneBasedQuestionNo) {
        return safeMilestones(variant).contains(oneBasedQuestionNo);
    }

    private void updateHostScore(FamilyRoom room, long prize) {
        if (room.getHostPlayerId() == null) return;
        playerRepository.findById(room.getHostPlayerId()).ifPresent(p -> {
            p.setScore(prize);
            playerRepository.save(p);
        });
    }

    private void saveState(FamilyRoom room, StoredState state) {
        try {
            room.setStateJson(objectMapper.writeValueAsString(state));
            room.setUpdatedAt(Instant.now(clock));
            roomRepository.save(room);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể lưu trạng thái ván chơi", e);
        }
    }

    private StoredState readState(FamilyRoom room) {
        if (room.getStateJson() == null || room.getStateJson().isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(room.getStateJson(), StoredState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể đọc trạng thái ván chơi", e);
        }
    }

    private void broadcast(String roomCode, MillionaireDtos.MillionaireStateView view) {
        messagingTemplate.convertAndSend("/topic/room/" + roomCode + "/millionaire", view);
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
            throw new ForbiddenOperationException("Chỉ người ngồi ghế nóng (chủ phòng) mới thực hiện được thao tác này");
        }
    }

    private void requirePhase(StoredState state, String expected) {
        if (state == null || !expected.equals(state.phase)) {
            throw new GameRuleException("Trạng thái ván chơi hiện tại không cho phép thao tác này");
        }
    }

    private String normalizeChoice(String raw) {
        if (raw == null) throw new GameRuleException("Vui lòng chọn A, B, C hoặc D");
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!List.of("A", "B", "C", "D").contains(upper)) {
            throw new GameRuleException("Đáp án phải là A, B, C hoặc D");
        }
        return upper;
    }

    private List<StoredQuestion> builtinVietnameseDeck() {
        return List.of(
                q("Câu thành ngữ nào nói về lòng biết ơn nguồn cội?", "Uống nước nhớ nguồn", "Ăn cháo đá bát", "Đứng núi này trông núi nọ", "Nước chảy đá mòn", "A", "Nhớ đến người tạo ra thành quả.", "Uống nước nhớ nguồn khuyên con người biết trân trọng công ơn người đi trước."),
                q("Đỉnh núi nào được mệnh danh là 'Nóc nhà Đông Dương'?", "Phan Xi Păng", "Tà Xùa", "Bạch Mã", "Lang Biang", "A", "Nằm ở dãy Hoàng Liên Sơn, Lào Cai.", "Phan Xi Păng cao 3.143m là đỉnh núi cao nhất Việt Nam và Đông Dương."),
                q("Món ăn truyền thống nào không thể thiếu trên mâm cỗ Tết miền Bắc?", "Bánh chưng", "Bánh tét", "Cơm tấm", "Cao lầu", "A", "Hình vuông tượng trưng cho Đất.", "Bánh chưng gắn liền với truyền thuyết Lang Liêu thời vua Hùng."),
                q("Đội tuyển bóng đá Việt Nam vô địch AFF Cup lần đầu tiên vào năm nào?", "2008", "2018", "2004", "2012", "A", "Dưới thời HLV Henrique Calisto.", "Việt Nam lần đầu vô địch AFF Suzuki Cup năm 2008 sau chiến thắng trước Thái Lan."),
                q("Vị tướng nào chỉ huy trận Bạch Đằng năm 938 đánh tan quân Nam Hán?", "Ngô Quyền", "Lý Thường Kiệt", "Trần Hưng Đạo", "Quang Trung", "A", "Người dùng cọc gỗ bịt sắt trên sông Bạch Đằng.", "Ngô Quyền đại thắng quân Nam Hán năm 938, mở ra thời kỳ độc lập lâu dài."),
                q("Phố cổ Hội An thuộc tỉnh/thành phố nào của Việt Nam?", "Quảng Nam", "Đà Nẵng", "Thừa Thiên Huế", "Bình Định", "A", "Di sản văn hóa thế giới bên sông Thu Bồn.", "Hội An là đô thị cổ nổi tiếng nằm tại tỉnh Quảng Nam."),
                q("Ai là tác giả của kiệt tác văn học 'Truyện Kiều'?", "Nguyễn Du", "Nguyễn Trãi", "Hồ Xuân Hương", "Nguyễn Đình Chiểu", "A", "Đại thi hào dân tộc quê Hà Tĩnh.", "Nguyễn Du sáng tác Truyện Kiều (Đoạn trường tân thanh) gồm 3.254 câu thơ lục bát."),
                q("Hồ nước ngọt tự nhiên lớn nhất Việt Nam nằm ở tỉnh Bắc Kạn là hồ nào?", "Hồ Ba Bể", "Hồ Hoàn Kiếm", "Hồ Tuyền Lâm", "Hồ Dầu Tiếng", "A", "Thuộc Vườn quốc gia ở vùng Đông Bắc.", "Hồ Ba Bể là hồ nước ngọt tự nhiên lớn nhất Việt Nam."),
                q("Ca khúc 'Tiến quân ca' (Quốc ca Việt Nam) do nhạc sĩ nào sáng tác?", "Văn Cao", "Phạm Tuyên", "Hoàng Việt", "Trịnh Công Sơn", "A", "Sáng tác năm 1944.", "Nhạc sĩ Văn Cao sáng tác Tiến quân ca năm 1944."),
                q("Bánh ít lá gai là đặc sản nổi tiếng gắn liền với vùng đất nào?", "Bình Định", "Cần Thơ", "Hải Phòng", "Lạng Sơn", "A", "Vùng đất võ miền Trung.", "Bánh ít lá gai là món đặc sản truyền thống trứ danh của Bình Định."),
                q("Đơn vị tiền tệ chính thức của Việt Nam có mã quốc tế là gì?", "VND", "VNC", "ĐNV", "VNM", "A", "Theo chuẩn ISO 4217.", "Mã ISO 4217 của Đồng Việt Nam là VND."),
                q("Hệ thống chữ viết hiện đại của tiếng Việt (chữ Quốc ngữ) sử dụng bảng chữ cái nào?", "Latinh", "Chữ Hán", "Chữ Phạn", "Chữ Ả Rập", "A", "Có thêm các dấu thanh điệu.", "Chữ Quốc ngữ sử dụng bộ ký tự Latinh kèm dấu phụ biểu thị âm và thanh điệu."),
                q("Chiến thắng Điện Biên Phủ lịch sử diễn ra vào ngày nào năm 1954?", "07/05/1954", "30/04/1954", "19/08/1954", "02/09/1954", "A", "Tháng 5 năm 1954.", "Chiến thắng Điện Biên Phủ lừng lẫy năm châu diễn ra ngày 7/5/1954."),
                q("Tỉnh nào của Việt Nam có diện tích lớn nhất cả nước?", "Nghệ An", "Gia Lai", "Sơn La", "Thanh Hóa", "A", "Quê hương Chủ tịch Hồ Chí Minh.", "Nghệ An là tỉnh có diện tích tự nhiên lớn nhất Việt Nam."),
                q("Trong truyện cổ tích 'Tấm Cám', loài cá nào được Tấm nuôi dưới giếng?", "Cá bống", "Cá chép", "Cá rô", "Cá lóc", "A", "Bống bống bang bang...", "Tấm nuôi cá bống và gọi lên ăn cơm bằng câu hát quen thuộc.")
        );
    }

    private StoredQuestion q(String text, String a, String b, String c, String d, String correct, String hint, String exp) {
        List<String> rawOptions = new ArrayList<>(List.of(a, b, c, d));
        int correctIdx = List.of("A", "B", "C", "D").indexOf(correct);
        String correctText = rawOptions.get(Math.max(0, correctIdx));
        Collections.shuffle(rawOptions, RANDOM);
        List<String> labels = List.of("A", "B", "C", "D");
        List<StoredChoice> choices = new ArrayList<>();
        String newCorrectLabel = "A";
        for (int i = 0; i < 4; i++) {
            choices.add(new StoredChoice(labels.get(i), rawOptions.get(i)));
            if (rawOptions.get(i).equals(correctText)) {
                newCorrectLabel = labels.get(i);
            }
        }
        return new StoredQuestion(text, choices, newCorrectLabel, hint, exp);
    }

    // ---- JSON-serializable state classes ----
    public static class StoredState {
        public String phase;
        public String variant;
        public int currentIndex;
        public List<StoredQuestion> deck = new ArrayList<>();
        public String selectedChoice;
        public String hintBanner;
        public long currentPrize;
        public long guaranteedPrize;
        public long finalPrize;
        public boolean fiftyFiftyUsed;
        public boolean phoneFriendUsed;
        public boolean companionUsed;
        public boolean wisePanelUsed;
        public boolean companionActive;
        public List<String> eliminated = new ArrayList<>();
        public Map<String, String> votes = new HashMap<>();
        public Map<String, Integer> simulatedPercentages;
    }

    public static class StoredQuestion {
        public String content;
        public List<StoredChoice> choices = new ArrayList<>();
        public String correctLabel;
        public String hintText;
        public String explanation;

        public StoredQuestion() {}

        public StoredQuestion(String content, List<StoredChoice> choices, String correctLabel, String hintText, String explanation) {
            this.content = content;
            this.choices = choices;
            this.correctLabel = correctLabel;
            this.hintText = hintText;
            this.explanation = explanation;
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
