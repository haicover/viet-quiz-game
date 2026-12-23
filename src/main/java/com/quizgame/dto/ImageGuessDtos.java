package com.quizgame.dto;

import java.util.List;
import java.util.UUID;

/**
 * DTOs for the realtime "Nhìn hình bắt chữ" (Đuổi hình bắt chữ) gameshow engine.
 */
public final class ImageGuessDtos {

    private ImageGuessDtos() {
    }

    public record GuessEntry(
            UUID playerId,
            String nickname,
            String avatarEmoji,
            String text,
            boolean correct,
            boolean nearMatch
    ) {
    }

    public record ScoreEntry(
            UUID playerId,
            String nickname,
            String avatarEmoji,
            long score
    ) {
    }

    public record ImageGuessStateView(
            String roomCode,
            String phase, // PLAYING, REVEALED, FINISHED
            String roundLabel,
            int currentIndex,
            int totalQuestions,
            String imagePath,
            String promptText,
            String letterMask,
            boolean hintShown,
            String hintText,
            String winnerNickname,
            String correctAnswer,
            String explanation,
            List<GuessEntry> recentGuesses,
            List<ScoreEntry> scoreboard,
            boolean isHost
    ) {
    }

    public record GuessRequest(String answer) {
    }

    public record ApproveRequest(UUID playerId) {
    }
}
