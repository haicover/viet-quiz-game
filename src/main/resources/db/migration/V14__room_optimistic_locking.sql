-- Đợt C: Optimistic locking on family_rooms to prevent concurrent double-award/lost-update
ALTER TABLE family_rooms
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
