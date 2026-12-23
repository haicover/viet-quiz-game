package com.quizgame.dto;

import java.util.List;
import java.util.Map;

/**
 * DTOs for the realtime "Ai là triệu phú" (VTV3 format) gameshow engine.
 */
public final class MillionaireDtos {

    private MillionaireDtos() {
    }

    public record ChoiceOption(String label, String text, boolean eliminated) {
    }

    public record LifelineState(
            boolean fiftyFiftyUsed,
            boolean phoneFriendUsed,
            boolean companionUsed,
            boolean wisePanelUsed,
            boolean wisePanelUnlocked
    ) {
    }

    public record AudienceVoteSummary(
            boolean active,
            int totalVotes,
            Map<String, Integer> percentages,
            String selfVote
    ) {
    }

    public record MillionaireStateView(
            String roomCode,
            String phase, // QUESTION, REVEALED, WON, LOST, WALKED_AWAY
            String variant, // QUICK (10) or CLASSIC (15)
            int currentIndex, // 0-based
            int totalQuestions,
            long[] prizeLadder,
            List<Integer> safeMilestones, // 1-based question numbers
            long currentPrize,
            long guaranteedPrize,
            long finalPrize,
            String questionText,
            List<ChoiceOption> choices,
            String selectedChoice,
            String correctChoice,
            String explanation,
            String hintBanner,
            LifelineState lifelines,
            AudienceVoteSummary audienceVote,
            boolean isHostOrActivePlayer
    ) {
    }

    public record AnswerRequest(String choice) {
    }

    public record LifelineRequest(String type) {
    }

    public record VoteRequest(String choice) {
    }
}
