package com.quizgame.service;

import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.RoomMatchHistory;
import com.quizgame.entity.RoomPlayer;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.RoomMatchHistoryRepository;
import com.quizgame.repository.RoomPlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Persists completed match records to Bảng Vàng and purges expired rooms periodically.
 */
@Service
public class FamilyHistoryService {

    private static final Logger log = LoggerFactory.getLogger(FamilyHistoryService.class);

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final RoomMatchHistoryRepository historyRepository;
    private final Clock clock;

    public FamilyHistoryService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            RoomMatchHistoryRepository historyRepository,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.historyRepository = historyRepository;
        this.clock = clock;
    }

    @Transactional
    public void recordMatch(FamilyRoom room) {
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer winner = players.stream()
                .max(Comparator.comparingLong(RoomPlayer::getScore))
                .orElse(null);

        historyRepository.save(new RoomMatchHistory(
                room.getRoomCode(),
                room.getGameMode().name(),
                room.getTopicFilter(),
                winner == null ? "Cả nhà" : winner.getNickname(),
                winner == null ? 0 : winner.getScore(),
                players.size(),
                Instant.now(clock)
        ));
    }

    @Transactional(readOnly = true)
    public List<RoomMatchHistory> recentMatches() {
        return historyRepository.findTop20ByOrderByFinishedAtDesc();
    }

    @Scheduled(fixedDelay = 60 * 60 * 1000L) // Every hour
    @Transactional
    public long purgeExpiredRooms() {
        long deleted = roomRepository.deleteByExpiresAtBefore(Instant.now(clock));
        if (deleted > 0) {
            log.info("Purged {} expired family rooms", deleted);
        }
        return deleted;
    }
}
