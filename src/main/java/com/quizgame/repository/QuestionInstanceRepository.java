package com.quizgame.repository;

import com.quizgame.entity.QuestionInstance;
import com.quizgame.entity.QuestionInstanceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface QuestionInstanceRepository extends JpaRepository<QuestionInstance, UUID> {

    List<QuestionInstance> findBySessionIdOrderByIssuedAtAsc(UUID sessionId);

    Optional<QuestionInstance> findFirstBySessionIdAndStatusInOrderByIssuedAtDesc(
            UUID sessionId,
            List<QuestionInstanceStatus> statuses
    );

    Optional<QuestionInstance> findFirstBySessionIdOrderByIssuedAtDesc(UUID sessionId);

    @Query("SELECT qi.question.id FROM QuestionInstance qi WHERE qi.session.id = :sessionId")
    List<Long> findUsedQuestionIdsBySessionId(@Param("sessionId") UUID sessionId);

    @Query("SELECT qi FROM QuestionInstance qi JOIN FETCH qi.session WHERE qi.status = 'ACTIVE' AND qi.deadline < :cutoff")
    List<QuestionInstance> findOverdueActiveInstances(@Param("cutoff") Instant cutoff);

    @Query("SELECT qi FROM QuestionInstance qi JOIN FETCH qi.session WHERE qi.status = 'WAITING' AND qi.imageConfirmDeadline < :now")
    List<QuestionInstance> findOverdueWaitingInstances(@Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE QuestionInstance qi
               SET qi.status = :newStatus,
                   qi.receivedAt = :receivedAt,
                   qi.submittedAnswer = :submittedAnswer,
                   qi.isCorrect = :isCorrect,
                   qi.scoreAwarded = :scoreAwarded,
                   qi.streakBonus = :streakBonus
             WHERE qi.id = :id
               AND qi.status = 'ACTIVE'
            """)
    int finishActiveInstance(
            @Param("id") UUID id,
            @Param("newStatus") QuestionInstanceStatus newStatus,
            @Param("receivedAt") Instant receivedAt,
            @Param("submittedAnswer") String submittedAnswer,
            @Param("isCorrect") Boolean isCorrect,
            @Param("scoreAwarded") long scoreAwarded,
            @Param("streakBonus") long streakBonus
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE QuestionInstance qi
               SET qi.status = 'ACTIVE',
                   qi.startedAt = :startedAt,
                   qi.deadline = :deadline
             WHERE qi.id = :id
               AND qi.status = 'WAITING'
            """)
    int activateWaitingInstance(
            @Param("id") UUID id,
            @Param("startedAt") Instant startedAt,
            @Param("deadline") Instant deadline
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE QuestionInstance qi
               SET qi.status = :newStatus,
                   qi.isCorrect = FALSE,
                   qi.scoreAwarded = 0
             WHERE qi.id = :id
               AND qi.status = 'WAITING'
            """)
    int closeWaitingInstance(
            @Param("id") UUID id,
            @Param("newStatus") QuestionInstanceStatus newStatus
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE QuestionInstance qi
               SET qi.status = 'CANCELLED',
                   qi.lifelineUsed = 'SKIP_QUESTION',
                   qi.isCorrect = FALSE,
                   qi.scoreAwarded = 0
             WHERE qi.id = :id
               AND qi.status = 'ACTIVE'
            """)
    int cancelActiveBySkip(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE QuestionInstance qi
               SET qi.lifelineUsed = :lifelineType,
                   qi.hintDisplay = :hintDisplay,
                   qi.eliminatedChoices = :eliminatedChoices,
                   qi.audiencePoll = :audiencePoll,
                   qi.deadline = :newDeadline
             WHERE qi.id = :id
               AND qi.status = 'ACTIVE'
               AND qi.lifelineUsed IS NULL
            """)
    int applyLifelineToActive(
            @Param("id") UUID id,
            @Param("lifelineType") com.quizgame.entity.LifelineType lifelineType,
            @Param("hintDisplay") String hintDisplay,
            @Param("eliminatedChoices") String eliminatedChoices,
            @Param("audiencePoll") String audiencePoll,
            @Param("newDeadline") Instant newDeadline
    );
}
