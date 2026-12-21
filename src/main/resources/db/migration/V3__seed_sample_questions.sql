-- Step 2: Sample questions (verified sources, SVG images, alternatives, 4-option choices)

-- ==========================================
-- 1. FILL_BLANK (Ca dao, tục ngữ: điền từ còn thiếu) - 10 active + 1 unverified
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('FB_001', 'FILL_BLANK', 'Có công mài sắt, có ngày nên ____.', 'kim', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Kiên trì nỗ lực sẽ đạt được thành công.'),
('FB_002', 'FILL_BLANK', 'Uống nước nhớ ____.', 'nguồn', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Biết ơn những người đi trước đã tạo dựng thành quả.'),
('FB_003', 'FILL_BLANK', 'Ăn quả nhớ kẻ ____ cây.', 'trồng', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Nhắc nhở lòng biết ơn đối với người làm ra thành quả.'),
('FB_004', 'FILL_BLANK', 'Gần mực thì đen, gần đèn thì ____.', 'sáng', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Môi trường sống và bạn bè ảnh hưởng lớn đến con người.'),
('FB_005', 'FILL_BLANK', 'Tốt gỗ hơn tốt ____ sơn.', 'nước', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Đánh giá con người qua phẩm chất bên trong hơn vẻ bề ngoài.'),
('FB_006', 'FILL_BLANK', 'Lá lành ____ lá rách.', 'đùm', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Tinh thần tương thân tương ái, giúp đỡ lúc khó khăn.'),
('FB_007', 'FILL_BLANK', 'Đi một ngày đàng, học một ____ khôn.', 'sàng', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Đi nhiều, trải nghiệm nhiều sẽ mở mang tri thức.'),
('FB_008', 'FILL_BLANK', 'Đói cho sạch, rách cho ____.', 'thơm', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Dù nghèo khó vẫn giữ gìn phẩm giá và danh dự.'),
('FB_009', 'FILL_BLANK', 'Chớ thấy sóng cả mà ngã tay ____.', 'chèo', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Không nản lòng trước thử thách lớn.'),
('FB_010', 'FILL_BLANK', 'Một cây làm chẳng nên non, ba cây chụm lại nên ____ núi cao.', 'hòn', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Đoàn kết tạo nên sức mạnh tập thể.'),
('FB_011', 'FILL_BLANK', 'Câu mẫu chưa kiểm chứng nguồn: Học một biết ____.', 'mười', 'MEDIUM', FALSE, 'NEEDS_VERIFICATION', 'cần kiểm chứng', 'Câu minh họa quy tắc: chưa có nguồn xác thực nên bị tắt.');

INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'rạng' FROM questions WHERE code = 'FB_004';

-- ==========================================
-- 2. WORD_ARRANGEMENT (Sắp xếp chữ cái) - 10 active
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('WA_001', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành một từ chỉ đức tính tốt.', 'kiên trì', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Kiên trì là bền bỉ theo đuổi mục tiêu.'),
('WA_002', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành từ chỉ quê hương đất nước.', 'tổ quốc', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tổ quốc là đất nước của mình.'),
('WA_003', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành tên một loài hoa mùa xuân.', 'hoa đào', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Hoa đào thường nở vào dịp Tết ở miền Bắc.'),
('WA_004', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành tên một nhạc cụ dân tộc.', 'đàn bầu', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Đàn bầu là nhạc cụ truyền thống một dây của Việt Nam.'),
('WA_005', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành một hiện tượng thiên nhiên.', 'cầu vồng', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cầu vồng xuất hiện khi ánh sáng mặt trời khúc xạ qua giọt nước.'),
('WA_006', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành tên một món ăn truyền thống.', 'bánh chưng', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Bánh chưng gắn liền với dịp Tết cổ truyền.'),
('WA_007', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành một từ chỉ sự hòa thuận.', 'đoàn kết', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Đoàn kết tạo nên sức mạnh chung.'),
('WA_008', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành một danh lam thắng cảnh nổi tiếng.', 'vịnh hạ long', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Vịnh Hạ Long thuộc tỉnh Quảng Ninh.'),
('WA_009', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành một phương tiện giao thông.', 'xe đạp', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Xe đạp chạy bằng sức người.'),
('WA_010', 'WORD_ARRANGEMENT', 'Sắp xếp các chữ cái thành từ chỉ thời điểm chuyển giao năm mới.', 'giao thừa', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Giao thừa là khoảnh khắc chuyển từ năm cũ sang năm mới.');

-- ==========================================
-- 3. IMAGE_GUESS (Nhìn hình đoán chữ) - 10 chính + 3 dự phòng = 13 active
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, image_path, image_source, image_license, explanation)
VALUES
('IG_001', 'IMAGE_GUESS', 'Nhìn hình đoán sự vật (2 tiếng).', 'mặt trời', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_001.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình vẽ biểu tượng mặt trời tỏa nắng.'),
('IG_002', 'IMAGE_GUESS', 'Nhìn hình đoán hiện tượng thiên nhiên (2 tiếng).', 'cầu vồng', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_002.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình dải màu cong giữa hai đám mây là cầu vồng.'),
('IG_003', 'IMAGE_GUESS', 'Nhìn hình đoán đồ vật (2 tiếng).', 'đồng hồ', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_003.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Đồ vật có kim chỉ giờ và phút là đồng hồ.'),
('IG_004', 'IMAGE_GUESS', 'Nhìn hình đoán địa hình (2 tiếng).', 'ngọn núi', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_004.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình các đỉnh nhọn phủ tuyết là ngọn núi.'),
('IG_005', 'IMAGE_GUESS', 'Nhìn hình đoán phương tiện trên nước (2 tiếng).', 'con thuyền', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_005.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình cánh buồm trên sóng nước là con thuyền.'),
('IG_006', 'IMAGE_GUESS', 'Nhìn hình đoán đồ dùng học tập (2 tiếng).', 'quyển sách', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_006.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình trang giấy mở đôi là quyển sách.'),
('IG_007', 'IMAGE_GUESS', 'Nhìn hình đoán vật dụng đi mưa (2 tiếng).', 'cây dù', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_007.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Vật dụng che mưa trong hình là cây dù (cái ô).'),
('IG_008', 'IMAGE_GUESS', 'Nhìn hình đoán vật dụng mở cửa (2 tiếng).', 'chìa khóa', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_008.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình chiếc chìa khóa màu vàng.'),
('IG_009', 'IMAGE_GUESS', 'Nhìn hình đoán hình khối trên trời (2 tiếng).', 'ngôi sao', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_009.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình ngôi sao năm cánh.'),
('IG_010', 'IMAGE_GUESS', 'Nhìn hình đoán biểu tượng (2 tiếng).', 'trái tim', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_010.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Biểu tượng trái tim màu đỏ.'),
('IG_011', 'IMAGE_GUESS', 'Câu dự phòng 1: Nhìn hình đoán dụng cụ đo lường (2 tiếng).', 'cái cân', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_011.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Cân hai đĩa dùng để đo khối lượng.'),
('IG_012', 'IMAGE_GUESS', 'Câu dự phòng 2: Nhìn hình đoán thiết bị chiếu sáng (2 tiếng).', 'bóng đèn', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_012.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Thiết bị phát sáng trong hình là bóng đèn.'),
('IG_013', 'IMAGE_GUESS', 'Câu dự phòng 3: Nhìn hình đoán thiên thể ban đêm (2 tiếng).', 'mặt trăng', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_013.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình trăng lưỡi liềm trên bầu trời đêm.');

INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'thuyền buồm' FROM questions WHERE code = 'IG_005';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'cuốn sách' FROM questions WHERE code = 'IG_006';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'cái ô' FROM questions WHERE code = 'IG_007';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'chìa khoá' FROM questions WHERE code = 'IG_008';

-- ==========================================
-- 4. MULTIPLE_CHOICE (Đố mẹo trắc nghiệm 4 lựa chọn) - 10 active
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('MC_001', 'MULTIPLE_CHOICE', 'Cái gì càng rửa lại càng bẩn?', 'B', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Nước dùng để rửa đồ vật, rửa càng nhiều thì nước càng bẩn.'),
('MC_002', 'MULTIPLE_CHOICE', 'Tháng nào ngắn nhất trong năm theo lịch dương?', 'C', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tháng 2 chỉ có 28 ngày (hoặc 29 ngày vào năm nhuận).'),
('MC_003', 'MULTIPLE_CHOICE', 'Con gì đập thì sống, không đập thì chết?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Con tim phải đập liên tục để duy trì sự sống.'),
('MC_004', 'MULTIPLE_CHOICE', 'Cái gì đi lên nhưng không bao giờ đi xuống?', 'D', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tuổi tác chỉ tăng lên chứ không giảm đi.'),
('MC_005', 'MULTIPLE_CHOICE', 'Cái gì có cổ nhưng không có đầu?', 'B', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cái áo (hoặc cái chai) có phần cổ nhưng không có đầu.'),
('MC_006', 'MULTIPLE_CHOICE', 'Trong cuộc đua, bạn vừa vượt qua người đứng thứ 2. Vậy bạn đang đứng thứ mấy?', 'B', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Vượt qua người thứ 2 nghĩa là bạn thế chỗ họ ở vị trí thứ 2.'),
('MC_007', 'MULTIPLE_CHOICE', 'Cái gì chứa đầy lỗ nhưng vẫn giữ được nước?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Miếng bọt biển có rất nhiều lỗ nhỏ nhưng thấm và giữ nước tốt.'),
('MC_008', 'MULTIPLE_CHOICE', 'Chữ nào trong tiếng Việt có 9 chữ h?', 'C', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Chữ "chính" đọc lái/chơi chữ là "chín h" (9 chữ h).'),
('MC_009', 'MULTIPLE_CHOICE', 'Cái gì của bạn nhưng người khác dùng nhiều hơn bạn?', 'D', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tên của bạn được mọi người gọi hàng ngày nhiều hơn chính bạn gọi.'),
('MC_010', 'MULTIPLE_CHOICE', 'Mặt trời mọc ở hướng nào?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Mặt trời mọc ở hướng Đông và lặn ở hướng Tây.');

INSERT INTO question_choices (question_id, choice_label, choice_text)
SELECT id, 'A', 'Cái khăn' FROM questions WHERE code = 'MC_001' UNION ALL
SELECT id, 'B', 'Nước' FROM questions WHERE code = 'MC_001' UNION ALL
SELECT id, 'C', 'Xà phòng' FROM questions WHERE code = 'MC_001' UNION ALL
SELECT id, 'D', 'Cái chén' FROM questions WHERE code = 'MC_001' UNION ALL

SELECT id, 'A', 'Tháng 1' FROM questions WHERE code = 'MC_002' UNION ALL
SELECT id, 'B', 'Tháng 4' FROM questions WHERE code = 'MC_002' UNION ALL
SELECT id, 'C', 'Tháng 2' FROM questions WHERE code = 'MC_002' UNION ALL
SELECT id, 'D', 'Tháng 12' FROM questions WHERE code = 'MC_002' UNION ALL

SELECT id, 'A', 'Con tim' FROM questions WHERE code = 'MC_003' UNION ALL
SELECT id, 'B', 'Con cá' FROM questions WHERE code = 'MC_003' UNION ALL
SELECT id, 'C', 'Con muỗi' FROM questions WHERE code = 'MC_003' UNION ALL
SELECT id, 'D', 'Con cua' FROM questions WHERE code = 'MC_003' UNION ALL

SELECT id, 'A', 'Cầu thang' FROM questions WHERE code = 'MC_004' UNION ALL
SELECT id, 'B', 'Khí cầu' FROM questions WHERE code = 'MC_004' UNION ALL
SELECT id, 'C', 'Nhiệt độ' FROM questions WHERE code = 'MC_004' UNION ALL
SELECT id, 'D', 'Tuổi tác' FROM questions WHERE code = 'MC_004' UNION ALL

SELECT id, 'A', 'Con hươu' FROM questions WHERE code = 'MC_005' UNION ALL
SELECT id, 'B', 'Cái áo' FROM questions WHERE code = 'MC_005' UNION ALL
SELECT id, 'C', 'Cái mũ' FROM questions WHERE code = 'MC_005' UNION ALL
SELECT id, 'D', 'Đôi giày' FROM questions WHERE code = 'MC_005' UNION ALL

SELECT id, 'A', 'Thứ 1' FROM questions WHERE code = 'MC_006' UNION ALL
SELECT id, 'B', 'Thứ 2' FROM questions WHERE code = 'MC_006' UNION ALL
SELECT id, 'C', 'Thứ 3' FROM questions WHERE code = 'MC_006' UNION ALL
SELECT id, 'D', 'Thứ 4' FROM questions WHERE code = 'MC_006' UNION ALL

SELECT id, 'A', 'Miếng bọt biển' FROM questions WHERE code = 'MC_007' UNION ALL
SELECT id, 'B', 'Cái rổ' FROM questions WHERE code = 'MC_007' UNION ALL
SELECT id, 'C', 'Cái lưới' FROM questions WHERE code = 'MC_007' UNION ALL
SELECT id, 'D', 'Ống hút' FROM questions WHERE code = 'MC_007' UNION ALL

SELECT id, 'A', 'Chữ hanh' FROM questions WHERE code = 'MC_008' UNION ALL
SELECT id, 'B', 'Chữ hoa' FROM questions WHERE code = 'MC_008' UNION ALL
SELECT id, 'C', 'Chữ chính' FROM questions WHERE code = 'MC_008' UNION ALL
SELECT id, 'D', 'Chữ hồng' FROM questions WHERE code = 'MC_008' UNION ALL

SELECT id, 'A', 'Điện thoại' FROM questions WHERE code = 'MC_009' UNION ALL
SELECT id, 'B', 'Chiếc xe' FROM questions WHERE code = 'MC_009' UNION ALL
SELECT id, 'C', 'Cái ví' FROM questions WHERE code = 'MC_009' UNION ALL
SELECT id, 'D', 'Tên của bạn' FROM questions WHERE code = 'MC_009' UNION ALL

SELECT id, 'A', 'Hướng Đông' FROM questions WHERE code = 'MC_010' UNION ALL
SELECT id, 'B', 'Hướng Tây' FROM questions WHERE code = 'MC_010' UNION ALL
SELECT id, 'C', 'Hướng Nam' FROM questions WHERE code = 'MC_010' UNION ALL
SELECT id, 'D', 'Hướng Bắc' FROM questions WHERE code = 'MC_010';
