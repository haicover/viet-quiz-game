package com.quizgame.service;

import com.quizgame.dto.SessionStateResponse;
import com.quizgame.entity.Difficulty;
import com.quizgame.entity.DifficultyMode;
import com.quizgame.entity.LifelineType;
import com.quizgame.entity.QuestionInstanceStatus;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.UserAccount;
import com.quizgame.entity.UserRole;
import com.quizgame.exception.GameRuleException;
import com.quizgame.repository.QuestionInstanceRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "app.scheduling.enabled=false")
@Testcontainers
class GameSessionIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private GameSessionService gameSessionService;

    @Autowired
    private QuestionInstanceRepository instanceRepository;

    @Autowired
    private QuestionRepository questionRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String TEST_USER = "gameplay_tester";

    @BeforeEach
    void ensureTestUser() {
        if (!userRepository.existsByUsernameIgnoreCase(TEST_USER)) {
            userRepository.save(new UserAccount(
                    TEST_USER,
                    "Gameplay Tester",
                    passwordEncoder.encode("SecretPass123!"),
                    UserRole.PLAYER,
                    Instant.now()
            ));
        }
    }

    @Test
    void concurrentSubmissionsGradeOnceAndReturnIdempotentResult() throws Exception {
        SessionStateResponse started = gameSessionService.startSession(QuestionType.MULTIPLE_CHOICE, TEST_USER);
        UUID sessionId = started.gameSessionId();
        UUID instanceId = started.currentQuestion().questionInstanceId();

        assertThat(started.currentQuestion().correctAnswer()).isNull();
        assertThat(started.currentQuestion().explanation()).isNull();
        assertThat(started.currentQuestion().choices()).hasSize(4);

        int threads = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Callable<SessionStateResponse>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                startGate.await();
                return gameSessionService.submitAnswer(sessionId, instanceId, "A", TEST_USER);
            });
        }

        List<Future<SessionStateResponse>> futures = new ArrayList<>();
        for (Callable<SessionStateResponse> task : tasks) {
            futures.add(pool.submit(task));
        }

        ready.await();
        startGate.countDown();

        List<SessionStateResponse> responses = new ArrayList<>();
        for (Future<SessionStateResponse> f : futures) {
            responses.add(f.get());
        }
        pool.shutdown();

        SessionStateResponse finalState = gameSessionService.getSessionState(sessionId, TEST_USER);
        assertThat(finalState.answeredCount()).isEqualTo(1);
        assertThat(finalState.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.ANSWERED);
        assertThat(finalState.currentQuestion().correctAnswer()).isNotBlank();

        long expectedScore = finalState.totalScore();
        for (SessionStateResponse r : responses) {
            assertThat(r.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.ANSWERED);
            assertThat(r.totalScore()).isEqualTo(expectedScore);
        }
    }

    @Test
    void imageGuessWaitsForConfirmationAndAllowsAtMostTwoReplacements() {
        SessionStateResponse state = gameSessionService.startSession(QuestionType.IMAGE_GUESS, TEST_USER);
        UUID sessionId = state.gameSessionId();

        assertThat(state.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.WAITING);
        assertThat(state.currentQuestion().startedAt()).isNull();
        assertThat(state.currentQuestion().deadline()).isNull();

        UUID firstId = state.currentQuestion().questionInstanceId();
        state = gameSessionService.reportImageFailed(sessionId, firstId, TEST_USER);
        assertThat(state.imageReplacementsUsed()).isEqualTo(1);
        assertThat(state.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.WAITING);
        assertThat(state.currentQuestion().questionInstanceId()).isNotEqualTo(firstId);
        assertThat(instanceRepository.findById(firstId).orElseThrow().getStatus())
                .isEqualTo(QuestionInstanceStatus.CANCELLED);

        UUID secondId = state.currentQuestion().questionInstanceId();
        state = gameSessionService.reportImageFailed(sessionId, secondId, TEST_USER);
        assertThat(state.imageReplacementsUsed()).isEqualTo(2);
        assertThat(state.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.WAITING);

        UUID thirdId = state.currentQuestion().questionInstanceId();
        state = gameSessionService.reportImageFailed(sessionId, thirdId, TEST_USER);
        assertThat(state.imageReplacementsUsed()).isEqualTo(2);
        assertThat(state.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.EXPIRED);
        assertThat(state.currentQuestion().scoreAwarded()).isZero();
        assertThat(state.answeredCount()).isEqualTo(1);

        SessionStateResponse next = gameSessionService.nextQuestion(sessionId, TEST_USER);
        assertThat(next.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.WAITING);
        SessionStateResponse ready = gameSessionService.confirmImageReady(
                sessionId,
                next.currentQuestion().questionInstanceId(),
                TEST_USER
        );
        assertThat(ready.currentQuestion().status()).isEqualTo(QuestionInstanceStatus.ACTIVE);
        assertThat(ready.currentQuestion().deadline()).isNotNull();
    }

    @Test
    void preventsSkippingActiveQuestionAndDoesNotLeakWordArrangementAnswer() {
        SessionStateResponse state = gameSessionService.startSession(QuestionType.WORD_ARRANGEMENT, TEST_USER);
        assertThat(state.currentQuestion().scrambledText()).isNotBlank();
        assertThat(state.currentQuestion().correctAnswer()).isNull();

        assertThatThrownBy(() -> gameSessionService.nextQuestion(state.gameSessionId(), TEST_USER))
                .isInstanceOf(GameRuleException.class);
    }

    @Test
    void towerModeProgressesFromEasyToMediumToHard() {
        SessionStateResponse state = gameSessionService.startSession(
                QuestionType.WORD_ARRANGEMENT,
                DifficultyMode.TOWER,
                TEST_USER
        );
        assertThat(state.difficultyMode()).isEqualTo(DifficultyMode.TOWER);
        assertThat(state.currentQuestion().difficulty()).isEqualTo(Difficulty.EASY);

        for (int seq = 1; seq <= 10; seq++) {
            Difficulty expected = seq <= 3 ? Difficulty.EASY : (seq <= 7 ? Difficulty.MEDIUM : Difficulty.HARD);
            assertThat(state.currentQuestion().sequenceNo()).isEqualTo(seq);
            assertThat(state.currentQuestion().difficulty()).isEqualTo(expected);

            state = gameSessionService.submitAnswer(
                    state.gameSessionId(),
                    state.currentQuestion().questionInstanceId(),
                    "wrong",
                    TEST_USER
            );
            if (seq < 10) {
                state = gameSessionService.nextQuestion(state.gameSessionId(), TEST_USER);
            }
        }
    }

    @Test
    void lifelinesEnforceLimitsAndSupportHintFiftyFiftyExtraTimeAndSkip() {
        // 1. WORD_ARRANGEMENT: HINT masks compound word, second lifeline on same question fails
        SessionStateResponse wa = gameSessionService.startSession(QuestionType.WORD_ARRANGEMENT, TEST_USER);
        UUID waSession = wa.gameSessionId();
        UUID waQ1 = wa.currentQuestion().questionInstanceId();
        assertThat(wa.currentQuestion().answerMask()).matches("^[\\s_]+$");

        wa = gameSessionService.useLifeline(waSession, waQ1, LifelineType.HINT, TEST_USER);
        assertThat(wa.lifelinesUsed()).isEqualTo(1);
        assertThat(wa.currentQuestion().hintDisplay()).contains("_");

        assertThatThrownBy(() -> gameSessionService.useLifeline(waSession, waQ1, LifelineType.EXTRA_TIME, TEST_USER))
                .isInstanceOf(GameRuleException.class);

        // Submit Q1, move to Q2, use SKIP_QUESTION (2nd lifeline), then Q3 cannot use 3rd lifeline
        wa = gameSessionService.submitAnswer(waSession, waQ1, "wrong", TEST_USER);
        wa = gameSessionService.nextQuestion(waSession, TEST_USER);
        UUID waQ2 = wa.currentQuestion().questionInstanceId();
        wa = gameSessionService.useLifeline(waSession, waQ2, LifelineType.SKIP_QUESTION, TEST_USER);
        assertThat(wa.lifelinesUsed()).isEqualTo(2);
        assertThat(wa.skipUsed()).isTrue();
        assertThat(wa.currentQuestion().questionInstanceId()).isNotEqualTo(waQ2);
        assertThat(instanceRepository.findById(waQ2).orElseThrow().getStatus())
                .isEqualTo(QuestionInstanceStatus.CANCELLED);

        UUID waQ2Replacement = wa.currentQuestion().questionInstanceId();
        assertThatThrownBy(() -> gameSessionService.useLifeline(waSession, waQ2Replacement, LifelineType.EXTRA_TIME, TEST_USER))
                .isInstanceOf(GameRuleException.class);

        // 2. FILL_BLANK: always-visible underscore mask + edge-revealed hint
        SessionStateResponse fb = gameSessionService.startSession(QuestionType.FILL_BLANK, TEST_USER);
        assertThat(fb.currentQuestion().answerMask()).matches("^[\\s_]+$");
        fb = gameSessionService.useLifeline(
                fb.gameSessionId(),
                fb.currentQuestion().questionInstanceId(),
                LifelineType.HINT,
                TEST_USER
        );
        assertThat(fb.currentQuestion().hintDisplay()).contains("_");

        // 3. MULTIPLE_CHOICE: answerMask is null; 50:50 eliminates 2 wrong choices; AUDIENCE_POLL sums to 100%
        SessionStateResponse mc = gameSessionService.startSession(QuestionType.MULTIPLE_CHOICE, TEST_USER);
        assertThat(mc.currentQuestion().answerMask()).isNull();
        UUID mcSession = mc.gameSessionId();
        UUID mcQ1 = mc.currentQuestion().questionInstanceId();
        mc = gameSessionService.useLifeline(mcSession, mcQ1, LifelineType.FIFTY_FIFTY, TEST_USER);
        assertThat(mc.currentQuestion().eliminatedChoices()).hasSize(2);

        mc = gameSessionService.submitAnswer(mcSession, mcQ1, "A", TEST_USER);
        mc = gameSessionService.nextQuestion(mcSession, TEST_USER);
        mc = gameSessionService.useLifeline(
                mcSession,
                mc.currentQuestion().questionInstanceId(),
                LifelineType.AUDIENCE_POLL,
                TEST_USER
        );
        assertThat(mc.currentQuestion().audiencePoll().values().stream().mapToInt(Integer::intValue).sum())
                .isEqualTo(100);
    }

    @Test
    void targetLevelSelectsMatchingLevelAndMixedModeSelects3Easy3Medium3Hard1Special() {
        SessionStateResponse levelState = gameSessionService.startSession(
                QuestionType.FILL_BLANK,
                DifficultyMode.EASY,
                5,
                TEST_USER
        );
        assertThat(levelState.targetLevel()).isEqualTo(5);
        assertThat(levelState.currentQuestion().difficulty()).isEqualTo(Difficulty.EASY);
        assertThat(levelState.currentQuestion().level()).isEqualTo(5);

        SessionStateResponse mixed = gameSessionService.startSession(
                QuestionType.WORD_ARRANGEMENT,
                DifficultyMode.ALL,
                null,
                TEST_USER
        );
        for (int seq = 1; seq <= 10; seq++) {
            Difficulty expected = seq <= 3 ? Difficulty.EASY
                    : (seq <= 6 ? Difficulty.MEDIUM : (seq <= 9 ? Difficulty.HARD : Difficulty.SPECIAL));
            assertThat(mixed.currentQuestion().sequenceNo()).isEqualTo(seq);
            assertThat(mixed.currentQuestion().difficulty()).isEqualTo(expected);

            mixed = gameSessionService.submitAnswer(
                    mixed.gameSessionId(),
                    mixed.currentQuestion().questionInstanceId(),
                    "wrong",
                    TEST_USER
            );
            if (seq < 10) {
                mixed = gameSessionService.nextQuestion(mixed.gameSessionId(), TEST_USER);
            }
        }
    }

    @Test
    void streakIncrementsOnConsecutiveCorrectAnswersAndResetsOnWrong() {
        SessionStateResponse state = gameSessionService.startSession(QuestionType.FILL_BLANK, TEST_USER);
        UUID sessionId = state.gameSessionId();

        for (int i = 1; i <= 3; i++) {
            UUID qId = state.currentQuestion().questionInstanceId();
            var qi = instanceRepository.findById(qId).orElseThrow();
            String answer = questionRepository.findById(qi.getQuestion().getId()).orElseThrow().getPrimaryAnswer();
            state = gameSessionService.submitAnswer(sessionId, qId, answer, TEST_USER);
            assertThat(state.currentStreak()).isEqualTo(i);
            assertThat(state.maxStreak()).isEqualTo(i);
            if (i == 3) {
                assertThat(state.currentQuestion().streakBonus()).isEqualTo(30L);
            }
            state = gameSessionService.nextQuestion(sessionId, TEST_USER);
        }

        state = gameSessionService.submitAnswer(
                sessionId,
                state.currentQuestion().questionInstanceId(),
                "completely_wrong_answer",
                TEST_USER
        );
        assertThat(state.currentStreak()).isZero();
        assertThat(state.maxStreak()).isEqualTo(3);
    }
}
