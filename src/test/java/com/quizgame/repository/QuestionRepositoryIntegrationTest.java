package com.quizgame.repository;

import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionChoice;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.VerificationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.scheduling.enabled=false")
@AutoConfigureMockMvc
@Testcontainers
class QuestionRepositoryIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private QuestionChoiceRepository choiceRepository;

    @Autowired
    private QuestionAlternativeRepository alternativeRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "tester", roles = "PLAYER")
    void seededQuestionsSatisfyAllModeCountsAndDataRules() throws Exception {
        assertThat(questionRepository.countByTypeAndActiveTrue(QuestionType.FILL_BLANK)).isEqualTo(2000);
        assertThat(questionRepository.countByTypeAndActiveTrue(QuestionType.WORD_ARRANGEMENT)).isEqualTo(1400);
        assertThat(questionRepository.countByTypeAndActiveTrue(QuestionType.IMAGE_GUESS)).isEqualTo(600);
        assertThat(questionRepository.countByTypeAndActiveTrue(QuestionType.MULTIPLE_CHOICE)).isEqualTo(10018);

        List<Question> mcQuestions = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.MULTIPLE_CHOICE);
        for (Question mc : mcQuestions) {
            List<QuestionChoice> choices = choiceRepository.findByQuestionIdOrderByChoiceLabelAsc(mc.getId());
            assertThat(choices).hasSize(4);
            assertThat(choices).extracting(QuestionChoice::getChoiceLabel).containsExactly("A", "B", "C", "D");
        }

        List<Question> imageQuestions = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(QuestionType.IMAGE_GUESS);
        for (Question img : imageQuestions) {
            assertThat(img.getImagePath()).startsWith("/images/guess/");
            assertThat(img.getImageSource()).isNotBlank();
            assertThat(img.getImageLicense()).isNotBlank();
            assertThat(new ClassPathResource("static" + img.getImagePath()).exists()).isTrue();
        }

        Question unverified = questionRepository.findByCode("FB_011").orElseThrow();
        assertThat(unverified.getVerificationStatus()).isEqualTo(VerificationStatus.NEEDS_VERIFICATION);
        assertThat(unverified.isActive()).isFalse();

        Question fb004 = questionRepository.findByCode("FB_004").orElseThrow();
        assertThat(alternativeRepository.findByQuestionId(fb004.getId())).isNotEmpty();

        mockMvc.perform(get("/api/questions/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questionsPerSession").value(10))
                .andExpect(jsonPath("$.activeCountsByType.FILL_BLANK").value(2000))
                .andExpect(jsonPath("$.activeCountsByType.WORD_ARRANGEMENT").value(1400))
                .andExpect(jsonPath("$.activeCountsByType.IMAGE_GUESS").value(600))
                .andExpect(jsonPath("$.activeCountsByType.MULTIPLE_CHOICE").value(10018));
    }
}
