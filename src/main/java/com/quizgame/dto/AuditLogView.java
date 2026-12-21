package com.quizgame.dto;

import java.time.Instant;

public record AuditLogView(
        Long id,
        String actorUsername,
        String action,
        String targetType,
        String targetId,
        String details,
        Instant createdAt
) {
}
