(() => {
  "use strict";

  const state = {
    selectedAvatar: "😀",
    selectedTopic: "ALL",
    catalog: null,
    user: null,
    currentRoom: null,
    milState: null,
    igState: null,
    vtvState: null,
    vtvChosenIdx: [],
    vtvTimerId: null,
    nncState: null,
    nncTimerId: null,
    cnState: null,
    cnWheelAngle: 0,
    cnSpinAnimId: null,
    soundEnabled: true,
    ws: null,
    wsReconnectTimer: null,
    inviteToken: new URLSearchParams(window.location.search).get("k") || ""
  };

  // ---- Lightweight Web Audio API sound effects (zero external files) ----
  let audioCtx = null;
  function playTone(freq, duration, type = "sine", volume = 0.08) {
    if (!state.soundEnabled) return;
    try {
      audioCtx = audioCtx || new (window.AudioContext || window.webkitAudioContext)();
      if (audioCtx.state === "suspended") audioCtx.resume();
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.type = type;
      osc.frequency.value = freq;
      gain.gain.value = volume;
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start();
      gain.gain.exponentialRampToValueAtTime(0.0001, audioCtx.currentTime + duration);
      osc.stop(audioCtx.currentTime + duration);
    } catch (_) {}
  }

  function sfxCorrect() {
    playTone(523.25, 0.14, "triangle", 0.09);
    setTimeout(() => playTone(659.25, 0.14, "triangle", 0.09), 90);
    setTimeout(() => playTone(783.99, 0.25, "triangle", 0.1), 180);
  }
  function sfxWrong() {
    playTone(220, 0.22, "sawtooth", 0.07);
    setTimeout(() => playTone(165, 0.3, "sawtooth", 0.06), 140);
  }
  function sfxClick() {
    playTone(620, 0.06, "sine", 0.05);
  }
  function sfxTick() {
    playTone(900, 0.035, "square", 0.03);
  }
  function sfxWheelTick() {
    playTone(540, 0.03, "triangle", 0.045);
  }
  function sfxTimeUp() {
    playTone(440, 0.18, "sawtooth", 0.07);
    setTimeout(() => playTone(330, 0.28, "sawtooth", 0.07), 160);
  }

  const $ = (id) => document.getElementById(id);

  function esc(raw) {
    return String(raw ?? "")
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  const ROOM_STORAGE_KEY = "nmv_room_code";

  function saveActiveRoomCode(roomCode) {
    try {
      if (roomCode) {
        sessionStorage.setItem(ROOM_STORAGE_KEY, roomCode);
        const url = new URL(window.location.href);
        url.searchParams.set("room", roomCode);
        window.history.replaceState({}, "", url.toString());
      } else {
        sessionStorage.removeItem(ROOM_STORAGE_KEY);
        const url = new URL(window.location.href);
        url.searchParams.delete("room");
        window.history.replaceState({}, "", url.toString());
      }
    } catch (_) {}
  }

  function getSavedRoomCode() {
    try {
      const fromUrl = new URLSearchParams(window.location.search).get("room");
      if (fromUrl && fromUrl.trim()) return fromUrl.trim().toUpperCase();
      const fromSession = sessionStorage.getItem(ROOM_STORAGE_KEY);
      if (fromSession && fromSession.trim()) return fromSession.trim().toUpperCase();
    } catch (_) {}
    return "";
  }

  function clearGameTimers() {
    if (state.vtvTimerId) {
      clearInterval(state.vtvTimerId);
      state.vtvTimerId = null;
    }
    if (state.nncTimerId) {
      clearInterval(state.nncTimerId);
      state.nncTimerId = null;
    }
    if (state.cnSpinAnimId) {
      cancelAnimationFrame(state.cnSpinAnimId);
      state.cnSpinAnimId = null;
    }
  }

  async function exitToLobby(skipConfirm = false) {
    const inActiveGame = ["millionaireView", "imageGuessView", "vtvView", "nhanhView", "cnView"]
      .some((id) => !$(id).classList.contains("hidden"));
    if (!skipConfirm && inActiveGame) {
      if (!window.confirm("Bạn chắc chắn muốn rời ván chơi và quay về sảnh?")) return;
    }
    const code = state.currentRoom && state.currentRoom.roomCode;
    clearGameTimers();
    disconnectSocket();
    saveActiveRoomCode("");
    state.currentRoom = null;
    state.milState = null;
    state.igState = null;
    state.vtvState = null;
    state.vtvChosenIdx = [];
    state.nncState = null;
    state.cnState = null;
    if (code) {
      await api(`/api/rooms/${encodeURIComponent(code)}/leave`, { method: "POST" }).catch(() => {});
    }
    showView("lobbyView");
    loadFamilyHistory();
  }

  function buildInviteUrl(roomCode) {
    const url = new URL(window.location.origin + "/");
    url.searchParams.set("room", roomCode);
    if (state.inviteToken) url.searchParams.set("k", state.inviteToken);
    return url.toString();
  }

  function showView(viewId) {
    ["gateView", "lobbyView", "roomView", "millionaireView", "imageGuessView", "vtvView", "nhanhView", "cnView"].forEach((id) => {
      $(id).classList.toggle("hidden", id !== viewId);
    });
    $("topbar").classList.toggle("hidden", viewId === "gateView");
  }

  function formatVnd(amount) {
    return (Number(amount || 0)).toLocaleString("vi-VN") + " đ";
  }

  function showError(elId, message) {
    const el = $(elId);
    if (!message) {
      el.textContent = "";
      el.classList.add("hidden");
      return;
    }
    el.textContent = message;
    el.classList.remove("hidden");
  }

  async function api(path, options = {}) {
    const res = await fetch(path, {
      credentials: "same-origin",
      headers: { "Content-Type": "application/json", ...(options.headers || {}) },
      ...options
    });
    if (res.status === 204) return null;
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
      throw new Error((data && data.message) || "Có lỗi xảy ra, vui lòng thử lại");
    }
    return data;
  }

  // ---- Minimal STOMP 1.2 client over native WebSocket (no external CDN needed) ----
  function connectRoomSocket(roomCode) {
    disconnectSocket();
    const proto = window.location.protocol === "https:" ? "wss:" : "ws:";
    const url = `${proto}//${window.location.host}/ws`;
    setWsBadge("Đang kết nối...", false);

    const ws = new WebSocket(url);
    state.ws = ws;

    ws.onopen = () => {
      ws.send("CONNECT\naccept-version:1.2\nhost:" + window.location.host + "\n\n\0");
    };

    ws.onmessage = (event) => {
      const frames = event.data.split("\0");
      for (const raw of frames) {
        if (!raw || raw === "\n") continue;
        if (raw.startsWith("CONNECTED")) {
          setWsBadge("● Trực tuyến", true);
          ws.send(`SUBSCRIBE\nid:room-sub\ndestination:/topic/room/${roomCode}\n\n\0`);
          ws.send(`SUBSCRIBE\nid:mil-sub\ndestination:/topic/room/${roomCode}/millionaire\n\n\0`);
          ws.send(`SUBSCRIBE\nid:ig-sub\ndestination:/topic/room/${roomCode}/image-guess\n\n\0`);
          ws.send(`SUBSCRIBE\nid:vtv-sub\ndestination:/topic/room/${roomCode}/vua-tieng-viet\n\n\0`);
          ws.send(`SUBSCRIBE\nid:nnc-sub\ndestination:/topic/room/${roomCode}/nhanh-nhu-chop\n\n\0`);
          ws.send(`SUBSCRIBE\nid:cn-sub\ndestination:/topic/room/${roomCode}/chiec-non\n\n\0`);
        } else if (raw.startsWith("MESSAGE")) {
          const splitIdx = raw.indexOf("\n\n");
          if (splitIdx !== -1) {
            try {
              const payload = JSON.parse(raw.slice(splitIdx + 2));
              if (raw.includes(`/topic/room/${roomCode}/millionaire`)) {
                const isHost = state.currentRoom && state.currentRoom.selfPlayerId === state.currentRoom.hostPlayerId;
                state.milState = { ...payload, isHostOrActivePlayer: isHost };
                renderMillionaire(state.milState);
                showView("millionaireView");
              } else if (raw.includes(`/topic/room/${roomCode}/image-guess`)) {
                const isHost = state.currentRoom && state.currentRoom.selfPlayerId === state.currentRoom.hostPlayerId;
                state.igState = { ...payload, isHost };
                renderImageGuess(state.igState);
                showView("imageGuessView");
              } else if (raw.includes(`/topic/room/${roomCode}/vua-tieng-viet`)) {
                const isHost = state.currentRoom && state.currentRoom.selfPlayerId === state.currentRoom.hostPlayerId;
                const qChanged = !state.vtvState || state.vtvState.roundNumber !== payload.roundNumber || state.vtvState.questionIndex !== payload.questionIndex;
                if (qChanged) state.vtvChosenIdx = [];
                state.vtvState = { ...payload, isHost };
                renderVtv(state.vtvState);
                showView("vtvView");
              } else if (raw.includes(`/topic/room/${roomCode}/nhanh-nhu-chop`)) {
                const isHost = state.currentRoom && state.currentRoom.selfPlayerId === state.currentRoom.hostPlayerId;
                const myNick = state.user && state.user.nickname;
                const isMyTurn = isHost || (myNick && payload.activePlayerNickname === myNick);
                state.nncState = { ...payload, isHost, isMyTurn };
                renderNhanh(state.nncState);
                showView("nhanhView");
              } else if (raw.includes(`/topic/room/${roomCode}/chiec-non`)) {
                const selfId = state.currentRoom && state.currentRoom.selfPlayerId;
                const isHost = state.currentRoom && selfId === state.currentRoom.hostPlayerId;
                state.cnState = { ...payload, isHost, isMyTurn: selfId && selfId === payload.activePlayerId };
                renderChiecNon(state.cnState);
                showView("cnView");
              } else {
                const selfId = state.currentRoom ? state.currentRoom.selfPlayerId : null;
                state.currentRoom = { ...payload, selfPlayerId: selfId || payload.selfPlayerId };
                if (state.currentRoom.status === "IN_PROGRESS" && state.currentRoom.gameMode === "MILLIONAIRE") {
                  loadMillionaireState(roomCode);
                } else if (state.currentRoom.status === "IN_PROGRESS" && state.currentRoom.gameMode === "IMAGE_GUESS") {
                  loadImageGuessState(roomCode);
                } else if (state.currentRoom.status === "IN_PROGRESS" && state.currentRoom.gameMode === "VUA_TIENG_VIET") {
                  loadVtvState(roomCode);
                } else if (state.currentRoom.status === "IN_PROGRESS" && state.currentRoom.gameMode === "NHANH_NHU_CHOP") {
                  loadNhanhState(roomCode);
                } else if (state.currentRoom.status === "IN_PROGRESS" && state.currentRoom.gameMode === "CHIEC_NON_KY_DIEU") {
                  loadChiecNonState(roomCode);
                } else {
                  renderRoom(state.currentRoom);
                }
              }
            } catch (err) {
              console.error("Failed to parse STOMP room update", err);
            }
          }
        }
      }
    };

    ws.onclose = () => {
      if (state.currentRoom && state.currentRoom.roomCode === roomCode) {
        setWsBadge("Mất kết nối — thử lại...", false);
        state.wsReconnectTimer = setTimeout(() => connectRoomSocket(roomCode), 2500);
      }
    };

    ws.onerror = () => ws.close();
  }

  function disconnectSocket() {
    if (state.wsReconnectTimer) {
      clearTimeout(state.wsReconnectTimer);
      state.wsReconnectTimer = null;
    }
    if (state.ws) {
      const ws = state.ws;
      state.ws = null;
      try {
        ws.close();
      } catch (_) {
        // ignore
      }
    }
  }

  function setWsBadge(text, live) {
    const badge = $("wsBadge");
    badge.textContent = text;
    badge.className = "ws-badge " + (live ? "ws-live" : "ws-connecting");
  }

  // ---- Catalog & Lobby Rendering ----
  async function loadCatalogAndShowLobby() {
    const catalog = await api("/api/family/catalog");
    state.catalog = catalog;
    $("brandTitle").textContent = catalog.familyTitle;
    $("gateTitle").textContent = catalog.familyTitle;

    renderTopicChips();
    renderGameCards();
    populateRoomTopicSelect();
    loadFamilyHistory();
    showView("lobbyView");
  }

  async function loadFamilyHistory() {
    const list = $("familyHistoryList");
    if (!list) return;
    try {
      const items = await api("/api/family/history");
      list.innerHTML = "";
      if (!items || !items.length) {
        list.innerHTML = `<li class="hint">Chưa có trận nào kết thúc. Cùng cả nhà chơi ván đầu tiên nhé!</li>`;
        return;
      }
      const modeNames = {
        MILLIONAIRE: "🏆 Ai là triệu phú",
        IMAGE_GUESS: "🖼️ Nhìn hình bắt chữ",
        VUA_TIENG_VIET: "📚 Vua Tiếng Việt",
        NHANH_NHU_CHOP: "⚡ Nhanh như chớp",
        CHIEC_NON_KY_DIEU: "🎡 Chiếc nón kỳ diệu"
      };
      items.forEach((h) => {
        const li = document.createElement("li");
        li.className = "player-item";
        const gameLabel = modeNames[h.gameMode] || h.gameMode;
        const scoreLabel = h.gameMode === "MILLIONAIRE" ? formatVnd(h.winnerScore) : `${h.winnerScore} đ`;
        li.innerHTML = `
          <div class="player-info"><span>${esc(gameLabel)}</span><span>·</span><strong>${esc(h.winnerNickname || "Cả nhà")}</strong></div>
          <span style="color:var(--gold-strong);font-weight:700;">${esc(scoreLabel)}</span>
        `;
        list.appendChild(li);
      });
    } catch (_) {
      list.innerHTML = `<li class="hint">Chưa tải được Bảng Vàng.</li>`;
    }
  }

  function renderTopicChips() {
    const container = $("topicChips");
    container.innerHTML = "";
    const allChip = document.createElement("button");
    allChip.type = "button";
    allChip.className = "chip" + (state.selectedTopic === "ALL" ? " active" : "");
    allChip.textContent = "🇻🇳 Tất cả chủ đề Việt Nam";
    allChip.onclick = () => {
      state.selectedTopic = "ALL";
      renderTopicChips();
    };
    container.appendChild(allChip);

    for (const topic of state.catalog.topics) {
      const chip = document.createElement("button");
      chip.type = "button";
      chip.className = "chip" + (state.selectedTopic === topic.code ? " active" : "");
      chip.textContent = `${topic.icon} ${topic.name}`;
      chip.onclick = () => {
        state.selectedTopic = topic.code;
        renderTopicChips();
      };
      container.appendChild(chip);
    }
  }

  function renderGameCards() {
    const grid = $("gamesGrid");
    grid.innerHTML = "";
    for (const game of state.catalog.games) {
      const card = document.createElement("article");
      card.className = "game-card";
      card.innerHTML = `
        <div>
          <div class="game-card-top">
            <span class="game-icon" aria-hidden="true">${esc(game.icon)}</span>
            <div>
              <h3>${esc(game.title)}</h3>
              <p>${esc(game.description)}</p>
            </div>
          </div>
          <div style="margin-top:12px;"><span class="game-badge">${esc(game.badge)}</span></div>
        </div>
        <button type="button" class="btn btn-primary btn-block">Tạo phòng chơi ngay</button>
      `;
      card.querySelector("button").onclick = () => createRoom(game.code);
      grid.appendChild(card);
    }
  }

  function populateRoomTopicSelect() {
    const sel = $("roomTopicSelect");
    sel.innerHTML = `<option value="ALL">🇻🇳 Tất cả chủ đề Việt Nam</option>`;
    for (const topic of state.catalog.topics) {
      const opt = document.createElement("option");
      opt.value = topic.code;
      opt.textContent = `${topic.icon} ${topic.name}`;
      sel.appendChild(opt);
    }
  }

  function topicLabel(code) {
    if (!code || code === "ALL") return "Tất cả chủ đề Việt Nam";
    const found = state.catalog && state.catalog.topics.find((t) => t.code === code);
    return found ? `${found.icon} ${found.name}` : code;
  }

  // ---- Room Actions ----
  async function createRoom(gameMode) {
    showError("lobbyError", "");
    try {
      const room = await api("/api/rooms", {
        method: "POST",
        body: JSON.stringify({
          gameMode,
          variant: "QUICK",
          topicFilter: state.selectedTopic
        })
      });
      enterRoomView(room);
    } catch (err) {
      showError("lobbyError", err.message);
    }
  }

  async function joinRoomByCode(code) {
    showError("lobbyError", "");
    try {
      const room = await api(`/api/rooms/${encodeURIComponent(code.trim().toUpperCase())}/join`, {
        method: "POST",
        body: JSON.stringify({})
      });
      enterRoomView(room);
    } catch (err) {
      showError("lobbyError", err.message);
    }
  }

  function enterRoomView(room) {
    state.currentRoom = room;
    saveActiveRoomCode(room.roomCode);
    const qrPanel = $("qrPanel");
    if (qrPanel) qrPanel.classList.add("hidden");
    connectRoomSocket(room.roomCode);
    if (room.status === "IN_PROGRESS" && room.gameMode === "MILLIONAIRE") {
      loadMillionaireState(room.roomCode);
    } else if (room.status === "IN_PROGRESS" && room.gameMode === "IMAGE_GUESS") {
      loadImageGuessState(room.roomCode);
    } else if (room.status === "IN_PROGRESS" && room.gameMode === "VUA_TIENG_VIET") {
      loadVtvState(room.roomCode);
    } else if (room.status === "IN_PROGRESS" && room.gameMode === "NHANH_NHU_CHOP") {
      loadNhanhState(room.roomCode);
    } else if (room.status === "IN_PROGRESS" && room.gameMode === "CHIEC_NON_KY_DIEU") {
      loadChiecNonState(room.roomCode);
    } else {
      renderRoom(room);
      showView("roomView");
    }
  }

  function renderRoom(room) {
    $("roomGameIcon").textContent = room.gameIcon;
    $("roomGameTitle").textContent = room.gameTitle;
    $("roomCodeDisplay").textContent = room.roomCode;
    $("roomVariantLabel").textContent = room.variant === "CLASSIC" ? "Bản chuẩn TV" : "Bản nhanh";
    $("roomTopicLabel").textContent = topicLabel(room.topicFilter);
    const isMillionaire = room.gameMode === "MILLIONAIRE";
    if ($("roomTableSettingRow")) {
      $("roomTableSettingRow").classList.toggle("hidden", isMillionaire);
    }
    if ($("roomTableControls")) {
      $("roomTableControls").classList.toggle("hidden", isMillionaire);
    }
    if ($("roomRandomNote")) {
      $("roomRandomNote").classList.toggle("hidden", !isMillionaire);
    }
    if ($("roomTableLabel")) {
      $("roomTableLabel").textContent = `Bàn ${room.tableNumber || 1}`;
    }
    $("playerCount").textContent = room.players.length;

    const isHost = room.selfPlayerId && room.selfPlayerId === room.hostPlayerId;
    $("startRoomBtn").classList.toggle("hidden", !isHost || room.status === "IN_PROGRESS");
    $("hostControls").classList.toggle("hidden", !isHost || room.status !== "LOBBY");
    $("guestWaitNote").classList.toggle("hidden", isHost);
    $("stagePlaceholder").classList.toggle("hidden", room.status !== "IN_PROGRESS");

    $("roomStatusText").textContent = room.status === "IN_PROGRESS"
      ? "Ván chơi đã bắt đầu!"
      : "Đang chờ mọi người vào phòng...";

    if ($("roomGameSelect")) $("roomGameSelect").value = room.gameMode;
    $("variantSelect").value = room.variant;
    $("roomTopicSelect").value = room.topicFilter;
    if (isHost && room.status === "LOBBY" && !isMillionaire) {
      loadRoomTables(room.gameMode, room.topicFilter, room.variant, room.tableNumber || 1);
    }

    const list = $("playerList");
    list.innerHTML = "";
    for (const p of room.players) {
      const li = document.createElement("li");
      li.className = "player-item" + (p.connected ? "" : " offline");
      const roleText = p.role === "HOST" ? "👑 Chủ phòng" : (p.connected ? "Sẵn sàng" : "Tạm rời");
      li.innerHTML = `
        <div class="player-info">
          <span>${esc(p.avatarEmoji)}</span>
          <span>${esc(p.nickname)}${p.id === room.selfPlayerId ? " (Bạn)" : ""}</span>
        </div>
        <span class="player-role">${esc(roleText)}</span>
      `;
      if (isHost && p.id !== room.hostPlayerId) {
        const kickBtn = document.createElement("button");
        kickBtn.type = "button";
        kickBtn.className = "kick-btn";
        kickBtn.textContent = "Mời ra";
        kickBtn.onclick = async () => {
          try {
            const updated = await api(`/api/rooms/${room.roomCode}/players/${p.id}`, { method: "DELETE" });
            state.currentRoom = updated;
            renderRoom(updated);
          } catch (err) {
            showError("roomError", err.message);
          }
        };
        li.querySelector(".player-role").appendChild(kickBtn);
      }
      list.appendChild(li);
    }
  }

  async function loadRoomTables(gameMode, topic, variant, selectedTable) {
    const sel = $("roomTableSelect");
    const meta = $("roomTableMeta");
    const label = $("roomTableLabel");
    if (!sel) return;
    try {
      const info = await api(`/api/family/tables?gameMode=${encodeURIComponent(gameMode)}&topic=${encodeURIComponent(topic || "ALL")}&variant=${encodeURIComponent(variant || "QUICK")}`);
      sel.innerHTML = "";
      const maxRender = Math.min(info.totalTables, 100);
      for (let t = 1; t <= maxRender; t++) {
        const opt = document.createElement("option");
        opt.value = String(t);
        opt.textContent = `Bàn ${t} (${info.tableSize} ${info.unitLabel})`;
        if (t === Number(selectedTable)) opt.selected = true;
        sel.appendChild(opt);
      }
      if (label) {
        label.textContent = `Bàn ${selectedTable || 1} (${info.tableSize} ${info.unitLabel})`;
      }
      if (meta) {
        meta.textContent = `Chủ đề này có ${info.totalQuestions} ${info.unitLabel} — chia thành ${info.totalTables} bàn không trùng nhau.`;
      }
    } catch (_) {}
  }

  async function updateRoomSettings() {
    if (!state.currentRoom) return;
    showError("roomError", "");
    try {
      const nextGame = $("roomGameSelect") ? $("roomGameSelect").value : state.currentRoom.gameMode;
      const nextTopic = $("roomTopicSelect").value;
      const topicChanged = nextTopic !== state.currentRoom.topicFilter || nextGame !== state.currentRoom.gameMode;
      const nextTable = topicChanged ? 1 : Number(($("roomTableSelect") && $("roomTableSelect").value) || 1);
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}`, {
        method: "PATCH",
        body: JSON.stringify({
          gameMode: nextGame,
          variant: $("variantSelect").value,
          topicFilter: nextTopic,
          tableNumber: nextTable
        })
      });
      state.currentRoom = updated;
      renderRoom(updated);
    } catch (err) {
      showError("roomError", err.message);
    }
  }

  if ($("roomTableSelect")) {
    $("roomTableSelect").addEventListener("change", updateRoomSettings);
  }

  function showPodium(title, entries) {
    const modal = $("podiumModal");
    if (!modal) return;
    $("podiumTitle").textContent = title;
    const list = $("podiumList");
    list.innerHTML = "";
    (entries || []).slice(0, 3).forEach((e, idx) => {
      const div = document.createElement("div");
      div.className = "podium-item" + (idx === 0 ? " rank-1" : "");
      const medal = idx === 0 ? "🥇" : idx === 1 ? "🥈" : "🥉";
      div.innerHTML = `<span>${medal} ${esc(e.avatar || "")} ${esc(e.name)}</span><span>${esc(e.scoreText)}</span>`;
      list.appendChild(div);
    });
    modal.classList.remove("hidden");
  }

  if ($("podiumCloseBtn")) {
    $("podiumCloseBtn").addEventListener("click", () => $("podiumModal").classList.add("hidden"));
  }
  if ($("podiumBackLobbyBtn")) {
    $("podiumBackLobbyBtn").addEventListener("click", async () => {
      $("podiumModal").classList.add("hidden");
      if (!state.currentRoom) return;
      try {
        const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/return-lobby`, { method: "POST" });
        state.currentRoom = updated;
        renderRoom(updated);
        showView("roomView");
      } catch (err) {
        showView("lobbyView");
      }
    });
  }
  if ($("roomGameSelect")) {
    $("roomGameSelect").addEventListener("change", updateRoomSettings);
  }

  // ---- Wire Events ----
  document.querySelectorAll(".avatar-opt").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".avatar-opt").forEach((b) => b.classList.remove("selected"));
      btn.classList.add("selected");
      state.selectedAvatar = btn.dataset.avatar;
    });
  });

  $("enterForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    showError("gateError", "");
    const btn = $("enterBtn");
    btn.disabled = true;
    try {
      const status = await api("/api/family/enter", {
        method: "POST",
        body: JSON.stringify({
          pin: $("pinInput").value.trim(),
          nickname: $("nicknameInput").value.trim(),
          avatarEmoji: state.selectedAvatar,
          inviteToken: state.inviteToken
        })
      });
      state.user = status;
      $("userAvatar").textContent = status.avatarEmoji;
      $("userName").textContent = status.nickname;
      await loadCatalogAndShowLobby();
      const pendingRoom = getSavedRoomCode();
      if (pendingRoom) {
        try {
          const room = await api(`/api/rooms/${encodeURIComponent(pendingRoom)}/join`, {
            method: "POST",
            body: JSON.stringify({})
          });
          enterRoomView(room);
        } catch (_) {
          saveActiveRoomCode("");
        }
      }
    } catch (err) {
      showError("gateError", err.message);
    } finally {
      btn.disabled = false;
    }
  });

  $("leaveBtn").addEventListener("click", async () => {
    clearGameTimers();
    disconnectSocket();
    saveActiveRoomCode("");
    await api("/api/family/leave", { method: "POST" }).catch(() => {});
    state.user = null;
    state.currentRoom = null;
    $("pinInput").value = "";
    showView("gateView");
  });

  $("soundToggleBtn").addEventListener("click", () => {
    state.soundEnabled = !state.soundEnabled;
    $("soundToggleBtn").textContent = state.soundEnabled ? "🔊" : "🔇";
    if (state.soundEnabled) sfxClick();
  });

  $("joinRoomForm").addEventListener("submit", (e) => {
    e.preventDefault();
    const code = $("roomCodeInput").value.trim();
    if (code) joinRoomByCode(code);
  });

  $("backToLobbyBtn").addEventListener("click", exitToLobby);

  $("copyCodeBtn").addEventListener("click", async () => {
    if (!state.currentRoom) return;
    try {
      await navigator.clipboard.writeText(state.currentRoom.roomCode);
      $("copyCodeBtn").textContent = "✅ Đã chép mã!";
      setTimeout(() => { $("copyCodeBtn").textContent = "📋 Sao chép mã"; }, 1800);
    } catch (_) {
      $("copyCodeBtn").textContent = state.currentRoom.roomCode;
    }
  });

  $("copyLinkBtn").addEventListener("click", async () => {
    if (!state.currentRoom) return;
    const link = buildInviteUrl(state.currentRoom.roomCode);
    try {
      await navigator.clipboard.writeText(link);
      $("copyLinkBtn").textContent = "✅ Đã chép link!";
      setTimeout(() => { $("copyLinkBtn").textContent = "🔗 Chép link mời"; }, 1800);
    } catch (_) {
      window.prompt("Sao chép link mời gia đình:", link);
    }
  });

  $("showQrBtn").addEventListener("click", () => {
    if (!state.currentRoom) return;
    const panel = $("qrPanel");
    const willShow = panel.classList.contains("hidden");
    if (willShow) {
      const link = buildInviteUrl(state.currentRoom.roomCode);
      $("qrImage").src = `https://api.qrserver.com/v1/create-qr-code/?size=200x200&data=${encodeURIComponent(link)}`;
      $("qrLinkText").textContent = link;
    }
    panel.classList.toggle("hidden", !willShow);
  });

  $("startRoomBtn").addEventListener("click", async () => {
    if (!state.currentRoom) return;
    showError("roomError", "");
    try {
      if (state.currentRoom.gameMode === "MILLIONAIRE") {
        const mil = await api(`/api/rooms/${state.currentRoom.roomCode}/millionaire/start`, { method: "POST" });
        state.milState = mil;
        renderMillionaire(mil);
        showView("millionaireView");
      } else if (state.currentRoom.gameMode === "IMAGE_GUESS") {
        const ig = await api(`/api/rooms/${state.currentRoom.roomCode}/image-guess/start`, { method: "POST" });
        state.igState = ig;
        renderImageGuess(ig);
        showView("imageGuessView");
      } else if (state.currentRoom.gameMode === "VUA_TIENG_VIET") {
        const vtv = await api(`/api/rooms/${state.currentRoom.roomCode}/vua-tieng-viet/start`, { method: "POST" });
        state.vtvChosenIdx = [];
        state.vtvState = vtv;
        renderVtv(vtv);
        showView("vtvView");
      } else if (state.currentRoom.gameMode === "NHANH_NHU_CHOP") {
        const nnc = await api(`/api/rooms/${state.currentRoom.roomCode}/nhanh-nhu-chop/start`, { method: "POST" });
        state.nncState = nnc;
        renderNhanh(nnc);
        showView("nhanhView");
      } else if (state.currentRoom.gameMode === "CHIEC_NON_KY_DIEU") {
        const cn = await api(`/api/rooms/${state.currentRoom.roomCode}/chiec-non/start`, { method: "POST" });
        state.cnState = cn;
        renderChiecNon(cn);
        showView("cnView");
      } else {
        const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/start`, { method: "POST" });
        state.currentRoom = updated;
        renderRoom(updated);
      }
    } catch (err) {
      showError("roomError", err.message);
    }
  });

  // ---- Millionaire Broadcast Studio Engine (Web Audio SFX + Vietnamese MC Voice + 30s Timer) ----
  const milStudio = {
    voiceOn: true,
    audioOn: true,
    pendingChoice: null,
    submitting: false,
    lastSpokenKey: "",
    timerId: null,
    timerSec: 0,
    audioCtx: null,
    droneGain: null,
    ensureCtx() {
      if (!this.audioOn) return null;
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return null;
      if (!this.audioCtx) this.audioCtx = new AC();
      if (this.audioCtx.state === "suspended") this.audioCtx.resume().catch(() => {});
      return this.audioCtx;
    },
    tone(freq, startOffset, dur, type = "triangle", gainVal = 0.09, endFreq = null) {
      const ctx = this.ensureCtx();
      if (!ctx) return;
      const t = ctx.currentTime + startOffset;
      const osc = ctx.createOscillator();
      const g = ctx.createGain();
      osc.type = type;
      osc.frequency.setValueAtTime(freq, t);
      if (endFreq) osc.frequency.exponentialRampToValueAtTime(endFreq, t + dur);
      g.gain.setValueAtTime(0.0001, t);
      g.gain.linearRampToValueAtTime(gainVal, t + 0.02);
      g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
      osc.connect(g);
      g.connect(ctx.destination);
      osc.start(t);
      osc.stop(t + dur + 0.04);
    },
    playLockIn() {
      this.tone(196, 0, 0.35, "sawtooth", 0.05);
      this.tone(293.66, 0.04, 0.45, "triangle", 0.08);
      this.tone(440, 0.08, 0.5, "sine", 0.06);
    },
    playCorrect(isMilestone) {
      if (isMilestone) {
        [392, 493.88, 587.33, 783.99, 987.77].forEach((f, i) => this.tone(f, i * 0.09, 0.65, "triangle", 0.09));
      } else {
        [392, 523.25, 659.25].forEach((f, i) => this.tone(f, i * 0.07, 0.45, "triangle", 0.08));
      }
    },
    playWrong() {
      this.tone(220, 0, 0.5, "sawtooth", 0.07, 130.81);
      this.tone(155.56, 0.12, 0.65, "sawtooth", 0.06, 98);
    },
    playFiftyFifty() {
      this.tone(900, 0, 0.18, "sawtooth", 0.06, 180);
      this.tone(600, 0.1, 0.22, "triangle", 0.06, 120);
    },
    playTick(urgent) {
      this.tone(urgent ? 1046.5 : 784, 0, 0.06, "square", urgent ? 0.05 : 0.03);
    },
    speak(text, interrupt = true) {
      if (!this.voiceOn || !("speechSynthesis" in window) || !text) return;
      try {
        if (interrupt) window.speechSynthesis.cancel();
        const u = new SpeechSynthesisUtterance(text);
        u.lang = "vi-VN";
        u.rate = 0.98;
        u.pitch = 1.0;
        const voices = window.speechSynthesis.getVoices();
        const vi = voices.find((v) => v.lang && v.lang.toLowerCase().startsWith("vi"));
        if (vi) u.voice = vi;
        window.speechSynthesis.speak(u);
      } catch (_) {}
    },
    stopSpeech() {
      if ("speechSynthesis" in window) {
        try { window.speechSynthesis.cancel(); } catch (_) {}
      }
    },
    startTimer(seconds = 30) {
      this.stopTimer();
      this.timerSec = seconds;
      const badge = $("milTimerBadge");
      const secEl = $("milTimerSec");
      if (!badge || !secEl) return;
      badge.classList.remove("hidden", "urgent");
      secEl.textContent = String(this.timerSec);
      this.timerId = window.setInterval(() => {
        this.timerSec -= 1;
        if (this.timerSec <= 0) {
          this.stopTimer();
          this.speak("Đã hết 30 giây trợ giúp!");
          return;
        }
        secEl.textContent = String(this.timerSec);
        if (this.timerSec <= 10) badge.classList.add("urgent");
        this.playTick(this.timerSec <= 10);
      }, 1000);
    },
    stopTimer() {
      if (this.timerId) {
        clearInterval(this.timerId);
        this.timerId = null;
      }
      const badge = $("milTimerBadge");
      if (badge) badge.classList.add("hidden", "urgent");
    },
    resetAll() {
      this.pendingChoice = null;
      this.submitting = false;
      this.lastSpokenKey = "";
      this.stopTimer();
      this.stopSpeech();
    }
  };

  if ($("milVoiceToggle")) {
    $("milVoiceToggle").addEventListener("click", () => {
      milStudio.voiceOn = !milStudio.voiceOn;
      $("milVoiceToggle").classList.toggle("active", milStudio.voiceOn);
      $("milVoiceToggle").textContent = milStudio.voiceOn ? "🎙️ MC đọc: BẬT" : "🎙️ MC đọc: TẮT";
      if (!milStudio.voiceOn) milStudio.stopSpeech();
    });
  }
  if ($("milAudioToggle")) {
    $("milAudioToggle").addEventListener("click", () => {
      milStudio.audioOn = !milStudio.audioOn;
      $("milAudioToggle").classList.toggle("active", milStudio.audioOn);
      $("milAudioToggle").textContent = milStudio.audioOn ? "🎵 Âm thanh: BẬT" : "🎵 Âm thanh: TẮT";
    });
  }
  if ($("milConfirmLockBtn")) {
    $("milConfirmLockBtn").addEventListener("click", () => {
      if (milStudio.pendingChoice) {
        const chosen = milStudio.pendingChoice;
        milStudio.pendingChoice = null;
        if ($("milConfirmBar")) $("milConfirmBar").classList.add("hidden");
        submitMillionaireAnswer(chosen);
      }
    });
  }
  if ($("milConfirmCancelBtn")) {
    $("milConfirmCancelBtn").addEventListener("click", () => {
      milStudio.pendingChoice = null;
      if ($("milConfirmBar")) $("milConfirmBar").classList.add("hidden");
      if (state.milState) renderMillionaire(state.milState);
    });
  }
  if ($("milExitBtn")) {
    $("milExitBtn").addEventListener("click", () => milStudio.resetAll());
  }

  // ---- Millionaire Stage Logic ----
  async function loadMillionaireState(roomCode) {
    try {
      const mil = await api(`/api/rooms/${roomCode}/millionaire`);
      state.milState = mil;
      renderMillionaire(mil);
      showView("millionaireView");
    } catch (_) {
      // Wait for host broadcast
    }
  }

  function renderMillionaire(m) {
    $("milRoomCode").textContent = m.roomCode;
    $("milSafePrize").textContent = formatVnd(m.guaranteedPrize);
    $("milQNum").textContent = m.currentIndex + 1;
    $("milQTotal").textContent = m.totalQuestions;
    $("milQPrize").textContent = formatVnd(m.prizeLadder[m.currentIndex]);
    $("milQuestionText").textContent = m.questionText;

    const active = m.isHostOrActivePlayer;
    const isQuestion = m.phase === "QUESTION";

    // Lifelines
    $("ll5050").disabled = !active || !isQuestion || m.lifelines.fiftyFiftyUsed;
    $("llPhone").disabled = !active || !isQuestion || m.lifelines.phoneFriendUsed;
    $("llCompanion").disabled = !active || !isQuestion || m.lifelines.companionUsed;
    $("llWise").disabled = !active || !isQuestion || m.lifelines.wisePanelUsed || !m.lifelines.wisePanelUnlocked;
    $("llWise").title = m.lifelines.wisePanelUnlocked ? "" : "Mở từ câu số 6";
    $("milWalkAwayBtn").disabled = !active || !isQuestion;

    // Hint Banner
    if (m.hintBanner) {
      $("milHintBanner").textContent = m.hintBanner;
      $("milHintBanner").classList.remove("hidden");
    } else {
      $("milHintBanner").classList.add("hidden");
    }

    // Audience Vote Bars
    const showVote = m.audienceVote && (m.audienceVote.active || m.audienceVote.totalVotes > 0);
    $("milVotePanel").classList.toggle("hidden", !showVote);
    if (showVote) {
      $("milVoteTotal").textContent = m.audienceVote.totalVotes === 100 && !m.audienceVote.active
        ? "mô phỏng"
        : m.audienceVote.totalVotes + " lượt";
      const bars = $("milVoteBars");
      bars.innerHTML = "";
      ["A", "B", "C", "D"].forEach((lbl) => {
        const pct = m.audienceVote.percentages[lbl] || 0;
        const col = document.createElement("div");
        col.className = "vote-bar-col";
        col.innerHTML = `
          <span>${pct}%</span>
          <div class="vote-bar-track"><div class="vote-bar-fill" style="height:${pct}%"></div></div>
          <strong>${lbl}</strong>
        `;
        bars.appendChild(col);
      });
      $("milAudienceButtons").classList.toggle("hidden", active || !m.audienceVote.active);
    }

    // Choices (2-step Final Answer lock-in on active player turn!)
    const choicesWrap = $("milChoices");
    choicesWrap.innerHTML = "";
    if (!isQuestion || !active) {
      milStudio.pendingChoice = null;
      if ($("milConfirmBar")) $("milConfirmBar").classList.add("hidden");
    }
    m.choices.forEach((c) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "mil-choice-btn";
      if (c.eliminated) btn.classList.add("eliminated");
      if (isQuestion && milStudio.pendingChoice === c.label && !c.eliminated) {
        btn.classList.add("locked");
      }
      if (m.correctChoice && c.label === m.correctChoice) btn.classList.add("correct");
      else if (m.correctChoice && c.label === m.selectedChoice && m.selectedChoice !== m.correctChoice) {
        btn.classList.add("wrong");
      }
      btn.disabled = !active || !isQuestion || c.eliminated || milStudio.submitting;
      btn.innerHTML = `<span class="mil-choice-label">${esc(c.label)}:</span><span>${esc(c.text)}</span>`;
      btn.onclick = () => {
        if (milStudio.submitting) return;
        if (milStudio.pendingChoice === c.label) {
          milStudio.pendingChoice = null;
          if ($("milConfirmBar")) $("milConfirmBar").classList.add("hidden");
          submitMillionaireAnswer(c.label);
        } else {
          milStudio.pendingChoice = c.label;
          milStudio.playLockIn();
          if ($("milConfirmText")) {
            $("milConfirmText").innerHTML = `Phương án <strong>${esc(c.label)}</strong> — đây là câu trả lời cuối cùng của bạn chứ?`;
          }
          if ($("milConfirmBar")) $("milConfirmBar").classList.remove("hidden");
          milStudio.speak(`Phương án ${c.label}. Đây là câu trả lời cuối cùng của bạn chưa?`);
          renderMillionaire(m);
        }
      };
      choicesWrap.appendChild(btn);
    });

    // Auto-read each new question once via Vietnamese MC voice
    const qKey = `${m.roomCode}-${m.currentIndex}-${m.phase}`;
    if (isQuestion && milStudio.lastSpokenKey !== qKey) {
      milStudio.lastSpokenKey = qKey;
      milStudio.stopTimer();
      const readChoices = m.choices.map((c) => `${c.label}: ${c.text}`).join(". ");
      milStudio.speak(`Câu hỏi số ${m.currentIndex + 1}, trị giá ${formatVnd(m.prizeLadder[m.currentIndex])}. ${m.questionText}. ${readChoices}`);
    }

    // Feedback & End State
    const fb = $("milFeedback");
    if (isQuestion) {
      fb.classList.add("hidden");
    } else {
      fb.classList.remove("hidden");
      let title = "";
      if (m.phase === "REVEALED") title = "🎉 Chính xác! Tuyệt vời!";
      else if (m.phase === "WON") title = `🏆 XUẤT SẮC! Bạn giành giải thưởng cao nhất ${formatVnd(m.finalPrize)}!`;
      else if (m.phase === "WALKED_AWAY") title = `🏳️ Dừng cuộc chơi an toàn với ${formatVnd(m.finalPrize)}`;
      else title = `😢 Rất tiếc! Bạn ra về với mốc an toàn ${formatVnd(m.finalPrize)}`;
      $("milFeedbackTitle").textContent = title;
      $("milExplanation").textContent = m.explanation || "";
      $("milNextBtn").classList.toggle("hidden", !active || m.phase !== "REVEALED");
      const finished = ["WON", "LOST", "WALKED_AWAY"].includes(m.phase);
      $("milRestartBtn").classList.toggle("hidden", !active || !finished);
    }

    $("milSpectatorNote").classList.toggle("hidden", active);

    // Prize Ladder
    const ladder = $("milLadderList");
    ladder.innerHTML = "";
    m.prizeLadder.forEach((prize, idx) => {
      const qNo = idx + 1;
      const li = document.createElement("li");
      li.className = "ladder-item";
      if (m.safeMilestones.includes(qNo)) li.classList.add("safe");
      if (idx === m.currentIndex) li.classList.add("current");
      else if (idx < m.currentIndex) li.classList.add("passed");
      li.innerHTML = `<span>${qNo}${m.safeMilestones.includes(qNo) ? " ★" : ""}</span><span>${formatVnd(prize)}</span>`;
      ladder.appendChild(li);
    });
  }

  async function submitMillionaireAnswer(choice) {
    if (!state.currentRoom || milStudio.submitting) return;
    milStudio.submitting = true;
    // Immediately disable choice & confirm buttons to prevent double-submit 409
    document.querySelectorAll(".mil-choice-btn, #milConfirmLockBtn, #milConfirmCancelBtn").forEach((el) => {
      el.disabled = true;
    });
    showError("milError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/millionaire/answer`, {
        method: "POST",
        body: JSON.stringify({ choice })
      });
      milStudio.stopTimer();
      if (updated.phase === "LOST") {
        milStudio.playWrong();
        sfxWrong();
        milStudio.speak(`Rất tiếc! Đáp án chính xác là ${updated.correctChoice}. Bạn ra về với ${formatVnd(updated.finalPrize)}.`);
      } else {
        const isSafe = updated.safeMilestones.includes(updated.currentIndex + 1) || updated.phase === "WON";
        milStudio.playCorrect(isSafe);
        sfxCorrect();
        if (updated.phase === "WON") {
          milStudio.speak(`Chúc mừng! Bạn đã trở thành triệu phú với giải thưởng ${formatVnd(updated.finalPrize)}!`);
        } else if (isSafe) {
          milStudio.speak(`Chính xác! Chúc mừng bạn đã vượt qua mốc an toàn với ${formatVnd(updated.guaranteedPrize)}!`);
        } else {
          milStudio.speak("Chính xác! Xin chúc mừng!");
        }
      }
      state.milState = updated;
      renderMillionaire(updated);
    } catch (err) {
      // If state was already changed on server (e.g. duplicate click / stale tab), resync cleanly
      await loadMillionaireState(state.currentRoom.roomCode);
      showError("milError", err.message);
    } finally {
      milStudio.submitting = false;
      if (state.milState) renderMillionaire(state.milState);
    }
  }

  async function callMilAction(path, body) {
    if (!state.currentRoom) return;
    showError("milError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/millionaire/${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined
      });
      if (path === "lifeline" && body) {
        if (body.type === "FIFTY_FIFTY") {
          milStudio.playFiftyFifty();
          milStudio.speak("Máy tính đã loại bỏ hai phương án sai!");
        } else if (body.type === "PHONE_FRIEND") {
          milStudio.playLockIn();
          milStudio.startTimer(30);
          milStudio.speak("Bạn có 30 giây gọi điện thoại cho người thân!");
        } else if (body.type === "WISE_PANEL") {
          milStudio.playLockIn();
          milStudio.startTimer(30);
          milStudio.speak("Xin mời hai nhà thông thái tư vấn trong 30 giây!");
        } else if (body.type === "COMPANION") {
          milStudio.playLockIn();
          milStudio.speak("Mời người đồng hành và cả nhà cùng bình chọn trợ giúp!");
        }
      } else if (path === "walk-away") {
        milStudio.stopTimer();
        milStudio.speak(`Bạn đã chọn dừng cuộc chơi và giữ vững ${formatVnd(updated.finalPrize)}!`);
      }
      state.milState = updated;
      renderMillionaire(updated);
    } catch (err) {
      showError("milError", err.message);
    }
  }

  document.querySelectorAll("[data-ll]").forEach((btn) => {
    btn.addEventListener("click", () => callMilAction("lifeline", { type: btn.dataset.ll }));
  });
  document.querySelectorAll("[data-vote]").forEach((btn) => {
    btn.addEventListener("click", () => callMilAction("vote", { choice: btn.dataset.vote }));
  });
  $("milWalkAwayBtn").addEventListener("click", () => {
    if (window.confirm("Bạn chắc chắn muốn dừng cuộc chơi và giữ mức thưởng hiện tại?")) {
      callMilAction("walk-away");
    }
  });
  $("milNextBtn").addEventListener("click", () => callMilAction("next"));
  $("milRestartBtn").addEventListener("click", () => callMilAction("start"));
  $("milExitBtn").addEventListener("click", exitToLobby);

  // ---- Image Guess Stage Logic (Nhìn hình bắt chữ) ----
  async function loadImageGuessState(roomCode) {
    try {
      const ig = await api(`/api/rooms/${roomCode}/image-guess`);
      state.igState = ig;
      renderImageGuess(ig);
      showView("imageGuessView");
    } catch (_) {
      // Wait for host broadcast
    }
  }

  function renderImageGuess(ig) {
    $("igRoomCode").textContent = ig.roomCode;
    $("igRoundLabel").textContent = ig.roundLabel;
    $("igQNum").textContent = ig.currentIndex + 1;
    $("igQTotal").textContent = ig.totalQuestions;
    $("igPrompt").textContent = ig.promptText || "";
    $("igImage").src = ig.imagePath;
    $("igMask").textContent = ig.phase === "PLAYING" ? ig.letterMask : (ig.correctAnswer || "").toUpperCase();

    const playing = ig.phase === "PLAYING";
    $("igGuessInput").disabled = !playing;
    $("igGuessBtn").disabled = !playing;
    $("igHostBar").classList.toggle("hidden", !ig.isHost || !playing);
    $("igHintBtn").disabled = ig.hintShown;

    if (ig.hintShown && ig.hintText) {
      $("igHintBanner").textContent = "💡 Gợi ý: " + ig.hintText;
      $("igHintBanner").classList.remove("hidden");
    } else {
      $("igHintBanner").classList.add("hidden");
    }

    const fb = $("igFeedback");
    if (playing) {
      fb.classList.add("hidden");
    } else {
      fb.classList.remove("hidden");
      if (ig.winnerNickname) {
        $("igFeedbackTitle").textContent = `🎉 Chúc mừng ${ig.winnerNickname}!`;
      } else {
        $("igFeedbackTitle").textContent = ig.phase === "FINISHED"
          ? "🏁 Kết thúc ván chơi!"
          : "⏭ Đáp án của hình này là:";
      }
      $("igAnswerReveal").textContent = ig.correctAnswer || "";
      $("igExplanation").textContent = ig.explanation || "";
      $("igNextBtn").classList.toggle("hidden", !ig.isHost || ig.phase !== "REVEALED");
      $("igRestartBtn").classList.toggle("hidden", !ig.isHost || ig.phase !== "FINISHED");
    }

    // Scoreboard
    const sb = $("igScoreboard");
    sb.innerHTML = "";
    ig.scoreboard.forEach((p, idx) => {
      const li = document.createElement("li");
      li.className = "player-item";
      const medal = idx === 0 ? "🥇" : idx === 1 ? "🥈" : idx === 2 ? "🥉" : `${idx + 1}.`;
      li.innerHTML = `
        <div class="player-info"><span>${medal}</span><span>${esc(p.avatarEmoji)}</span><span>${esc(p.nickname)}</span></div>
        <strong style="color:var(--gold-strong)">${p.score} đ</strong>
      `;
      sb.appendChild(li);
    });

    // Recent guesses
    const gl = $("igGuessList");
    gl.innerHTML = "";
    if (!ig.recentGuesses.length) {
      gl.innerHTML = `<li class="hint">Chưa có ai đoán hình này. Nhanh tay nào!</li>`;
    } else {
      ig.recentGuesses.forEach((g) => {
        const li = document.createElement("li");
        li.className = "ig-guess-item" + (g.correct ? " correct" : g.nearMatch ? " near" : "");
        const tag = g.correct ? " ✅" : g.nearMatch ? " (gần đúng)" : "";
        li.innerHTML = `<span>${esc(g.avatarEmoji)} <strong>${esc(g.nickname)}:</strong> ${esc(g.text)}${tag}</span>`;
        if (ig.isHost && playing && !g.correct) {
          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "ig-approve-btn";
          btn.textContent = "Tính đúng!";
          btn.onclick = () => callIgAction("approve", { playerId: g.playerId });
          li.appendChild(btn);
        }
        gl.appendChild(li);
      });
    }
  }

  async function callIgAction(path, body) {
    if (!state.currentRoom) return;
    showError("igError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/image-guess/${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined
      });
      state.igState = updated;
      renderImageGuess(updated);
    } catch (err) {
      showError("igError", err.message);
    }
  }

  $("igGuessForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const val = $("igGuessInput").value.trim();
    if (!val) return;
    await callIgAction("guess", { answer: val });
    $("igGuessInput").value = "";
  });
  $("igHintBtn").addEventListener("click", () => callIgAction("hint"));
  $("igSkipBtn").addEventListener("click", () => callIgAction("skip"));
  $("igNextBtn").addEventListener("click", () => callIgAction("next"));
  $("igRestartBtn").addEventListener("click", () => callIgAction("start"));
  $("igExitBtn").addEventListener("click", exitToLobby);

  // ---- Vua Tiếng Việt Stage Logic ----
  async function loadVtvState(roomCode) {
    try {
      const vtv = await api(`/api/rooms/${roomCode}/vua-tieng-viet`);
      state.vtvState = vtv;
      renderVtv(vtv);
      showView("vtvView");
    } catch (_) {
      // Wait for host broadcast
    }
  }

  function renderVtv(v) {
    $("vtvRoomCode").textContent = v.roomCode;
    $("vtvPointBadge").textContent = `+${v.possiblePoints} điểm`;

    // Live countdown timer for timed rounds (R1: 90s, R2/R4: 60s)
    if (state.vtvTimerId) clearInterval(state.vtvTimerId);
    if (v.phase === "PLAYING" && v.roundDurationSeconds > 0 && v.roundStartedAt) {
      $("vtvTimerPill").classList.remove("hidden");
      const endMs = new Date(v.roundStartedAt).getTime() + v.roundDurationSeconds * 1000;
      const tickVtv = () => {
        const remain = Math.max(0, Math.floor((endMs - Date.now()) / 1000));
        const mm = String(Math.floor(remain / 60)).padStart(2, "0");
        const ss = String(remain % 60).padStart(2, "0");
        const nextText = `${mm}:${ss}`;
        if ($("vtvTimer").textContent !== nextText && remain > 0 && remain <= 10) {
          sfxTick();
        }
        $("vtvTimer").textContent = nextText;
        if (remain <= 0) {
          clearInterval(state.vtvTimerId);
          sfxTimeUp();
        }
      };
      tickVtv();
      state.vtvTimerId = setInterval(tickVtv, 500);
    } else {
      $("vtvTimerPill").classList.add("hidden");
    }
    $("vtvRoundTitle").textContent = v.roundTitle;
    $("vtvRoundSub").textContent = v.roundSubtitle;
    $("vtvQNum").textContent = v.questionIndex + 1;
    $("vtvQTotal").textContent = v.totalQuestionsInRound;
    $("vtvPrompt").textContent = v.prompt;
    $("vtvHint").textContent = v.subHint || "";

    document.querySelectorAll(".vtv-step").forEach((el) => {
      const r = Number(el.dataset.r);
      el.classList.toggle("active", r === v.roundNumber);
      el.classList.toggle("done", r < v.roundNumber || v.phase === "FINISHED");
    });

    const playing = v.phase === "PLAYING";
    const isScramble = v.roundNumber === 3 && Array.isArray(v.scrambledTokens);
    $("vtvScrambleArea").classList.toggle("hidden", !isScramble || !playing);
    $("vtvAnswerForm").classList.toggle("hidden", isScramble || !playing);
    $("vtvHostBar").classList.toggle("hidden", !v.isHost || !playing);

    if (isScramble && playing) {
      renderVtvTiles(v.scrambledTokens);
    }

    const fb = $("vtvFeedback");
    if (playing) {
      fb.classList.add("hidden");
    } else {
      fb.classList.remove("hidden");
      if (v.phase === "FINISHED") {
        $("vtvFeedbackTitle").textContent = `👑 Vinh danh Vua Tiếng Việt: ${v.championNickname || "Cả nhà"}!`;
      } else if (v.phase === "ROUND_SUMMARY") {
        $("vtvFeedbackTitle").textContent = `🎉 Kết thúc ${v.roundTitle}! Sang vòng mới điểm sẽ reset về 0.`;
      } else {
        $("vtvFeedbackTitle").textContent = v.lastWinnerText || "Đáp án:";
      }
      $("vtvAnswerReveal").textContent = v.correctAnswer || "";
      $("vtvExplanation").textContent = v.explanation || "";
      $("vtvNextBtn").classList.toggle("hidden", !v.isHost || v.phase === "FINISHED");
      $("vtvRestartBtn").classList.toggle("hidden", !v.isHost || v.phase !== "FINISHED");
    }

    const sb = $("vtvScoreboard");
    sb.innerHTML = "";
    v.scoreboard.forEach((p, idx) => {
      const li = document.createElement("li");
      li.className = "player-item";
      li.innerHTML = `
        <div class="player-info"><span>${idx === 0 ? "🥇" : `${idx + 1}.`}</span><span>${esc(p.avatarEmoji)}</span><span>${esc(p.nickname)}</span></div>
        <strong style="color:var(--gold-strong)">${p.roundScore} đ ${p.totalWins > 0 ? `(👑×${p.totalWins})` : ""}</strong>
      `;
      sb.appendChild(li);
    });
  }

  function renderVtvTiles(tokens) {
    const tray = $("vtvChosenTray");
    const pool = $("vtvTokenPool");
    tray.innerHTML = "";
    pool.innerHTML = "";

    state.vtvChosenIdx.forEach((tokIdx) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "vtv-tile chosen";
      btn.textContent = tokens[tokIdx];
      btn.onclick = () => {
        state.vtvChosenIdx = state.vtvChosenIdx.filter((i) => i !== tokIdx);
        renderVtvTiles(tokens);
      };
      tray.appendChild(btn);
    });

    tokens.forEach((word, idx) => {
      if (state.vtvChosenIdx.includes(idx)) return;
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "vtv-tile";
      btn.textContent = word;
      btn.onclick = () => {
        state.vtvChosenIdx.push(idx);
        renderVtvTiles(tokens);
      };
      pool.appendChild(btn);
    });
  }

  async function callVtvAction(path, body) {
    if (!state.currentRoom) return;
    showError("vtvError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/vua-tieng-viet/${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined
      });
      if (path === "next" || path === "start") state.vtvChosenIdx = [];
      state.vtvState = updated;
      renderVtv(updated);
    } catch (err) {
      showError("vtvError", err.message);
    }
  }

  $("vtvAnswerForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const val = $("vtvAnswerInput").value.trim();
    if (!val) return;
    await callVtvAction("answer", { answer: val });
    $("vtvAnswerInput").value = "";
  });
  $("vtvClearTilesBtn").addEventListener("click", () => {
    state.vtvChosenIdx = [];
    if (state.vtvState && state.vtvState.scrambledTokens) renderVtvTiles(state.vtvState.scrambledTokens);
  });
  $("vtvSubmitTilesBtn").addEventListener("click", async () => {
    if (!state.vtvState || !state.vtvState.scrambledTokens) return;
    const sentence = state.vtvChosenIdx.map((i) => state.vtvState.scrambledTokens[i]).join(" ");
    await callVtvAction("answer", { answer: sentence });
  });
  $("vtvSkipBtn").addEventListener("click", () => callVtvAction("skip"));
  $("vtvNextBtn").addEventListener("click", () => callVtvAction("next"));
  $("vtvRestartBtn").addEventListener("click", () => callVtvAction("start"));
  $("vtvExitBtn").addEventListener("click", exitToLobby);

  // ---- Nhanh như chớp Stage Logic ----
  async function loadNhanhState(roomCode) {
    try {
      const nnc = await api(`/api/rooms/${roomCode}/nhanh-nhu-chop`);
      state.nncState = nnc;
      renderNhanh(nnc);
      showView("nhanhView");
    } catch (_) {}
  }

  function renderNhanh(n) {
    $("nncQNum").textContent = n.currentIndex + 1;
    $("nncQTotal").textContent = n.totalQuestions;
    $("nncBest").textContent = n.bestStreak;
    $("nncTurnPlayer").textContent = n.activePlayerNickname || "-";
    $("nncQuestionText").textContent = n.phase === "FINISHED"
      ? `🎉 Kết thúc! Chuỗi đúng liên tiếp dài nhất của bạn: ${n.bestStreak} / 10 điểm`
      : n.questionText;

    const playing = n.phase === "PLAYING";
    const canAnswer = Boolean(n.isMyTurn || n.isHost);
    const wrap = $("nncChoices");
    wrap.innerHTML = "";
    if (playing) {
      n.choices.forEach((c) => {
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "mil-choice-btn";
        btn.disabled = !canAnswer;
        btn.innerHTML = `<span class="mil-choice-label">${esc(c.label)}:</span><span>${esc(c.text)}</span>`;
        btn.onclick = () => callNncAction("answer", { choice: c.label });
        wrap.appendChild(btn);
      });
    }

    if (n.lastFeedback) {
      $("nncFeedback").textContent = n.lastFeedback;
      $("nncFeedback").classList.remove("hidden");
    } else {
      $("nncFeedback").classList.add("hidden");
    }
    $("nncRestartBtn").classList.toggle("hidden", !n.isHost || playing);

    const slope = $("nncSlope");
    slope.innerHTML = "";
    for (let s = 0; s <= 10; s++) {
      const li = document.createElement("li");
      li.className = "nnc-step";
      if (s === n.currentStep) li.classList.add("active");
      else if (s < n.currentStep) li.classList.add("reached");
      li.innerHTML = `<span>Nấc ${s}</span><span>${s === 10 ? "🏆" : s === 0 ? "Đáy dốc" : ""}</span>`;
      slope.appendChild(li);
    }

    if (state.nncTimerId) clearInterval(state.nncTimerId);
    if (playing && n.deadlineAt) {
      const tick = () => {
        const remain = Math.max(0, Math.floor((new Date(n.deadlineAt).getTime() - Date.now()) / 1000));
        const mm = String(Math.floor(remain / 60)).padStart(2, "0");
        const ss = String(remain % 60).padStart(2, "0");
        const nextText = `${mm}:${ss}`;
        if ($("nncTimer").textContent !== nextText && remain > 0 && remain <= 10) {
          sfxTick();
        }
        $("nncTimer").textContent = nextText;
        if (remain <= 0) {
          clearInterval(state.nncTimerId);
          sfxTimeUp();
          if (n.isHost) callNncAction("finish");
        }
      };
      tick();
      state.nncTimerId = setInterval(tick, 500);
    } else {
      $("nncTimer").textContent = "00:00";
    }
  }

  async function callNncAction(path, body) {
    if (!state.currentRoom) return;
    showError("nncError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/nhanh-nhu-chop/${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined
      });
      if (path === "answer") {
        if (updated.lastCorrect) sfxCorrect();
        else sfxWrong();
      }
      state.nncState = updated;
      renderNhanh(updated);
    } catch (err) {
      showError("nncError", err.message);
    }
  }

  $("nncRestartBtn").addEventListener("click", () => callNncAction("start"));
  $("nncExitBtn").addEventListener("click", exitToLobby);

  // ---- Chiếc nón kỳ diệu Stage Logic ----
  const CN_LETTERS = ["A","B","C","D","E","G","H","I","K","L","M","N","O","P","Q","R","S","T","U","V","X","Y"];

  async function loadChiecNonState(roomCode) {
    try {
      const cn = await api(`/api/rooms/${roomCode}/chiec-non`);
      state.cnState = cn;
      renderChiecNon(cn);
      showView("cnView");
    } catch (_) {}
  }

  function drawWheel(segments, angleRad) {
    const canvas = $("cnWheelCanvas");
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const cx = canvas.width / 2;
    const cy = canvas.height / 2;
    const r = cx - 8;
    const n = segments.length;
    const slice = (Math.PI * 2) / n;

    ctx.clearRect(0, 0, canvas.width, canvas.height);
    for (let i = 0; i < n; i++) {
      const start = angleRad + i * slice;
      const end = start + slice;
      ctx.beginPath();
      ctx.moveTo(cx, cy);
      ctx.arc(cx, cy, r, start, end);
      ctx.closePath();
      ctx.fillStyle = segments[i].color;
      ctx.fill();
      ctx.strokeStyle = "#f8fafc";
      ctx.lineWidth = 2;
      ctx.stroke();

      ctx.save();
      ctx.translate(cx, cy);
      ctx.rotate(start + slice / 2);
      ctx.textAlign = "right";
      ctx.fillStyle = "#fff";
      ctx.font = "bold 12px sans-serif";
      ctx.fillText(segments[i].label, r - 12, 4);
      ctx.restore();
    }
    ctx.beginPath();
    ctx.arc(cx, cy, 24, 0, Math.PI * 2);
    ctx.fillStyle = "#0b1426";
    ctx.fill();
    ctx.strokeStyle = "#f5b942";
    ctx.lineWidth = 3;
    ctx.stroke();
  }

  function renderChiecNon(cn) {
    $("cnRoomCode").textContent = cn.roomCode;
    $("cnRoundNum").textContent = cn.roundIndex + 1;
    $("cnRoundTotal").textContent = cn.totalRounds;
    $("cnHint").textContent = cn.hint || "";
    $("cnBoard").textContent = cn.maskedPuzzle;

    const sliceAngle = (Math.PI * 2) / cn.wheelSegments.length;
    const targetAngle = -Math.PI / 2 - (cn.lastWheelIndex + 0.5) * sliceAngle;
    const willSpin = Math.abs(targetAngle - (state.cnWheelAngle % (Math.PI * 2))) >= 0.01 && cn.lastWheelLabel;

    if (willSpin) {
      $("cnBanner").textContent = "🎡 Chiếc nón đang quay...";
      $("cnLastWheel").textContent = "";
      animateWheelTo(cn.wheelSegments, targetAngle, () => {
        $("cnBanner").textContent = cn.bannerText || "";
        $("cnLastWheel").textContent = cn.lastWheelLabel ? `Ô vừa quay: ${cn.lastWheelLabel}` : "";
      });
    } else {
      animateWheelTo(cn.wheelSegments, targetAngle);
      $("cnBanner").textContent = cn.bannerText || "";
      $("cnLastWheel").textContent = cn.lastWheelLabel ? `Ô vừa quay: ${cn.lastWheelLabel}` : "";
    }

    $("cnSpinBtn").disabled = !cn.isMyTurn || cn.phase !== "NEED_SPIN";
    $("cnSkipTurnBtn").classList.toggle("hidden", !cn.isHost || cn.phase === "ROUND_WON" || cn.players.length <= 1);
    $("cnSolveInput").disabled = !cn.isMyTurn || cn.phase === "ROUND_WON";
    $("cnSolveBtn").disabled = !cn.isMyTurn || cn.phase === "ROUND_WON";
    $("cnNextRoundBtn").classList.toggle("hidden", !cn.isHost || cn.phase !== "ROUND_WON");

    const kb = $("cnKeyboard");
    kb.innerHTML = "";
    CN_LETTERS.forEach((ltr) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "cn-key";
      btn.textContent = ltr;
      const used = cn.guessedLetters.includes(ltr);
      btn.disabled = used || !cn.isMyTurn || cn.phase !== "NEED_LETTER";
      btn.onclick = () => callCnAction("letter", { letter: ltr });
      kb.appendChild(btn);
    });

    const pl = $("cnPlayers");
    pl.innerHTML = "";
    cn.players.forEach((p) => {
      const li = document.createElement("li");
      li.className = "player-item";
      if (p.currentTurn) li.style.border = "1px solid var(--gold)";
      li.innerHTML = `
        <div class="player-info">
          <span>${p.currentTurn ? "👉" : ""}</span>
          <span>${esc(p.avatarEmoji)}</span>
          <span>${esc(p.nickname)}</span>
        </div>
        <span style="color:var(--gold-strong);font-weight:700;">${p.roundScore} đ ${p.strikes > 0 ? `(${p.strikes}/3 lỗi)` : ""}</span>
      `;
      pl.appendChild(li);
    });
  }

  async function callCnAction(path, body) {
    if (!state.currentRoom) return;
    showError("cnError", "");
    try {
      const updated = await api(`/api/rooms/${state.currentRoom.roomCode}/chiec-non/${path}`, {
        method: "POST",
        body: body ? JSON.stringify(body) : undefined
      });
      if (path === "spin") sfxClick();
      else if (updated.phase === "ROUND_WON") sfxCorrect();
      state.cnState = updated;
      renderChiecNon(updated);
    } catch (err) {
      showError("cnError", err.message);
    }
  }

  function animateWheelTo(segments, targetAngle, onDone) {
    if (state.cnSpinAnimId) cancelAnimationFrame(state.cnSpinAnimId);
    const startAngle = state.cnWheelAngle;
    const endAngle = targetAngle + Math.PI * 2 * 4;
    if (Math.abs(targetAngle - (startAngle % (Math.PI * 2))) < 0.01) {
      drawWheel(segments, targetAngle);
      if (onDone) onDone();
      return;
    }
    const duration = 1200;
    const startTime = performance.now();
    const slice = (Math.PI * 2) / segments.length;
    let lastSliceIdx = Math.floor(startAngle / slice);
    const step = (now) => {
      const t = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      state.cnWheelAngle = startAngle + (endAngle - startAngle) * eased;
      const curSliceIdx = Math.floor(state.cnWheelAngle / slice);
      if (curSliceIdx !== lastSliceIdx) {
        lastSliceIdx = curSliceIdx;
        sfxWheelTick();
      }
      drawWheel(segments, state.cnWheelAngle);
      if (t < 1) {
        state.cnSpinAnimId = requestAnimationFrame(step);
      } else {
        state.cnWheelAngle = targetAngle;
        if (onDone) onDone();
      }
    };
    state.cnSpinAnimId = requestAnimationFrame(step);
  }

  $("cnSpinBtn").addEventListener("click", () => callCnAction("spin"));
  $("cnSkipTurnBtn").addEventListener("click", () => callCnAction("skip-turn"));
  $("cnSolveForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    const val = $("cnSolveInput").value.trim();
    if (!val) return;
    await callCnAction("solve", { answer: val });
    $("cnSolveInput").value = "";
  });
  $("cnNextRoundBtn").addEventListener("click", () => callCnAction("next"));
  $("cnExitBtn").addEventListener("click", exitToLobby);

  $("variantSelect").addEventListener("change", updateRoomSettings);
  $("roomTopicSelect").addEventListener("change", updateRoomSettings);

  // ---- Boot ----
  async function boot() {
    try {
      const status = await api("/api/family/status");
      $("gateTitle").textContent = status.familyTitle;
      $("brandTitle").textContent = status.familyTitle;
      if (status.authenticated) {
        state.user = status;
        $("userAvatar").textContent = status.avatarEmoji;
        $("userName").textContent = status.nickname;
        await loadCatalogAndShowLobby();
        const savedRoom = getSavedRoomCode();
        if (savedRoom) {
          try {
            const room = await api(`/api/rooms/${encodeURIComponent(savedRoom)}/join`, {
              method: "POST",
              body: JSON.stringify({})
            });
            enterRoomView(room);
          } catch (_) {
            saveActiveRoomCode("");
          }
        }
      } else {
        showView("gateView");
      }
    } catch (err) {
      showView("gateView");
      showError("gateError", "Không kết nối được máy chủ. Kiểm tra backend đã chạy chưa nhé.");
    }
  }

  boot();
})();
