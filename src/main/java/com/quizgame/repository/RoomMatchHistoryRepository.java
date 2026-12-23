package com.quizgame.repository;

import com.quizgame.entity.RoomMatchHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomMatchHistoryRepository extends JpaRepository<RoomMatchHistory, Long> {
    List<RoomMatchHistory> findTop20ByOrderByFinishedAtDesc();
}
