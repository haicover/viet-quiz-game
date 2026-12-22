package com.quizgame.controller;

import com.quizgame.dto.LeaderboardEntryView;
import com.quizgame.dto.SessionStateResponse;
import com.quizgame.dto.StartSessionRequest;
import com.quizgame.dto.SubmitAnswerRequest;
import com.quizgame.dto.UseLifelineRequest;
import com.quizgame.entity.QuestionType;
import com.quizgame.service.GameSessionService;
import com.quizgame.service.RateLimiterService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Exposes gameplay session endpoints; all business rules live in {@link GameSessionService}.
 */
@RestController
@RequestMapping("/api/sessions")
public class GameSessionController {

    private static final int SUBMIT_MAX_ATTEMPTS = 30;
    private static final Duration SUBMIT_WINDOW = Duration.ofMinutes(1);

    private final GameSessionService gameSessionService;
    private final RateLimiterService rateLimiterService;

    public GameSessionController(
            GameSessionService gameSessionService,
            RateLimiterService rateLimiterService
    ) {
        this.gameSessionService = gameSessionService;
        this.rateLimiterService = rateLimiterService;
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<LeaderboardEntryView>> getLeaderboard(
            @RequestParam(required = false) QuestionType mode
    ) {
        return ResponseEntity.ok(gameSessionService.getLeaderboard(mode));
    }

    @PostMapping
    public ResponseEntity<SessionStateResponse> startSession(
            @Valid @RequestBody StartSessionRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                gameSessionService.startSession(
                        request.mode(),
                        request.effectiveDifficultyMode(),
                        request.targetLevel(),
                        authentication.getName()
                )
        );
    }

    @GetMapping("/{sessionId}")
    public ResponseEntity<SessionStateResponse> getSession(
            @PathVariable UUID sessionId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(gameSessionService.getSessionState(sessionId, authentication.getName()));
    }

    @PostMapping("/{sessionId}/next")
    public ResponseEntity<SessionStateResponse> nextQuestion(
            @PathVariable UUID sessionId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(gameSessionService.nextQuestion(sessionId, authentication.getName()));
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/image-ready")
    public ResponseEntity<SessionStateResponse> confirmImageReady(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                gameSessionService.confirmImageReady(sessionId, instanceId, authentication.getName())
        );
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/image-failed")
    public ResponseEntity<SessionStateResponse> reportImageFailed(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                gameSessionService.reportImageFailed(sessionId, instanceId, authentication.getName())
        );
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/submit")
    public ResponseEntity<SessionStateResponse> submitAnswer(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId,
            @Valid @RequestBody SubmitAnswerRequest request,
            Authentication authentication
    ) {
        rateLimiterService.checkLimit("submit:" + authentication.getName(), SUBMIT_MAX_ATTEMPTS, SUBMIT_WINDOW);
        return ResponseEntity.ok(
                gameSessionService.submitAnswer(sessionId, instanceId, request.answer(), authentication.getName())
        );
    }

    @PostMapping("/{sessionId}/questions/{instanceId}/lifeline")
    public ResponseEntity<SessionStateResponse> useLifeline(
            @PathVariable UUID sessionId,
            @PathVariable UUID instanceId,
            @Valid @RequestBody UseLifelineRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                gameSessionService.useLifeline(sessionId, instanceId, request.type(), authentication.getName())
        );
    }

    @PostMapping("/{sessionId}/abandon")
    public ResponseEntity<SessionStateResponse> abandonSession(
            @PathVariable UUID sessionId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(gameSessionService.abandonSession(sessionId, authentication.getName()));
    }
}
