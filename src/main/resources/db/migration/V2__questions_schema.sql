-- Step 2: Questions, separate primary/alternative answers, and 4-option choices

CREATE TABLE questions (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    type VARCHAR(32) NOT NULL CHECK (type IN ('FILL_BLANK', 'WORD_ARRANGEMENT', 'IMAGE_GUESS', 'MULTIPLE_CHOICE')),
    content TEXT NOT NULL,
    primary_answer VARCHAR(255) NOT NULL,
    difficulty VARCHAR(16) NOT NULL CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    active BOOLEAN NOT NULL DEFAULT FALSE,
    verification_status VARCHAR(32) NOT NULL CHECK (verification_status IN ('VERIFIED', 'NEEDS_VERIFICATION')),
    source_info VARCHAR(255),
    image_path VARCHAR(255),
    image_source VARCHAR(255),
    image_license VARCHAR(128),
    explanation TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_unverified_must_be_inactive CHECK (
        verification_status <> 'NEEDS_VERIFICATION' OR active = FALSE
    ),
    CONSTRAINT chk_image_guess_requires_image_and_license CHECK (
        type <> 'IMAGE_GUESS' OR (image_path IS NOT NULL AND image_source IS NOT NULL AND image_license IS NOT NULL)
    )
);

CREATE INDEX idx_questions_type_active ON questions (type, active);

CREATE TABLE question_alternatives (
    id BIGSERIAL PRIMARY KEY,
    question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    answer_text VARCHAR(255) NOT NULL,
    CONSTRAINT uq_question_alternative UNIQUE (question_id, answer_text)
);

CREATE TABLE question_choices (
    id BIGSERIAL PRIMARY KEY,
    question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    choice_label VARCHAR(1) NOT NULL CHECK (choice_label IN ('A', 'B', 'C', 'D')),
    choice_text VARCHAR(255) NOT NULL,
    CONSTRAINT uq_question_choice_label UNIQUE (question_id, choice_label)
);
