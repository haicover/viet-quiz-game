-- Step 8: Lifelines (HINT, FIFTY_FIFTY, EXTRA_TIME, SKIP_QUESTION, AUDIENCE_POLL)

ALTER TABLE questions
    ADD COLUMN hint_text VARCHAR(255);

ALTER TABLE game_sessions
    ADD COLUMN lifelines_used INT NOT NULL DEFAULT 0,
    ADD COLUMN skip_used BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE question_instances
    ADD COLUMN lifeline_used VARCHAR(32),
    ADD COLUMN hint_display VARCHAR(255),
    ADD COLUMN eliminated_choices VARCHAR(16),
    ADD COLUMN audience_poll VARCHAR(64);

-- Practical contextual hints for single-syllable FILL_BLANK questions
UPDATE questions SET hint_text = 'Đồ vật nhỏ bằng thép có mũi nhọn dùng để khâu vá' WHERE code = 'FB_001';
UPDATE questions SET hint_text = 'Nơi bắt đầu của dòng sông, dòng suối' WHERE code = 'FB_002';
UPDATE questions SET hint_text = 'Hành động đưa cây non xuống đất để nuôi lớn' WHERE code = 'FB_003';
UPDATE questions SET hint_text = 'Trạng thái rực rỡ, ngược với tối tăm' WHERE code = 'FB_004';
UPDATE questions SET hint_text = 'Chất lỏng phủ lên bề mặt gỗ để bảo vệ và làm bóng' WHERE code = 'FB_005';
UPDATE questions SET hint_text = 'Hành động bọc, che chở bảo vệ bên ngoài' WHERE code = 'FB_006';
UPDATE questions SET hint_text = 'Dụng cụ đan bằng tre dùng để lọc gạo, cám' WHERE code = 'FB_007';
UPDATE questions SET hint_text = 'Mùi hương dễ chịu, sạch sẽ' WHERE code = 'FB_008';
UPDATE questions SET hint_text = 'Dụng cụ dùng để đẩy thuyền đi trên nước' WHERE code = 'FB_009';
UPDATE questions SET hint_text = 'Đơn vị chỉ khối đất đá nhỏ nhô cao (từ ghép: hòn núi)' WHERE code = 'FB_010';
UPDATE questions SET hint_text = 'Động từ chỉ tình cảm yêu mến, quý trọng' WHERE code = 'FB_012';
UPDATE questions SET hint_text = 'Bộ phận cơ thể dùng để cầm nắm' WHERE code = 'FB_013';
UPDATE questions SET hint_text = 'Khung tre gỗ làm chỗ cho dây leo bám lên' WHERE code = 'FB_014';
UPDATE questions SET hint_text = 'Người nhỏ tuổi hơn trong gia đình cùng thế hệ' WHERE code = 'FB_015';
UPDATE questions SET hint_text = 'Đạt được kết quả, thành tựu' WHERE code = 'FB_016';
UPDATE questions SET hint_text = 'Người cùng học, cùng trang lứa với mình' WHERE code = 'FB_017';
UPDATE questions SET hint_text = 'Tấm lòng, tình cảm của con người' WHERE code = 'FB_018';
UPDATE questions SET hint_text = 'Không còn sự sống' WHERE code = 'FB_019';
UPDATE questions SET hint_text = 'Phần mép ngoài của trang giấy, trang sách' WHERE code = 'FB_020';
UPDATE questions SET hint_text = 'Điều tốt đẹp, an toàn, không gặp dữ' WHERE code = 'FB_021';
UPDATE questions SET hint_text = 'Làm nhiều lần đến mức thành thạo' WHERE code = 'FB_022';
UPDATE questions SET hint_text = 'Không còn chỗ trống, đã chứa đủ' WHERE code = 'FB_023';
UPDATE questions SET hint_text = 'Bị bào giảm dần theo thời gian' WHERE code = 'FB_024';
UPDATE questions SET hint_text = 'Thời điểm mặt trời lên, bắt đầu ban ngày' WHERE code = 'FB_025';
UPDATE questions SET hint_text = 'Hiện tượng nước rơi từ trên mây xuống' WHERE code = 'FB_026';
UPDATE questions SET hint_text = 'Kiến thức văn hóa, chữ nghĩa' WHERE code = 'FB_027';
UPDATE questions SET hint_text = 'Người sinh thành, nuôi dưỡng (nghĩa bóng: nguồn gốc sinh ra)' WHERE code = 'FB_028';
UPDATE questions SET hint_text = 'Sự thông minh, sáng dạ, lanh lợi' WHERE code = 'FB_029';
UPDATE questions SET hint_text = 'Thông minh, hiểu biết, giỏi giang' WHERE code = 'FB_030';
UPDATE questions SET hint_text = 'Nhẹ nhàng, êm ái (ghép: dịu ____)' WHERE code = 'FB_031';
