package com.quizgame.repository;

import com.quizgame.entity.RoomPlayer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RoomPlayerRepository extends JpaRepository<RoomPlayer, UUID> {
    List<RoomPlayer> findByRoomIdOrderByJoinedAtAsc(UUID roomId);
    Optional<RoomPlayer> findByRoomIdAndSessionKey(UUID roomId, String sessionKey);
}
