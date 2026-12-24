package com.quizgame.service;

import com.quizgame.dto.RoomDtos;
import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.entity.RoomPlayer;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.RoomPlayerRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Manages realtime multiplayer family rooms (create, join, configure, start, leave, broadcast).
 */
@Service
public class RoomService {

    private static final String ROOM_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int ROOM_CODE_LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final FamilyRoomRepository roomRepository;
    private final RoomPlayerRepository playerRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final Clock clock;

    public RoomService(
            FamilyRoomRepository roomRepository,
            RoomPlayerRepository playerRepository,
            SimpMessagingTemplate messagingTemplate,
            Clock clock
    ) {
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.messagingTemplate = messagingTemplate;
        this.clock = clock;
    }

    @Transactional
    public RoomDtos.RoomStateResponse createRoom(
            RoomDtos.CreateRoomRequest req,
            String sessionKey,
            String nickname,
            String avatarEmoji
    ) {
        Instant now = Instant.now(clock);
        String code = generateUniqueCode();
        FamilyRoom room = new FamilyRoom(
                UUID.randomUUID(),
                code,
                req.gameMode(),
                req.variant() == null ? FamilyRoom.Variant.QUICK : req.variant(),
                req.topicFilter(),
                now
        );
        room.setTableNumber(req.tableNumber() == null ? 1 : Math.max(1, req.tableNumber()));
        UUID hostId = UUID.randomUUID();
        room.setHostPlayerId(hostId);
        roomRepository.save(room);

        RoomPlayer host = new RoomPlayer(
                hostId,
                room,
                sanitizeNickname(nickname),
                avatarEmoji,
                RoomPlayer.Role.HOST,
                sessionKey,
                now
        );
        playerRepository.save(host);

        RoomDtos.RoomStateResponse response = toResponse(room, List.of(host), host.getId());
        broadcast(room.getRoomCode(), toResponse(room, List.of(host), null));
        return response;
    }

    @Transactional
    public RoomDtos.RoomStateResponse joinRoom(
            String rawCode,
            String sessionKey,
            String nickname,
            String avatarEmoji
    ) {
        FamilyRoom room = findByCode(rawCode);
        Instant now = Instant.now(clock);

        RoomPlayer player = playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .map(existing -> {
                    existing.setConnected(true);
                    existing.setLastSeenAt(now);
                    if (nickname != null && !nickname.isBlank()) {
                        existing.setNickname(sanitizeNickname(nickname));
                    }
                    if (avatarEmoji != null && !avatarEmoji.isBlank()) {
                        existing.setAvatarEmoji(avatarEmoji.trim());
                    }
                    return playerRepository.save(existing);
                })
                .orElseGet(() -> playerRepository.save(new RoomPlayer(
                        UUID.randomUUID(),
                        room,
                        sanitizeNickname(nickname),
                        avatarEmoji,
                        RoomPlayer.Role.PLAYER,
                        sessionKey,
                        now
                )));

        room.setUpdatedAt(now);
        roomRepository.save(room);

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        broadcast(room.getRoomCode(), toResponse(room, players, null));
        return toResponse(room, players, player.getId());
    }

    @Transactional(readOnly = true)
    public RoomDtos.RoomStateResponse getRoom(String rawCode, String sessionKey) {
        FamilyRoom room = findByCode(rawCode);
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        UUID selfId = players.stream()
                .filter(p -> p.getSessionKey().equals(sessionKey))
                .map(RoomPlayer::getId)
                .findFirst()
                .orElse(null);
        return toResponse(room, players, selfId);
    }

    @Transactional
    public RoomDtos.RoomStateResponse updateSettings(
            String rawCode,
            RoomDtos.UpdateRoomRequest req,
            String sessionKey
    ) {
        FamilyRoom room = findByCode(rawCode);
        requireHost(room, sessionKey);
        if (room.getStatus() != FamilyRoom.Status.LOBBY) {
            throw new GameRuleException("Chỉ đổi cài đặt khi phòng đang ở trạng thái chờ");
        }
        if (req.gameMode() != null) {
            room.setGameMode(req.gameMode());
        }
        if (req.variant() != null) {
            room.setVariant(req.variant());
        }
        if (req.topicFilter() != null && !req.topicFilter().isBlank()) {
            room.setTopicFilter(req.topicFilter().trim());
        }
        if (req.tableNumber() != null) {
            room.setTableNumber(Math.max(1, req.tableNumber()));
        }
        room.setUpdatedAt(Instant.now(clock));
        roomRepository.save(room);

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomDtos.RoomStateResponse publicView = toResponse(room, players, null);
        broadcast(room.getRoomCode(), publicView);
        return toResponse(room, players, room.getHostPlayerId());
    }

    @Transactional
    public RoomDtos.RoomStateResponse startRoom(String rawCode, String sessionKey) {
        FamilyRoom room = findByCode(rawCode);
        requireHost(room, sessionKey);
        room.setStatus(FamilyRoom.Status.IN_PROGRESS);
        room.setUpdatedAt(Instant.now(clock));
        roomRepository.save(room);

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        broadcast(room.getRoomCode(), toResponse(room, players, null));
        return toResponse(room, players, room.getHostPlayerId());
    }

    @Transactional
    public RoomDtos.RoomStateResponse returnToLobby(String rawCode, GameshowMode nextGameMode, String sessionKey) {
        FamilyRoom room = findByCode(rawCode);
        requireHost(room, sessionKey);
        if (nextGameMode != null) {
            room.setGameMode(nextGameMode);
        }
        room.setStatus(FamilyRoom.Status.LOBBY);
        room.setStateJson(null);
        room.setUpdatedAt(Instant.now(clock));
        roomRepository.save(room);

        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        for (RoomPlayer p : players) {
            p.setScore(0);
            playerRepository.save(p);
        }
        RoomDtos.RoomStateResponse publicView = toResponse(room, players, null);
        broadcast(room.getRoomCode(), publicView);
        return toResponse(room, players, room.getHostPlayerId());
    }

    @Transactional
    public RoomDtos.RoomStateResponse kickPlayer(String rawCode, UUID targetPlayerId, String sessionKey) {
        FamilyRoom room = findByCode(rawCode);
        requireHost(room, sessionKey);
        if (targetPlayerId.equals(room.getHostPlayerId())) {
            throw new GameRuleException("Không thể mời chính chủ phòng ra khỏi phòng");
        }
        RoomPlayer target = playerRepository.findById(targetPlayerId)
                .filter(p -> p.getRoom().getId().equals(room.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên này trong phòng"));
        playerRepository.delete(target);

        List<RoomPlayer> remaining = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        broadcast(room.getRoomCode(), toResponse(room, remaining, null));
        return toResponse(room, remaining, room.getHostPlayerId());
    }

    @Transactional
    public void leaveRoom(String rawCode, String sessionKey) {
        FamilyRoom room = findByCode(rawCode);
        List<RoomPlayer> players = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        RoomPlayer leaving = players.stream()
                .filter(p -> p.getSessionKey().equals(sessionKey))
                .findFirst()
                .orElse(null);

        if (leaving != null) {
            leaving.setConnected(false);
            leaving.setLastSeenAt(Instant.now(clock));
            playerRepository.save(leaving);

            // Auto-transfer host role if the host leaves while others remain connected
            if (leaving.getId().equals(room.getHostPlayerId())) {
                players.stream()
                        .filter(p -> !p.getId().equals(leaving.getId()) && p.isConnected())
                        .findFirst()
                        .ifPresent(newHost -> {
                            leaving.setRole(RoomPlayer.Role.PLAYER);
                            playerRepository.save(leaving);
                            newHost.setRole(RoomPlayer.Role.HOST);
                            playerRepository.save(newHost);
                            room.setHostPlayerId(newHost.getId());
                            room.setUpdatedAt(Instant.now(clock));
                            roomRepository.save(room);
                        });
            }
        }
        List<RoomPlayer> refreshed = playerRepository.findByRoomIdOrderByJoinedAtAsc(room.getId());
        broadcast(room.getRoomCode(), toResponse(room, refreshed, null));
    }

    private FamilyRoom findByCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ResourceNotFoundException("Không tìm thấy phòng chơi");
        }
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
        return roomRepository.findByRoomCodeIgnoreCase(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phòng mã: " + normalized));
    }

    private void requireHost(FamilyRoom room, String sessionKey) {
        RoomPlayer caller = playerRepository.findByRoomIdAndSessionKey(room.getId(), sessionKey)
                .orElseThrow(() -> new ForbiddenOperationException("Bạn chưa tham gia phòng này"));
        if (!caller.getId().equals(room.getHostPlayerId())) {
            throw new ForbiddenOperationException("Chỉ chủ phòng (MC) mới có quyền thực hiện thao tác này");
        }
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(ROOM_CODE_LENGTH);
            for (int i = 0; i < ROOM_CODE_LENGTH; i++) {
                sb.append(ROOM_CODE_ALPHABET.charAt(RANDOM.nextInt(ROOM_CODE_ALPHABET.length())));
            }
            String candidate = sb.toString();
            if (!roomRepository.existsByRoomCodeIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Không thể tạo mã phòng mới, vui lòng thử lại");
    }

    private String sanitizeNickname(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Thành viên";
        }
        String trimmed = raw.trim();
        return trimmed.length() > 32 ? trimmed.substring(0, 32) : trimmed;
    }

    private void broadcast(String roomCode, RoomDtos.RoomStateResponse payload) {
        messagingTemplate.convertAndSend("/topic/room/" + roomCode, payload);
    }

    private RoomDtos.RoomStateResponse toResponse(FamilyRoom room, List<RoomPlayer> players, UUID selfPlayerId) {
        GameshowMode mode = room.getGameMode();
        List<RoomDtos.RoomPlayerView> playerViews = players.stream()
                .map(p -> new RoomDtos.RoomPlayerView(
                        p.getId(),
                        p.getNickname(),
                        p.getAvatarEmoji(),
                        p.getRole().name(),
                        p.getScore(),
                        p.isConnected()
                ))
                .toList();

        return new RoomDtos.RoomStateResponse(
                room.getId(),
                room.getRoomCode(),
                mode.name(),
                mode.getTitle(),
                mode.getIcon(),
                room.getVariant().name(),
                room.getTopicFilter(),
                room.getTableNumber(),
                room.getStatus().name(),
                room.getHostPlayerId(),
                selfPlayerId,
                playerViews,
                room.getUpdatedAt()
        );
    }
}
