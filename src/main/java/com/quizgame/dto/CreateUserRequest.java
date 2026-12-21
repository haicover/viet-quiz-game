package com.quizgame.dto;

import com.quizgame.entity.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "username is required")
        @Size(min = 3, max = 64)
        @Pattern(regexp = "^[a-zA-Z0-9_.-]+$", message = "username must be alphanumeric/._-")
        String username,

        @NotBlank(message = "displayName is required")
        @Size(min = 2, max = 100)
        String displayName,

        @NotBlank(message = "password is required")
        @Size(min = 8, max = 128, message = "password must be at least 8 characters")
        String password,

        @NotNull(message = "role is required")
        UserRole role
) {
}
