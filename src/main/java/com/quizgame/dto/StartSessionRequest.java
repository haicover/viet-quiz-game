package com.quizgame.dto;

import com.quizgame.entity.DifficultyMode;
import com.quizgame.entity.QuestionType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record StartSessionRequest(
        @NotNull(message = "mode is required")
        QuestionType mode,
        DifficultyMode difficultyMode,
        @Min(value = 1, message = "targetLevel must be between 1 and 10")
        @Max(value = 10, message = "targetLevel must be between 1 and 10")
        Integer targetLevel
) {
    public DifficultyMode effectiveDifficultyMode() {
        return difficultyMode == null ? DifficultyMode.ALL : difficultyMode;
    }
}
