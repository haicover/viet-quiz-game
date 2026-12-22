package com.quizgame.service;

import com.quizgame.dto.LeaderboardEntryView;
import com.quizgame.dto.QuestionChoiceView;
import com.quizgame.dto.QuestionInstanceView;
import com.quizgame.dto.SessionStateResponse;
import com.quizgame.entity.Difficulty;
import com.quizgame.entity.DifficultyMode;
import com.quizgame.entity.GameSession;
import com.quizgame.entity.LifelineType;
import com.quizgame.entity.Question;
import com.quizgame.entity.QuestionAlternative;
import com.quizgame.entity.QuestionInstance;
import com.quizgame.entity.QuestionInstanceStatus;
import com.quizgame.entity.QuestionType;
import com.quizgame.entity.SessionStatus;
import com.quizgame.entity.UserAccount;
import com.quizgame.exception.ForbiddenOperationException;
import com.quizgame.exception.GameRuleException;
import com.quizgame.exception.ResourceNotFoundException;
import com.quizgame.repository.GameSessionRepository;
import com.quizgame.repository.QuestionAlternativeRepository;
import com.quizgame.repository.QuestionChoiceRepository;
import com.quizgame.repository.QuestionInstanceRepository;
import com.quizgame.repository.QuestionRepository;
import com.quizgame.repository.UserAccountRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Orchestrates game session lifecycle, server-authoritative timers, image confirmation,
 * conditional answer submission, and score calculation.
 */
@Service
public class GameSessionService {

    public static final int QUESTIONS_PER_SESSION = 10;
    public static final int MAX_IMAGE_REPLACEMENTS = 2;
    public static final int MAX_LIFELINES_PER_SESSION = 2;
    public static final Duration IMAGE_CONFIRM_TIMEOUT = Duration.ofSeconds(10);
    public static final Duration EXTRA_TIME_AMOUNT = Duration.ofSeconds(10);

    private static final List<QuestionInstanceStatus> OPEN_STATUSES = List.of(
            QuestionInstanceStatus.WAITING,
            QuestionInstanceStatus.ACTIVE
    );

    private final GameSessionRepository sessionRepository;
    private final QuestionInstanceRepository instanceRepository;
    private final QuestionRepository questionRepository;
    private final QuestionAlternativeRepository alternativeRepository;
    private final QuestionChoiceRepository choiceRepository;
    private final UserAccountRepository userRepository;
    private final AnswerNormalizer answerNormalizer;
    private final ScoringService scoringService;
    private final WordScrambler wordScrambler;
    private final LifelineHintBuilder lifelineHintBuilder;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public GameSessionService(
            GameSessionRepository sessionRepository,
            QuestionInstanceRepository instanceRepository,
            QuestionRepository questionRepository,
            QuestionAlternativeRepository alternativeRepository,
            QuestionChoiceRepository choiceRepository,
            UserAccountRepository userRepository,
            AnswerNormalizer answerNormalizer,
            ScoringService scoringService,
            WordScrambler wordScrambler,
            LifelineHintBuilder lifelineHintBuilder,
            Clock clock
    ) {
        this.sessionRepository = sessionRepository;
        this.instanceRepository = instanceRepository;
        this.questionRepository = questionRepository;
        this.alternativeRepository = alternativeRepository;
        this.choiceRepository = choiceRepository;
        this.userRepository = userRepository;
        this.answerNormalizer = answerNormalizer;
        this.scoringService = scoringService;
        this.wordScrambler = wordScrambler;
        this.lifelineHintBuilder = lifelineHintBuilder;
        this.clock = clock;
    }

    @Transactional
    public SessionStateResponse startSession(QuestionType mode, String username) {
        return startSession(mode, DifficultyMode.ALL, username);
    }

    @Transactional
    public SessionStateResponse startSession(QuestionType mode, DifficultyMode difficultyMode, String username) {
        return startSession(mode, difficultyMode, null, username);
    }

    @Transactional
    public SessionStateResponse startSession(
            QuestionType mode,
            DifficultyMode difficultyMode,
            Integer targetLevel,
            String username
    ) {
        UserAccount user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        long activeCount = questionRepository.countByTypeAndActiveTrue(mode);
        if (activeCount < QUESTIONS_PER_SESSION) {
            throw new GameRuleException("Not enough active questions for mode " + mode);
        }

        DifficultyMode effectiveMode = difficultyMode == null ? DifficultyMode.ALL : difficultyMode;
        Integer effectiveLevel = (effectiveMode == DifficultyMode.EASY
                || effectiveMode == DifficultyMode.MEDIUM
                || effectiveMode == DifficultyMode.HARD) ? targetLevel : null;

        Instant now = Instant.now(clock);
        GameSession session = new GameSession(
                UUID.randomUUID(),
                user,
                mode,
                effectiveMode,
                effectiveLevel,
                QUESTIONS_PER_SESSION,
                now
        );
        sessionRepository.save(session);

        QuestionInstance first = issueNextQuestionInternal(session, 1, now);
        return buildSessionState(session, first, now);
    }

    @Transactional
    public SessionStateResponse getSessionState(UUID sessionId, String username) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        expireOpenQuestionIfOverdue(session, now);
        QuestionInstance current = instanceRepository.findFirstBySessionIdOrderByIssuedAtDesc(sessionId).orElse(null);
        return buildSessionState(session, current, now);
    }

    @Transactional
    public SessionStateResponse nextQuestion(UUID sessionId, String username) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        expireOpenQuestionIfOverdue(session, now);

        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new GameRuleException("Session is already " + session.getStatus());
        }

        instanceRepository.findFirstBySessionIdAndStatusInOrderByIssuedAtDesc(sessionId, OPEN_STATUSES)
                .ifPresent(open -> {
                    throw new GameRuleException("Current question must finish before requesting the next one");
                });

        int nextSequence = session.getAnsweredCount() + 1;
        if (nextSequence > session.getTotalQuestions()) {
            throw new GameRuleException("All questions in this session have already been completed");
        }

        QuestionInstance next = issueNextQuestionInternal(session, nextSequence, now);
        return buildSessionState(session, next, now);
    }

    @Transactional
    public SessionStateResponse confirmImageReady(UUID sessionId, UUID instanceId, String username) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        QuestionInstance qi = findInstanceInSession(sessionId, instanceId);

        if (qi.getQuestion().getType() != QuestionType.IMAGE_GUESS) {
            throw new GameRuleException("Image confirmation is only valid for IMAGE_GUESS questions");
        }

        if (qi.getStatus() == QuestionInstanceStatus.ACTIVE) {
            return buildSessionState(session, qi, now);
        }
        if (qi.getStatus() != QuestionInstanceStatus.WAITING) {
            return buildSessionState(session, qi, now);
        }

        if (now.isAfter(qi.getImageConfirmDeadline())) {
            QuestionInstance result = handleImageFailureOrTimeout(session, qi, now);
            return buildSessionState(result.getSession(), result, now);
        }

        Instant deadline = now.plusSeconds(QuestionType.IMAGE_GUESS.getDurationSeconds());
        instanceRepository.activateWaitingInstance(qi.getId(), now, deadline);
        session = findSessionForUpdate(sessionId);
        QuestionInstance refreshed = findInstanceInSession(sessionId, instanceId);
        return buildSessionState(session, refreshed, now);
    }

    @Transactional
    public SessionStateResponse reportImageFailed(UUID sessionId, UUID instanceId, String username) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        QuestionInstance qi = findInstanceInSession(sessionId, instanceId);

        if (qi.getQuestion().getType() != QuestionType.IMAGE_GUESS) {
            throw new GameRuleException("Image failure report is only valid for IMAGE_GUESS questions");
        }

        if (qi.getStatus() != QuestionInstanceStatus.WAITING) {
            return buildSessionState(session, qi, now);
        }

        QuestionInstance result = handleImageFailureOrTimeout(session, qi, now);
        return buildSessionState(result.getSession(), result, now);
    }

    @Transactional
    public SessionStateResponse submitAnswer(UUID sessionId, UUID instanceId, String rawAnswer, String username) {
        Instant receivedAt = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        QuestionInstance qi = findInstanceInSession(sessionId, instanceId);

        if (qi.getStatus() == QuestionInstanceStatus.ANSWERED
                || qi.getStatus() == QuestionInstanceStatus.EXPIRED
                || qi.getStatus() == QuestionInstanceStatus.CANCELLED) {
            return buildSessionState(session, qi, receivedAt);
        }

        if (qi.getStatus() == QuestionInstanceStatus.WAITING) {
            throw new GameRuleException("Question timer has not started yet");
        }

        if (!scoringService.isWithinAcceptedWindow(receivedAt, qi.getDeadline())) {
            int updated = instanceRepository.finishActiveInstance(
                    qi.getId(),
                    QuestionInstanceStatus.EXPIRED,
                    receivedAt,
                    null,
                    false,
                    0L,
                    0L
            );
            if (updated == 1) {
                session = findSessionForUpdate(sessionId);
                session.recordQuestionFinished(false, 0L, receivedAt);
            }
            QuestionInstance refreshed = findInstanceInSession(sessionId, instanceId);
            return buildSessionState(session, refreshed, receivedAt);
        }

        Question question = qi.getQuestion();
        boolean correct = isAnswerCorrect(question, rawAnswer);
        long totalMs = question.getType().getDurationSeconds() * 1000L;
        long baseScore = scoringService.calculateScore(
                correct,
                receivedAt,
                qi.getDeadline(),
                totalMs,
                question.getDifficulty(),
                qi.getLifelineUsed() != null
        );
        long streakBonus = correct ? scoringService.calculateStreakBonus(session.getCurrentStreak() + 1) : 0L;
        long scoreAwarded = baseScore + streakBonus;
        String storedAnswer = rawAnswer == null ? "" : rawAnswer.trim();

        int updated = instanceRepository.finishActiveInstance(
                qi.getId(),
                QuestionInstanceStatus.ANSWERED,
                receivedAt,
                storedAnswer,
                correct,
                scoreAwarded,
                streakBonus
        );

        if (updated == 1) {
            session = findSessionForUpdate(sessionId);
            session.recordQuestionFinished(correct, scoreAwarded, receivedAt);
        }

        QuestionInstance refreshed = findInstanceInSession(sessionId, instanceId);
        return buildSessionState(session, refreshed, receivedAt);
    }

    @Transactional
    public SessionStateResponse useLifeline(
            UUID sessionId,
            UUID instanceId,
            LifelineType type,
            String username
    ) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        QuestionInstance qi = findInstanceInSession(sessionId, instanceId);

        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            throw new GameRuleException("Session is already " + session.getStatus());
        }
        if (qi.getStatus() != QuestionInstanceStatus.ACTIVE) {
            throw new GameRuleException("Lifelines can only be used on an ACTIVE question");
        }
        if (session.getLifelinesUsed() >= MAX_LIFELINES_PER_SESSION) {
            throw new GameRuleException("Maximum lifelines per session reached (" + MAX_LIFELINES_PER_SESSION + ")");
        }
        if (qi.getLifelineUsed() != null) {
            throw new GameRuleException("Only 1 lifeline is allowed per question");
        }

        Question q = qi.getQuestion();
        if (type == LifelineType.SKIP_QUESTION) {
            if (session.isSkipUsed()) {
                throw new GameRuleException("Question skip lifeline can only be used once per session");
            }
            Question replacement = pickUnusedQuestionOrNull(session, qi.getSequenceNo());
            if (replacement == null) {
                throw new GameRuleException("No unused questions available to skip to");
            }
            int cancelled = instanceRepository.cancelActiveBySkip(qi.getId());
            if (cancelled != 1) {
                throw new GameRuleException("Unable to skip current question");
            }
            GameSession freshSession = findSessionForUpdate(sessionId);
            freshSession.recordLifelineUsed(true, now);
            QuestionInstance nextInstance = createQuestionInstanceForQuestion(
                    freshSession,
                    replacement,
                    qi.getSequenceNo(),
                    now
            );
            return buildSessionState(freshSession, nextInstance, now);
        }

        String hintDisplay = null;
        String eliminatedChoices = null;
        String audiencePoll = null;
        Instant newDeadline = qi.getDeadline();

        switch (type) {
            case HINT -> {
                if (q.getType() == QuestionType.MULTIPLE_CHOICE) {
                    throw new GameRuleException("HINT is not applicable for MULTIPLE_CHOICE; use 50:50 or AUDIENCE_POLL");
                }
                hintDisplay = lifelineHintBuilder.buildHintDisplay(q);
            }
            case FIFTY_FIFTY -> {
                if (q.getType() != QuestionType.MULTIPLE_CHOICE) {
                    throw new GameRuleException("50:50 is only available for MULTIPLE_CHOICE questions");
                }
                eliminatedChoices = String.join(",", lifelineHintBuilder.pickTwoWrongLabels(q.getPrimaryAnswer()));
            }
            case AUDIENCE_POLL -> {
                if (q.getType() != QuestionType.MULTIPLE_CHOICE) {
                    throw new GameRuleException("AUDIENCE_POLL is only available for MULTIPLE_CHOICE questions");
                }
                audiencePoll = lifelineHintBuilder.serializePoll(
                        lifelineHintBuilder.buildAudiencePoll(q.getPrimaryAnswer())
                );
            }
            case EXTRA_TIME -> newDeadline = qi.getDeadline().plus(EXTRA_TIME_AMOUNT);
            case SKIP_QUESTION -> throw new IllegalStateException("Handled above");
        }

        int updated = instanceRepository.applyLifelineToActive(
                qi.getId(),
                type,
                hintDisplay,
                eliminatedChoices,
                audiencePoll,
                newDeadline
        );
        if (updated != 1) {
            throw new GameRuleException("Unable to apply lifeline to current question");
        }

        GameSession freshSession = findSessionForUpdate(sessionId);
        freshSession.recordLifelineUsed(false, now);
        QuestionInstance refreshed = findInstanceInSession(sessionId, instanceId);
        return buildSessionState(freshSession, refreshed, now);
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryView> getLeaderboard(QuestionType mode) {
        List<GameSession> top = sessionRepository.findTopLeaderboardByMode(mode, PageRequest.of(0, 10));
        List<LeaderboardEntryView> entries = new ArrayList<>();
        for (int i = 0; i < top.size(); i++) {
            GameSession gs = top.get(i);
            entries.add(new LeaderboardEntryView(
                    i + 1,
                    gs.getUser().getDisplayName(),
                    gs.getMode(),
                    gs.getDifficultyMode(),
                    gs.getTotalScore(),
                    gs.getMaxStreak(),
                    gs.getUpdatedAt()
            ));
        }
        return entries;
    }

    @Transactional
    public SessionStateResponse abandonSession(UUID sessionId, String username) {
        Instant now = Instant.now(clock);
        GameSession session = findOwnedSessionForUpdate(sessionId, username);
        if (session.getStatus() == SessionStatus.IN_PROGRESS) {
            session.markAbandoned(now);
        }
        QuestionInstance current = instanceRepository.findFirstBySessionIdOrderByIssuedAtDesc(sessionId).orElse(null);
        return buildSessionState(session, current, now);
    }

    @Transactional
    public void cleanupExpiredInstances() {
        Instant now = Instant.now(clock);
        Instant activeCutoff = now.minus(ScoringService.GRACE_PERIOD);
        List<QuestionInstance> overdueActive = instanceRepository.findOverdueActiveInstances(activeCutoff);
        for (QuestionInstance qi : overdueActive) {
            int updated = instanceRepository.finishActiveInstance(
                    qi.getId(),
                    QuestionInstanceStatus.EXPIRED,
                    now,
                    null,
                    false,
                    0L,
                    0L
            );
            if (updated == 1) {
                GameSession session = findSessionForUpdate(qi.getSession().getId());
                if (session.getStatus() == SessionStatus.IN_PROGRESS) {
                    session.recordQuestionFinished(false, 0L, now);
                }
            }
        }

        List<QuestionInstance> overdueWaiting = instanceRepository.findOverdueWaitingInstances(now);
        for (QuestionInstance qi : overdueWaiting) {
            GameSession session = findSessionForUpdate(qi.getSession().getId());
            if (session.getStatus() == SessionStatus.IN_PROGRESS) {
                handleImageFailureOrTimeout(session, qi, now);
            }
        }
    }

    private void expireOpenQuestionIfOverdue(GameSession session, Instant now) {
        if (session.getStatus() != SessionStatus.IN_PROGRESS) {
            return;
        }
        instanceRepository.findFirstBySessionIdAndStatusInOrderByIssuedAtDesc(session.getId(), OPEN_STATUSES)
                .ifPresent(qi -> {
                    if (qi.getStatus() == QuestionInstanceStatus.ACTIVE
                            && !scoringService.isWithinAcceptedWindow(now, qi.getDeadline())) {
                        int updated = instanceRepository.finishActiveInstance(
                                qi.getId(),
                                QuestionInstanceStatus.EXPIRED,
                                now,
                                null,
                                false,
                                0L,
                                0L
                        );
                        if (updated == 1) {
                            GameSession freshSession = findSessionForUpdate(session.getId());
                            freshSession.recordQuestionFinished(false, 0L, now);
                        }
                    } else if (qi.getStatus() == QuestionInstanceStatus.WAITING
                            && qi.getImageConfirmDeadline() != null
                            && now.isAfter(qi.getImageConfirmDeadline())) {
                        handleImageFailureOrTimeout(session, qi, now);
                    }
                });
    }

    private QuestionInstance handleImageFailureOrTimeout(GameSession session, QuestionInstance qi, Instant now) {
        UUID sessionId = session.getId();
        if (session.getImageReplacementsUsed() < MAX_IMAGE_REPLACEMENTS) {
            Question replacementQuestion = pickUnusedQuestionOrNull(session, qi.getSequenceNo());
            if (replacementQuestion != null) {
                int closed = instanceRepository.closeWaitingInstance(qi.getId(), QuestionInstanceStatus.CANCELLED);
                if (closed == 1) {
                    GameSession freshSession = findSessionForUpdate(sessionId);
                    freshSession.incrementImageReplacements(now);
                    QuestionInstance replacement = QuestionInstance.createWaitingForImage(
                            UUID.randomUUID(),
                            freshSession,
                            replacementQuestion,
                            qi.getSequenceNo(),
                            now,
                            now.plus(IMAGE_CONFIRM_TIMEOUT)
                    );
                    return instanceRepository.save(replacement);
                }
                return findInstanceInSession(sessionId, qi.getId());
            }
        }

        int expired = instanceRepository.closeWaitingInstance(qi.getId(), QuestionInstanceStatus.EXPIRED);
        if (expired == 1) {
            GameSession freshSession = findSessionForUpdate(sessionId);
            freshSession.recordQuestionFinished(0L, now);
        }
        return findInstanceInSession(sessionId, qi.getId());
    }

    private QuestionInstance issueNextQuestionInternal(GameSession session, int sequenceNo, Instant now) {
        Question selected = pickUnusedQuestionOrNull(session, sequenceNo);
        if (selected == null) {
            throw new GameRuleException("No unused active questions available for mode " + session.getMode());
        }
        return createQuestionInstanceForQuestion(session, selected, sequenceNo, now);
    }

    private QuestionInstance createQuestionInstanceForQuestion(
            GameSession session,
            Question selected,
            int sequenceNo,
            Instant now
    ) {
        if (selected.getType() == QuestionType.IMAGE_GUESS) {
            QuestionInstance waiting = QuestionInstance.createWaitingForImage(
                    UUID.randomUUID(),
                    session,
                    selected,
                    sequenceNo,
                    now,
                    now.plus(IMAGE_CONFIRM_TIMEOUT)
            );
            return instanceRepository.save(waiting);
        }

        String scrambled = selected.getType() == QuestionType.WORD_ARRANGEMENT
                ? wordScrambler.scramble(selected.getPrimaryAnswer())
                : null;
        Instant deadline = now.plusSeconds(selected.getType().getDurationSeconds());
        QuestionInstance active = QuestionInstance.createActive(
                UUID.randomUUID(),
                session,
                selected,
                sequenceNo,
                scrambled,
                now,
                deadline
        );
        return instanceRepository.save(active);
    }

    private Question pickUnusedQuestionOrNull(GameSession session, int sequenceNo) {
        Set<Long> usedIds = new HashSet<>(instanceRepository.findUsedQuestionIdsBySessionId(session.getId()));
        List<Question> unused = questionRepository.findByTypeAndActiveTrueOrderByCodeAsc(session.getMode())
                .stream()
                .filter(q -> !usedIds.contains(q.getId()))
                .toList();
        if (unused.isEmpty()) {
            return null;
        }

        Difficulty targetDifficulty = session.getDifficultyMode().targetDifficultyForSequence(sequenceNo);
        Integer targetLevel = session.getTargetLevel();

        if (targetDifficulty != null && targetLevel != null) {
            List<Question> exact = unused.stream()
                    .filter(q -> q.getDifficulty() == targetDifficulty && q.getLevel() == targetLevel)
                    .toList();
            if (!exact.isEmpty()) {
                return exact.get(random.nextInt(exact.size()));
            }
        }
        if (targetDifficulty != null) {
            List<Question> matchingDiff = unused.stream()
                    .filter(q -> q.getDifficulty() == targetDifficulty)
                    .toList();
            if (!matchingDiff.isEmpty()) {
                return matchingDiff.get(random.nextInt(matchingDiff.size()));
            }
        }
        if (targetLevel != null) {
            List<Question> matchingLevel = unused.stream()
                    .filter(q -> q.getLevel() == targetLevel)
                    .toList();
            if (!matchingLevel.isEmpty()) {
                return matchingLevel.get(random.nextInt(matchingLevel.size()));
            }
        }
        return unused.get(random.nextInt(unused.size()));
    }

    private boolean isAnswerCorrect(Question question, String rawAnswer) {
        String normalizedPlayer = answerNormalizer.normalize(rawAnswer);
        if (normalizedPlayer.isEmpty()) {
            return false;
        }

        String normalizedPrimary = answerNormalizer.normalize(question.getPrimaryAnswer());
        if (normalizedPlayer.equals(normalizedPrimary)) {
            return true;
        }

        List<QuestionAlternative> alternatives = alternativeRepository.findByQuestionId(question.getId());
        for (QuestionAlternative alt : alternatives) {
            if (normalizedPlayer.equals(answerNormalizer.normalize(alt.getAnswerText()))) {
                return true;
            }
        }
        return false;
    }

    private GameSession findOwnedSessionForUpdate(UUID sessionId, String username) {
        GameSession session = findSessionForUpdate(sessionId);
        if (session.getUser() == null || !session.getUser().getUsername().equalsIgnoreCase(username)) {
            throw new ForbiddenOperationException("You do not have access to this game session");
        }
        return session;
    }

    private GameSession findSessionForUpdate(UUID sessionId) {
        return sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Game session not found"));
    }

    private QuestionInstance findInstanceInSession(UUID sessionId, UUID instanceId) {
        QuestionInstance qi = instanceRepository.findById(instanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Question instance not found"));
        if (!qi.getSession().getId().equals(sessionId)) {
            throw new ResourceNotFoundException("Question instance does not belong to this session");
        }
        return qi;
    }

    private SessionStateResponse buildSessionState(GameSession session, QuestionInstance qi, Instant now) {
        QuestionInstanceView questionView = qi == null ? null : toView(qi);
        return new SessionStateResponse(
                session.getId(),
                session.getMode(),
                session.getDifficultyMode(),
                session.getTargetLevel(),
                session.getStatus(),
                session.getTotalQuestions(),
                session.getAnsweredCount(),
                session.getTotalScore(),
                session.getImageReplacementsUsed(),
                MAX_IMAGE_REPLACEMENTS,
                session.getLifelinesUsed(),
                MAX_LIFELINES_PER_SESSION,
                session.isSkipUsed(),
                session.getCurrentStreak(),
                session.getMaxStreak(),
                now,
                questionView
        );
    }

    private QuestionInstanceView toView(QuestionInstance qi) {
        Question q = qi.getQuestion();
        boolean finished = qi.getStatus() == QuestionInstanceStatus.ANSWERED
                || qi.getStatus() == QuestionInstanceStatus.EXPIRED;

        List<QuestionChoiceView> choices = q.getType() == QuestionType.MULTIPLE_CHOICE
                ? choiceRepository.findByQuestionIdOrderByChoiceLabelAsc(q.getId()).stream()
                .map(c -> new QuestionChoiceView(c.getChoiceLabel(), c.getChoiceText()))
                .toList()
                : List.of();

        List<String> eliminated = (qi.getEliminatedChoices() == null || qi.getEliminatedChoices().isBlank())
                ? List.of()
                : Arrays.stream(qi.getEliminatedChoices().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        Map<String, Integer> poll = lifelineHintBuilder.parsePoll(qi.getAudiencePoll());
        String answerMask = lifelineHintBuilder.buildAnswerMask(q);

        return new QuestionInstanceView(
                qi.getId(),
                qi.getSequenceNo(),
                q.getType(),
                q.getDifficulty(),
                q.getLevel(),
                qi.getStatus(),
                q.getContent(),
                qi.getScrambledText(),
                answerMask,
                q.getImagePath(),
                choices,
                qi.getIssuedAt(),
                qi.getImageConfirmDeadline(),
                qi.getStartedAt(),
                qi.getDeadline(),
                q.getType().getDurationSeconds(),
                qi.getLifelineUsed(),
                qi.getHintDisplay(),
                eliminated,
                poll,
                finished ? qi.getIsCorrect() : null,
                finished ? qi.getScoreAwarded() : null,
                finished ? qi.getStreakBonus() : null,
                finished ? q.getPrimaryAnswer() : null,
                finished ? q.getExplanation() : null
        );
    }
}
