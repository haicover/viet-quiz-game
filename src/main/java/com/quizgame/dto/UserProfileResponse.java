package com.quizgame.dto;

import com.quizgame.entity.UserRole;

import java.time.Instant;

public record UserProfileResponse(
        Long id,
        String username,
        String displayName,
        UserRole role,
        boolean enabled,
        Instant createdAt
) {
}
