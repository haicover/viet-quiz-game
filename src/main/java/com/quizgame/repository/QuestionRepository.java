package com.quizgame.repository;

import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByTypeAndActiveTrueOrderByCodeAsc(QuestionType type);

    List<Question> findByTypeAndTopicCodeAndActiveTrueOrderByCodeAsc(QuestionType type, String topicCode);

    long countByTypeAndActiveTrue(QuestionType type);

    Optional<Question> findByCode(String code);
}
