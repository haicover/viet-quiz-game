package com.quizgame.dto;

import java.time.Instant;
import java.util.List;

/**
 * DTOs for the realtime "Nhanh như chớp" (HTV7 slope 0..10 format) gameshow engine.
 */
public final class NhanhNhuChopDtos {

    private NhanhNhuChopDtos() {
    }

    public record ChoiceView(String label, String text) {
    }

    public record NhanhStateView(
            String roomCode,
            String phase, // PLAYING, FINISHED
            int currentIndex,
            int totalQuestions,
            int currentStep, // 0..10 on the slope
            int bestStreak,  // Longest consecutive correct streak (final score)
            Instant deadlineAt,
            String questionText,
            List<ChoiceView> choices,
            String lastFeedback,
            boolean lastCorrect,
            boolean isHost,
            String activePlayerNickname,
            boolean isMyTurn
    ) {
    }

    public record AnswerRequest(String choice) {
    }
}
