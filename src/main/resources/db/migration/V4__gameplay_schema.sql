-- Step 3: Game sessions and question instances

CREATE TABLE game_sessions (
    id UUID PRIMARY KEY,
    mode VARCHAR(32) NOT NULL CHECK (mode IN ('FILL_BLANK', 'WORD_ARRANGEMENT', 'IMAGE_GUESS', 'MULTIPLE_CHOICE')),
    status VARCHAR(16) NOT NULL CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'ABANDONED')),
    total_questions INT NOT NULL DEFAULT 10,
    answered_count INT NOT NULL DEFAULT 0,
    total_score BIGINT NOT NULL DEFAULT 0,
    image_replacements_used INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ
);

CREATE TABLE question_instances (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES game_sessions(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES questions(id),
    sequence_no INT NOT NULL,
    status VARCHAR(16) NOT NULL CHECK (status IN ('WAITING', 'ACTIVE', 'ANSWERED', 'EXPIRED', 'CANCELLED')),
    scrambled_text VARCHAR(255),
    issued_at TIMESTAMPTZ NOT NULL,
    image_confirm_deadline TIMESTAMPTZ,
    started_at TIMESTAMPTZ,
    deadline TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    submitted_answer VARCHAR(255),
    is_correct BOOLEAN,
    score_awarded BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_qi_session_status ON question_instances (session_id, status);
CREATE INDEX idx_qi_active_deadline ON question_instances (status, deadline) WHERE status = 'ACTIVE';
CREATE INDEX idx_qi_waiting_confirm ON question_instances (status, image_confirm_deadline) WHERE status = 'WAITING';
