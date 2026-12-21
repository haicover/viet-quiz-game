package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * One of the 4 options (A, B, C, D) for a {@link QuestionType#MULTIPLE_CHOICE} question.
 */
@Entity
@Table(name = "question_choices")
public class QuestionChoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "choice_label", nullable = false, length = 1)
    private String choiceLabel;

    @Column(name = "choice_text", nullable = false)
    private String choiceText;

    protected QuestionChoice() {
    }

    public QuestionChoice(Question question, String choiceLabel, String choiceText) {
        this.question = question;
        this.choiceLabel = choiceLabel;
        this.choiceText = choiceText;
    }

    public Long getId() {
        return id;
    }

    public Question getQuestion() {
        return question;
    }

    public String getChoiceLabel() {
        return choiceLabel;
    }

    public String getChoiceText() {
        return choiceText;
    }
}
