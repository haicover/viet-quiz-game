package com.quizgame.dto;

import com.quizgame.entity.LifelineType;
import jakarta.validation.constraints.NotNull;

public record UseLifelineRequest(
        @NotNull(message = "type is required")
        LifelineType type
) {
}
