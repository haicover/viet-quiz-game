package com.quizgame.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically closes overdue active or unconfirmed image questions.
 */
@Component
public class SessionCleanupScheduler {

    private final GameSessionService gameSessionService;

    public SessionCleanupScheduler(GameSessionService gameSessionService) {
        this.gameSessionService = gameSessionService;
    }

    @Scheduled(fixedDelay = 5000)
    public void cleanupExpired() {
        gameSessionService.cleanupExpiredInstances();
    }
}
