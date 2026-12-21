package com.quizgame.dto;

import java.time.Instant;

/**
 * Standardized error payload returned by {@link com.quizgame.exception.GlobalExceptionHandler}.
 */
public record ErrorResponse(
        int status,
        String error,
        String message,
        String path,
        Instant timestampUtc
) {
}
