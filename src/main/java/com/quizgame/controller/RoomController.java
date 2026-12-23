package com.quizgame.controller;

import com.quizgame.dto.RoomDtos;
import com.quizgame.entity.GameshowMode;
import com.quizgame.service.FamilyAccessService;
import com.quizgame.service.RoomService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST endpoints for creating, joining, configuring, and syncing realtime family rooms.
 * State updates are broadcast live to /topic/room/{code} via STOMP.
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final FamilyAccessService familyAccessService;

    public RoomController(RoomService roomService, FamilyAccessService familyAccessService) {
        this.roomService = roomService;
        this.familyAccessService = familyAccessService;
    }

    @PostMapping
    public RoomDtos.RoomStateResponse create(
            @Valid @RequestBody RoomDtos.CreateRoomRequest request,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        String nickname = familyAccessService.getNickname(httpRequest, "Chủ phòng");
        String avatar = familyAccessService.getAvatar(httpRequest, "👑");
        return roomService.createRoom(request, sessionKey, nickname, avatar);
    }

    @PostMapping("/{code}/join")
    public RoomDtos.RoomStateResponse join(
            @PathVariable String code,
            @RequestBody(required = false) RoomDtos.JoinRoomRequest request,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        String nickname = familyAccessService.getNickname(httpRequest, request == null ? null : request.nickname());
        String avatar = familyAccessService.getAvatar(httpRequest, request == null ? null : request.avatarEmoji());
        return roomService.joinRoom(code, sessionKey, nickname, avatar);
    }

    @GetMapping("/{code}")
    public RoomDtos.RoomStateResponse get(
            @PathVariable String code,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        return roomService.getRoom(code, sessionKey);
    }

    @PatchMapping("/{code}")
    public RoomDtos.RoomStateResponse update(
            @PathVariable String code,
            @RequestBody RoomDtos.UpdateRoomRequest request,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        return roomService.updateSettings(code, request, sessionKey);
    }

    @PostMapping("/{code}/start")
    public RoomDtos.RoomStateResponse start(
            @PathVariable String code,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        return roomService.startRoom(code, sessionKey);
    }

    @PostMapping("/{code}/return-lobby")
    public RoomDtos.RoomStateResponse returnToLobby(
            @PathVariable String code,
            @RequestParam(required = false) GameshowMode gameMode,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        return roomService.returnToLobby(code, gameMode, sessionKey);
    }

    @DeleteMapping("/{code}/players/{playerId}")
    public RoomDtos.RoomStateResponse kickPlayer(
            @PathVariable String code,
            @PathVariable UUID playerId,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        return roomService.kickPlayer(code, playerId, sessionKey);
    }

    @PostMapping("/{code}/leave")
    public void leave(
            @PathVariable String code,
            HttpServletRequest httpRequest
    ) {
        String sessionKey = familyAccessService.getOrCreateSessionKey(httpRequest);
        roomService.leaveRoom(code, sessionKey);
    }
}
