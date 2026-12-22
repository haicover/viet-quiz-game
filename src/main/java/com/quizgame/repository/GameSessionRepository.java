package com.quizgame.repository;

import com.quizgame.entity.GameSession;
import com.quizgame.entity.QuestionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GameSessionRepository extends JpaRepository<GameSession, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT gs FROM GameSession gs WHERE gs.id = :id")
    Optional<GameSession> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT gs FROM GameSession gs
              JOIN FETCH gs.user u
             WHERE gs.totalScore > 0
               AND gs.status IN ('COMPLETED', 'IN_PROGRESS')
               AND (:mode IS NULL OR gs.mode = :mode)
             ORDER BY gs.totalScore DESC, gs.maxStreak DESC, gs.createdAt ASC
            """)
    List<GameSession> findTopLeaderboardByMode(@Param("mode") QuestionType mode, Pageable pageable);
}
