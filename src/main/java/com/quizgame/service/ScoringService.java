package com.quizgame.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Computes integer question scores on the server:
 * Correct = 100 + floor(100 * remainingMs / totalMs), Wrong/Expired = 0.
 */
@Component
public class ScoringService {

    public static final long BASE_SCORE = 100L;
    public static final long MAX_BONUS = 100L;
    public static final Duration GRACE_PERIOD = Duration.ofSeconds(1);

    public boolean isWithinAcceptedWindow(Instant receivedAt, Instant deadline) {
        if (receivedAt == null || deadline == null) {
            return false;
        }
        return !receivedAt.isAfter(deadline.plus(GRACE_PERIOD));
    }

    public long calculateScore(boolean correct, Instant receivedAt, Instant deadline, long totalMs) {
        if (!correct || totalMs <= 0 || !isWithinAcceptedWindow(receivedAt, deadline)) {
            return 0L;
        }
        long remainingMs = Math.max(0L, Duration.between(receivedAt, deadline).toMillis());
        long boundedRemainingMs = Math.min(remainingMs, totalMs);
        long bonus = (MAX_BONUS * boundedRemainingMs) / totalMs;
        return BASE_SCORE + bonus;
    }
}
