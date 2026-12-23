package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Core question entity; primary answer is stored here while alternative answers
 * and multiple-choice options are stored in dedicated child tables.
 */
@Entity
@Table(name = "questions")
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private QuestionType type;

    @Column(name = "topic_code", nullable = false, length = 32)
    private String topicCode = "DO_MEO_DAN_GIAN";

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "primary_answer", nullable = false)
    private String primaryAnswer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Difficulty difficulty;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false)
    private boolean active;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 32)
    private VerificationStatus verificationStatus;

    @Column(name = "source_info")
    private String sourceInfo;

    @Column(name = "image_path")
    private String imagePath;

    @Column(name = "image_source")
    private String imageSource;

    @Column(name = "image_license", length = 128)
    private String imageLicense;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "hint_text")
    private String hintText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Question() {
    }

    public Question(
            String code,
            QuestionType type,
            String content,
            String primaryAnswer,
            Difficulty difficulty,
            int level,
            boolean active,
            VerificationStatus verificationStatus,
            String sourceInfo,
            String imagePath,
            String imageSource,
            String imageLicense,
            String hintText,
            String explanation,
            Instant now
    ) {
        this.code = code;
        this.type = type;
        this.content = content;
        this.primaryAnswer = primaryAnswer;
        this.difficulty = difficulty;
        this.level = level;
        this.active = active;
        this.verificationStatus = verificationStatus;
        this.sourceInfo = sourceInfo;
        this.imagePath = imagePath;
        this.imageSource = imageSource;
        this.imageLicense = imageLicense;
        this.hintText = hintText;
        this.explanation = explanation;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public QuestionType getType() {
        return type;
    }

    public String getTopicCode() {
        return topicCode;
    }

    public String getContent() {
        return content;
    }

    public String getPrimaryAnswer() {
        return primaryAnswer;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public int getLevel() {
        return level;
    }

    public boolean isActive() {
        return active;
    }

    public VerificationStatus getVerificationStatus() {
        return verificationStatus;
    }

    public String getSourceInfo() {
        return sourceInfo;
    }

    public String getImagePath() {
        return imagePath;
    }

    public String getImageSource() {
        return imageSource;
    }

    public String getImageLicense() {
        return imageLicense;
    }

    public String getExplanation() {
        return explanation;
    }

    public String getHintText() {
        return hintText;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateActiveStatus(boolean active, Instant now) {
        this.active = active;
        this.updatedAt = now;
    }
}
