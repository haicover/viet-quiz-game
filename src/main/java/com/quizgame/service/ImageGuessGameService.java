package com.quizgame.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.dto.ImageGuessDtos;
import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionAlternative;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.RoomPlayer;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.QuestionAlternativeRepository;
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
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Authoritative realtime engine for "Nhìn hình bắt chữ" (HanoiTV Đuổi hình bắt chữ style).
 * Reuses the existing SVG image bank, AnswerNormalizer, and QuestionAlternative records.
 */
@Service
public class ImageGuessGameService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_RECENT_GUESSES = 8;

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final QuestionRepository questionRepository;
    private final QuestionAlternativeRepository alternativeRepository;
    private final AnswerNormalizer answerNormalizer;
    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyHistoryService historyService;
    private final Clock clock;

    public ImageGuessGameService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            QuestionRepository questionRepository,
            QuestionAlternativeRepository alternativeRepository,
            AnswerNormalizer answerNormalizer,
            ObjectMapper objectMapper,
            SimpMessagingTemplate messagingTemplate,
            FamilyHistoryService historyService,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.questionRepository = questionRepository;
        this.alternativeRepository = alternativeRepository;
        this.answerNormalizer = answerNormalizer;
        this.objectMapper = objectMapper;
        this.messagingTemplate = messagingTemplate;
        this.historyService = historyService;
        this.clock = clock;
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView startGame(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        if (room.getGameMode() != GameshowMode.IMAGE_GUESS) {
            throw new GameRuleException("Phòng này không phải chế độ Nhìn hình bắt chữ");
        }

        // Reset scores for the new game
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        for (RoomPlayer p : players) {
            p.setScore(0);
            playerRepository.save(p);
        }

        int total = room.getVariant() == FamilyRoom.Variant.CLASSIC ? 12 : 8;
        StoredState state = new StoredState();
        state.phase = "PLAYING";
        state.currentIndex = 0;
        state.deck = buildDeck(total, room.getTopicFilter());
        state.hintShown = false;
        state.recentGuesses = new ArrayList<>();

        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        saveState(room, state);

        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional(readOnly = true)
    public ImageGuessDtos.ImageGuessStateView getState(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null) {
            throw new ResourceNotFoundException("Ván Nhìn hình bắt chữ chưa được khởi tạo");
        }
        return toView(room, state, isHost(room, sessionKey));
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView submitGuess(String roomCode, String rawAnswer, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        RoomPlayer player = playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .orElseThrow(() -> new ForbiddenOperationException("Bạn chưa tham gia phòng này"));

        String guessText = rawAnswer == null ? "" : rawAnswer.trim();
        if (guessText.isEmpty()) {
            throw new GameRuleException("Vui lòng nhập câu trả lời của bạn");
        }

        StoredQuestion current = state.deck.get(state.currentIndex);
        boolean exact = isExactMatch(guessText, current);
        boolean near = !exact && isDiacriticInsensitiveMatch(guessText, current);

        StoredGuess entry = new StoredGuess(
                player.getId(),
                player.getNickname(),
                player.getAvatarEmoji(),
                guessText,
                exact,
                near
        );
        state.recentGuesses.add(0, entry);
        if (state.recentGuesses.size() > MAX_RECENT_GUESSES) {
            state.recentGuesses = new ArrayList<>(state.recentGuesses.subList(0, MAX_RECENT_GUESSES));
        }

        if (exact) {
            awardWinner(room, state, player);
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, player.getId().equals(room.getHostPlayerId()));
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView revealHint(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        state.hintShown = true;
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView approvePlayerGuess(String roomCode, UUID targetPlayerId, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        RoomPlayer winner = playerRepository.findById(targetPlayerId)
                .filter(p -> p.getRoom().getId().equals(room.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người chơi này"));

        for (StoredGuess g : state.recentGuesses) {
            if (g.playerId.equals(targetPlayerId)) {
                g.correct = true;
                break;
            }
        }
        awardWinner(room, state, winner);
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView skipQuestion(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        state.winnerNickname = null;
        state.phase = (state.currentIndex + 1 >= state.deck.size()) ? "FINISHED" : "REVEALED";
        if ("FINISHED".equals(state.phase)) {
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
        }
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional
    public ImageGuessDtos.ImageGuessStateView nextQuestion(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "REVEALED");

        state.currentIndex += 1;
        state.phase = "PLAYING";
        state.hintShown = false;
        state.winnerNickname = null;
        state.recentGuesses = new ArrayList<>();
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    private void awardWinner(FamilyRoom room, StoredState state, RoomPlayer winner) {
        long points = state.hintShown ? 100 : roundBasePoints(state.currentIndex, state.deck.size());
        winner.setScore(winner.getScore() + points);
        playerRepository.save(winner);

        state.winnerNickname = winner.getNickname() + " (+" + points + " điểm)";
        state.phase = (state.currentIndex + 1 >= state.deck.size()) ? "FINISHED" : "REVEALED";
        if ("FINISHED".equals(state.phase)) {
            room.setStatus(FamilyRoom.Status.FINISHED);
            historyService.recordMatch(room);
        }
    }

    private long roundBasePoints(int idx, int total) {
        if (idx < total / 3) return 150;
        if (idx < (total * 2) / 3) return 200;
        return 250;
    }

    private String roundLabel(int idx, int total) {
        if (idx == total - 1) return "Vòng Đặc biệt: Siêu tốc";
        if (idx < total / 3) return "Vòng 1: Ngẫu hứng";
        if (idx < (total * 2) / 3) return "Vòng 2: Theo chủ đề";
        return "Vòng 3: Tăng tốc";
    }

    private boolean isExactMatch(String guess, StoredQuestion q) {
        String normGuess = answerNormalizer.normalize(guess);
        if (normGuess.equals(answerNormalizer.normalize(q.answer))) return true;
        for (String alt : q.alternatives) {
            if (normGuess.equals(answerNormalizer.normalize(alt))) return true;
        }
        return false;
    }

    private boolean isDiacriticInsensitiveMatch(String guess, StoredQuestion q) {
        String plainGuess = stripDiacritics(answerNormalizer.normalize(guess));
        if (plainGuess.equals(stripDiacritics(answerNormalizer.normalize(q.answer)))) return true;
        for (String alt : q.alternatives) {
            if (plainGuess.equals(stripDiacritics(answerNormalizer.normalize(alt)))) return true;
        }
        return false;
    }

    private String stripDiacritics(String input) {
        String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private String buildLetterMask(String answer) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < answer.length(); i++) {
            char ch = answer.charAt(i);
            if (Character.isWhitespace(ch)) {
                sb.append("  /  ");
            } else {
                sb.append("_ ");
            }
        }
        return sb.toString().trim();
    }

    private List<StoredQuestion> buildDeck(int total, String topicFilter) {
        List<Question> preferred = new ArrayList<>();
        List<Question> allActive = new ArrayList<>(questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.IMAGE_GUESS));
        if (topicFilter != null && !topicFilter.isBlank() && !"ALL".equalsIgnoreCase(topicFilter)) {
            preferred.addAll(questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.IMAGE_GUESS, topicFilter));
            allActive.removeIf(q -> topicFilter.equalsIgnoreCase(q.getTopicCode()));
        }
        Collections.shuffle(preferred, RANDOM);
        Collections.shuffle(allActive, RANDOM);
        List<Question> active = new ArrayList<>(preferred);
        active.addAll(allActive);

        List<StoredQuestion> deck = new ArrayList<>();
        for (Question q : active) {
            if (deck.size() >= total) break;
            if (q.getImagePath() == null || q.getImagePath().isBlank()) continue;
            List<String> alts = alternativeRepository.findByQuestionId(q.getId()).stream()
                    .map(QuestionAlternative::getAnswerText)
                    .toList();
            deck.add(new StoredQuestion(
                    q.getImagePath(),
                    q.getContent(),
                    q.getPrimaryAnswer(),
                    alts,
                    q.getHintText(),
                    q.getExplanation()
            ));
        }

        if (deck.isEmpty()) {
            deck.add(new StoredQuestion(
                    "/images/guess/ig_l1_001.svg",
                    "Nhìn hình đoán cụm từ tiếng Việt quen thuộc!",
                    "Áo dài",
                    List.of("Ao dai"),
                    "Trang phục truyền thống Việt Nam.",
                    "Áo dài là nét đẹp văn hóa truyền thống của người Việt."
            ));
        }
        return deck;
    }

    private ImageGuessDtos.ImageGuessStateView toView(FamilyRoom room, StoredState state, boolean isHost) {
        StoredQuestion current = state.deck.get(Math.min(state.currentIndex, state.deck.size() - 1));
        boolean revealed = !"PLAYING".equals(state.phase);

        List<ImageGuessDtos.GuessEntry> guesses = state.recentGuesses.stream()
                .map(g -> new ImageGuessDtos.GuessEntry(g.playerId, g.nickname, g.avatarEmoji, g.text, g.correct, g.nearMatch))
                .toList();

        List<ImageGuessDtos.ScoreEntry> scoreboard = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId()).stream()
                .sorted(Comparator.comparingLong(RoomPlayer::getScore).reversed())
                .map(p -> new ImageGuessDtos.ScoreEntry(p.getId(), p.getNickname(), p.getAvatarEmoji(), p.getScore()))
                .toList();

        return new ImageGuessDtos.ImageGuessStateView(
                room.getRoomCode(),
                state.phase,
                roundLabel(state.currentIndex, state.deck.size()),
                state.currentIndex,
                state.deck.size(),
                current.imagePath,
                current.prompt,
                buildLetterMask(current.answer),
                state.hintShown,
                state.hintShown ? (current.hintText == null || current.hintText.isBlank() ? "Hãy liên tưởng từng chi tiết trong hình!" : current.hintText) : null,
                state.winnerNickname,
                revealed ? current.answer : null,
                revealed ? current.explanation : null,
                guesses,
                scoreboard,
                isHost
        );
    }

    private void broadcast(FamilyRoom room, StoredState state) {
        messagingTemplate.convertAndSend("/topic/room/" + room.getRoomCode() + "/image-guess", toView(room, state, false));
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
            throw new ForbiddenOperationException("Chỉ chủ phòng (MC) mới thực hiện được thao tác này");
        }
    }

    private void requirePhase(StoredState state, String expected) {
        if (state == null || !expected.equals(state.phase)) {
            throw new GameRuleException("Trạng thái ván chơi hiện tại không cho phép thao tác này");
        }
    }

    private void saveState(FamilyRoom room, StoredState state) {
        try {
            room.setStateJson(objectMapper.writeValueAsString(state));
            room.setUpdatedAt(Instant.now(clock));
            roomRepository.save(room);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể lưu trạng thái Nhìn hình bắt chữ", e);
        }
    }

    private StoredState readState(FamilyRoom room) {
        if (room.getStateJson() == null || room.getStateJson().isBlank()) return null;
        try {
            return objectMapper.readValue(room.getStateJson(), StoredState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể đọc trạng thái Nhìn hình bắt chữ", e);
        }
    }

    public static class StoredState {
        public String phase;
        public int currentIndex;
        public List<StoredQuestion> deck = new ArrayList<>();
        public boolean hintShown;
        public String winnerNickname;
        public List<StoredGuess> recentGuesses = new ArrayList<>();
    }

    public static class StoredQuestion {
        public String imagePath;
        public String prompt;
        public String answer;
        public List<String> alternatives = new ArrayList<>();
        public String hintText;
        public String explanation;

        public StoredQuestion() {}

        public StoredQuestion(String imagePath, String prompt, String answer, List<String> alternatives, String hintText, String explanation) {
            this.imagePath = imagePath;
            this.prompt = prompt;
            this.answer = answer;
            this.alternatives = alternatives == null ? new ArrayList<>() : new ArrayList<>(alternatives);
            this.hintText = hintText;
            this.explanation = explanation;
        }
    }

    public static class StoredGuess {
        public UUID playerId;
        public String nickname;
        public String avatarEmoji;
        public String text;
        public boolean correct;
        public boolean nearMatch;

        public StoredGuess() {}

        public StoredGuess(UUID playerId, String nickname, String avatarEmoji, String text, boolean correct, boolean nearMatch) {
            this.playerId = playerId;
            this.nickname = nickname;
            this.avatarEmoji = avatarEmoji;
            this.text = text;
            this.correct = correct;
            this.nearMatch = nearMatch;
        }
    }
}
