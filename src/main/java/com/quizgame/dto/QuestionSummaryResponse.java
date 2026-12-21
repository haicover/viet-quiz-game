package com.quizgame.dto;

import com.quizgame.entity.QuestionType;

import java.util.Map;

/**
 * Safe summary of active question counts per game mode (never exposes answers).
 */
public record QuestionSummaryResponse(
        Map<QuestionType, Long> activeCountsByType,
        int questionsPerSession
) {
}
