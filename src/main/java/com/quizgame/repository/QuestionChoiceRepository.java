package com.quizgame.repository;

import com.quizgame.entity.QuestionChoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionChoiceRepository extends JpaRepository<QuestionChoice, Long> {

    List<QuestionChoice> findByQuestionIdOrderByChoiceLabelAsc(Long questionId);
}
