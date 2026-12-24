-- Track which Ai là triệu phú questions each player (session_key) has already seen
-- so consecutive games always pick unseen random questions first and maximize cooldown.

CREATE TABLE IF NOT EXISTS millionaire_seen_questions (
    session_key VARCHAR(128) NOT NULL,
    question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (session_key, question_id)
);

CREATE INDEX IF NOT EXISTS idx_mil_seen_session_time
    ON millionaire_seen_questions (session_key, seen_at ASC);
