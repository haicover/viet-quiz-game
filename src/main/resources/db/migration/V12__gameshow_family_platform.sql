-- Stage 1: Family gameshow platform (topics, settings, realtime rooms, match history)

ALTER TABLE questions
    ADD COLUMN IF NOT EXISTS topic_code VARCHAR(32) NOT NULL DEFAULT 'DO_MEO_DAN_GIAN',
    ADD COLUMN IF NOT EXISTS payload_json JSONB;

CREATE INDEX IF NOT EXISTS idx_questions_topic_active ON questions (topic_code, active);

CREATE TABLE IF NOT EXISTS question_game_modes (
    question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    game_mode VARCHAR(32) NOT NULL CHECK (game_mode IN (
        'MILLIONAIRE',
        'IMAGE_GUESS',
        'VUA_TIENG_VIET',
        'NHANH_NHU_CHOP',
        'CHIEC_NON_KY_DIEU'
    )),
    PRIMARY KEY (question_id, game_mode)
);

-- Backfill existing question types into the 5 Vietnamese gameshows
INSERT INTO question_game_modes (question_id, game_mode)
SELECT id, 'MILLIONAIRE' FROM questions WHERE type = 'MULTIPLE_CHOICE'
ON CONFLICT DO NOTHING;

INSERT INTO question_game_modes (question_id, game_mode)
SELECT id, 'NHANH_NHU_CHOP' FROM questions WHERE type = 'MULTIPLE_CHOICE'
ON CONFLICT DO NOTHING;

INSERT INTO question_game_modes (question_id, game_mode)
SELECT id, 'IMAGE_GUESS' FROM questions WHERE type = 'IMAGE_GUESS'
ON CONFLICT DO NOTHING;

INSERT INTO question_game_modes (question_id, game_mode)
SELECT id, 'VUA_TIENG_VIET' FROM questions WHERE type IN ('FILL_BLANK', 'WORD_ARRANGEMENT')
ON CONFLICT DO NOTHING;

INSERT INTO question_game_modes (question_id, game_mode)
SELECT id, 'CHIEC_NON_KY_DIEU' FROM questions WHERE type = 'FILL_BLANK'
ON CONFLICT DO NOTHING;

-- Singleton family privacy & branding configuration
CREATE TABLE IF NOT EXISTS family_settings (
    id SMALLINT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    family_title VARCHAR(120) NOT NULL DEFAULT 'Nhà Mình Vui',
    invite_token_hash VARCHAR(255),
    pin_hash VARCHAR(255),
    require_invite_token BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Realtime multiplayer rooms
CREATE TABLE IF NOT EXISTS family_rooms (
    id UUID PRIMARY KEY,
    room_code VARCHAR(8) NOT NULL UNIQUE,
    game_mode VARCHAR(32) NOT NULL CHECK (game_mode IN (
        'MILLIONAIRE',
        'IMAGE_GUESS',
        'VUA_TIENG_VIET',
        'NHANH_NHU_CHOP',
        'CHIEC_NON_KY_DIEU'
    )),
    variant VARCHAR(24) NOT NULL DEFAULT 'QUICK' CHECK (variant IN ('QUICK', 'CLASSIC')),
    topic_filter VARCHAR(64) NOT NULL DEFAULT 'ALL',
    status VARCHAR(24) NOT NULL DEFAULT 'LOBBY' CHECK (status IN ('LOBBY', 'IN_PROGRESS', 'PAUSED', 'FINISHED')),
    host_player_id UUID,
    state_json JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_family_rooms_status ON family_rooms (status, expires_at);

CREATE TABLE IF NOT EXISTS room_players (
    id UUID PRIMARY KEY,
    room_id UUID NOT NULL REFERENCES family_rooms(id) ON DELETE CASCADE,
    nickname VARCHAR(40) NOT NULL,
    avatar_emoji VARCHAR(16) NOT NULL DEFAULT '😀',
    role VARCHAR(16) NOT NULL CHECK (role IN ('HOST', 'PLAYER', 'SPECTATOR')),
    score BIGINT NOT NULL DEFAULT 0,
    connected BOOLEAN NOT NULL DEFAULT TRUE,
    session_key VARCHAR(128) NOT NULL,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_room_player_session UNIQUE (room_id, session_key)
);

CREATE INDEX IF NOT EXISTS idx_room_players_room ON room_players (room_id);

CREATE TABLE IF NOT EXISTS room_match_history (
    id BIGSERIAL PRIMARY KEY,
    room_code VARCHAR(8) NOT NULL,
    game_mode VARCHAR(32) NOT NULL,
    topic_filter VARCHAR(64) NOT NULL,
    winner_nickname VARCHAR(40),
    winner_score BIGINT NOT NULL DEFAULT 0,
    players_count INT NOT NULL DEFAULT 1,
    finished_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_room_match_history_recent ON room_match_history (finished_at DESC);
