package com.quizgame.entity;

/**
 * Difficulty selection mode for a game session.
 * TOWER progresses from EASY (1-3) -> MEDIUM (4-7) -> HARD (8-10).
 */
public enum DifficultyMode {
    ALL,
    EASY,
    MEDIUM,
    HARD,
    TOWER;

    public Difficulty targetDifficultyForSequence(int sequenceNo) {
        return switch (this) {
            case ALL -> null;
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
