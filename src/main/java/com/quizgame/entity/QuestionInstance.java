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
@Table(name = "question_instances")
public class QuestionInstance {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession session;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private QuestionInstanceStatus status;

    @Column(name = "scrambled_text")
    private String scrambledText;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "image_confirm_deadline")
    private Instant imageConfirmDeadline;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "deadline")
    private Instant deadline;

    @Column(name = "received_at")
    private Instant receivedAt;

    @Column(name = "submitted_answer")
    private String submittedAnswer;

    @Column(name = "is_correct")
    private Boolean isCorrect;

    @Column(name = "score_awarded", nullable = false)
    private long scoreAwarded;

    @Column(name = "streak_bonus", nullable = false)
    private long streakBonus;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifeline_used", length = 32)
    private LifelineType lifelineUsed;

    @Column(name = "hint_display")
    private String hintDisplay;

    @Column(name = "eliminated_choices", length = 16)
    private String eliminatedChoices;

    @Column(name = "audience_poll", length = 64)
    private String audiencePoll;

    protected QuestionInstance() {
    }

    public static QuestionInstance createActive(
            UUID id,
            GameSession session,
            Question question,
            int sequenceNo,
            String scrambledText,
            Instant now,
            Instant deadline
    ) {
        QuestionInstance qi = new QuestionInstance();
        qi.id = id;
        qi.session = session;
        qi.question = question;
        qi.sequenceNo = sequenceNo;
        qi.status = QuestionInstanceStatus.ACTIVE;
        qi.scrambledText = scrambledText;
        qi.issuedAt = now;
        qi.startedAt = now;
        qi.deadline = deadline;
        qi.scoreAwarded = 0L;
        return qi;
    }

    public static QuestionInstance createWaitingForImage(
            UUID id,
            GameSession session,
            Question question,
            int sequenceNo,
            Instant now,
            Instant imageConfirmDeadline
    ) {
        QuestionInstance qi = new QuestionInstance();
        qi.id = id;
        qi.session = session;
        qi.question = question;
        qi.sequenceNo = sequenceNo;
        qi.status = QuestionInstanceStatus.WAITING;
        qi.issuedAt = now;
        qi.imageConfirmDeadline = imageConfirmDeadline;
        qi.scoreAwarded = 0L;
        return qi;
    }

    public UUID getId() {
        return id;
    }

    public GameSession getSession() {
        return session;
    }

    public Question getQuestion() {
        return question;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public QuestionInstanceStatus getStatus() {
        return status;
    }

    public String getScrambledText() {
        return scrambledText;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public Instant getImageConfirmDeadline() {
        return imageConfirmDeadline;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getDeadline() {
        return deadline;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public String getSubmittedAnswer() {
        return submittedAnswer;
    }

    public Boolean getIsCorrect() {
        return isCorrect;
    }

    public long getScoreAwarded() {
        return scoreAwarded;
    }

    public long getStreakBonus() {
        return streakBonus;
    }

    public LifelineType getLifelineUsed() {
        return lifelineUsed;
    }

    public String getHintDisplay() {
        return hintDisplay;
    }

    public String getEliminatedChoices() {
        return eliminatedChoices;
    }

    public String getAudiencePoll() {
        return audiencePoll;
    }
}
