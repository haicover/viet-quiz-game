package com.quizgame.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.dto.VuaTiengVietDtos;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative realtime engine for "Vua Tiếng Việt" (VTV3 4-round format):
 * Round 1: Phản xạ (90s)
 * Round 2: Giải nghĩa (4 -> 3 -> 2 -> 1 pts per 15s block)
 * Round 3: Xâu chuỗi (tap shuffled syllables to form a sentence)
 * Round 4: Soán ngôi (60s speed challenge)
 * Points reset to 0 at the start of every new round.
 */
@Service
public class VuaTiengVietGameService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final QuestionRepository questionRepository;
    private final AnswerNormalizer answerNormalizer;
    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate messagingTemplate;
    private final FamilyHistoryService historyService;
    private final Clock clock;

    public VuaTiengVietGameService(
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
    public VuaTiengVietDtos.VtvStateView startGame(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        if (room.getGameMode() != GameshowMode.VUA_TIENG_VIET) {
            throw new GameRuleException("Phòng này không phải chế độ Vua Tiếng Việt");
        }

        // Reset scores
        for (RoomPlayer p : playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId())) {
            p.setScore(0);
            playerRepository.save(p);
        }

        Instant now = Instant.now(clock);
        boolean quick = room.getVariant() == FamilyRoom.Variant.QUICK;

        StoredState state = new StoredState();
        state.phase = "PLAYING";
        state.roundNumber = 1;
        state.questionIndex = 0;
        state.roundStartedAt = now;
        state.questionStartedAt = now;
        state.roundScores = new HashMap<>();
        state.roundWins = new HashMap<>();
        state.round1Deck = buildRound1Deck(quick ? 5 : 8, room.getTopicFilter());
        state.round2Deck = buildRound2Deck(quick ? 3 : 5);
        state.round3Deck = buildRound3Deck(quick ? 4 : 7, room.getTopicFilter());
        state.round4Deck = buildRound4Deck(quick ? 4 : 6);

        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional(readOnly = true)
    public VuaTiengVietDtos.VtvStateView getState(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        if (state == null) {
            throw new ResourceNotFoundException("Ván Vua Tiếng Việt chưa được khởi tạo");
        }
        return toView(room, state, isHost(room, sessionKey));
    }

    @Transactional
    public VuaTiengVietDtos.VtvStateView submitAnswer(String roomCode, String rawAnswer, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        // Enforce server-side timer for timed rounds (R1: 90s, R2/R4: 60s)
        int dur = switch (state.roundNumber) {
            case 1 -> 90;
            case 2, 4 -> 60;
            default -> 0;
        };
        if (dur > 0 && state.roundStartedAt != null) {
            long elapsed = Duration.between(state.roundStartedAt, Instant.now(clock)).getSeconds();
            if (elapsed > dur + 2) { // 2s network grace window
                markRoundWinner(state);
                if (state.roundNumber >= 4) {
                    state.phase = "FINISHED";
                    room.setStatus(FamilyRoom.Status.FINISHED);
                    historyService.recordMatch(room);
                } else {
                    state.phase = "ROUND_SUMMARY";
                }
                state.lastWinnerText = "⏰ Hết giờ vòng " + state.roundNumber + "!";
                saveState(room, state);
                broadcast(room, state);
                return toView(room, state, isHost(room, sessionKey));
            }
        }

        RoomPlayer player = playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .orElseThrow(() -> new ForbiddenOperationException("Bạn chưa tham gia phòng này"));

        String attempt = rawAnswer == null ? "" : rawAnswer.trim();
        if (attempt.isEmpty()) {
            throw new GameRuleException("Vui lòng nhập hoặc xếp câu trả lời");
        }

        StoredItem current = currentItem(state);
        if (!isMatchAny(attempt, current)) {
            throw new GameRuleException("Chưa đúng rồi, thử lại nhé!");
        }

        int pts = computePoints(state);
        String pid = player.getId().toString();
        long newRoundScore = state.roundScores.getOrDefault(pid, 0L) + pts;
        state.roundScores.put(pid, newRoundScore);

        player.setScore(player.getScore() + pts);
        playerRepository.save(player);

        state.lastWinnerText = player.getNickname() + " trả lời đúng! (+" + pts + " điểm)";
        state.phase = "REVEALED";

        // Check early finish condition in Round 3 (first to 5 points)
        if (state.roundNumber == 3 && newRoundScore >= 5) {
            state.phase = "ROUND_SUMMARY";
            markRoundWinner(state);
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, player.getId().equals(room.getHostPlayerId()));
    }

    @Transactional
    public VuaTiengVietDtos.VtvStateView skipQuestion(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);
        requirePhase(state, "PLAYING");

        // Enforce server-side timer for timed rounds (R1: 90s, R2/R4: 60s)
        int dur = switch (state.roundNumber) {
            case 1 -> 90;
            case 2, 4 -> 60;
            default -> 0;
        };
        if (dur > 0 && state.roundStartedAt != null) {
            long elapsed = Duration.between(state.roundStartedAt, Instant.now(clock)).getSeconds();
            if (elapsed > dur + 2) { // 2s network grace window
                markRoundWinner(state);
                if (state.roundNumber >= 4) {
                    state.phase = "FINISHED";
                    room.setStatus(FamilyRoom.Status.FINISHED);
                    historyService.recordMatch(room);
                } else {
                    state.phase = "ROUND_SUMMARY";
                }
                state.lastWinnerText = "⏰ Hết giờ vòng " + state.roundNumber + "!";
                saveState(room, state);
                broadcast(room, state);
                return toView(room, state, isHost(room, sessionKey));
            }
        }

        state.lastWinnerText = "Đã bỏ qua câu này";
        state.phase = "REVEALED";
        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    @Transactional
    public VuaTiengVietDtos.VtvStateView next(String roomCode, String sessionKey) {
        FamilyRoom room = findRoom(roomCode);
        requireHost(room, sessionKey);
        StoredState state = readState(room);

        Instant now = Instant.now(clock);
        if ("ROUND_SUMMARY".equals(state.phase)) {
            if (state.roundNumber >= 4) {
                state.phase = "FINISHED";
                room.setStatus(FamilyRoom.Status.FINISHED);
                historyService.recordMatch(room);
            } else {
                state.roundNumber += 1;
                state.questionIndex = 0;
                state.roundScores = new HashMap<>(); // Reset points each round (VTV3 rule)
                state.phase = "PLAYING";
                state.roundStartedAt = now;
                state.questionStartedAt = now;
                state.lastWinnerText = null;
            }
        } else if ("REVEALED".equals(state.phase)) {
            List<StoredItem> deck = currentDeck(state);
            if (state.questionIndex + 1 >= deck.size()) {
                markRoundWinner(state);
                if (state.roundNumber >= 4) {
                    state.phase = "FINISHED";
                    room.setStatus(FamilyRoom.Status.FINISHED);
                    historyService.recordMatch(room);
                } else {
                    state.phase = "ROUND_SUMMARY";
                }
            } else {
                state.questionIndex += 1;
                state.phase = "PLAYING";
                state.questionStartedAt = now;
                state.lastWinnerText = null;
            }
        } else {
            throw new GameRuleException("Chưa thể chuyển tiếp ở trạng thái này");
        }

        saveState(room, state);
        broadcast(room, state);
        return toView(room, state, true);
    }

    private void markRoundWinner(StoredState state) {
        state.roundScores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .ifPresent(entry -> state.roundWins.merge(entry.getKey(), 1L, Long::sum));
    }

    private int computePoints(StoredState state) {
        if (state.roundNumber == 2 && state.questionStartedAt != null) {
            long elapsedSec = Math.max(0, Duration.between(state.questionStartedAt, Instant.now(clock)).getSeconds());
            int block = (int) (elapsedSec / 15);
            return Math.max(1, 4 - block); // 4 -> 3 -> 2 -> 1
        }
        return 1;
    }

    private boolean isMatchAny(String rawAttempt, StoredItem item) {
        if (isMatch(rawAttempt, item.answer)) return true;
        if (item.alternatives != null) {
            for (String alt : item.alternatives) {
                if (isMatch(rawAttempt, alt)) return true;
            }
        }
        return false;
    }

    private boolean isMatch(String rawAttempt, String rawTarget) {
        String a = answerNormalizer.normalize(rawAttempt);
        String t = answerNormalizer.normalize(rawTarget);
        if (a.equals(t)) return true;
        // Also allow matching without punctuation/diacritics for smooth family play
        String plainA = stripPunctuation(stripDiacritics(a));
        String plainT = stripPunctuation(stripDiacritics(t));
        return !plainT.isEmpty() && plainA.equals(plainT);
    }

    private String stripDiacritics(String input) {
        String nfd = Normalizer.normalize(input, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private String stripPunctuation(String input) {
        return input.replaceAll("[,.;:!?\"'“”‘’]", "").replaceAll("\\s+", " ").trim();
    }

    private List<StoredItem> buildRound1Deck(int count, String topicFilter) {
        List<StoredItem> pool = new ArrayList<>();
        List<Question> qs = (topicFilter != null && !topicFilter.isBlank() && !"ALL".equalsIgnoreCase(topicFilter))
                ? questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.FILL_BLANK, topicFilter)
                : questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.FILL_BLANK);
        if (qs.isEmpty()) qs = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.FILL_BLANK);
        for (Question q : qs) {
            pool.add(new StoredItem(q.getContent(), q.getPrimaryAnswer(), "Điền từ còn thiếu", q.getExplanation(), null));
        }
        pool.addAll(List.of(
                item("Từ nào viết đúng chính tả: 'xán lạn' hay 'sáng lạn'?", "xán lạn", "Nghĩa là rực rỡ, tươi sáng.", "Từ đúng theo từ điển tiếng Việt là 'xán lạn'."),
                item("Điền từ vào câu tục ngữ: 'Có công mài sắt, có ngày nên ...'", "kim", "Nhấn mạnh lòng kiên trì.", "Câu tục ngữ đầy đủ: 'Có công mài sắt, có ngày nên kim'."),
                item("Từ nào viết đúng chính tả: 'dành dụm' hay 'giành dụm'?", "dành dụm", "Chỉ việc tiết kiệm tiền của.", "'Dành dụm' dùng âm d; 'giành' mang nghĩa tranh đoạt."),
                item("Điền từ: 'Gần mực thì đen, gần ... thì sáng'", "đèn", "Chỉ ảnh hưởng của môi trường sống.", "Tục ngữ khuyên chọn bạn mà chơi."),
                item("Từ nào viết đúng: 'bàng quan' hay 'bàng quang' khi nói về thái độ thờ ơ?", "bàng quan", "Đứng ngoài cuộc, thờ ơ.", "'Bàng quan' = đứng ngoài nhìn; 'bàng quang' = cơ quan cơ thể."),
                item("Điền từ vào ca dao: 'Công cha như núi Thái Sơn, nghĩa mẹ như nước trong ... chảy ra'", "nguồn", "Lòng hiếu thảo.", "So sánh tình mẹ bao la không bao giờ cạn."),
                item("Từ nào viết đúng chính tả: 'sơ suất' hay 'sơ xuất'?", "sơ suất", "Nghĩa là thiếu cẩn thận.", "'Sơ suất' là từ viết đúng chính tả."),
                item("Điền từ: 'Một cây làm chẳng nên non, ba cây chụm lại nên hòn ... cao'", "núi", "Tinh thần đoàn kết.", "Ca dao đề cao sức mạnh tập thể.")
        ));
        Collections.shuffle(pool, RANDOM);
        return pool.subList(0, Math.min(count, pool.size()));
    }

    private List<StoredItem> buildRound2Deck(int count) {
        List<StoredItem> pool = new ArrayList<>(List.of(
                item("Giải nghĩa: Lòng biết ơn, ghi nhớ công lao của người đã giúp đỡ mình (2 tiếng)", "tri ân", "Bắt đầu bằng chữ T.", "'Tri ân' nghĩa là biết ơn và ghi nhớ công ơn."),
                item("Giải nghĩa: Không chịu lùi bước trước khó khăn, thử thách (2 tiếng)", "kiên cường", "Bắt đầu bằng chữ K.", "'Kiên cường' chỉ ý chí vững vàng, không khuất phục."),
                item("Giải nghĩa: Sống đơn giản, không cầu kỳ, phô trương (2 tiếng)", "giản dị", "Bắt đầu bằng chữ G.", "'Giản dị' là lối sống mộc mạc, thanh tao."),
                item("Giải nghĩa: Luôn giữ lời hứa, trung thực trong giao tiếp và làm ăn (2 tiếng)", "uy tín", "Bắt đầu bằng chữ U.", "'Uy tín' là sự tín nhiệm, tin cậy của mọi người."),
                item("Giải nghĩa: Tình cảm gắn bó, chia sẻ vui buồn giữa anh em, bạn bè thân thiết (2 tiếng)", "tình nghĩa", "Gồm từ 'tình' và 'nghĩa'.", "'Tình nghĩa' là sự gắn bó thủy chung, sâu nặng."),
                item("Giải nghĩa: Cư xử lịch sự, nhã nhặn, có học thức và tôn trọng người khác (2 tiếng)", "lịch sự", "Bắt đầu bằng chữ L.", "'Lịch sự' là phép tắc ứng xử văn minh."),
                item("Giải nghĩa: Hết lòng vì người khác mà không màng lợi ích bản thân (2 tiếng)", "vị tha", "Bắt đầu bằng chữ V.", "'Vị tha' là biết bỏ qua lỗi lầm và nghĩ cho người khác."),
                item("Giải nghĩa: Chịu khó, bền bỉ làm việc liên tục không ngại vất vả (2 tiếng)", "cần cù", "Bắt đầu bằng chữ C.", "'Cần cù' chỉ tính chăm chỉ, siêng năng lâu dài."),
                item("Giải nghĩa: Thật thà, ngay thẳng, không gian dối (2 tiếng)", "trung thực", "Bắt đầu bằng chữ T.", "'Trung thực' là tôn trọng sự thật và lẽ phải."),
                item("Giải nghĩa: Không kiêu ngạo, tự mãn dù có tài năng hay thành tích cao (2 tiếng)", "khiêm tốn", "Bắt đầu bằng chữ K.", "'Khiêm tốn' là đức tính đánh giá đúng mình, luôn học hỏi."),
                item("Giải nghĩa: Sẵn lòng chia sẻ, giúp đỡ người gặp khó khăn hoạn nạn (2 tiếng)", "hào phóng", "Bắt đầu bằng chữ H.", "'Hào phóng' thể hiện tấm lòng rộng rãi, không so đo."),
                item("Giải nghĩa: Mềm dẻo, khéo léo trong cách ăn nói và đối nhân xử thế (2 tiếng)", "tế nhị", "Bắt đầu bằng chữ T.", "'Tế nhị' giúp giao tiếp nhẹ nhàng, tránh làm người khác phật lòng."),
                item("Giải nghĩa: Dám nghĩ, dám làm, không sợ nguy hiểm để bảo vệ lẽ phải (2 tiếng)", "dũng cảm", "Bắt đầu bằng chữ D.", "'Dũng cảm' là tinh thần gan dạ, quả cảm."),
                item("Giải nghĩa: Luôn gắn bó, chung thủy một lòng không thay đổi (2 tiếng)", "thủy chung", "Bắt đầu bằng chữ T.", "'Thủy chung' là trước sau như một, son sắt."),
                item("Giải nghĩa: Nhanh trí, khéo xử lý tình huống bất ngờ (2 tiếng)", "lanh lợi", "Bắt đầu bằng chữ L.", "'Lanh lợi' chỉ sự nhanh nhẹn, hoạt bát trong suy nghĩ và hành động."),
                item("Giải nghĩa: Giữ lòng trong sạch, không tham lam tiền của bất chính (2 tiếng)", "liêm khiết", "Bắt đầu bằng chữ L.", "'Liêm khiết' là phẩm chất thanh cao, trong sạch."),
                item("Giải nghĩa: Nề nếp, trật tự, đúng giờ giấc và quy định chung (2 tiếng)", "kỷ luật", "Bắt đầu bằng chữ K.", "'Kỷ luật' là sự tuân thủ quy tắc tự giác."),
                item("Giải nghĩa: Thấy điều đẹp đẽ, tốt lành ở tương lai dù hiện tại khó khăn (2 tiếng)", "lạc quan", "Bắt đầu bằng chữ L.", "'Lạc quan' giúp con người giữ tinh thần tích cực.")
        ));
        Collections.shuffle(pool, RANDOM);
        return pool.subList(0, Math.min(count, pool.size()));
    }

    private List<StoredItem> buildRound3Deck(int count, String topicFilter) {
        List<StoredItem> pool = new ArrayList<>();
        List<Question> qs = (topicFilter != null && !topicFilter.isBlank() && !"ALL".equalsIgnoreCase(topicFilter))
                ? questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType.WORD_ARRANGEMENT, topicFilter)
                : questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.WORD_ARRANGEMENT);
        if (qs.isEmpty()) qs = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.WORD_ARRANGEMENT);
        for (Question q : qs) {
            List<String> tokens = new ArrayList<>(Arrays.asList(q.getPrimaryAnswer().trim().split("\\s+")));
            if (tokens.size() >= 3 && tokens.size() <= 10) {
                Collections.shuffle(tokens, RANDOM);
                pool.add(new StoredItem("Xâu chuỗi các tiếng sau thành câu hoàn chỉnh:", q.getPrimaryAnswer(), q.getHintText(), q.getExplanation(), tokens));
            }
        }
        pool.addAll(List.of(
                scrambleItem("Uống nước nhớ nguồn", "Thành ngữ về lòng biết ơn"),
                scrambleItem("Lá lành đùm lá rách", "Tục ngữ về tinh thần tương thân tương ái"),
                scrambleItem("Đi một ngày đàng học một sàng khôn", "Tục ngữ về học hỏi từ trải nghiệm"),
                scrambleItem("Học thầy không tày học bạn", "Tục ngữ về việc học hỏi"),
                scrambleItem("Ăn quả nhớ kẻ trồng cây", "Thành ngữ về biết ơn người đi trước"),
                scrambleItem("Tốt gỗ hơn tốt nước sơn", "Tục ngữ đề cao phẩm chất bên trong"),
                scrambleItem("Có chí thì nên", "Tục ngữ khích lệ ý chí")
        ));
        Collections.shuffle(pool, RANDOM);
        return pool.subList(0, Math.min(count, pool.size()));
    }

    private List<StoredItem> buildRound4Deck(int count) {
        List<StoredItem> pool = new ArrayList<>(List.of(
                itemAlt("Tìm từ TRÁI NGHĨA với 'chăm chỉ' (2 tiếng)", "lười biếng", List.of("lười nhác", "biếng nhác"), "Chỉ thái độ ngại làm việc.", "Từ trái nghĩa chuẩn với 'chăm chỉ' là 'lười biếng'."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'dũng cảm' (2 tiếng)", "can đảm", List.of("anh dũng", "gan dạ", "quả cảm"), "Gợi ý: gan dạ, can đảm, anh dũng...", "Các từ đồng nghĩa chuẩn gồm: can đảm, gan dạ, anh dũng, quả cảm."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'thật thà' (2 tiếng)", "gian dối", List.of("dối trá", "lừa dối", "giả dối"), "Thiếu trung thực.", "Các từ trái nghĩa chuẩn: gian dối, dối trá, giả dối."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'bình tĩnh' (2 tiếng)", "điềm tĩnh", List.of("bình thản", "ung dung", "thản nhiên"), "Giữ được sự vững vàng.", "Các từ đồng nghĩa chuẩn: điềm tĩnh, bình thản, ung dung."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'đoàn kết' (2 tiếng)", "chia rẽ", List.of("mất đoàn kết", "ly tán", "phân rẽ"), "Không gắn bó thống nhất.", "Các từ trái nghĩa chuẩn: chia rẽ, phân rẽ, ly tán."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'hy vọng' (2 tiếng)", "mong chờ", List.of("mong đợi", "kỳ vọng", "trông mong"), "Trông đợi điều tốt đẹp.", "Các từ đồng nghĩa chuẩn: mong chờ, mong đợi, kỳ vọng, trông mong."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'khiêm tốn' (2 tiếng)", "kiêu ngạo", List.of("tự cao", "tự phụ", "kiêu căng"), "Tự đề cao bản thân quá mức.", "Các từ trái nghĩa chuẩn: kiêu ngạo, tự cao, tự phụ, kiêu căng."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'siêng năng' (2 tiếng)", "chăm chỉ", List.of("cần cù", "chịu khó", "cần mẫn"), "Chịu khó làm việc.", "Các từ đồng nghĩa chuẩn: chăm chỉ, cần cù, chịu khó, cần mẫn."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'tiết kiệm' (2 tiếng)", "lãng phí", List.of("phung phí", "hoang phí", "xa xỉ"), "Chi tiêu không hợp lý.", "Các từ trái nghĩa chuẩn: lãng phí, phung phí, hoang phí."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'hạnh phúc' (2 tiếng)", "sung sướng", List.of("viên mãn", "vui sướng", "an vui"), "Trạng thái vui vẻ trọn vẹn.", "Các từ đồng nghĩa chuẩn: sung sướng, viên mãn, vui sướng."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'lạc quan' (2 tiếng)", "bi quan", List.of("chán nản", "tuyệt vọng", "tiêu cực"), "Chỉ nhìn thấy điều xấu.", "Các từ trái nghĩa chuẩn: bi quan, tiêu cực, chán nản."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'thông minh' (2 tiếng)", "nhanh trí", List.of("sáng dạ", "tài trí", "minh mẫn", "lanh lợi"), "Sáng suốt, hiểu nhanh.", "Các từ đồng nghĩa chuẩn: nhanh trí, sáng dạ, tài trí, minh mẫn."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'gọn gàng' (2 tiếng)", "bừa bộn", List.of("lộn xộn", "ngổn ngang", "luộm thuộm"), "Không ngăn nắp.", "Các từ trái nghĩa chuẩn: bừa bộn, lộn xộn, ngổn ngang."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'nhân hậu' (2 tiếng)", "hiền lành", List.of("tử tế", "lương thiện", "tốt bụng", "nhân từ"), "Giàu lòng thương người.", "Các từ đồng nghĩa chuẩn: nhân từ, hiền lành, lương thiện, tốt bụng."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'thành công' (2 tiếng)", "thất bại", List.of("bại trận", "đổ vỡ", "sa sút"), "Không đạt được kết quả mong muốn.", "Các từ trái nghĩa chuẩn: thất bại, đổ vỡ."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'yên tĩnh' (2 tiếng)", "tĩnh lặng", List.of("yên ắng", "êm ả", "thanh bình"), "Không ồn ào.", "Các từ đồng nghĩa chuẩn: tĩnh lặng, yên ắng, êm ả, thanh bình."),
                itemAlt("Tìm từ TRÁI NGHĨA với 'rộng rãi' (2 tiếng)", "chật hẹp", List.of("chật chội", "nhỏ hẹp", "hẹp hòi"), "Không gian nhỏ.", "Các từ trái nghĩa chuẩn: chật hẹp, chật chội, nhỏ hẹp."),
                itemAlt("Tìm từ ĐỒNG NGHĨA với 'giúp đỡ' (2 tiếng)", "hỗ trợ", List.of("nâng đỡ", "tương trợ", "cứu giúp"), "Chung tay san sẻ.", "Các từ đồng nghĩa chuẩn: hỗ trợ, tương trợ, nâng đỡ, cứu giúp.")
        ));
        Collections.shuffle(pool, RANDOM);
        return pool.subList(0, Math.min(count, pool.size()));
    }

    private StoredItem scrambleItem(String sentence, String exp) {
        List<String> tokens = new ArrayList<>(Arrays.asList(sentence.split("\\s+")));
        Collections.shuffle(tokens, RANDOM);
        if (String.join(" ", tokens).equals(sentence) && tokens.size() > 1) {
            Collections.swap(tokens, 0, tokens.size() - 1);
        }
        return new StoredItem("Xâu chuỗi các tiếng sau thành câu có nghĩa:", sentence, "Chạm lần lượt từng thẻ từ để xếp câu.", exp, tokens);
    }

    private StoredItem item(String prompt, String answer, String hint, String exp) {
        return new StoredItem(prompt, answer, hint, exp, null, null);
    }

    private StoredItem itemAlt(String prompt, String answer, List<String> alternatives, String hint, String exp) {
        return new StoredItem(prompt, answer, hint, exp, null, alternatives);
    }

    private List<StoredItem> currentDeck(StoredState state) {
        return switch (state.roundNumber) {
            case 1 -> state.round1Deck;
            case 2 -> state.round2Deck;
            case 3 -> state.round3Deck;
            default -> state.round4Deck;
        };
    }

    private StoredItem currentItem(StoredState state) {
        List<StoredItem> deck = currentDeck(state);
        return deck.get(Math.min(state.questionIndex, deck.size() - 1));
    }

    private VuaTiengVietDtos.VtvStateView toView(FamilyRoom room, StoredState state, boolean isHost) {
        List<StoredItem> deck = currentDeck(state);
        StoredItem item = currentItem(state);
        boolean revealed = !"PLAYING".equals(state.phase);

        String title = switch (state.roundNumber) {
            case 1 -> "Vòng 1: Phản xạ";
            case 2 -> "Vòng 2: Giải nghĩa";
            case 3 -> "Vòng 3: Xâu chuỗi";
            default -> "Vòng 4: Soán ngôi";
        };
        String subtitle = switch (state.roundNumber) {
            case 1 -> "Trả lời nhanh chính tả & ca dao — mỗi câu đúng +1 điểm";
            case 2 -> "Đoán từ khóa qua mô tả — điểm giảm dần 4 → 3 → 2 → 1 mỗi 15 giây";
            case 3 -> "Chạm sắp xếp âm tiết thành câu hoàn chỉnh — chạm 5 điểm thắng vòng";
            default -> "Thử thách đồng nghĩa / trái nghĩa giành ngôi Vua Tiếng Việt!";
        };
        int duration = switch (state.roundNumber) {
            case 1 -> 90;
            case 2, 4 -> 60;
            default -> 0;
        };

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        List<VuaTiengVietDtos.RoundPlayerScore> scoreboard = players.stream()
                .map(p -> new VuaTiengVietDtos.RoundPlayerScore(
                        p.getId(),
                        p.getNickname(),
                        p.getAvatarEmoji(),
                        state.roundScores.getOrDefault(p.getId().toString(), 0L),
                        state.roundWins.getOrDefault(p.getId().toString(), 0L)
                ))
                .sorted(Comparator.comparingLong(VuaTiengVietDtos.RoundPlayerScore::roundScore).reversed()
                        .thenComparing(Comparator.comparingLong(VuaTiengVietDtos.RoundPlayerScore::totalWins).reversed()))
                .toList();

        String champion = null;
        if ("FINISHED".equals(state.phase) && !scoreboard.isEmpty()) {
            champion = scoreboard.stream()
                    .max(Comparator.comparingLong(VuaTiengVietDtos.RoundPlayerScore::totalWins)
                            .thenComparingLong(VuaTiengVietDtos.RoundPlayerScore::roundScore))
                    .map(VuaTiengVietDtos.RoundPlayerScore::nickname)
                    .orElse(null);
        }

        return new VuaTiengVietDtos.VtvStateView(
                room.getRoomCode(),
                state.phase,
                state.roundNumber,
                title,
                subtitle,
                state.questionIndex,
                deck.size(),
                item.prompt,
                item.hint,
                item.scrambledTokens,
                computePoints(state),
                state.roundStartedAt,
                state.questionStartedAt,
                duration,
                revealed ? item.answer : null,
                revealed ? item.explanation : null,
                state.lastWinnerText,
                champion,
                scoreboard,
                isHost
        );
    }

    private void broadcast(FamilyRoom room, StoredState state) {
        messagingTemplate.convertAndSend("/topic/room/" + room.getRoomCode() + "/vua-tieng-viet", toView(room, state, false));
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
            throw new IllegalStateException("Không thể lưu trạng thái Vua Tiếng Việt", e);
        }
    }

    private StoredState readState(FamilyRoom room) {
        if (room.getStateJson() == null || room.getStateJson().isBlank()) return null;
        try {
            return objectMapper.readValue(room.getStateJson(), StoredState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Không thể đọc trạng thái Vua Tiếng Việt", e);
        }
    }

    public static class StoredState {
        public String phase;
        public int roundNumber;
        public int questionIndex;
        public Instant roundStartedAt;
        public Instant questionStartedAt;
        public String lastWinnerText;
        public Map<String, Long> roundScores = new HashMap<>();
        public Map<String, Long> roundWins = new HashMap<>();
        public List<StoredItem> round1Deck = new ArrayList<>();
        public List<StoredItem> round2Deck = new ArrayList<>();
        public List<StoredItem> round3Deck = new ArrayList<>();
        public List<StoredItem> round4Deck = new ArrayList<>();
    }

    public static class StoredItem {
        public String prompt;
        public String answer;
        public String hint;
        public String explanation;
        public List<String> scrambledTokens;
        public List<String> alternatives;

        public StoredItem() {}

        public StoredItem(String prompt, String answer, String hint, String explanation, List<String> scrambledTokens) {
            this(prompt, answer, hint, explanation, scrambledTokens, null);
        }

        public StoredItem(String prompt, String answer, String hint, String explanation, List<String> scrambledTokens, List<String> alternatives) {
            this.prompt = prompt;
            this.answer = answer;
            this.hint = hint;
            this.explanation = explanation;
            this.scrambledTokens = scrambledTokens;
            this.alternatives = alternatives;
        }
    }
}
