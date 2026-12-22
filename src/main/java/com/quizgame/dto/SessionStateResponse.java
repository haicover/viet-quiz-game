package com.quizgame.dto;

import com.quizgame.entity.DifficultyMode;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.SessionStatus;

import java.time.Instant;
import java.util.UUID;

public record SessionStateResponse(
        UUID gameSessionId,
        QuestionType mode,
        DifficultyMode difficultyMode,
        Integer targetLevel,
        SessionStatus status,
        int totalQuestions,
        int answeredCount,
        long totalScore,
        int imageReplacementsUsed,
        int maxImageReplacements,
        int lifelinesUsed,
        int maxLifelines,
        boolean skipUsed,
        int currentStreak,
        int maxStreak,
        Instant serverTimeUtc,
        QuestionInstanceView currentQuestion
) {
}
