(() => {
    const MODE_LABELS = {
        FILL_BLANK: "Ca dao, tục ngữ",
        WORD_ARRANGEMENT: "Sắp xếp chữ cái",
        IMAGE_GUESS: "Nhìn hình đoán chữ",
        MULTIPLE_CHOICE: "Đố mẹo 4 lựa chọn"
    };

    const els = {
        healthBadge: document.getElementById("healthBadge"),
        lobbyView: document.getElementById("lobbyView"),
        gameView: document.getElementById("gameView"),
        summaryView: document.getElementById("summaryView"),
        modeGrid: document.getElementById("modeGrid"),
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

    let currentState = null;
    let clockOffsetMs = 0;
    let timerInterval = null;
    let isSubmitting = false;
    let expiredSyncTriggered = false;
    let isImeComposing = false;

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
        els.lobbyView.classList.toggle("hidden", viewName !== "lobby");
        els.gameView.classList.toggle("hidden", viewName !== "game");
        els.summaryView.classList.toggle("hidden", viewName !== "summary");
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
        els.hudMode.textContent = MODE_LABELS[state.mode] || state.mode;
        els.hudProgress.textContent = `${Math.min(state.answeredCount + (state.currentQuestion && (state.currentQuestion.status === "ACTIVE" || state.currentQuestion.status === "WAITING") ? 1 : 0), state.totalQuestions)} / ${state.totalQuestions}`;
        els.hudScore.textContent = String(state.totalScore);

        const q = state.currentQuestion;
        if (!q) {
            renderSummary(state);
            return;
        }

        els.questionPrompt.textContent = `Câu ${q.sequenceNo}: ${q.prompt}`;
        els.scrambleBox.classList.add("hidden");
        els.imageBox.classList.add("hidden");
        els.textAnswerForm.classList.add("hidden");
        els.choicesGrid.classList.add("hidden");
        els.feedbackBox.classList.add("hidden");
        els.nextBtn.classList.add("hidden");

        if (q.type === "WORD_ARRANGEMENT" && q.scrambledText) {
            els.scrambleBox.classList.remove("hidden");
            els.scrambleText.textContent = q.scrambledText;
        }

        if (q.type === "IMAGE_GUESS") {
            renderImageStage(state, q);
        }

        const isOpen = q.status === "ACTIVE" || q.status === "WAITING";
        if (q.type === "MULTIPLE_CHOICE") {
            els.choicesGrid.classList.remove("hidden");
            els.choicesGrid.innerHTML = "";
            for (const c of q.choices || []) {
                const btn = document.createElement("button");
                btn.type = "button";
                btn.className = "choice-btn";
                btn.textContent = `${c.label}. ${c.text}`;
                btn.disabled = q.status !== "ACTIVE" || isSubmitting;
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
        if (q.status === "EXPIRED") {
            els.feedbackBox.classList.add("wrong");
            els.feedbackTitle.textContent = "Hết giờ! (+0 điểm)";
        } else if (q.correct) {
            els.feedbackBox.classList.add("correct");
            els.feedbackTitle.textContent = `Chính xác! (+${q.scoreAwarded} điểm)`;
        } else {
            els.feedbackBox.classList.add("wrong");
            els.feedbackTitle.textContent = "Chưa đúng! (+0 điểm)";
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
                body: JSON.stringify({ mode })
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

    els.modeGrid.querySelectorAll(".mode-card").forEach((btn) => {
        btn.addEventListener("click", () => startGame(btn.dataset.mode));
    });

    async function initLobby() {
        try {
            const [health, summary] = await Promise.all([
                apiFetch("/api/health"),
                apiFetch("/api/questions/summary")
            ]);
            els.healthBadge.textContent = `Máy chủ: ${health.status}`;
            els.healthBadge.classList.add("ok");

            const counts = summary.activeCountsByType || {};
            for (const mode of Object.keys(MODE_LABELS)) {
                const count = counts[mode] ?? 0;
                const countEl = document.getElementById(`count-${mode}`);
                const cardEl = els.modeGrid.querySelector(`[data-mode="${mode}"]`);
                if (countEl) countEl.textContent = `${count} câu sẵn sàng`;
                if (cardEl) cardEl.disabled = count < summary.questionsPerSession;
            }
        } catch (err) {
            els.healthBadge.textContent = "Mất kết nối máy chủ";
            showToast(err.message);
        }
    }

    initLobby();
})();
