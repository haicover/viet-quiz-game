package com.quizgame.controller;

import com.quizgame.dto.QuestionSummaryResponse;
import com.quizgame.service.QuestionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes safe metadata about available game modes without leaking answers.
 */
@RestController
@RequestMapping("/api/questions")
public class QuestionController {

    private final QuestionService questionService;

    public QuestionController(QuestionService questionService) {
        this.questionService = questionService;
    }

    @GetMapping("/summary")
    public ResponseEntity<QuestionSummaryResponse> getSummary() {
        return ResponseEntity.ok(questionService.getActiveSummary());
    }
}
