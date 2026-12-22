package com.quizgame.service;

import com.quizgame.entity.Difficulty;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ScoringServiceTest {

    private final ScoringService scoringService = new ScoringService();

    @Test
    void calculatesFullAndPartialBonusUsingLongIntegerFloor() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant deadline = start.plusSeconds(30);
        long totalMs = 30_000L;

        assertThat(scoringService.calculateScore(true, start, deadline, totalMs)).isEqualTo(200L);
        assertThat(scoringService.calculateScore(true, start.plusSeconds(15), deadline, totalMs)).isEqualTo(150L);
        assertThat(scoringService.calculateScore(true, deadline, deadline, totalMs)).isEqualTo(100L);
    }

    @Test
    void acceptsWithinOneSecondGracePeriodWithZeroBonus() {
        Instant deadline = Instant.parse("2026-01-01T00:00:30Z");
        long totalMs = 30_000L;

        assertThat(scoringService.isWithinAcceptedWindow(deadline.plusMillis(900), deadline)).isTrue();
        assertThat(scoringService.calculateScore(true, deadline.plusMillis(900), deadline, totalMs)).isEqualTo(100L);

        assertThat(scoringService.isWithinAcceptedWindow(deadline.plusMillis(1001), deadline)).isFalse();
        assertThat(scoringService.calculateScore(true, deadline.plusMillis(1001), deadline, totalMs)).isEqualTo(0L);
    }

    @Test
    void returnsZeroForWrongAnswer() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant deadline = start.plusSeconds(15);

        assertThat(scoringService.calculateScore(false, start, deadline, 15_000L)).isEqualTo(0L);
    }

    @Test
    void scalesScoreByDifficultyMultiplier() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant deadline = start.plusSeconds(30);
        long totalMs = 30_000L;

        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.EASY)).isEqualTo(200L);
        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.MEDIUM)).isEqualTo(240L);
        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.HARD)).isEqualTo(300L);
        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.SPECIAL)).isEqualTo(400L);
        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.EASY, true)).isEqualTo(140L);
        assertThat(scoringService.calculateScore(true, start, deadline, totalMs, Difficulty.HARD, true)).isEqualTo(210L);
    }

    @Test
    void awardsStreakBonusAtMilestones3And5And7() {
        assertThat(scoringService.calculateStreakBonus(1)).isZero();
        assertThat(scoringService.calculateStreakBonus(2)).isZero();
        assertThat(scoringService.calculateStreakBonus(3)).isEqualTo(30L);
        assertThat(scoringService.calculateStreakBonus(5)).isEqualTo(60L);
        assertThat(scoringService.calculateStreakBonus(7)).isEqualTo(100L);
    }
}
