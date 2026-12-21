package com.quizgame.service;

import com.quizgame.dto.QuestionSummaryResponse;
import com.quizgame.entity.QuestionType;
import com.quizgame.repository.QuestionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.Map;

/**
 * Provides safe, read-only question bank metadata and counts.
 */
@Service
@Transactional(readOnly = true)
public class QuestionService {

    public static final int QUESTIONS_PER_SESSION = 10;

    private final QuestionRepository questionRepository;

    public QuestionService(QuestionRepository questionRepository) {
        this.questionRepository = questionRepository;
    }

    public QuestionSummaryResponse getActiveSummary() {
        Map<QuestionType, Long> counts = new EnumMap<>(QuestionType.class);
        for (QuestionType type : QuestionType.values()) {
            counts.put(type, questionRepository.countByTypeAndActiveTrue(type));
        }
        return new QuestionSummaryResponse(counts, QUESTIONS_PER_SESSION);
    }
}
