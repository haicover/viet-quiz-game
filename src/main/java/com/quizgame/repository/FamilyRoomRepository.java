package com.quizgame.repository;

import com.quizgame.entity.FamilyRoom;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface FamilyRoomRepository extends JpaRepository<FamilyRoom, UUID> {
    Optional<FamilyRoom> findByRoomCodeIgnoreCase(String roomCode);
    boolean existsByRoomCodeIgnoreCase(String roomCode);
    long deleteByExpiresAtBefore(Instant cutoff);
}
