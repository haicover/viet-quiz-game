-- Initial schema baseline for Viet Quiz Game (internal preview)
CREATE TABLE IF NOT EXISTS system_metadata (
    meta_key VARCHAR(64) PRIMARY KEY,
    meta_value VARCHAR(255) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO system_metadata (meta_key, meta_value)
VALUES ('schema_stage', 'step_1_init')
ON CONFLICT (meta_key) DO NOTHING;
