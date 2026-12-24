-- Partition each (game_mode, topic_filter) into disjoint 10-question tables (Bàn 1, Bàn 2, ...)
ALTER TABLE family_rooms
    ADD COLUMN IF NOT EXISTS table_number INT NOT NULL DEFAULT 1;
