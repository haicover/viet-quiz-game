package com.quizgame.service;

import com.quizgame.entity.Difficulty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Computes integer question scores on the server:
 * Base = 100 + floor(100 * remainingMs / totalMs), scaled by difficulty (EASY x1.0, MEDIUM x1.2, HARD x1.5).
 * Wrong or expired = 0.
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
        return calculateScore(correct, receivedAt, deadline, totalMs, Difficulty.EASY);
    }

    public long calculateScore(
            boolean correct,
            Instant receivedAt,
            Instant deadline,
            long totalMs,
            Difficulty difficulty
    ) {
        return calculateScore(correct, receivedAt, deadline, totalMs, difficulty, false);
    }

    public long calculateScore(
            boolean correct,
            Instant receivedAt,
            Instant deadline,
            long totalMs,
            Difficulty difficulty,
            boolean lifelineUsed
    ) {
        if (!correct || totalMs <= 0 || !isWithinAcceptedWindow(receivedAt, deadline)) {
            return 0L;
        }
        long remainingMs = Math.max(0L, Duration.between(receivedAt, deadline).toMillis());
        long boundedRemainingMs = Math.min(remainingMs, totalMs);
        long bonus = (MAX_BONUS * boundedRemainingMs) / totalMs;
        long rawScore = BASE_SCORE + bonus;
        int multiplierPercent = difficultyMultiplierPercent(difficulty);
        long scaled = (rawScore * multiplierPercent) / 100L;
        return lifelineUsed ? (scaled * 70L) / 100L : scaled;
    }

    /**
     * Awards streak bonus at milestones: 3+ (+30), 5+ (+60), 7+ (+100).
     */
    public long calculateStreakBonus(int newStreak) {
        if (newStreak >= 7) {
            return 100L;
        }
        if (newStreak >= 5) {
            return 60L;
        }
        if (newStreak >= 3) {
            return 30L;
        }
        return 0L;
    }

    public static int difficultyMultiplierPercent(Difficulty difficulty) {
        if (difficulty == null) {
            return 100;
        }
        return switch (difficulty) {
            case EASY -> 100;
            case MEDIUM -> 120;
            case HARD -> 150;
            case SPECIAL -> 200;
        };
    }
}
