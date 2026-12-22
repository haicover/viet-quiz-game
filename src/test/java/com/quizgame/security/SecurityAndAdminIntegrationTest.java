package com.quizgame.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quizgame.entity.Question;
import com.quizgame.entity.UserAccount;
import com.quizgame.repository.AdminAuditLogRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.scheduling.enabled=false",
        "app.bootstrap.admin-username=admin",
        "app.bootstrap.admin-password=AdminTestPassword!123"
})
@AutoConfigureMockMvc
@Testcontainers
class SecurityAndAdminIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private AdminAuditLogRepository auditLogRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Test
    void enforcesInviteOnlyAuthOwnershipAdminRbacAuditAndRateLimit() throws Exception {
        // 1. Public health works; protected endpoints require auth
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
        mockMvc.perform(get("/api/questions/summary")).andExpect(status().isUnauthorized());

        // 2. Admin logs in
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"AdminTestPassword!123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
        assertThat(adminSession).isNotNull();

        // 3. Admin creates two players with BCrypt-hashed passwords and audit logging
        mockMvc.perform(post("/api/admin/users")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"player_a\",\"displayName\":\"Người Chơi A\",\"password\":\"PlayerAPass123!\",\"role\":\"PLAYER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("player_a"));

        mockMvc.perform(post("/api/admin/users")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"player_b\",\"displayName\":\"Người Chơi B\",\"password\":\"PlayerBPass123!\",\"role\":\"PLAYER\"}"))
                .andExpect(status().isOk());

        UserAccount playerA = userRepository.findByUsernameIgnoreCase("player_a").orElseThrow();
        assertThat(playerA.getPasswordHash()).startsWith("$2");
        assertThat(auditLogRepository.findTop50ByOrderByCreatedAtDesc())
                .anyMatch(a -> "CREATE_USER".equals(a.getAction()) && "admin".equals(a.getActorUsername()));

        // 4. Admin cannot activate an unverified question (FB_011), but can toggle a verified one with audit log
        Question unverified = questionRepository.findByCode("FB_011").orElseThrow();
        mockMvc.perform(patch("/api/admin/questions/" + unverified.getId() + "/status")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isConflict());

        Question verified = questionRepository.findByCode("FB_001").orElseThrow();
        mockMvc.perform(patch("/api/admin/questions/" + verified.getId() + "/status")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(patch("/api/admin/questions/" + verified.getId() + "/status")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        assertThat(auditLogRepository.findTop50ByOrderByCreatedAtDesc())
                .anyMatch(a -> "DISABLE_QUESTION".equals(a.getAction()) && "FB_001".equals(a.getTargetId()))
                .anyMatch(a -> "ENABLE_QUESTION".equals(a.getAction()) && "FB_001".equals(a.getTargetId()));

        // 4b. Admin CSV import validates 4 choices, sourceInfo, and supports 18-col level + hintText
        String csvContent = """
                code,type,content,primaryAnswer,alternatives,choiceA,choiceB,choiceC,choiceD,difficulty,level,sourceInfo,imagePath,imageSource,imageLicense,hintText,explanation,active
                FB_CSV_T1,FILL_BLANK,"Đất lành ____ đậu.",chim,"",,,,,"EASY",2,"Kho tàng tục ngữ ca dao Việt Nam (dân gian)",,,,"Loài vật có cánh","Giải thích mẫu",true
                MC_CSV_BAD,MULTIPLE_CHOICE,"Thiếu lựa chọn D",A,"","Một","Hai","Ba","","EASY",1,"Biên soạn nội bộ",,,,,"Thiếu lựa chọn",true
                FB_CSV_NOSRC,FILL_BLANK,"Chưa có nguồn mà bật",test,"",,,,,"EASY",1,"",,,,"","Chưa nguồn",true
                """;
        MockMultipartFile csvFile = new MockMultipartFile(
                "file",
                "questions.csv",
                "text/csv",
                csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/admin/questions/import-csv")
                        .file(csvFile)
                        .session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.importedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(2));

        assertThat(questionRepository.findByCode("FB_CSV_T1")).isPresent();
        assertThat(questionRepository.findByCode("MC_CSV_BAD")).isEmpty();
        assertThat(questionRepository.findByCode("FB_CSV_NOSRC")).isEmpty();
        assertThat(auditLogRepository.findTop50ByOrderByCreatedAtDesc())
                .anyMatch(a -> "IMPORT_QUESTIONS_CSV".equals(a.getAction()));

        // 5. Player A logs in, cannot access admin API, and owns their session exclusively
        MvcResult loginA = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"player_a\",\"password\":\"PlayerAPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession sessionA = (MockHttpSession) loginA.getRequest().getSession(false);

        mockMvc.perform(get("/api/admin/users").session(sessionA))
                .andExpect(status().isForbidden());

        MvcResult started = mockMvc.perform(post("/api/sessions")
                        .session(sessionA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"FILL_BLANK\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode sessionJson = objectMapper.readTree(started.getResponse().getContentAsString());
        String gameSessionId = sessionJson.get("gameSessionId").asText();

        // Player B logs in and cannot access Player A's session
        MvcResult loginB = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"player_b\",\"password\":\"PlayerBPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession sessionB = (MockHttpSession) loginB.getRequest().getSession(false);

        mockMvc.perform(get("/api/sessions/" + gameSessionId).session(sessionB))
                .andExpect(status().isForbidden());

        // 5b. Internal leaderboard requires auth and exposes displayName only (no username)
        mockMvc.perform(get("/api/sessions/leaderboard"))
                .andExpect(status().isUnauthorized());

        String instanceId = sessionJson.get("currentQuestion").get("questionInstanceId").asText();
        String qCode = questionRepository.findAll().stream()
                .filter(q -> q.getType().name().equals("FILL_BLANK") && q.isActive())
                .findFirst().orElseThrow().getPrimaryAnswer();
        // Submit any answer on A's session, or check leaderboard returns 200 without username
        mockMvc.perform(get("/api/sessions/leaderboard").session(sessionB))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString()).doesNotContain("player_a"));

        // 6. Rate limiting on repeated login attempts
        for (int i = 0; i < 10; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"rate_target\",\"password\":\"WrongPass123!\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rate_target\",\"password\":\"WrongPass123!\"}"))
                .andExpect(status().isTooManyRequests());
    }
}
