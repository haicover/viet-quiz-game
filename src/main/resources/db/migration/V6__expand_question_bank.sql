-- Step 6: Expand question bank to 30+ active questions per mode (120+ total)

-- ==========================================
-- 1. FILL_BLANK (+20 => 30 active)
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('FB_012', 'FILL_BLANK', 'Thương người như thể ____ thân.', 'thương', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Biết yêu thương, đồng cảm với mọi người như chính bản thân mình.'),
('FB_013', 'FILL_BLANK', 'Anh em như thể ____ chân.', 'tay', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Anh em trong nhà gắn bó mật thiết như tay với chân.'),
('FB_014', 'FILL_BLANK', 'Bầu ơi thương lấy bí cùng, tuy rằng khác giống nhưng chung một ____.', 'giàn', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Khuyên nhủ mọi người đoàn kết, đùm bọc lẫn nhau.'),
('FB_015', 'FILL_BLANK', 'Chị ngã ____ nâng.', 'em', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Anh chị em hòa thuận, giúp đỡ nhau khi gặp hoạn nạn.'),
('FB_016', 'FILL_BLANK', 'Không thầy đố mày làm ____.', 'nên', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Đề cao vai trò dẫn dắt, dạy dỗ của người thầy.'),
('FB_017', 'FILL_BLANK', 'Học thầy không tày học ____.', 'bạn', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Bên cạnh học thầy, việc trao đổi và học hỏi từ bạn bè rất quan trọng.'),
('FB_018', 'FILL_BLANK', 'Lời nói chẳng mất tiền mua, lựa lời mà nói cho vừa ____ nhau.', 'lòng', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Khuyên cách giao tiếp khéo léo, lịch sự và tôn trọng người nghe.'),
('FB_019', 'FILL_BLANK', 'Cây ngay không sợ ____ đứng.', 'chết', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Người sống ngay thẳng, chính trực không ngại điều tiếng.'),
('FB_020', 'FILL_BLANK', 'Giấy rách phải giữ lấy ____.', 'lề', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Dù hoàn cảnh khó khăn vẫn giữ gìn nề nếp, phẩm chất tốt đẹp.'),
('FB_021', 'FILL_BLANK', 'Ở hiền gặp ____.', 'lành', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Sống lương thiện, tử tế sẽ gặp điều tốt đẹp.'),
('FB_022', 'FILL_BLANK', 'Trăm hay không bằng tay ____.', 'quen', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Thực hành thành thạo quan trọng hơn chỉ biết lý thuyết.'),
('FB_023', 'FILL_BLANK', 'Kiến tha lâu cũng ____ tổ.', 'đầy', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Tích tiểu thành đại, kiên nhẫn làm từng chút sẽ có kết quả.'),
('FB_024', 'FILL_BLANK', 'Nước chảy đá ____.', 'mòn', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Kiên trì bền bỉ lâu ngày sẽ vượt qua trở ngại lớn.'),
('FB_025', 'FILL_BLANK', 'Đêm tháng năm chưa nằm đã ____, ngày tháng mười chưa cười đã tối.', 'sáng', 'HARD', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Kinh nghiệm dân gian về độ dài ngày và đêm theo mùa.'),
('FB_026', 'FILL_BLANK', 'Chuồn chuồn bay thấp thì ____, bay cao thì nắng, bay vừa thì râm.', 'mưa', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Kinh nghiệm dự báo thời tiết qua tập tính của chuồn chuồn.'),
('FB_027', 'FILL_BLANK', 'Tiên học lễ, hậu học ____.', 'văn', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Trước hết học đạo đức, lễ phép rồi mới học kiến thức.'),
('FB_028', 'FILL_BLANK', 'Thất bại là ____ thành công.', 'mẹ', 'EASY', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Những lần vấp ngã giúp rút kinh nghiệm để đi đến thành công.'),
('FB_029', 'FILL_BLANK', 'Cái khó ló cái ____.', 'khôn', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Trong hoàn cảnh ngặt nghèo, con người thường nảy ra sáng kiến.'),
('FB_030', 'FILL_BLANK', 'Ăn vóc học ____.', 'hay', 'HARD', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Ăn uống đủ chất để khỏe mạnh, học hành chăm chỉ để giỏi giang.'),
('FB_031', 'FILL_BLANK', 'Chim khôn kêu tiếng rảnh rang, người khôn nói tiếng dịu ____ dễ nghe.', 'dàng', 'MEDIUM', TRUE, 'VERIFIED', 'Kho tàng tục ngữ ca dao Việt Nam (dân gian)', 'Người hiểu biết luôn giữ lời ăn tiếng nói nhẹ nhàng, chừng mực.');

-- ==========================================
-- 2. WORD_ARRANGEMENT (+20 => 30 active)
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('WA_011', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ lòng kính trọng cha mẹ.', 'hiếu thảo', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Hiếu thảo là kính yêu và phụng dưỡng cha mẹ.'),
('WA_012', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ tính thật thà, ngay thẳng.', 'trung thực', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Trung thực là tôn trọng sự thật, không gian dối.'),
('WA_013', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ đức tính siêng năng.', 'cần cù', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cần cù là chăm chỉ, chịu khó trong công việc.'),
('WA_014', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành trang phục truyền thống Việt Nam.', 'áo dài', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Áo dài là trang phục truyền thống tôn vinh nét đẹp Việt.'),
('WA_015', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành vật đội đầu truyền thống của người Việt.', 'nón lá', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Nón lá gắn liền với đời sống nông nghiệp và văn hóa Việt.'),
('WA_016', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành món ăn nổi tiếng của ẩm thực Việt.', 'phở bò', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Phở bò là món ăn truyền thống được bạn bè quốc tế yêu thích.'),
('WA_017', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành loài hoa biểu tượng của sự thanh cao.', 'hoa sen', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Hoa sen gần bùn mà chẳng hôi tanh mùi bùn.'),
('WA_018', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành cổ vật tiêu biểu của văn hóa Đông Sơn.', 'trống đồng', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Trống đồng Đông Sơn là biểu tượng rực rỡ của văn minh Việt cổ.'),
('WA_019', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành loài cây gắn bó với làng quê Việt Nam.', 'cây tre', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cây tre tượng trưng cho sức sống bền bỉ và đoàn kết.'),
('WA_020', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ vùng nông thôn yên bình.', 'làng quê', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Làng quê gợi nhớ mái đình, lũy tre và cánh đồng.'),
('WA_021', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành dạng địa hình rộng, bằng phẳng.', 'đồng bằng', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Việt Nam có hai đồng bằng lớn là sông Hồng và sông Cửu Long.'),
('WA_022', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành công trình chiếu sáng dẫn đường tàu biển.', 'hải đăng', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Ngọn hải đăng giúp tàu thuyền định hướng an toàn ban đêm.'),
('WA_023', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành khoảnh khắc mặt trời vừa mọc.', 'bình minh', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Bình minh là lúc trời bắt đầu hửng sáng buổi sớm.'),
('WA_024', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành khoảnh khắc mặt trời lặn cuối ngày.', 'hoàng hôn', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Hoàng hôn thường nhuộm bầu trời sắc cam đỏ.'),
('WA_025', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ ký ức đáng nhớ.', 'kỷ niệm', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Kỷ niệm là những dấu ấn khó quên trong đời.'),
('WA_026', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ đồ mang theo khi đi xa (hoặc kiến thức).', 'hành trang', 'HARD', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Hành trang là vật dụng hoặc tri thức chuẩn bị cho chặng đường mới.'),
('WA_027', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ lòng yêu thương con người.', 'nhân ái', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Nhân ái là đức tính biết thương yêu và giúp đỡ người khác.'),
('WA_028', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ sự rộng lượng, dễ tha thứ.', 'khoan dung', 'HARD', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Khoan dung giúp cuộc sống hòa thuận và nhẹ nhàng hơn.'),
('WA_029', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ cảm xúc hãnh diện tốt đẹp.', 'tự hào', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tự hào về truyền thống và thành quả đạt được.'),
('WA_030', 'WORD_ARRANGEMENT', 'Sắp xếp chữ cái thành từ ghép chỉ truyền thống văn hóa lâu đời.', 'văn hiến', 'HARD', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Đất nước ngàn năm văn hiến.');

-- ==========================================
-- 3. IMAGE_GUESS (+17 => 30 active)
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, image_path, image_source, image_license, explanation)
VALUES
('IG_014', 'IMAGE_GUESS', 'Nhìn hình đoán vật đội đầu truyền thống (2 tiếng).', 'nón lá', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_014.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình chiếc nón lá hình chóp có quai đỏ.'),
('IG_015', 'IMAGE_GUESS', 'Nhìn hình đoán sự vật trong tự nhiên (2 tiếng).', 'bông hoa', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_015.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình bông hoa năm cánh màu hồng.'),
('IG_016', 'IMAGE_GUESS', 'Nhìn hình đoán dụng cụ học tập (2 tiếng).', 'bút chì', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_016.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Cây bút chì màu vàng có tẩy hồng ở đầu.'),
('IG_017', 'IMAGE_GUESS', 'Nhìn hình đoán nơi ở quen thuộc (2 tiếng).', 'ngôi nhà', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_017.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Ngôi nhà mái đỏ có cửa chính và hai cửa sổ.'),
('IG_018', 'IMAGE_GUESS', 'Nhìn hình đoán con vật sống dưới nước (2 tiếng).', 'con cá', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_018.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình chú cá màu cam đang bơi.'),
('IG_019', 'IMAGE_GUESS', 'Nhìn hình đoán sự vật trên bầu trời (2 tiếng).', 'đám mây', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_019.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Hình đám mây trắng bồng bềnh.'),
('IG_020', 'IMAGE_GUESS', 'Nhìn hình đoán hiện tượng khi trời giông (2 tiếng).', 'tia chớp', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_020.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Tia chớp vàng xuất hiện trong cơn giông.'),
('IG_021', 'IMAGE_GUESS', 'Nhìn hình đoán hiện tượng tỏa nhiệt (2 tiếng).', 'ngọn lửa', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_021.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Ngọn lửa đỏ vàng bập bùng.'),
('IG_022', 'IMAGE_GUESS', 'Nhìn hình đoán công trình giao thông (2 tiếng).', 'cây cầu', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_022.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Cây cầu vòm bắc qua sông.'),
('IG_023', 'IMAGE_GUESS', 'Nhìn hình đoán vật chứa tin nhắn gửi đi (2 tiếng).', 'phong thư', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_023.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Chiếc phong thư dùng để gửi thư.'),
('IG_024', 'IMAGE_GUESS', 'Nhìn hình đoán dụng cụ cắt giấy (2 tiếng).', 'cái kéo', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_024.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Cái kéo gồm hai lưỡi bắt chéo nhau.'),
('IG_025', 'IMAGE_GUESS', 'Nhìn hình đoán một loại trái cây (2 tiếng).', 'quả táo', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_025.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Quả táo đỏ chín mọng.'),
('IG_026', 'IMAGE_GUESS', 'Nhìn hình đoán nhạc cụ gõ truyền thống (2 tiếng).', 'cái trống', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_026.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Chiếc trống đỏ truyền thống.'),
('IG_027', 'IMAGE_GUESS', 'Nhìn hình đoán bộ phận của cây (2 tiếng).', 'chiếc lá', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_027.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Chiếc lá xanh có gân lá.'),
('IG_028', 'IMAGE_GUESS', 'Nhìn hình đoán phương tiện công cộng (2 tiếng).', 'xe buýt', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_028.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Xe buýt chở khách trong thành phố.'),
('IG_029', 'IMAGE_GUESS', 'Nhìn hình đoán thiết bị liên lạc (2 tiếng).', 'điện thoại', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_029.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Chiếc điện thoại thông minh.'),
('IG_030', 'IMAGE_GUESS', 'Nhìn hình đoán thiết bị chụp hình (2 tiếng).', 'máy ảnh', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '/images/guess/ig_030.svg', 'Tự tạo (SVG nội bộ)', 'CC0-1.0 / Internal', 'Chiếc máy ảnh có ống kính tròn.');

INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'cây bút' FROM questions WHERE code = 'IG_016';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'lá thư' FROM questions WHERE code = 'IG_023';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'cây kéo' FROM questions WHERE code = 'IG_024';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'trái táo' FROM questions WHERE code = 'IG_025';
INSERT INTO question_alternatives (question_id, answer_text)
SELECT id, 'máy hình' FROM questions WHERE code = 'IG_030';

-- ==========================================
-- 4. MULTIPLE_CHOICE (+20 => 30 active, gồm đố mẹo & từ ghép)
-- ==========================================
INSERT INTO questions (code, type, content, primary_answer, difficulty, active, verification_status, source_info, explanation)
VALUES
('MC_011', 'MULTIPLE_CHOICE', 'Trong tiếng Việt, từ ghép nào dưới đây là từ ghép đẳng lập (các tiếng bình đẳng về nghĩa)?', 'B', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Quần áo" gồm hai tiếng có nghĩa ngang hàng nhau, chỉ chung trang phục.'),
('MC_012', 'MULTIPLE_CHOICE', 'Bỏ dấu sắc của từ "khó" thì thành gì?', 'C', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Chữ "khó" bỏ dấu sắc thành "kho".'),
('MC_013', 'MULTIPLE_CHOICE', 'Từ ghép "bàn ghế" thuộc nhóm nghĩa nào?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Bàn ghế" là từ ghép tổng hợp chỉ đồ đạc nói chung.'),
('MC_014', 'MULTIPLE_CHOICE', 'Con gì không chân mà leo núi rất nhanh?', 'D', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Con đường (đường đèo, đường núi) uốn lượn lên núi không cần chân.'),
('MC_015', 'MULTIPLE_CHOICE', 'Cái gì càng cắt lại càng dài?', 'C', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cái rãnh/cái mương đào hoặc cắt đất càng nhiều thì càng dài ra.'),
('MC_016', 'MULTIPLE_CHOICE', 'Từ nào sau đây viết ĐÚNG chính tả tiếng Việt?', 'B', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Sáng suốt" viết đúng với âm đầu s ở cả hai tiếng.'),
('MC_017', 'MULTIPLE_CHOICE', 'Một năm có 12 tháng, có bao nhiêu tháng có 28 ngày?', 'D', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Tất cả 12 tháng trong năm đều có ít nhất 28 ngày.'),
('MC_018', 'MULTIPLE_CHOICE', 'Từ ghép nào đồng nghĩa với "kiên nhẫn"?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Nhẫn nại" đồng nghĩa với kiên nhẫn, bền bỉ.'),
('MC_019', 'MULTIPLE_CHOICE', 'Cái gì đứng im một chỗ nhưng đi khắp thế gian?', 'B', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Con tem dán trên góc bì thư đi khắp nơi.'),
('MC_020', 'MULTIPLE_CHOICE', 'Từ ghép "xe đạp" được cấu tạo theo kiểu nào?', 'C', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Xe đạp" là từ ghép chính phụ: "xe" là tiếng chính, "đạp" bổ sung nghĩa.'),
('MC_021', 'MULTIPLE_CHOICE', 'Đố mẹo chơi chữ: Con gì đầu dê mình ốc?', 'A', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Ghép âm đầu "d" (dê) với vần "ốc" (ốc) thành "dốc".'),
('MC_022', 'MULTIPLE_CHOICE', 'Cái gì bạn có thể giữ lại sau khi đã cho người khác?', 'D', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Lời hứa: khi đã hứa cho ai, bạn vẫn phải giữ lời hứa.'),
('MC_023', 'MULTIPLE_CHOICE', 'Từ ghép nào viết ĐÚNG chính tả?', 'C', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Chỉnh chu" hay "chỉn chu"? Đáp án chuẩn là "chỉn chu".'),
('MC_024', 'MULTIPLE_CHOICE', 'Con sông nào dài nhất chảy qua lãnh thổ Việt Nam (tính phần chảy qua Việt Nam hay hệ thống sông)? Chọn sông nổi tiếng nhất miền Nam có 9 cửa biển.', 'B', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Sông Cửu Long (hạ lưu sông Mê Kông) đổ ra biển qua nhiều cửa.'),
('MC_025', 'MULTIPLE_CHOICE', 'Nếu bạn có 1 que diêm và bước vào căn phòng tối có đèn dầu, bếp củi và nến, bạn thắp cái gì trước?', 'A', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Bạn phải quẹt que diêm trước thì mới có lửa thắp các thứ khác.'),
('MC_026', 'MULTIPLE_CHOICE', 'Từ nào sau đây KHÔNG phải từ ghép (mà là từ láy)?', 'D', 'MEDIUM', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Long lanh" là từ láy âm đầu "l", các từ còn lại là từ ghép.'),
('MC_027', 'MULTIPLE_CHOICE', 'Cái gì có răng mà không bao giờ biết cắn?', 'C', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cái lược (hoặc cái cưa) có răng nhưng không biết cắn.'),
('MC_028', 'MULTIPLE_CHOICE', 'Từ ghép "sách vở" có nghĩa là gì?', 'B', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Sách vở" là từ ghép tổng hợp chỉ đồ dùng học tập nói chung.'),
('MC_029', 'MULTIPLE_CHOICE', 'Từ nào viết ĐÚNG chính tả?', 'A', 'HARD', TRUE, 'VERIFIED', 'Biên soạn nội bộ', '"Xán lạn" (với x và a) là cách viết chuẩn nghĩa rực rỡ, tươi sáng.'),
('MC_030', 'MULTIPLE_CHOICE', 'Cái gì không có cánh mà biết bay, không có miệng mà biết thổi?', 'D', 'EASY', TRUE, 'VERIFIED', 'Biên soạn nội bộ', 'Cơn gió bay khắp nơi và thổi vi vu.');

INSERT INTO question_choices (question_id, choice_label, choice_text)
SELECT id, 'A', 'Xe máy' FROM questions WHERE code = 'MC_011' UNION ALL
SELECT id, 'B', 'Quần áo' FROM questions WHERE code = 'MC_011' UNION ALL
SELECT id, 'C', 'Bánh chưng' FROM questions WHERE code = 'MC_011' UNION ALL
SELECT id, 'D', 'Sân bay' FROM questions WHERE code = 'MC_011' UNION ALL

SELECT id, 'A', 'Khờ' FROM questions WHERE code = 'MC_012' UNION ALL
SELECT id, 'B', 'Khô' FROM questions WHERE code = 'MC_012' UNION ALL
SELECT id, 'C', 'Kho' FROM questions WHERE code = 'MC_012' UNION ALL
SELECT id, 'D', 'Khá' FROM questions WHERE code = 'MC_012' UNION ALL

SELECT id, 'A', 'Đồ đạc nói chung' FROM questions WHERE code = 'MC_013' UNION ALL
SELECT id, 'B', 'Loài thực vật' FROM questions WHERE code = 'MC_013' UNION ALL
SELECT id, 'C', 'Thời tiết' FROM questions WHERE code = 'MC_013' UNION ALL
SELECT id, 'D', 'Âm nhạc' FROM questions WHERE code = 'MC_013' UNION ALL

SELECT id, 'A', 'Con kiến' FROM questions WHERE code = 'MC_014' UNION ALL
SELECT id, 'B', 'Con rắn' FROM questions WHERE code = 'MC_014' UNION ALL
SELECT id, 'C', 'Con ốc' FROM questions WHERE code = 'MC_014' UNION ALL
SELECT id, 'D', 'Con đường' FROM questions WHERE code = 'MC_014' UNION ALL

SELECT id, 'A', 'Sợi dây' FROM questions WHERE code = 'MC_015' UNION ALL
SELECT id, 'B', 'Cái thước' FROM questions WHERE code = 'MC_015' UNION ALL
SELECT id, 'C', 'Cái rãnh (mương)' FROM questions WHERE code = 'MC_015' UNION ALL
SELECT id, 'D', 'Cái kéo' FROM questions WHERE code = 'MC_015' UNION ALL

SELECT id, 'A', 'Xáng xuốt' FROM questions WHERE code = 'MC_016' UNION ALL
SELECT id, 'B', 'Sáng suốt' FROM questions WHERE code = 'MC_016' UNION ALL
SELECT id, 'C', 'Sáng xuốt' FROM questions WHERE code = 'MC_016' UNION ALL
SELECT id, 'D', 'Xáng suốt' FROM questions WHERE code = 'MC_016' UNION ALL

SELECT id, 'A', '1 tháng' FROM questions WHERE code = 'MC_017' UNION ALL
SELECT id, 'B', '4 tháng' FROM questions WHERE code = 'MC_017' UNION ALL
SELECT id, 'C', '7 tháng' FROM questions WHERE code = 'MC_017' UNION ALL
SELECT id, 'D', '12 tháng' FROM questions WHERE code = 'MC_017' UNION ALL

SELECT id, 'A', 'Nhẫn nại' FROM questions WHERE code = 'MC_018' UNION ALL
SELECT id, 'B', 'Nóng vội' FROM questions WHERE code = 'MC_018' UNION ALL
SELECT id, 'C', 'Lơ đãng' FROM questions WHERE code = 'MC_018' UNION ALL
SELECT id, 'D', 'Bất cẩn' FROM questions WHERE code = 'MC_018' UNION ALL

SELECT id, 'A', 'Ngọn đèn' FROM questions WHERE code = 'MC_019' UNION ALL
SELECT id, 'B', 'Con tem thư' FROM questions WHERE code = 'MC_019' UNION ALL
SELECT id, 'C', 'Bản đồ' FROM questions WHERE code = 'MC_019' UNION ALL
SELECT id, 'D', 'Cái la bàn' FROM questions WHERE code = 'MC_019' UNION ALL

SELECT id, 'A', 'Từ láy hoàn toàn' FROM questions WHERE code = 'MC_020' UNION ALL
SELECT id, 'B', 'Từ ghép đẳng lập' FROM questions WHERE code = 'MC_020' UNION ALL
SELECT id, 'C', 'Từ ghép chính phụ' FROM questions WHERE code = 'MC_020' UNION ALL
SELECT id, 'D', 'Từ đơn' FROM questions WHERE code = 'MC_020' UNION ALL

SELECT id, 'A', 'Con dốc' FROM questions WHERE code = 'MC_021' UNION ALL
SELECT id, 'B', 'Con cua' FROM questions WHERE code = 'MC_021' UNION ALL
SELECT id, 'C', 'Con rùa' FROM questions WHERE code = 'MC_021' UNION ALL
SELECT id, 'D', 'Con nhím' FROM questions WHERE code = 'MC_021' UNION ALL

SELECT id, 'A', 'Bí mật' FROM questions WHERE code = 'MC_022' UNION ALL
SELECT id, 'B', 'Tiền bạc' FROM questions WHERE code = 'MC_022' UNION ALL
SELECT id, 'C', 'Món quà' FROM questions WHERE code = 'MC_022' UNION ALL
SELECT id, 'D', 'Lời hứa' FROM questions WHERE code = 'MC_022' UNION ALL

SELECT id, 'A', 'Chỉnh chu' FROM questions WHERE code = 'MC_023' UNION ALL
SELECT id, 'B', 'Chín chu' FROM questions WHERE code = 'MC_023' UNION ALL
SELECT id, 'C', 'Chỉn chu' FROM questions WHERE code = 'MC_023' UNION ALL
SELECT id, 'D', 'Chĩn chu' FROM questions WHERE code = 'MC_023' UNION ALL

SELECT id, 'A', 'Sông Hồng' FROM questions WHERE code = 'MC_024' UNION ALL
SELECT id, 'B', 'Sông Cửu Long' FROM questions WHERE code = 'MC_024' UNION ALL
SELECT id, 'C', 'Sông Hương' FROM questions WHERE code = 'MC_024' UNION ALL
SELECT id, 'D', 'Sông Đà' FROM questions WHERE code = 'MC_024' UNION ALL

SELECT id, 'A', 'Que diêm' FROM questions WHERE code = 'MC_025' UNION ALL
SELECT id, 'B', 'Đèn dầu' FROM questions WHERE code = 'MC_025' UNION ALL
SELECT id, 'C', 'Ngọn nến' FROM questions WHERE code = 'MC_025' UNION ALL
SELECT id, 'D', 'Bếp củi' FROM questions WHERE code = 'MC_025' UNION ALL

SELECT id, 'A', 'Nhà cửa' FROM questions WHERE code = 'MC_026' UNION ALL
SELECT id, 'B', 'Sách vở' FROM questions WHERE code = 'MC_026' UNION ALL
SELECT id, 'C', 'Hoa quả' FROM questions WHERE code = 'MC_026' UNION ALL
SELECT id, 'D', 'Long lanh' FROM questions WHERE code = 'MC_026' UNION ALL

SELECT id, 'A', 'Con chó' FROM questions WHERE code = 'MC_027' UNION ALL
SELECT id, 'B', 'Con mèo' FROM questions WHERE code = 'MC_027' UNION ALL
SELECT id, 'C', 'Cái lược' FROM questions WHERE code = 'MC_027' UNION ALL
SELECT id, 'D', 'Cái chén' FROM questions WHERE code = 'MC_027' UNION ALL

SELECT id, 'A', 'Chỉ riêng sách giáo khoa' FROM questions WHERE code = 'MC_028' UNION ALL
SELECT id, 'B', 'Đồ dùng học tập nói chung' FROM questions WHERE code = 'MC_028' UNION ALL
SELECT id, 'C', 'Chỉ vở ô ly' FROM questions WHERE code = 'MC_028' UNION ALL
SELECT id, 'D', 'Bàn học' FROM questions WHERE code = 'MC_028' UNION ALL

SELECT id, 'A', 'Xán lạn' FROM questions WHERE code = 'MC_029' UNION ALL
SELECT id, 'B', 'Sáng lạng' FROM questions WHERE code = 'MC_029' UNION ALL
SELECT id, 'C', 'Xán lạng' FROM questions WHERE code = 'MC_029' UNION ALL
SELECT id, 'D', 'Sán lạn' FROM questions WHERE code = 'MC_029' UNION ALL

SELECT id, 'A', 'Con chim' FROM questions WHERE code = 'MC_030' UNION ALL
SELECT id, 'B', 'Chiếc máy bay' FROM questions WHERE code = 'MC_030' UNION ALL
SELECT id, 'C', 'Cái quạt' FROM questions WHERE code = 'MC_030' UNION ALL
SELECT id, 'D', 'Cơn gió' FROM questions WHERE code = 'MC_030';
