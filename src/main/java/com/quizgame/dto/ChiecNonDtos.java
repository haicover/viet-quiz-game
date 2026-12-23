package com.quizgame.dto;

import java.util.List;
import java.util.UUID;

/**
 * DTOs for the realtime "Chiếc nón kỳ diệu" (VTV3 Wheel of Fortune format) gameshow engine.
 */
public final class ChiecNonDtos {

    private ChiecNonDtos() {
    }

    public record WheelSegment(String label, String type, int value, String color) {
    }

    public record PlayerStatus(
            UUID id,
            String nickname,
            String avatarEmoji,
            long roundScore,
            int strikes,
            boolean currentTurn
    ) {
    }

    public record ChiecNonStateView(
            String roomCode,
            String phase, // NEED_SPIN, NEED_LETTER, ROUND_WON
            int roundIndex,
            int totalRounds,
            String hint,
            String maskedPuzzle,
            String fullPuzzle,
            List<String> guessedLetters,
            List<WheelSegment> wheelSegments,
            int lastWheelIndex,
            String lastWheelLabel,
            int pendingWheelValue,
            boolean luckySpin,
            String bannerText,
            UUID activePlayerId,
            String activePlayerNickname,
            List<PlayerStatus> players,
            boolean isMyTurn,
            boolean isHost
    ) {
    }

    public record LetterRequest(String letter) {
    }

    public record SolveRequest(String answer) {
    }
}
