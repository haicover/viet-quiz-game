package com.quizgame.service;

import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionType;
import com.quizgame.repository.QuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

/**
 * Deterministically partitions each (QuestionType, TopicCode) bank into
 * strictly disjoint tables ("Bàn 1", "Bàn 2", ...) whose size follows
 * EACH gameshow's authentic rules and selected variant (QUICK / CLASSIC).
 *
 * - Ai là triệu phú: QUICK = 10 câu | CLASSIC = 15 câu (chuẩn VTV3)
 * - Nhanh như chớp:  QUICK = 20 câu | CLASSIC = 30 câu (đủ chạy 2 phút liên tục)
 * - Nhìn hình bắt chữ: QUICK = 8 hình | CLASSIC = 12 hình
 * - Vua Tiếng Việt:  4 vòng riêng (QUICK = 5 câu V1 | CLASSIC = 8 câu V1)
 * - Chiếc nón kỳ diệu: QUICK = 3 ô chữ | CLASSIC = 5 ô chữ
 */
@Service
public class QuestionTableService {

    private final QuestionRepository questionRepository;

    public QuestionTableService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public record TableInfo(
            String gameMode,
            String variant,
            String topicFilter,
            int tableSize,
            String unitLabel,
            int totalQuestions,
            int totalTables
    ) {
    }

    /**
     * Returns the authentic question/puzzle count per table for the given game & variant.
     */
    public int tableSizeFor(GameshowMode mode, FamilyRoom.Variant variant) {
        boolean classic = variant == FamilyRoom.Variant.CLASSIC;
        return switch (mode) {
            case MILLIONAIRE -> classic ? 15 : 10;
            case NHANH_NHU_CHOP -> classic ? 30 : 20;
            case IMAGE_GUESS -> classic ? 12 : 8;
            case VUA_TIENG_VIET -> classic ? 8 : 5;
            case CHIEC_NON_KY_DIEU -> classic ? 5 : 3;
        };
    }

    public String unitLabelFor(GameshowMode mode) {
        return switch (mode) {
            case IMAGE_GUESS -> "hình";
            case CHIEC_NON_KY_DIEU -> "ô chữ";
            case VUA_TIENG_VIET -> "câu/vòng 1";
            default -> "câu";
        };
    }

    @Transactional(readOnly = true)
    public TableInfo getTableInfo(GameshowMode mode, String topicFilter, FamilyRoom.Variant variant) {
        FamilyRoom.Variant effectiveVariant = variant == null ? FamilyRoom.Variant.QUICK : variant;
        int size = tableSizeFor(mode, effectiveVariant);
        QuestionType type = primaryTypeFor(mode);
        List<Question> pool = loadSortedPool(type, topicFilter);
        int total = pool.size();
        int totalTables = total == 0 ? 1 : (int) Math.ceil((double) total / size);
        return new TableInfo(
                mode.name(),
                effectiveVariant.name(),
                normalizeTopic(topicFilter),
                size,
                unitLabelFor(mode),
                total,
                totalTables
        );
    }

    @Transactional(readOnly = true)
    public List<Question> getTableQuestions(QuestionType type, String topicFilter, int tableNumber, int size) {
        List<Question> pool = loadSortedPool(type, topicFilter);
        if (pool.isEmpty()) {
            return Collections.emptyList();
        }
        int safeSize = Math.max(1, size);
        int totalTables = Math.max(1, (int) Math.ceil((double) pool.size() / safeSize));
        int effectiveTable = Math.max(1, Math.min(tableNumber, totalTables));
        int fromIdx = (effectiveTable - 1) * safeSize;
        int toIdx = Math.min(fromIdx + safeSize, pool.size());
        return pool.subList(fromIdx, toIdx);
    }

    private List<Question> loadSortedPool(QuestionType type, String topicFilter) {
        String topic = normalizeTopic(topicFilter);
        if ("ALL".equals(topic)) {
            return questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(type);
        }
        List<Question> filtered = questionRepository.findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(type, topic);
        if (filtered.isEmpty()) {
            return questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(type);
        }
        return filtered;
    }

    private QuestionType primaryTypeFor(GameshowMode mode) {
        return switch (mode) {
            case IMAGE_GUESS -> QuestionType.IMAGE_GUESS;
            case VUA_TIENG_VIET -> QuestionType.FILL_BLANK;
            default -> QuestionType.MULTIPLE_CHOICE;
        };
    }

    private String normalizeTopic(String raw) {
        return (raw == null || raw.isBlank()) ? "ALL" : raw.trim().toUpperCase();
    }
}
