(() => {
    const MODE_LABELS = {
        FILL_BLANK: "Ca dao, tục ngữ",
        WORD_ARRANGEMENT: "Sắp xếp chữ cái",
        IMAGE_GUESS: "Nhìn hình đoán chữ",
        MULTIPLE_CHOICE: "Đố mẹo 4 lựa chọn"
    };

    const DIFF_LABELS = {
        EASY: "Dễ (x1.0)",
        MEDIUM: "Trung bình (x1.2)",
        HARD: "Khó (x1.5)",
        SPECIAL: "Đặc biệt (x2.0)"
    };

    const DIFF_MODE_LABELS = {
        ALL: "Hỗn hợp",
        EASY: "Dễ",
        MEDIUM: "Trung bình",
        HARD: "Khó",
        TOWER: "Leo tháp"
    };

    const els = {
        healthBadge: document.getElementById("healthBadge"),
        soundToggleBtn: document.getElementById("soundToggleBtn"),
        userBadge: document.getElementById("userBadge"),
        leaderboardBtn: document.getElementById("leaderboardBtn"),
        adminToggleBtn: document.getElementById("adminToggleBtn"),
        logoutBtn: document.getElementById("logoutBtn"),
        loginView: document.getElementById("loginView"),
        loginForm: document.getElementById("loginForm"),
        loginUsername: document.getElementById("loginUsername"),
        loginPassword: document.getElementById("loginPassword"),
        lobbyView: document.getElementById("lobbyView"),
        gameView: document.getElementById("gameView"),
        summaryView: document.getElementById("summaryView"),
        leaderboardView: document.getElementById("leaderboardView"),
        closeLeaderboardBtn: document.getElementById("closeLeaderboardBtn"),
        leaderboardFilterBar: document.getElementById("leaderboardFilterBar"),
        leaderboardBody: document.getElementById("leaderboardBody"),
        adminView: document.getElementById("adminView"),
        closeAdminBtn: document.getElementById("closeAdminBtn"),
        createUserForm: document.getElementById("createUserForm"),
        newUsername: document.getElementById("newUsername"),
        newDisplayName: document.getElementById("newDisplayName"),
        newPassword: document.getElementById("newPassword"),
        newRole: document.getElementById("newRole"),
        csvImportForm: document.getElementById("csvImportForm"),
        csvFileInput: document.getElementById("csvFileInput"),
        csvImportResult: document.getElementById("csvImportResult"),
        adminQuestionsBody: document.getElementById("adminQuestionsBody"),
        auditLogList: document.getElementById("auditLogList"),
        modeGrid: document.getElementById("modeGrid"),
        difficultyBar: document.getElementById("difficultyBar"),
        levelBar: document.getElementById("levelBar"),
        questionDiffBadge: document.getElementById("questionDiffBadge"),
        lifelineBadge: document.getElementById("lifelineBadge"),
        streakBadge: document.getElementById("streakBadge"),
        btnHint: document.getElementById("btnHint"),
        btnFifty: document.getElementById("btnFifty"),
        btnPoll: document.getElementById("btnPoll"),
        btnExtraTime: document.getElementById("btnExtraTime"),
        btnSkipQuestion: document.getElementById("btnSkipQuestion"),
        hintBox: document.getElementById("hintBox"),
        pollBox: document.getElementById("pollBox"),
        hudMode: document.getElementById("hudMode"),
        hudProgress: document.getElementById("hudProgress"),
        hudScore: document.getElementById("hudScore"),
        hudTimer: document.getElementById("hudTimer"),
        timerBox: document.querySelector(".timer-box"),
        timerBar: document.getElementById("timerBar"),
        questionPrompt: document.getElementById("questionPrompt"),
        scrambleBox: document.getElementById("scrambleBox"),
        scrambleText: document.getElementById("scrambleText"),
        imageBox: document.getElementById("imageBox"),
        answerMaskBox: document.getElementById("answerMaskBox"),
        imageLoadingNotice: document.getElementById("imageLoadingNotice"),
        questionImage: document.getElementById("questionImage"),
        textAnswerForm: document.getElementById("textAnswerForm"),
        answerInput: document.getElementById("answerInput"),
        submitTextBtn: document.getElementById("submitTextBtn"),
        choicesGrid: document.getElementById("choicesGrid"),
        feedbackBox: document.getElementById("feedbackBox"),
        feedbackTitle: document.getElementById("feedbackTitle"),
        feedbackAnswer: document.getElementById("feedbackAnswer"),
        feedbackExplanation: document.getElementById("feedbackExplanation"),
        abandonBtn: document.getElementById("abandonBtn"),
        nextBtn: document.getElementById("nextBtn"),
        summaryStatusBadge: document.getElementById("summaryStatusBadge"),
        summaryScore: document.getElementById("summaryScore"),
        summaryCount: document.getElementById("summaryCount"),
        summaryReplacements: document.getElementById("summaryReplacements"),
        backLobbyBtn: document.getElementById("backLobbyBtn"),
        toast: document.getElementById("toast")
    };

    let currentUser = null;
    let currentState = null;
    let selectedDifficultyMode = "ALL";
    let selectedTargetLevel = null;
    let clockOffsetMs = 0;
    let timerInterval = null;
    let isSubmitting = false;
    let expiredSyncTriggered = false;
    let isImeComposing = false;
    let lastTickSecond = null;
    let lastPlayedFeedbackKey = null;
    let soundEnabled = localStorage.getItem("quiz_sound_enabled") !== "false";
    let audioCtx = null;

    function getAudioCtx() {
        if (!soundEnabled) return null;
        if (!audioCtx && (window.AudioContext || window.webkitAudioContext)) {
            const Ctx = window.AudioContext || window.webkitAudioContext;
            audioCtx = new Ctx();
        }
        if (audioCtx && audioCtx.state === "suspended") {
            audioCtx.resume().catch(() => {});
        }
        return audioCtx;
    }

    function playTone(freq, durationSec, type = "sine", gainVal = 0.08, delaySec = 0) {
        const ctx = getAudioCtx();
        if (!ctx) return;
        const now = ctx.currentTime + delaySec;
        const osc = ctx.createOscillator();
        const gain = ctx.createGain();
        osc.type = type;
        osc.frequency.setValueAtTime(freq, now);
        gain.gain.setValueAtTime(gainVal, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + durationSec);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + durationSec);
    }

    const SoundFX = {
        tick: () => playTone(880, 0.06, "triangle", 0.04),
        correct: () => {
            playTone(523.25, 0.12, "sine", 0.08, 0);
            playTone(659.25, 0.16, "sine", 0.08, 0.09);
        },
        streak: () => {
            playTone(523.25, 0.1, "triangle", 0.08, 0);
            playTone(659.25, 0.1, "triangle", 0.08, 0.08);
            playTone(783.99, 0.22, "triangle", 0.09, 0.16);
        },
        wrong: () => {
            playTone(220, 0.18, "sawtooth", 0.06, 0);
            playTone(165, 0.22, "sawtooth", 0.06, 0.12);
        }
    };

    function updateSoundButton() {
        els.soundToggleBtn.textContent = soundEnabled ? "Âm thanh: Bật" : "Âm thanh: Tắt";
    }
    updateSoundButton();

    els.soundToggleBtn.addEventListener("click", () => {
        soundEnabled = !soundEnabled;
        localStorage.setItem("quiz_sound_enabled", String(soundEnabled));
        updateSoundButton();
        if (soundEnabled) SoundFX.tick();
    });

    async function apiFetch(url, options = {}) {
        const response = await fetch(url, {
            headers: { "Content-Type": "application/json" },
            ...options
        });
        const data = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new Error(data.message || "Có lỗi xảy ra khi gọi máy chủ");
        }
        return data;
    }

    function showToast(message) {
        els.toast.textContent = message;
        els.toast.classList.remove("hidden");
        setTimeout(() => els.toast.classList.add("hidden"), 4000);
    }

    function switchView(viewName) {
        els.loginView.classList.toggle("hidden", viewName !== "login");
        els.lobbyView.classList.toggle("hidden", viewName !== "lobby");
        els.gameView.classList.toggle("hidden", viewName !== "game");
        els.summaryView.classList.toggle("hidden", viewName !== "summary");
        els.leaderboardView.classList.toggle("hidden", viewName !== "leaderboard");
        els.adminView.classList.toggle("hidden", viewName !== "admin");
    }

    function updateUserChrome(user) {
        currentUser = user;
        if (user) {
            els.userBadge.textContent = `${user.displayName} (${user.role})`;
            els.userBadge.classList.remove("hidden");
            els.leaderboardBtn.classList.remove("hidden");
            els.logoutBtn.classList.remove("hidden");
            els.adminToggleBtn.classList.toggle("hidden", user.role !== "ADMIN");
        } else {
            els.userBadge.classList.add("hidden");
            els.leaderboardBtn.classList.add("hidden");
            els.logoutBtn.classList.add("hidden");
            els.adminToggleBtn.classList.add("hidden");
        }
    }

    function stopTimer() {
        if (timerInterval) {
            clearInterval(timerInterval);
            timerInterval = null;
        }
    }

    function syncClockOffset(serverTimeUtc) {
        if (!serverTimeUtc) return;
        clockOffsetMs = Date.parse(serverTimeUtc) - Date.now();
    }

    function estimatedServerNowMs() {
        return Date.now() + clockOffsetMs;
    }

    function startCountdown(question) {
        stopTimer();
        expiredSyncTriggered = false;
        lastTickSecond = null;

        if (!question || question.status !== "ACTIVE" || !question.deadline) {
            els.hudTimer.textContent = question && question.status === "WAITING" ? "Chờ hình" : "0s";
            els.timerBar.style.width = "100%";
            els.timerBox.classList.remove("urgent");
            return;
        }

        const deadlineMs = Date.parse(question.deadline);
        const totalMs = (question.totalSeconds || 30) * 1000;

        const tick = async () => {
            const remainingMs = Math.max(0, deadlineMs - estimatedServerNowMs());
            const remainingSec = Math.ceil(remainingMs / 1000);
            els.hudTimer.textContent = `${remainingSec}s`;
            const pct = Math.max(0, Math.min(100, (remainingMs / totalMs) * 100));
            els.timerBar.style.width = `${pct}%`;
            els.timerBox.classList.toggle("urgent", remainingSec <= 5);

            if (remainingSec > 0 && remainingSec <= 5 && remainingSec !== lastTickSecond) {
                lastTickSecond = remainingSec;
                SoundFX.tick();
            }

            if (remainingMs <= 0 && !expiredSyncTriggered) {
                expiredSyncTriggered = true;
                stopTimer();
                // Allow server grace window to settle before polling state
                setTimeout(async () => {
                    if (!currentState || currentState.status !== "IN_PROGRESS") return;
                    try {
                        const updated = await apiFetch(`/api/sessions/${currentState.gameSessionId}`);
                        renderState(updated);
                    } catch (err) {
                        showToast(err.message);
                    }
                }, 1150);
            }
        };

        tick();
        timerInterval = setInterval(tick, 200);
    }

    function renderState(state) {
        currentState = state;
        syncClockOffset(state.serverTimeUtc);

        if (state.status !== "IN_PROGRESS" && (!state.currentQuestion || state.currentQuestion.status === "ANSWERED" || state.currentQuestion.status === "EXPIRED")) {
            // Show summary when session ends and user isn't viewing last feedback, or after next
            if (state.status === "ABANDONED" || !state.currentQuestion) {
                renderSummary(state);
                return;
            }
        }

        switchView("game");
        const modeText = MODE_LABELS[state.mode] || state.mode;
        const diffModeText = DIFF_MODE_LABELS[state.difficultyMode] || "";
        els.hudMode.textContent = diffModeText ? `${modeText} (${diffModeText})` : modeText;
        els.hudProgress.textContent = `${Math.min(state.answeredCount + (state.currentQuestion && (state.currentQuestion.status === "ACTIVE" || state.currentQuestion.status === "WAITING") ? 1 : 0), state.totalQuestions)} / ${state.totalQuestions}`;
        els.hudScore.textContent = String(state.totalScore);

        const q = state.currentQuestion;
        if (!q) {
            renderSummary(state);
            return;
        }

        const diffLabel = DIFF_LABELS[q.difficulty] || q.difficulty || "";
        els.questionDiffBadge.textContent = q.level ? `${diffLabel} · Cấp ${q.level}` : diffLabel;
        const remainingLifelines = Math.max(0, (state.maxLifelines || 2) - (state.lifelinesUsed || 0));
        els.lifelineBadge.textContent = `Trợ giúp: ${remainingLifelines} / ${state.maxLifelines || 2}`;
        if ((state.currentStreak || 0) >= 2) {
            els.streakBadge.textContent = `Chuỗi: ${state.currentStreak} đúng liên tiếp`;
            els.streakBadge.classList.remove("hidden");
        } else {
            els.streakBadge.classList.add("hidden");
        }
        els.questionPrompt.textContent = `Câu ${q.sequenceNo}: ${q.prompt}`;
        els.scrambleBox.classList.add("hidden");
        els.imageBox.classList.add("hidden");
        els.answerMaskBox.classList.add("hidden");
        els.textAnswerForm.classList.add("hidden");
        els.choicesGrid.classList.add("hidden");
        els.feedbackBox.classList.add("hidden");
        els.nextBtn.classList.add("hidden");
        els.hintBox.classList.add("hidden");
        els.pollBox.classList.add("hidden");

        const canUseLifeline = q.status === "ACTIVE" && remainingLifelines > 0 && !q.lifelineUsed;
        const isMc = q.type === "MULTIPLE_CHOICE";
        els.btnHint.classList.toggle("hidden", isMc);
        els.btnFifty.classList.toggle("hidden", !isMc);
        els.btnPoll.classList.toggle("hidden", !isMc);
        els.btnHint.disabled = !canUseLifeline;
        els.btnFifty.disabled = !canUseLifeline;
        els.btnPoll.disabled = !canUseLifeline;
        els.btnExtraTime.disabled = !canUseLifeline;
        els.btnSkipQuestion.disabled = !canUseLifeline || Boolean(state.skipUsed);

        if (q.hintDisplay) {
            els.hintBox.textContent = q.hintDisplay;
            els.hintBox.classList.remove("hidden");
        }

        if (q.audiencePoll && Object.keys(q.audiencePoll).length > 0) {
            els.pollBox.innerHTML = "";
            for (const [label, pct] of Object.entries(q.audiencePoll)) {
                const row = document.createElement("div");
                row.className = "poll-row";
                const lbl = document.createElement("strong");
                lbl.textContent = label;
                const track = document.createElement("div");
                track.className = "poll-track";
                const fill = document.createElement("div");
                fill.className = "poll-fill";
                fill.style.width = `${pct}%`;
                track.appendChild(fill);
                const val = document.createElement("span");
                val.textContent = `${pct}%`;
                row.append(lbl, track, val);
                els.pollBox.appendChild(row);
            }
            els.pollBox.classList.remove("hidden");
        }

        if (q.type === "WORD_ARRANGEMENT" && q.scrambledText) {
            els.scrambleBox.classList.remove("hidden");
            els.scrambleText.textContent = q.scrambledText;
        }

        if (q.type === "IMAGE_GUESS") {
            renderImageStage(state, q);
        }

        if (q.answerMask) {
            els.answerMaskBox.textContent = q.answerMask;
            els.answerMaskBox.classList.remove("hidden");
        }

        const isOpen = q.status === "ACTIVE" || q.status === "WAITING";
        const eliminatedSet = new Set(q.eliminatedChoices || []);
        if (q.type === "MULTIPLE_CHOICE") {
            els.choicesGrid.classList.remove("hidden");
            els.choicesGrid.innerHTML = "";
            for (const c of q.choices || []) {
                const btn = document.createElement("button");
                btn.type = "button";
                const isEliminated = eliminatedSet.has(c.label);
                btn.className = isEliminated ? "choice-btn eliminated" : "choice-btn";
                btn.textContent = `${c.label}. ${c.text}`;
                btn.disabled = q.status !== "ACTIVE" || isSubmitting || isEliminated;
                btn.addEventListener("click", () => submitAnswer(c.label));
                els.choicesGrid.appendChild(btn);
            }
        } else {
            els.textAnswerForm.classList.remove("hidden");
            els.answerInput.disabled = q.status !== "ACTIVE" || isSubmitting;
            els.submitTextBtn.disabled = q.status !== "ACTIVE" || isSubmitting;
            if (q.status === "ACTIVE") {
                els.answerInput.focus();
            }
        }

        if (!isOpen) {
            stopTimer();
            renderFeedback(state, q);
        } else {
            startCountdown(q);
        }
    }

    function renderImageStage(state, q) {
        els.imageBox.classList.remove("hidden");
        els.questionImage.onload = null;
        els.questionImage.onerror = null;

        if (q.status === "WAITING") {
            els.imageLoadingNotice.textContent = "Đang tải hình... (chưa tính giờ)";
            els.imageLoadingNotice.classList.remove("hidden");
            els.questionImage.classList.add("hidden");

            els.questionImage.onload = async () => {
                els.imageLoadingNotice.classList.add("hidden");
                els.questionImage.classList.remove("hidden");
                try {
                    const updated = await apiFetch(
                        `/api/sessions/${state.gameSessionId}/questions/${q.questionInstanceId}/image-ready`,
                        { method: "POST" }
                    );
                    renderState(updated);
                } catch (err) {
                    showToast(err.message);
                }
            };

            els.questionImage.onerror = async () => {
                try {
                    const updated = await apiFetch(
                        `/api/sessions/${state.gameSessionId}/questions/${q.questionInstanceId}/image-failed`,
                        { method: "POST" }
                    );
                    renderState(updated);
                } catch (err) {
                    showToast(err.message);
                }
            };

            els.questionImage.src = q.imagePath;
        } else {
            els.imageLoadingNotice.classList.add("hidden");
            els.questionImage.classList.remove("hidden");
            if (els.questionImage.getAttribute("src") !== q.imagePath) {
                els.questionImage.src = q.imagePath;
            }
        }
    }

    function renderFeedback(state, q) {
        els.feedbackBox.classList.remove("hidden", "correct", "wrong");
        const feedbackKey = `${q.questionInstanceId}:${q.status}`;
        const shouldPlay = lastPlayedFeedbackKey !== feedbackKey;
        lastPlayedFeedbackKey = feedbackKey;

        if (q.status === "EXPIRED") {
            els.feedbackBox.classList.add("wrong");
            els.feedbackTitle.textContent = "Hết giờ! (+0 điểm)";
            if (shouldPlay) SoundFX.wrong();
        } else if (q.correct) {
            els.feedbackBox.classList.add("correct");
            const streakPart = q.streakBonus > 0 ? ` (gồm +${q.streakBonus} điểm chuỗi!)` : "";
            els.feedbackTitle.textContent = `Chính xác! (+${q.scoreAwarded} điểm)${streakPart}`;
            if (shouldPlay) {
                if ((state.currentStreak || 0) >= 3) {
                    SoundFX.streak();
                } else {
                    SoundFX.correct();
                }
            }
        } else {
            els.feedbackBox.classList.add("wrong");
            els.feedbackTitle.textContent = "Chưa đúng! (+0 điểm)";
            if (shouldPlay) SoundFX.wrong();
        }

        els.feedbackAnswer.textContent = q.correctAnswer ? `Đáp án đúng: ${q.correctAnswer}` : "";
        els.feedbackExplanation.textContent = q.explanation || "";

        els.nextBtn.classList.remove("hidden");
        els.nextBtn.textContent = state.status === "COMPLETED" ? "Xem tổng kết" : "Câu tiếp theo";
    }

    function renderSummary(state) {
        stopTimer();
        switchView("summary");
        els.summaryStatusBadge.textContent = state.status === "COMPLETED" ? "HOÀN THÀNH" : "ĐÃ DỪNG";
        els.summaryScore.textContent = String(state.totalScore);
        els.summaryCount.textContent = `${state.answeredCount} / ${state.totalQuestions}`;
        els.summaryReplacements.textContent = `${state.imageReplacementsUsed} / ${state.maxImageReplacements}`;
    }

    async function startGame(mode) {
        try {
            const state = await apiFetch("/api/sessions", {
                method: "POST",
                body: JSON.stringify({
                    mode,
                    difficultyMode: selectedDifficultyMode,
                    targetLevel: selectedTargetLevel
                })
            });
            els.answerInput.value = "";
            renderState(state);
        } catch (err) {
            showToast(err.message);
        }
    }

    async function submitAnswer(answer) {
        if (!currentState || !currentState.currentQuestion || isSubmitting) return;
        const q = currentState.currentQuestion;
        if (q.status !== "ACTIVE") return;

        const trimmed = (answer || "").trim();
        if (!trimmed) {
            showToast("Vui lòng nhập đáp án trước khi gửi.");
            return;
        }

        isSubmitting = true;
        try {
            const updated = await apiFetch(
                `/api/sessions/${currentState.gameSessionId}/questions/${q.questionInstanceId}/submit`,
                {
                    method: "POST",
                    body: JSON.stringify({ answer: trimmed })
                }
            );
            renderState(updated);
        } catch (err) {
            showToast(err.message);
        } finally {
            isSubmitting = false;
        }
    }

    // IME composition guard for Vietnamese typing (Telex / VNI)
    els.answerInput.addEventListener("compositionstart", () => {
        isImeComposing = true;
    });
    els.answerInput.addEventListener("compositionend", () => {
        isImeComposing = false;
    });
    els.answerInput.addEventListener("keydown", (event) => {
        if (event.key === "Enter" && (event.isComposing || isImeComposing || event.keyCode === 229)) {
            event.preventDefault();
        }
    });

    els.textAnswerForm.addEventListener("submit", (event) => {
        event.preventDefault();
        if (isImeComposing) return;
        submitAnswer(els.answerInput.value);
    });

    els.nextBtn.addEventListener("click", async () => {
        if (!currentState) return;
        if (currentState.status === "COMPLETED") {
            renderSummary(currentState);
            return;
        }
        try {
            els.answerInput.value = "";
            const updated = await apiFetch(`/api/sessions/${currentState.gameSessionId}/next`, {
                method: "POST"
            });
            renderState(updated);
        } catch (err) {
            showToast(err.message);
        }
    });

    els.abandonBtn.addEventListener("click", async () => {
        if (!currentState) return;
        try {
            const updated = await apiFetch(`/api/sessions/${currentState.gameSessionId}/abandon`, {
                method: "POST"
            });
            renderSummary(updated);
        } catch (err) {
            showToast(err.message);
        }
    });

    els.backLobbyBtn.addEventListener("click", () => {
        currentState = null;
        switchView("lobby");
    });

    async function triggerLifeline(type) {
        if (!currentState || !currentState.currentQuestion) return;
        const q = currentState.currentQuestion;
        try {
            const updated = await apiFetch(
                `/api/sessions/${currentState.gameSessionId}/questions/${q.questionInstanceId}/lifeline`,
                {
                    method: "POST",
                    body: JSON.stringify({ type })
                }
            );
            renderState(updated);
        } catch (err) {
            showToast(err.message);
        }
    }

    els.btnHint.addEventListener("click", () => triggerLifeline("HINT"));
    els.btnFifty.addEventListener("click", () => triggerLifeline("FIFTY_FIFTY"));
    els.btnPoll.addEventListener("click", () => triggerLifeline("AUDIENCE_POLL"));
    els.btnExtraTime.addEventListener("click", () => triggerLifeline("EXTRA_TIME"));
    els.btnSkipQuestion.addEventListener("click", () => triggerLifeline("SKIP_QUESTION"));

    els.difficultyBar.querySelectorAll(".diff-pill").forEach((btn) => {
        btn.addEventListener("click", () => {
            selectedDifficultyMode = btn.dataset.diff || "ALL";
            els.difficultyBar.querySelectorAll(".diff-pill").forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
            const showLevel = selectedDifficultyMode === "EASY"
                || selectedDifficultyMode === "MEDIUM"
                || selectedDifficultyMode === "HARD";
            els.levelBar.classList.toggle("hidden", !showLevel);
            if (!showLevel) {
                selectedTargetLevel = null;
            }
        });
    });

    els.levelBar.querySelectorAll(".level-pill").forEach((btn) => {
        btn.addEventListener("click", () => {
            const raw = btn.dataset.level;
            selectedTargetLevel = raw ? Number(raw) : null;
            els.levelBar.querySelectorAll(".level-pill").forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
        });
    });

    els.modeGrid.querySelectorAll(".mode-card").forEach((btn) => {
        btn.addEventListener("click", () => startGame(btn.dataset.mode));
    });

    async function loadAdminQuestions() {
        try {
            const questions = await apiFetch("/api/admin/questions");
            els.adminQuestionsBody.innerHTML = "";
            for (const q of questions) {
                const tr = document.createElement("tr");

                const codeTd = document.createElement("td");
                codeTd.textContent = q.code;

                const typeTd = document.createElement("td");
                typeTd.textContent = MODE_LABELS[q.type] || q.type;

                const contentTd = document.createElement("td");
                contentTd.textContent = q.content;

                const diffTd = document.createElement("td");
                diffTd.textContent = q.difficulty;

                const levelTd = document.createElement("td");
                levelTd.textContent = String(q.level || 1);

                const verifyTd = document.createElement("td");
                verifyTd.textContent = q.verificationStatus === "VERIFIED" ? "Đã kiểm chứng" : "Cần kiểm chứng";

                const statusTd = document.createElement("td");
                statusTd.textContent = q.active ? "Đang bật" : "Đang tắt";
                statusTd.className = q.active ? "badge-on" : "badge-off";

                const actionTd = document.createElement("td");
                const toggleBtn = document.createElement("button");
                toggleBtn.type = "button";
                toggleBtn.className = q.active ? "btn btn-ghost btn-sm" : "btn btn-primary btn-sm";
                toggleBtn.textContent = q.active ? "Tắt" : "Bật";
                if (!q.active && q.verificationStatus === "NEEDS_VERIFICATION") {
                    toggleBtn.disabled = true;
                    toggleBtn.title = "Cần kiểm chứng nguồn trước khi bật";
                } else {
                    toggleBtn.addEventListener("click", async () => {
                        toggleBtn.disabled = true;
                        try {
                            await apiFetch(`/api/admin/questions/${q.id}/status`, {
                                method: "PATCH",
                                body: JSON.stringify({ active: !q.active })
                            });
                            await Promise.all([loadAdminQuestions(), loadAuditLogs()]);
                            showToast(`Đã ${q.active ? "tắt" : "bật"} câu ${q.code}.`);
                        } catch (err) {
                            showToast(err.message);
                            toggleBtn.disabled = false;
                        }
                    });
                }
                actionTd.appendChild(toggleBtn);

                tr.append(codeTd, typeTd, contentTd, diffTd, levelTd, verifyTd, statusTd, actionTd);
                els.adminQuestionsBody.appendChild(tr);
            }
        } catch (err) {
            showToast(err.message);
        }
    }

    async function loadAuditLogs() {
        try {
            const logs = await apiFetch("/api/admin/audit-logs");
            els.auditLogList.innerHTML = "";
            for (const entry of logs) {
                const div = document.createElement("div");
                div.className = "audit-item";
                div.textContent = `[${entry.createdAt}] ${entry.actorUsername} -> ${entry.action} (${entry.targetType}:${entry.targetId}) ${entry.details || ""}`;
                els.auditLogList.appendChild(div);
            }
        } catch (err) {
            showToast(err.message);
        }
    }

    els.loginForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            const user = await apiFetch("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({
                    username: els.loginUsername.value,
                    password: els.loginPassword.value
                })
            });
            els.loginPassword.value = "";
            updateUserChrome(user);
            await initLobby();
        } catch (err) {
            showToast(err.message);
        }
    });

    els.logoutBtn.addEventListener("click", async () => {
        stopTimer();
        await apiFetch("/api/auth/logout", { method: "POST" }).catch(() => {});
        currentState = null;
        updateUserChrome(null);
        switchView("login");
    });

    async function loadLeaderboard(mode = "") {
        try {
            const url = mode ? `/api/sessions/leaderboard?mode=${encodeURIComponent(mode)}` : "/api/sessions/leaderboard";
            const rows = await apiFetch(url);
            els.leaderboardBody.innerHTML = "";
            if (!rows.length) {
                const tr = document.createElement("tr");
                const td = document.createElement("td");
                td.colSpan = 6;
                td.textContent = "Chưa có lượt chơi nào ghi điểm.";
                tr.appendChild(td);
                els.leaderboardBody.appendChild(tr);
                return;
            }
            for (const row of rows) {
                const tr = document.createElement("tr");
                const rankTd = document.createElement("td");
                rankTd.textContent = `#${row.rank}`;
                const nameTd = document.createElement("td");
                nameTd.textContent = row.displayName;
                const modeTd = document.createElement("td");
                modeTd.textContent = MODE_LABELS[row.mode] || row.mode;
                const diffTd = document.createElement("td");
                diffTd.textContent = DIFF_MODE_LABELS[row.difficultyMode] || row.difficultyMode;
                const streakTd = document.createElement("td");
                streakTd.textContent = String(row.maxStreak);
                const scoreTd = document.createElement("td");
                scoreTd.textContent = String(row.totalScore);
                scoreTd.className = "score-value";
                tr.append(rankTd, nameTd, modeTd, diffTd, streakTd, scoreTd);
                els.leaderboardBody.appendChild(tr);
            }
        } catch (err) {
            showToast(err.message);
        }
    }

    els.leaderboardBtn.addEventListener("click", async () => {
        stopTimer();
        switchView("leaderboard");
        await loadLeaderboard("");
    });

    els.closeLeaderboardBtn.addEventListener("click", async () => {
        await initLobby();
    });

    els.leaderboardFilterBar.querySelectorAll(".diff-pill").forEach((btn) => {
        btn.addEventListener("click", async () => {
            els.leaderboardFilterBar.querySelectorAll(".diff-pill").forEach((b) => b.classList.remove("active"));
            btn.classList.add("active");
            await loadLeaderboard(btn.dataset.lbMode || "");
        });
    });

    els.adminToggleBtn.addEventListener("click", async () => {
        stopTimer();
        switchView("admin");
        await Promise.all([loadAdminQuestions(), loadAuditLogs()]);
    });

    els.closeAdminBtn.addEventListener("click", async () => {
        await initLobby();
    });

    els.createUserForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        try {
            await apiFetch("/api/admin/users", {
                method: "POST",
                body: JSON.stringify({
                    username: els.newUsername.value,
                    displayName: els.newDisplayName.value,
                    password: els.newPassword.value,
                    role: els.newRole.value
                })
            });
            els.newUsername.value = "";
            els.newDisplayName.value = "";
            els.newPassword.value = "";
            await loadAuditLogs();
            showToast("Đã tạo tài khoản mới thành công.");
        } catch (err) {
            showToast(err.message);
        }
    });

    els.csvImportForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const file = els.csvFileInput.files[0];
        if (!file) return;

        const formData = new FormData();
        formData.append("file", file);

        try {
            const response = await fetch("/api/admin/questions/import-csv", {
                method: "POST",
                body: formData
            });
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                throw new Error(data.message || "Import CSV thất bại");
            }
            const lines = [`Đã import: ${data.importedCount} câu | Bỏ qua: ${data.skippedCount} dòng`];
            if (data.errors && data.errors.length > 0) {
                lines.push(...data.errors);
            }
            els.csvImportResult.textContent = lines.join("\n");
            els.csvImportResult.classList.remove("hidden");
            els.csvFileInput.value = "";
            await Promise.all([loadAdminQuestions(), loadAuditLogs()]);
        } catch (err) {
            showToast(err.message);
        }
    });

    async function initLobby() {
        try {
            const health = await apiFetch("/api/health");
            els.healthBadge.textContent = `Máy chủ: ${health.status}`;
            els.healthBadge.classList.add("ok");
        } catch (err) {
            els.healthBadge.textContent = "Mất kết nối máy chủ";
            showToast(err.message);
            return;
        }

        try {
            const me = await apiFetch("/api/auth/me");
            updateUserChrome(me);
        } catch {
            updateUserChrome(null);
            switchView("login");
            return;
        }

        try {
            const summary = await apiFetch("/api/questions/summary");
            switchView("lobby");
            const counts = summary.activeCountsByType || {};
            for (const mode of Object.keys(MODE_LABELS)) {
                const count = counts[mode] ?? 0;
                const countEl = document.getElementById(`count-${mode}`);
                const cardEl = els.modeGrid.querySelector(`[data-mode="${mode}"]`);
                if (countEl) countEl.textContent = `${count} câu sẵn sàng`;
                if (cardEl) cardEl.disabled = count < summary.questionsPerSession;
            }
        } catch (err) {
            showToast(err.message);
        }
    }

    initLobby();
})();
