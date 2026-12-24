package com.quizgame.dto;

import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RoomDtos {

    private RoomDtos() {
    }

    public record CreateRoomRequest(
            @NotNull(message = "Vui lòng chọn trò chơi")
            GameshowMode gameMode,
            FamilyRoom.Variant variant,
            @Size(max = 64)
            String topicFilter,
            Integer tableNumber
    ) {
        public CreateRoomRequest(GameshowMode gameMode, FamilyRoom.Variant variant, String topicFilter) {
            this(gameMode, variant, topicFilter, 1);
        }
    }

    public record JoinRoomRequest(
            @Size(max = 32)
            String nickname,
            @Size(max = 16)
            String avatarEmoji
    ) {
    }

    public record UpdateRoomRequest(
            GameshowMode gameMode,
            FamilyRoom.Variant variant,
            @Size(max = 64)
            String topicFilter,
            Integer tableNumber
    ) {
    }

    public record RoomPlayerView(
            UUID id,
            String nickname,
            String avatarEmoji,
            String role,
            long score,
            boolean connected
    ) {
    }

    public record RoomStateResponse(
            UUID id,
            String roomCode,
            String gameMode,
            String gameTitle,
            String gameIcon,
            String variant,
            String topicFilter,
            int tableNumber,
            String status,
            UUID hostPlayerId,
            UUID selfPlayerId,
            List<RoomPlayerView> players,
            Instant updatedAt
    ) {
    }
}
