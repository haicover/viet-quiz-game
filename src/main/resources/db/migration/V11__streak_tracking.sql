-- Step 11: Add streak tracking to game_sessions and streak_bonus to question_instances

ALTER TABLE game_sessions
    ADD COLUMN current_streak INT NOT NULL DEFAULT 0,
    ADD COLUMN max_streak INT NOT NULL DEFAULT 0;

ALTER TABLE question_instances
    ADD COLUMN streak_bonus BIGINT NOT NULL DEFAULT 0;
