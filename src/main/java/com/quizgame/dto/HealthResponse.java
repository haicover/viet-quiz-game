package com.quizgame.dto;

import java.time.Instant;

/**
 * Response payload for the system health check endpoint.
 */
public record HealthResponse(
        String status,
        String database,
        Instant serverTimeUtc
) {
}
