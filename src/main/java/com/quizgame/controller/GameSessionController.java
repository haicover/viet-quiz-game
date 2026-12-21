package com.quizgame.controller;

import com.quizgame.dto.SessionStateResponse;
import com.quizgame.dto.StartSessionRequest;
import com.quizgame.dto.SubmitAnswerRequest;
import com.quizgame.service.GameSessionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Exposes gameplay session endpoints; all business rules live in {@link GameSessionService}.
 */
@RestController
@RequestMapping("/api/sessions")
public class GameSessionController {

    private final GameSessionService gameSessionService;

    public GameSessionController(GameSessionService gameSessionService) {
        this.gameSessionService = gameSessionService;
    }

    @PostMapping
    public ResponseEntity<SessionStateResponse> startSession(@Valid @RequestBody StartSessionRequest request) {
        return ResponseEntity.ok(gameSessionService.startSession(request.mode()));
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionStateResponse> getSession(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(gameSessionService.getSessionState(sessionId));
    }

    @PostMapping("/{sessionId}/next")
    public ResponseEntity<SessionStateResponse> nextQuestion(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(gameSessionService.nextQuestion(sessionId));
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/image-ready")
    public ResponseEntity<SessionStateResponse> confirmImageReady(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId
    ) {
        return ResponseEntity.ok(gameSessionService.confirmImageReady(sessionId, instanceId));
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/image-failed")
    public ResponseEntity<SessionStateResponse> reportImageFailed(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId
    ) {
        return ResponseEntity.ok(gameSessionService.reportImageFailed(sessionId, instanceId));
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/submit")
    public ResponseEntity<SessionStateResponse> submitAnswer(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId,
            @Valid @RequestBody SubmitAnswerRequest request
    ) {
        return ResponseEntity.ok(gameSessionService.submitAnswer(sessionId, instanceId, request.answer()));
    }

    @PostMapping("/{sessionId}/abandon")
    public ResponseEntity<SessionStateResponse> abandonSession(@PathVariable UUID sessionId) {
        return ResponseEntity.ok(gameSessionService.abandonSession(sessionId));
    }
}
