package com.quizgame.dto;

import com.quizgame.entity.QuestionType;
import com.quizgame.entity.SessionStatus;

import java.time.Instant;
import java.util.UUID;

public record SessionStateResponse(
        UUID gameSessionId,
        QuestionType mode,
        SessionStatus status,
        int totalQuestions,
        int answeredCount,
        long totalScore,
        int imageReplacementsUsed,
        int maxImageReplacements,
        Instant serverTimeUtc,
        QuestionInstanceView currentQuestion
) {
}
