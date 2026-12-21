package com.quizgame.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitAnswerRequest(
        @NotBlank(message = "answer must not be blank")
        @Size(max = 255, message = "answer is too long")
        String answer
) {
}
