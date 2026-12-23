package com.quizgame.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTOs for the realtime "Vua Tiếng Việt" (VTV3 4-round format) gameshow engine.
 */
public final class VuaTiengVietDtos {

    private VuaTiengVietDtos() {
    }

    public record RoundPlayerScore(
            UUID playerId,
            String nickname,
            String avatarEmoji,
            long roundScore,
            long totalWins
    ) {
    }

    public record VtvStateView(
            String roomCode,
            String phase, // PLAYING, ROUND_SUMMARY, REVEALED, FINISHED
            int roundNumber, // 1..4
            String roundTitle,
            String roundSubtitle,
            int questionIndex,
            int totalQuestionsInRound,
            String prompt,
            String subHint,
            List<String> scrambledTokens, // Used for Round 3 (Xâu chuỗi)
            int possiblePoints, // Round 2: 4 -> 3 -> 2 -> 1
            Instant roundStartedAt,
            Instant questionStartedAt,
            int roundDurationSeconds, // 90s R1, 60s R2/R4, 0 R3
            String correctAnswer,
            String explanation,
            String lastWinnerText,
            String championNickname,
            List<RoundPlayerScore> scoreboard,
            boolean isHost
    ) {
    }

    public record AnswerRequest(String answer) {
    }
}
