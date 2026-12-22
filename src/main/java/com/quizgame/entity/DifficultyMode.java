package com.quizgame.entity;

/**
 * Difficulty selection mode for a game session.
 * ALL: 3 EASY (1-3) + 3 MEDIUM (4-6) + 3 HARD (7-9) + 1 SPECIAL (10).
 * TOWER: 3 EASY (1-3) + 4 MEDIUM (4-7) + 3 HARD (8-10).
 */
public enum DifficultyMode {
    ALL,
    EASY,
    MEDIUM,
    HARD,
    TOWER;

    public Difficulty targetDifficultyForSequence(int sequenceNo) {
        return switch (this) {
            case ALL -> {
                if (sequenceNo <= 3) {
                    yield Difficulty.EASY;
                }
                if (sequenceNo <= 6) {
                    yield Difficulty.MEDIUM;
                }
                if (sequenceNo <= 9) {
                    yield Difficulty.HARD;
                }
                yield Difficulty.SPECIAL;
            }
            case EASY -> Difficulty.EASY;
            case MEDIUM -> Difficulty.MEDIUM;
            case HARD -> Difficulty.HARD;
            case TOWER -> {
                if (sequenceNo <= 3) {
                    yield Difficulty.EASY;
                }
                if (sequenceNo <= 7) {
                    yield Difficulty.MEDIUM;
                }
                yield Difficulty.HARD;
            }
        };
    }
}
