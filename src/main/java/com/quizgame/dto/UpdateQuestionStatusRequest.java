package com.quizgame.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateQuestionStatusRequest(
        @NotNull(message = "active is required")
        Boolean active
) {
}
