package com.quizgame.dto;

import com.quizgame.entity.Difficulty;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.VerificationStatus;

public record AdminQuestionView(
        Long id,
        String code,
        QuestionType type,
        String content,
        Difficulty difficulty,
        int level,
        boolean active,
        VerificationStatus verificationStatus,
        String sourceInfo
) {
}
