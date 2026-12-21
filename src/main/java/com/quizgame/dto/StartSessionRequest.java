package com.quizgame.dto;

import com.quizgame.entity.QuestionType;
import jakarta.validation.constraints.NotNull;

public record StartSessionRequest(
        @NotNull(message = "mode is required")
        QuestionType mode
) {
}
