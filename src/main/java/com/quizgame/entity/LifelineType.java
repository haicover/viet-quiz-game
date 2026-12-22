package com.quizgame.entity;

/**
 * Available player lifelines (maximum 2 per session, 1 per question).
 */
public enum LifelineType {
    HINT,
    FIFTY_FIFTY,
    EXTRA_TIME,
    SKIP_QUESTION,
    AUDIENCE_POLL
}
