package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/**
 * Realtime multiplayer family gameshow room.
 */
@Entity
@Table(name = "family_rooms")
public class FamilyRoom {

    public enum Status {
        LOBBY,
        IN_PROGRESS,
        PAUSED,
        FINISHED
    }

    public enum Variant {
        QUICK,
        CLASSIC
    }

    @Id
    private UUID id;

    @Column(name = "room_code", nullable = false, unique = true, length = 8)
    private String roomCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_mode", nullable = false, length = 32)
    private GameshowMode gameMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "variant", nullable = false, length = 24)
    private Variant variant = Variant.QUICK;

    @Column(name = "topic_filter", nullable = false, length = 64)
    private String topicFilter = "ALL";

    @Column(name = "table_number", nullable = false)
    private int tableNumber = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 24)
    private Status status = Status.LOBBY;

    @Column(name = "host_player_id")
    private UUID hostPlayerId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "state_json", columnDefinition = "jsonb")
    private String stateJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected FamilyRoom() {
    }

    public FamilyRoom(
            UUID id,
            String roomCode,
            GameshowMode gameMode,
            Variant variant,
            String topicFilter,
            Instant now
    ) {
        this.id = id;
        this.roomCode = roomCode;
        this.gameMode = gameMode;
        this.variant = variant == null ? Variant.QUICK : variant;
        this.topicFilter = (topicFilter == null || topicFilter.isBlank()) ? "ALL" : topicFilter;
        this.status = Status.LOBBY;
        this.createdAt = now;
        this.updatedAt = now;
        this.expiresAt = now.plusSeconds(24 * 60 * 60);
    }

    public UUID getId() { return id; }
    public String getRoomCode() { return roomCode; }
    public GameshowMode getGameMode() { return gameMode; }
    public void setGameMode(GameshowMode gameMode) { this.gameMode = gameMode; }
    public Variant getVariant() { return variant; }
    public void setVariant(Variant variant) { this.variant = variant; }
    public String getTopicFilter() { return topicFilter; }
    public void setTopicFilter(String topicFilter) { this.topicFilter = topicFilter; }
    public int getTableNumber() { return tableNumber; }
    public void setTableNumber(int tableNumber) { this.tableNumber = Math.max(1, tableNumber); }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public UUID getHostPlayerId() { return hostPlayerId; }
    public void setHostPlayerId(UUID hostPlayerId) { this.hostPlayerId = hostPlayerId; }
    public String getStateJson() { return stateJson; }
    public void setStateJson(String stateJson) { this.stateJson = stateJson; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getExpiresAt() { return expiresAt; }
}
