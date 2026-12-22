package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_sessions")
public class GameSession {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserAccount user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private QuestionType mode;

    @Enumerated(EnumType.STRING)
    @Column(name = "difficulty_mode", nullable = false, length = 16)
    private DifficultyMode difficultyMode;

    @Column(name = "target_level")
    private Integer targetLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SessionStatus status;

    @Column(name = "total_questions", nullable = false)
    private int totalQuestions;

    @Column(name = "answered_count", nullable = false)
    private int answeredCount;

    @Column(name = "total_score", nullable = false)
    private long totalScore;

    @Column(name = "image_replacements_used", nullable = false)
    private int imageReplacementsUsed;

    @Column(name = "lifelines_used", nullable = false)
    private int lifelinesUsed;

    @Column(name = "skip_used", nullable = false)
    private boolean skipUsed;

    @Column(name = "current_streak", nullable = false)
    private int currentStreak;

    @Column(name = "max_streak", nullable = false)
    private int maxStreak;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected GameSession() {
    }

    public GameSession(
            UUID id,
            UserAccount user,
            QuestionType mode,
            DifficultyMode difficultyMode,
            Integer targetLevel,
            int totalQuestions,
            Instant now
    ) {
        this.id = id;
        this.user = user;
        this.mode = mode;
        this.difficultyMode = difficultyMode == null ? DifficultyMode.ALL : difficultyMode;
        this.targetLevel = targetLevel;
        this.status = SessionStatus.IN_PROGRESS;
        this.totalQuestions = totalQuestions;
        this.answeredCount = 0;
        this.totalScore = 0L;
        this.imageReplacementsUsed = 0;
        this.lifelinesUsed = 0;
        this.skipUsed = false;
        this.currentStreak = 0;
        this.maxStreak = 0;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public DifficultyMode getDifficultyMode() {
        return difficultyMode;
    }

    public Integer getTargetLevel() {
        return targetLevel;
    }

    public UserAccount getUser() {
        return user;
    }

    public UUID getId() {
        return id;
    }

    public QuestionType getMode() {
        return mode;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public int getTotalQuestions() {
        return totalQuestions;
    }

    public int getAnsweredCount() {
        return answeredCount;
    }

    public long getTotalScore() {
        return totalScore;
    }

    public int getImageReplacementsUsed() {
        return imageReplacementsUsed;
    }

    public int getLifelinesUsed() {
        return lifelinesUsed;
    }

    public boolean isSkipUsed() {
        return skipUsed;
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public int getMaxStreak() {
        return maxStreak;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void recordQuestionFinished(long scoreAwarded, Instant now) {
        recordQuestionFinished(false, scoreAwarded, now);
    }

    public void recordQuestionFinished(boolean correct, long scoreAwarded, Instant now) {
        this.totalScore += scoreAwarded;
        this.answeredCount += 1;
        if (correct) {
            this.currentStreak += 1;
            if (this.currentStreak > this.maxStreak) {
                this.maxStreak = this.currentStreak;
            }
        } else {
            this.currentStreak = 0;
        }
        this.updatedAt = now;
        if (this.answeredCount >= this.totalQuestions) {
            this.status = SessionStatus.COMPLETED;
            this.completedAt = now;
        }
    }

    public void incrementImageReplacements(Instant now) {
        this.imageReplacementsUsed += 1;
        this.updatedAt = now;
    }

    public void recordLifelineUsed(boolean isSkip, Instant now) {
        this.lifelinesUsed += 1;
        if (isSkip) {
            this.skipUsed = true;
        }
        this.updatedAt = now;
    }

    public void markAbandoned(Instant now) {
        this.status = SessionStatus.ABANDONED;
        this.updatedAt = now;
        this.completedAt = now;
    }
}
