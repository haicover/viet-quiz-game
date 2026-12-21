package com.quizgame.repository;

import com.quizgame.entity.QuestionAlternative;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionAlternativeRepository extends JpaRepository<QuestionAlternative, Long> {

    List<QuestionAlternative> findByQuestionId(Long questionId);
}
