package com.quizgame.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A family member participating in a realtime room.
 */
@Entity
@Table(name = "room_players")
public class RoomPlayer {

    public enum Role {
        HOST,
        PLAYER,
        SPECTATOR
    }

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private FamilyRoom room;

    @Column(name = "nickname", nullable = false, length = 40)
    private String nickname;

    @Column(name = "avatar_emoji", nullable = false, length = 16)
    private String avatarEmoji;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 16)
    private Role role;

    @Column(name = "score", nullable = false)
    private long score;

    @Column(name = "connected", nullable = false)
    private boolean connected = true;

    @Column(name = "session_key", nullable = false, length = 128)
    private String sessionKey;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    protected RoomPlayer() {
    }

    public RoomPlayer(
            UUID id,
            FamilyRoom room,
            String nickname,
            String avatarEmoji,
            Role role,
            String sessionKey,
            Instant now
    ) {
        this.id = id;
        this.room = room;
        this.nickname = nickname;
        this.avatarEmoji = (avatarEmoji == null || avatarEmoji.isBlank()) ? "😀" : avatarEmoji;
        this.role = role;
        this.score = 0;
        this.connected = true;
        this.sessionKey = sessionKey;
        this.joinedAt = now;
        this.lastSeenAt = now;
    }

    public UUID getId() { return id; }
    public FamilyRoom getRoom() { return room; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getAvatarEmoji() { return avatarEmoji; }
    public void setAvatarEmoji(String avatarEmoji) { this.avatarEmoji = avatarEmoji; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public long getScore() { return score; }
    public void setScore(long score) { this.score = score; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }
    public String getSessionKey() { return sessionKey; }
    public Instant getJoinedAt() { return joinedAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(Instant lastSeenAt) { this.lastSeenAt = lastSeenAt; }
}
