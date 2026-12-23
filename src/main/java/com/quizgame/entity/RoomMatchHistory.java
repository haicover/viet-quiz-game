package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Completed match record displayed on the family Hall of Fame (Bảng Vàng).
 */
@Entity
@Table(name = "room_match_history")
public class RoomMatchHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_code", nullable = false, length = 8)
    private String roomCode;

    @Column(name = "game_mode", nullable = false, length = 32)
    private String gameMode;

    @Column(name = "topic_filter", nullable = false, length = 64)
    private String topicFilter;

    @Column(name = "winner_nickname", length = 40)
    private String winnerNickname;

    @Column(name = "winner_score", nullable = false)
    private long winnerScore;

    @Column(name = "players_count", nullable = false)
    private int playersCount;

    @Column(name = "finished_at", nullable = false)
    private Instant finishedAt;

    protected RoomMatchHistory() {
    }

    public RoomMatchHistory(
            String roomCode,
            String gameMode,
            String topicFilter,
            String winnerNickname,
            long winnerScore,
            int playersCount,
            Instant finishedAt
    ) {
        this.roomCode = roomCode;
        this.gameMode = gameMode;
        this.topicFilter = topicFilter;
        this.winnerNickname = winnerNickname;
        this.winnerScore = winnerScore;
        this.playersCount = playersCount;
        this.finishedAt = finishedAt;
    }

    public Long getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public String getGameMode() { return gameMode; }
    public String getTopicFilter() { return topicFilter; }
    public String getWinnerNickname() { return winnerNickname; }
    public long getWinnerScore() { return winnerScore; }
    public int getPlayersCount() { return playersCount; }
    public Instant getFinishedAt() { return finishedAt; }
}
