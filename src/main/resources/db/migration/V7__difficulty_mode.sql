-- Step 7: Add difficulty_mode to game_sessions (ALL, EASY, MEDIUM, HARD, TOWER)

ALTER TABLE game_sessions
    ADD COLUMN difficulty_mode VARCHAR(16) NOT NULL DEFAULT 'ALL'
        CHECK (difficulty_mode IN ('ALL', 'EASY', 'MEDIUM', 'HARD', 'TOWER'));
