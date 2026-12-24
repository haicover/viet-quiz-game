package com.quizgame.service;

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
 * strictly disjoint 10-question tables ("Bàn 1", "Bàn 2", "Bàn 3", ...).
 *
 * Analogy: Topic = Casino (Sòng bạc), Table = Bàn 1, Bàn 2, ...
 * Questions in Bàn 1 NEVER appear in Bàn 2, eliminating duplicate questions across tables.
 */
@Service
public class QuestionTableService {

    public static final int TABLE_SIZE = 10;

    private final QuestionRepository questionRepository;

    public QuestionTableService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public record TableInfo(
            String gameMode,
            String topicFilter,
            int tableSize,
            int totalQuestions,
            int totalTables
    ) {
    }

    /**
     * Returns metadata about how many disjoint 10-question tables exist for a game + topic.
     */
    @Transactional(readOnly = true)
    public TableInfo getTableInfo(GameshowMode mode, String topicFilter) {
        QuestionType type = primaryTypeFor(mode);
        List<Question> pool = loadSortedPool(type, topicFilter);
        int total = pool.size();
        int totalTables = total == 0 ? 1 : (int) Math.ceil((double) total / TABLE_SIZE);
        return new TableInfo(
                mode.name(),
                normalizeTopic(topicFilter),
                TABLE_SIZE,
                total,
                totalTables
        );
    }

    /**
     * Returns the exact disjoint 10-question slice for the requested 1-based tableNumber.
     * Guarantees zero overlap between Bàn 1, Bàn 2, Bàn 3, ... within the same (type, topic).
     */
    @Transactional(readOnly = true)
    public List<Question> getTableQuestions(QuestionType type, String topicFilter, int tableNumber) {
        return getTableQuestions(type, topicFilter, tableNumber, TABLE_SIZE);
    }

    @Transactional(readOnly = true)
    public List<Question> getTableQuestions(QuestionType type, String topicFilter, int tableNumber, int size) {
        List<Question> pool = loadSortedPool(type, topicFilter);
        if (pool.isEmpty()) {
            return Collections.emptyList();
        }
        int safeSize = Math.max(1, size);
        int totalTables = Math.max(1, (int) Math.ceil((double) pool.size() / safeSize));
        // Clamp out-of-range tableNumber safely into valid range [1..totalTables]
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
        // Only fall back to full pool when a specific topic literally has zero questions of that type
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
