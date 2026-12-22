-- Step 9: Add question level (1..10), SPECIAL difficulty, and session target_level

ALTER TABLE questions
    DROP CONSTRAINT IF EXISTS questions_difficulty_check;

ALTER TABLE questions
    ADD CONSTRAINT questions_difficulty_check
        CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD', 'SPECIAL'));

ALTER TABLE questions
    ADD COLUMN level INT NOT NULL DEFAULT 1 CHECK (level BETWEEN 1 AND 10);

CREATE INDEX idx_questions_type_diff_level ON questions (type, active, difficulty, level);

ALTER TABLE game_sessions
    ADD COLUMN target_level INT CHECK (target_level IS NULL OR target_level BETWEEN 1 AND 10);

-- Seed 1 SPECIAL question per mode so ALL (3 EASY + 3 MEDIUM + 3 HARD + 1 SPECIAL) works immediately
INSERT INTO questions (code, type, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)
VALUES
('FB_SP_001', 'FILL_BLANK', 'Gần bùn mà chẳng hôi tanh mùi ____.', 'bùn', 'SPECIAL', 10, TRUE, 'VERIFIED', 'Ca dao Việt Nam (dân gian)', 'Đất ướt nhão dưới đáy ao, đầm sen', 'Ca ngợi phẩm chất thanh cao, giữ mình trong sạch dù sống ở môi trường phức tạp.'),
('WA_SP_001', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành thành ngữ 4 tiếng nói về lòng biết ơn.', 'uống nước nhớ nguồn', 'SPECIAL', 10, TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Thành ngữ khuyên con người luôn nhớ cội nguồn', 'Thành ngữ truyền thống nhắc nhở lòng biết ơn tổ tiên và người đi trước.'),
('MC_SP_001', 'MULTIPLE_CHOICE', 'Trong câu "Con kiến mà leo cành đa, leo phải cành cộc leo ra leo vào", cành cộc nghĩa là gì?', 'C', 'SPECIAL', 10, TRUE, 'VERIFIED', 'Ca dao Việt Nam (dân gian)', NULL, 'Cành cộc là cành bị gãy cụt, không có lối đi tiếp nên phải quay ra quay vào.');

INSERT INTO question_choices (question_id, choice_label, choice_text)
SELECT id, 'A', 'Cành cây rất cao' FROM questions WHERE code = 'MC_SP_001' UNION ALL
SELECT id, 'B', 'Cành có nhiều hoa' FROM questions WHERE code = 'MC_SP_001' UNION ALL
SELECT id, 'C', 'Cành bị gãy cụt' FROM questions WHERE code = 'MC_SP_001' UNION ALL
SELECT id, 'D', 'Cành hướng ra sông' FROM questions WHERE code = 'MC_SP_001';
