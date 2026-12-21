package com.quizgame.entity;

/**
 * Supported game modes and their server-enforced time limit per question.
 */
public enum QuestionType {
    FILL_BLANK(30),
    WORD_ARRANGEMENT(30),
    IMAGE_GUESS(30),
    MULTIPLE_CHOICE(15);

    private final int durationSeconds;

    QuestionType(int durationSeconds) {
        this.durationSeconds = durationSeconds;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }
}
