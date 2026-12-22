package com.quizgame.dto;

import com.quizgame.entity.DifficultyMode;
import com.quizgame.entity.QuestionType;

import java.time.Instant;

/**
 * Public-safe internal leaderboard entry (exposes pseudonym displayName only, never username or PII).
 */
public record LeaderboardEntryView(
        int rank,
        String displayName,
        QuestionType mode,
        DifficultyMode difficultyMode,
        long totalScore,
        int maxStreak,
        Instant achievedAt
) {
}
