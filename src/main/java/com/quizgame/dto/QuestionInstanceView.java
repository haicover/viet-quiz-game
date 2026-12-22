package com.quizgame.dto;

import com.quizgame.entity.Difficulty;
import com.quizgame.entity.LifelineType;
import com.quizgame.entity.QuestionInstanceStatus;
import com.quizgame.entity.QuestionType;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Player-facing question view. Correct answer and explanation are strictly null
 * until the question has finished (ANSWERED or EXPIRED).
 */
public record QuestionInstanceView(
        UUID questionInstanceId,
        int sequenceNo,
        QuestionType type,
        Difficulty difficulty,
        int level,
        QuestionInstanceStatus status,
        String prompt,
        String scrambledText,
        String answerMask,
        String imagePath,
        List<QuestionChoiceView> choices,
        Instant issuedAt,
        Instant imageConfirmDeadline,
        Instant startedAt,
        Instant deadline,
        int totalSeconds,
        LifelineType lifelineUsed,
        String hintDisplay,
        List<String> eliminatedChoices,
        Map<String, Integer> audiencePoll,
        Boolean correct,
        Long scoreAwarded,
        Long streakBonus,
        String correctAnswer,
        String explanation
) {
}
