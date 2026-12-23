package com.quizgame.service;

import com.quizgame.dto.FamilyEnterRequest;
import com.quizgame.entity.FamilyRoom;
import com.quizgame.entity.GameshowMode;
import com.quizgame.repository.FamilyRoomRepository;
import com.quizgame.repository.RoomMatchHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.scheduling.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
class FamilyGameshowIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RoomService roomService;

    @Autowired
    private MillionaireGameService millionaireGameService;

    @Autowired
    private ChiecNonGameService chiecNonGameService;

    @Autowired
    private FamilyHistoryService familyHistoryService;

    @Autowired
    private FamilyRoomRepository familyRoomRepository;

    @Autowired
    private RoomMatchHistoryRepository historyRepository;

    @Test
    void familyPinGateRoomHostTransferAndGameshowsWorkEndToEnd() throws Exception {
        // Privacy header present
        mockMvc.perform(get("/api/family/status"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Robots-Tag", "noindex, nofollow, noarchive, nosnippet"));

        // Wrong PIN rejected
        mockMvc.perform(post("/api/family/enter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"0000\",\"nickname\":\"Test\"}"))
                .andExpect(status().isForbidden());

        // Correct default dev PIN accepted
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post("/api/family/enter")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pin\":\"2026\",\"nickname\":\"Ba\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true));

        // History endpoint accessible to family session
        mockMvc.perform(get("/api/family/history").session(session))
                .andExpect(status().isOk());

        // Create room & test host auto-transfer when host leaves
        var room = roomService.createRoom(
                new com.quizgame.dto.RoomDtos.CreateRoomRequest(GameshowMode.MILLIONAIRE, FamilyRoom.Variant.QUICK, "THE_THAO_VN"),
                "sess-host", "Ba", "😎"
        );
        var joined = roomService.joinRoom(room.roomCode(), "sess-guest", "Mẹ", "🥰");
        assertThat(joined.players()).hasSize(2);

        roomService.leaveRoom(room.roomCode(), "sess-host");
        var afterLeave = roomService.getRoom(room.roomCode(), "sess-guest");
        assertThat(afterLeave.hostPlayerId()).isEqualTo(joined.selfPlayerId());

        // Start Millionaire with topic filter (now owned by Mẹ)
        var mil = millionaireGameService.startGame(room.roomCode(), "sess-guest");
        assertThat(mil.totalQuestions()).isEqualTo(10);
        assertThat(mil.choices()).hasSize(4);

        // Start Chiếc nón & skip turn
        var cnRoom = roomService.createRoom(
                new com.quizgame.dto.RoomDtos.CreateRoomRequest(GameshowMode.CHIEC_NON_KY_DIEU, FamilyRoom.Variant.QUICK, "ALL"),
                "cn-host", "Bo", "🐯"
        );
        roomService.joinRoom(cnRoom.roomCode(), "cn-guest", "Bin", "🐰");
        var cnStart = chiecNonGameService.startGame(cnRoom.roomCode(), "cn-host");
        assertThat(cnStart.isMyTurn()).isTrue();
        var cnSkipped = chiecNonGameService.skipTurn(cnRoom.roomCode(), "cn-host");
        assertThat(cnSkipped.activePlayerNickname()).isEqualTo("Bin");

        // Verify match history recording & expired room purge
        FamilyRoom entity = familyRoomRepository.findByRoomCodeIgnoreCase(cnRoom.roomCode()).orElseThrow();
        familyHistoryService.recordMatch(entity);
        assertThat(historyRepository.findTop20ByOrderByFinishedAtDesc()).isNotEmpty();

        FamilyRoom expired = new FamilyRoom(UUID.randomUUID(), "EXP999", GameshowMode.IMAGE_GUESS, FamilyRoom.Variant.QUICK, "ALL", Instant.now().minusSeconds(48 * 3600));
        familyRoomRepository.save(expired);
        long purged = familyHistoryService.purgeExpiredRooms();
        assertThat(purged).isGreaterThanOrEqualTo(1);
    }
}
