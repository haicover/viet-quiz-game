-- Đợt B: Tag existing questions into proper Vietnamese topics and seed 60 new
-- MULTIPLE_CHOICE questions covering all 10 Vietnamese topics with EASY/MEDIUM/HARD tiers.

-- Re-tag legacy seeded questions so topic filtering is meaningful right away
UPDATE questions SET topic_code = 'CA_DAO_TUC_NGU' WHERE type IN ('FILL_BLANK', 'WORD_ARRANGEMENT') AND topic_code = 'DO_MEO_DAN_GIAN';
UPDATE questions SET topic_code = 'TIENG_VIET_VAN_HOC' WHERE type = 'MULTIPLE_CHOICE' AND content ILIKE '%chính tả%' AND topic_code = 'DO_MEO_DAN_GIAN';

-- Helper function to insert a verified MULTIPLE_CHOICE question with 4 choices cleanly
CREATE OR REPLACE FUNCTION pg_temp.seed_mc(
    p_code VARCHAR,
    p_topic VARCHAR,
    p_diff VARCHAR,
    p_level INT,
    p_content TEXT,
    p_a TEXT,
    p_b TEXT,
    p_c TEXT,
    p_d TEXT,
    p_correct VARCHAR,
    p_hint TEXT,
    p_exp TEXT
) RETURNS VOID AS $$
DECLARE
    v_qid BIGINT;
BEGIN
    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)
    VALUES (p_code, 'MULTIPLE_CHOICE', p_topic, p_content, p_correct, p_diff, p_level, TRUE, 'VERIFIED', 'Biên soạn nội dung Việt Nam', p_hint, p_exp)
    ON CONFLICT (code) DO NOTHING
    RETURNING id INTO v_qid;

    IF v_qid IS NOT NULL THEN
        INSERT INTO question_choices (question_id, choice_label, choice_text) VALUES
            (v_qid, 'A', p_a),
            (v_qid, 'B', p_b),
            (v_qid, 'C', p_c),
            (v_qid, 'D', p_d);
        INSERT INTO question_game_modes (question_id, game_mode) VALUES
            (v_qid, 'MILLIONAIRE'),
            (v_qid, 'NHANH_NHU_CHOP')
        ON CONFLICT DO NOTHING;
    END IF;
END;
$$ LANGUAGE plpgsql;

-- 1. CA_DAO_TUC_NGU
SELECT pg_temp.seed_mc('VN_CD_01','CA_DAO_TUC_NGU','EASY',1,'Câu tục ngữ "Có công mài sắt, có ngày nên..." kết thúc bằng từ nào?','kim','dao','kéo','kiếm','A','Vật nhỏ bằng thép dùng để khâu vá.','Câu tục ngữ khuyên con người kiên trì sẽ thành công.');
SELECT pg_temp.seed_mc('VN_CD_02','CA_DAO_TUC_NGU','EASY',2,'Thành ngữ nào khuyên con người biết ơn người đi trước?','Uống nước nhớ nguồn','Nước chảy đá mòn','Chó cắn áo rách','Ăn không nói có','A','Nhắc nhớ đến cội nguồn, nơi khởi đầu.','Uống nước nhớ nguồn là truyền thống đạo lý quý báu của người Việt.');
SELECT pg_temp.seed_mc('VN_CD_03','CA_DAO_TUC_NGU','MEDIUM',6,'Trong câu "Thương nhau mấy núi cũng trèo, mấy sông cũng lội, mấy ... cũng qua", từ còn thiếu là gì?','đèo','rừng','biển','đồng','A','Đoạn đường uốn lượn vượt qua núi cao.','Đèo là hình ảnh quen thuộc trong ca dao Việt Nam về tình nghĩa.');
SELECT pg_temp.seed_mc('VN_CD_04','CA_DAO_TUC_NGU','MEDIUM',7,'Câu tục ngữ "Chuồn chuồn bay thấp thì mưa, bay cao thì nắng, bay vừa thì..." kết thúc bằng từ nào?','râm','gió','sương','lạnh','A','Trời mát mẻ, không nắng gắt.','Kinh nghiệm dân gian quan sát loài chuồn chuồn để dự báo thời tiết.');
SELECT pg_temp.seed_mc('VN_CD_05','CA_DAO_TUC_NGU','HARD',9,'Câu tục ngữ "Cái nết đánh chết cái đẹp" đề cao điều gì?','Phẩm hạnh, đạo đức bên trong','Ngoại hình sang trọng','Sự giàu có về tiền bạc','Địa vị xã hội','A','Cái nết chỉ tính cách và đức hạnh.','Dân gian coi trọng nhân cách hơn vẻ bề ngoài.');
SELECT pg_temp.seed_mc('VN_CD_06','CA_DAO_TUC_NGU','HARD',10,'Trong kho tàng tục ngữ, câu "Nhất nước, nhì phân, tam cần, tứ giống" dùng trong lĩnh vực nào?','Sản xuất nông nghiệp lúa nước','Chăn nuôi gia cầm','Xây dựng nhà cửa','Buôn bán đường thủy','A','Nói về 4 yếu tố quyết định mùa màng.','Đây là kinh nghiệm trồng lúa nước truyền đời của nông dân Việt Nam.');

-- 2. LICH_SU_VN
SELECT pg_temp.seed_mc('VN_LS_01','LICH_SU_VN','EASY',1,'Vị anh hùng nào chỉ huy trận Bạch Đằng năm 938 đánh tan quân Nam Hán?','Ngô Quyền','Trần Hưng Đạo','Quang Trung','Lý Thường Kiệt','A','Người dùng kế đóng cọc gỗ bịt sắt dưới lòng sông.','Ngô Quyền đại thắng năm 938, mở ra kỷ nguyên độc lập lâu dài.');
SELECT pg_temp.seed_mc('VN_LS_02','LICH_SU_VN','EASY',2,'Chiến thắng Điện Biên Phủ lịch sử diễn ra vào ngày nào năm 1954?','07/05/1954','30/04/1954','02/09/1954','19/08/1954','A','Đầu tháng 5 năm 1954.','Chiến thắng Điện Biên Phủ ngày 7/5/1954 chấn động địa cầu.');
SELECT pg_temp.seed_mc('VN_LS_03','LICH_SU_VN','MEDIUM',6,'Vị vua nào ban "Chiếu dời đô" chuyển kinh đô từ Hoa Lư ra Thăng Long năm 1010?','Lý Thái Tổ','Đinh Tiên Hoàng','Lê Đại Hành','Trần Thái Tông','A','Tên húy là Lý Công Uẩn.','Năm 1010, Lý Thái Tổ dời đô về thành Đại La và đổi tên thành Thăng Long.');
SELECT pg_temp.seed_mc('VN_LS_04','LICH_SU_VN','MEDIUM',7,'Bộ phim tài liệu - lịch sử nổi tiếng về trận chiến 81 ngày đêm năm 1972 gắn với địa danh nào?','Thành cổ Quảng Trị','Cầu Hiền Lương','Địa đạo Củ Chi','Hàm Rồng','A','Nằm ở tỉnh Quảng Trị bên dòng Thạch Hãn.','Thành cổ Quảng Trị là biểu tượng bất khuất năm 1972.');
SELECT pg_temp.seed_mc('VN_LS_05','LICH_SU_VN','HARD',9,'Triều đại nhà Trần đánh bại quân Nguyên - Mông tổng cộng bao nhiêu lần?','3 lần','2 lần','4 lần','1 lần','A','Vào các năm 1258, 1285 và 1287-1288.','Quân dân nhà Trần lập kỳ tích 3 lần đại phá quân Nguyên - Mông.');
SELECT pg_temp.seed_mc('VN_LS_06','LICH_SU_VN','HARD',10,'Bản "Tuyên ngôn Độc lập" đầu tiên của nước ta - bài thơ "Nam quốc sơn hà" - gắn với trận chiến nào?','Phòng tuyến sông Như Nguyệt','Trận Đống Đa','Trận Chi Lăng','Trận Rạch Gầm - Xoài Mút','A','Thế kỷ XI dưới thời nhà Lý.','Bài thơ thần vang lên trên phòng tuyến sông Như Nguyệt năm 1077.');

-- 3. DIA_LY_3_MIEN
SELECT pg_temp.seed_mc('VN_DL_01','DIA_LY_3_MIEN','EASY',1,'Đỉnh núi nào được mệnh danh là "Nóc nhà Đông Dương"?','Phan Xi Păng','Bạch Mã','Tà Xùa','Lang Biang','A','Cao 3.143m, thuộc dãy Hoàng Liên Sơn.','Phan Xi Păng ở Lào Cai là đỉnh núi cao nhất Việt Nam và Đông Dương.');
SELECT pg_temp.seed_mc('VN_DL_02','DIA_LY_3_MIEN','EASY',2,'Phố cổ Hội An thuộc tỉnh nào của Việt Nam?','Quảng Nam','Đà Nẵng','Thừa Thiên Huế','Quảng Ngãi','A','Nằm bên hạ lưu sông Thu Bồn.','Hội An là di sản văn hóa thế giới tại tỉnh Quảng Nam.');
SELECT pg_temp.seed_mc('VN_DL_03','DIA_LY_3_MIEN','MEDIUM',6,'Tỉnh nào của Việt Nam có diện tích tự nhiên lớn nhất cả nước?','Nghệ An','Gia Lai','Sơn La','Thanh Hóa','A','Quê hương Chủ tịch Hồ Chí Minh.','Nghệ An có diện tích hơn 16.400 km2, lớn nhất cả nước.');
SELECT pg_temp.seed_mc('VN_DL_04','DIA_LY_3_MIEN','MEDIUM',7,'Hồ nước ngọt tự nhiên lớn nhất Việt Nam nằm ở tỉnh Bắc Kạn là hồ nào?','Hồ Ba Bể','Hồ Tuyền Lâm','Hồ Tây','Hồ Dầu Tiếng','A','Thuộc Vườn quốc gia ở vùng Đông Bắc.','Hồ Ba Bể hình thành từ ba nhánh hồ Pe Lầm, Pe Lù, Pe Lèng.');
SELECT pg_temp.seed_mc('VN_DL_05','DIA_LY_3_MIEN','HARD',9,'Đèo nào được mệnh danh là một trong "Tứ đại đỉnh đèo" nối Lai Châu và Lào Cai?','Đèo Ô Quy Hồ','Đèo Hải Vân','Đèo Cả','Đèo Ngang','A','Nằm ngay dưới chân dãy Hoàng Liên Sơn.','Ô Quy Hồ dài gần 50km, là đèo hiểm trở bậc nhất miền Bắc.');
SELECT pg_temp.seed_mc('VN_DL_06','DIA_LY_3_MIEN','HARD',10,'Điểm cực Nam trên đất liền của Việt Nam (Mũi Cà Mau) thuộc huyện nào?','Ngọc Hiển','Năm Căn','Đầm Dơi','U Minh','A','Nơi có cột mốc tọa độ quốc gia GPS 0001.','Đất Mũi thuộc huyện Ngọc Hiển, tỉnh Cà Mau.');

-- 4. AM_THUC_DOI_SONG
SELECT pg_temp.seed_mc('VN_AT_01','AM_THUC_DOI_SONG','EASY',1,'Món ăn truyền thống nào hình vuông không thể thiếu trong mâm cỗ Tết miền Bắc?','Bánh chưng','Bánh tét','Bánh ít','Bánh pía','A','Gắn với truyền thuyết Lang Liêu.','Bánh chưng gói bằng lá dong, tượng trưng cho Đất.');
SELECT pg_temp.seed_mc('VN_AT_02','AM_THUC_DOI_SONG','EASY',2,'Cơm tấm sườn bì chả là đặc sản gắn liền với thành phố nào?','TP. Hồ Chí Minh','Hà Nội','Đà Nẵng','Cần Thơ','A','Món ăn sáng trứ danh của Sài Gòn.','Cơm tấm là nét ẩm thực bình dân biểu tượng của TP.HCM.');
SELECT pg_temp.seed_mc('VN_AT_03','AM_THUC_DOI_SONG','MEDIUM',6,'Món "Cao lầu" với sợi mì vàng dai đặc trưng là đặc sản của địa phương nào?','Hội An','Nha Trang','Phan Thiết','Hải Phòng','A','Chỉ chuẩn vị khi dùng nước giếng Bá Lễ.','Cao lầu là món đặc sản lâu đời của phố cổ Hội An.');
SELECT pg_temp.seed_mc('VN_AT_04','AM_THUC_DOI_SONG','MEDIUM',7,'Nước mắm truyền thống nổi tiếng bậc nhất vùng biển Tây Nam thuộc hòn đảo nào?','Phú Quốc','Cát Bà','Lý Sơn','Côn Đảo','A','Hòn đảo lớn nhất Việt Nam ở Kiên Giang.','Nước mắm Phú Quốc được bảo hộ chỉ dẫn địa lý châu Âu.');
SELECT pg_temp.seed_mc('VN_AT_05','AM_THUC_DOI_SONG','HARD',9,'Bánh đậu xanh truyền thống lâu đời nhất nổi tiếng ở tỉnh nào?','Hải Dương','Bắc Ninh','Nam Định','Thái Bình','A','Nằm giữa Hà Nội và Hải Phòng.','Bánh đậu xanh Hải Dương nổi tiếng thơm béo, tan ngay khi thưởng thức.');
SELECT pg_temp.seed_mc('VN_AT_06','AM_THUC_DOI_SONG','HARD',10,'Trong món Bún bò Huế chuẩn vị, gia vị tạo mùi thơm đặc trưng không thể thiếu là gì?','Sả và mắm ruốc','Mẻ và thì là','Ngò gai và hẹ','Quế và hồi','A','Hai nguyên liệu tạo nên hương vị cố đô.','Mắm ruốc Huế và sả đập dập làm nên linh hồn nồi nước dùng bún bò Huế.');

-- 5. THE_THAO_VN
SELECT pg_temp.seed_mc('VN_TT_01','THE_THAO_VN','EASY',1,'Đội tuyển bóng đá Việt Nam vô địch AFF Cup lần đầu tiên vào năm nào?','2008','2018','2004','2014','A','Dưới thời HLV Henrique Calisto.','Việt Nam thắng Thái Lan ở chung kết AFF Suzuki Cup 2008.');
SELECT pg_temp.seed_mc('VN_TT_02','THE_THAO_VN','EASY',2,'Kỳ tích "Thường Châu tuyết trắng" của U23 Việt Nam diễn ra vào năm nào?','2018','2019','2016','2022','A','Á quân U23 châu Á dưới thời HLV Park Hang-seo.','Năm 2018, U23 Việt Nam giành ngôi Á quân châu Á đầy cảm xúc.');
SELECT pg_temp.seed_mc('VN_TT_03','THE_THAO_VN','MEDIUM',6,'Vận động viên nào mang về tấm Huy chương Vàng Olympic đầu tiên trong lịch sử thể thao Việt Nam?','Hoàng Xuân Vinh','Nguyễn Thị Ánh Viên','Trần Hiếu Ngân','Thạch Kim Tuấn','A','Ở môn bắn súng năm 2016.','Xạ thủ Hoàng Xuân Vinh giành HCV Olympic Rio 2016 nội dung 10m súng ngắn hơi.');
SELECT pg_temp.seed_mc('VN_TT_04','THE_THAO_VN','MEDIUM',7,'Đội tuyển bóng đá nữ Việt Nam lần đầu tiên giành vé dự World Cup vào năm nào?','2023','2019','2015','2022','A','Giải đấu tổ chức tại Úc và New Zealand.','Năm 2023, bóng đá nữ Việt Nam lần đầu góp mặt tại sân chơi World Cup.');
SELECT pg_temp.seed_mc('VN_TT_05','THE_THAO_VN','HARD',9,'Cầu thủ nào ghi bàn thắng quyết định ở trận chung kết lượt về AFF Cup 2018 trên sân Mỹ Đình?','Nguyễn Anh Đức','Nguyễn Quang Hải','Đoàn Văn Hậu','Phan Văn Đức','A','Pha bắt vô-lê chân trái đẹp mắt ngay phút thứ 6.','Anh Đức ghi bàn duy nhất giúp Việt Nam thắng Malaysia 1-0 lượt về.');
SELECT pg_temp.seed_mc('VN_TT_06','THE_THAO_VN','HARD',10,'Sân vận động quốc gia Mỹ Đình có sức chứa khoảng bao nhiêu nghìn chỗ ngồi?','40.000 chỗ','25.000 chỗ','60.000 chỗ','80.000 chỗ','A','Khánh thành năm 2003 phục vụ SEA Games 22.','Sân Mỹ Đình tại Hà Nội có sức chứa khoảng 40.192 khán giả.');

-- 6. GIAI_TRI_PHIM_NHAC
SELECT pg_temp.seed_mc('VN_GT_01','GIAI_TRI_PHIM_NHAC','EASY',1,'Nhạc sĩ nào sáng tác bài "Tiến quân ca" (Quốc ca Việt Nam)?','Văn Cao','Phạm Tuyên','Hoàng Việt','Trịnh Công Sơn','A','Sáng tác năm 1944.','Nhạc sĩ Văn Cao sáng tác Tiến quân ca năm 1944.');
SELECT pg_temp.seed_mc('VN_GT_02','GIAI_TRI_PHIM_NHAC','EASY',2,'Ca khúc "Như có Bác trong ngày đại thắng" là sáng tác của nhạc sĩ nào?','Phạm Tuyên','Huy Du','Phan Huỳnh Điểu','Đỗ Nhuận','A','Sáng tác ngay đêm 28/4/1975.','Bài hát vang lên khắp cả nước trong niềm vui thống nhất năm 1975.');
SELECT pg_temp.seed_mc('VN_GT_03','GIAI_TRI_PHIM_NHAC','MEDIUM',6,'Bộ phim điện ảnh Việt Nam kinh điển "Cánh đồng hoang" (1979) lấy bối cảnh vùng nào?','Đồng Tháp Mười','Tây Nguyên','Vùng núi Tây Bắc','Đồng bằng sông Hồng','A','Vùng đất ngập nước miền Tây Nam Bộ.','Cánh đồng hoang đoạt Huy chương Vàng Liên hoan phim Moskva 1981.');
SELECT pg_temp.seed_mc('VN_GT_04','GIAI_TRI_PHIM_NHAC','MEDIUM',7,'Đạo diễn bộ phim truyền hình "Đất phương Nam" (1997) nổi tiếng là ai?','Nguyễn Vinh Sơn','Vũ Ngọc Đãng','Lê Hoàng','Trần Anh Hùng','A','Gắn liền với nhân vật Bé An và thằng Cò.','Đất phương Nam là một trong những phim truyền hình Việt được yêu mến nhất.');
SELECT pg_temp.seed_mc('VN_GT_05','GIAI_TRI_PHIM_NHAC','HARD',9,'Nghệ thuật đờn ca tài tử Nam Bộ được UNESCO công nhận là Di sản văn hóa phi vật thể đại diện của nhân loại vào năm nào?','2013','2009','2016','2005','A','Đầu thập niên 2010.','UNESCO vinh danh đờn ca tài tử Nam Bộ vào tháng 12/2013.');
SELECT pg_temp.seed_mc('VN_GT_06','GIAI_TRI_PHIM_NHAC','HARD',10,'Bộ phim hoạt hình Việt Nam đầu tiên có màu ra đời năm 1959 mang tên gì?','Đáng đời thằng Cáo','Con sáo biết nói','Mèo Con','Gà trống hoa mơ','A','Sản xuất bởi Xưởng phim Hoạt hình Việt Nam.','Đáng đời thằng Cáo mở đầu lịch sử phim hoạt hình Việt Nam.');

-- 7. KHOA_HOC_CONG_NGHE
SELECT pg_temp.seed_mc('VN_KH_01','KHOA_HOC_CONG_NGHE','EASY',1,'Đầu số điện thoại khẩn cấp gọi Cứu hỏa tại Việt Nam là số nào?','114','113','115','111','A','113 Công an, 115 Cấp cứu.','Số 114 là tổng đài báo cháy, cứu nạn cứu hộ toàn quốc.');
SELECT pg_temp.seed_mc('VN_KH_02','KHOA_HOC_CONG_NGHE','EASY',2,'Đơn vị tiền tệ chính thức của Việt Nam có mã quốc tế ISO là gì?','VND','VNM','ĐVN','VNC','A','Gồm 3 chữ cái tiếng Anh.','Mã quốc tế của Đồng Việt Nam là VND.');
SELECT pg_temp.seed_mc('VN_KH_03','KHOA_HOC_CONG_NGHE','MEDIUM',6,'Vệ tinh viễn thông đầu tiên của Việt Nam được phóng lên quỹ đạo năm 2008 tên là gì?','VINASAT-1','VINASAT-2','LOTUSat-1','MicroDragon','A','Đánh dấu bước tiến công nghệ vũ trụ Việt Nam.','VINASAT-1 phóng thành công ngày 18/4/2008.');
SELECT pg_temp.seed_mc('VN_KH_04','KHOA_HOC_CONG_NGHE','MEDIUM',7,'Nhà máy thủy điện nào có công suất lớn nhất Việt Nam hiện nay?','Thủy điện Sơn La','Thủy điện Hòa Bình','Thủy điện Yaly','Thủy điện Trị An','A','Công suất 2.400 MW trên sông Đà.','Thủy điện Sơn La là nhà máy thủy điện lớn nhất Đông Nam Á.');
SELECT pg_temp.seed_mc('VN_KH_05','KHOA_HOC_CONG_NGHE','HARD',9,'Nhà khoa học Việt Nam nào là người Việt Nam đầu tiên đoạt giải thưởng Fields (được ví như Nobel Toán học)?','Ngô Bảo Châu','Tôn Thất Tùng','Trần Đại Nghĩa','Lê Văn Thiêm','A','Với công trình chứng minh Bổ đề cơ bản.','GS. Ngô Bảo Châu đoạt Huy chương Fields năm 2010.');
SELECT pg_temp.seed_mc('VN_KH_06','KHOA_HOC_CONG_NGHE','HARD',10,'Tên lửa chống tăng và súng không giật nổi tiếng trong kháng chiến do giáo sư - kỹ sư Việt Nam nào chế tạo?','Trần Đại Nghĩa','Tạ Quang Bửu','Lương Định Của','Nguyễn Văn Huyên','A','Ông là Cục trưởng Cục Quân giới đầu tiên.','GS. Trần Đại Nghĩa có đóng góp to lớn cho nền công nghiệp quốc phòng Việt Nam.');

-- 8. TIENG_VIET_VAN_HOC
SELECT pg_temp.seed_mc('VN_TV_01','TIENG_VIET_VAN_HOC','EASY',1,'Ai là tác giả của kiệt tác "Truyện Kiều"?','Nguyễn Du','Nguyễn Trãi','Hồ Xuân Hương','Nguyễn Khuyến','A','Đại thi hào dân tộc quê Hà Tĩnh.','Truyện Kiều gồm 3.254 câu thơ lục bát bất hủ của Nguyễn Du.');
SELECT pg_temp.seed_mc('VN_TV_02','TIENG_VIET_VAN_HOC','EASY',2,'Hệ thống chữ Quốc ngữ hiện đại của Việt Nam sử dụng bảng chữ cái nào?','Latinh','Chữ Hán','Chữ Nôm','Chữ Phạn','A','Kết hợp dấu mũ và dấu thanh điệu.','Chữ Quốc ngữ dùng ký tự Latinh kèm dấu phụ tiếng Việt.');
SELECT pg_temp.seed_mc('VN_TV_03','TIENG_VIET_VAN_HOC','MEDIUM',6,'Tác phẩm "Dế Mèn phiêu lưu ký" nổi tiếng của nhà văn nào?','Tô Hoài','Nam Cao','Vũ Trọng Phụng','Ngô Tất Tố','A','Tác phẩm văn học thiếu nhi kinh điển Việt Nam.','Nhà văn Tô Hoài sáng tác Dế Mèn phiêu lưu ký năm 1941.');
SELECT pg_temp.seed_mc('VN_TV_04','TIENG_VIET_VAN_HOC','MEDIUM',7,'Thể thơ truyền thống gồm các cặp câu 6 tiếng và 8 tiếng xen kẽ gọi là gì?','Lục bát','Song thất lục bát','Thất ngôn bát cú','Ngũ ngôn','A','Lục là 6, bát là 8.','Lục bát là thể thơ đặc trưng nhất của ca dao và Truyện Kiều.');
SELECT pg_temp.seed_mc('VN_TV_05','TIENG_VIET_VAN_HOC','HARD',9,'Nhà văn nào là tác giả truyện ngắn nổi tiếng "Chí Phèo"?','Nam Cao','Nguyễn Công Hoan','Thạch Lam','Nguyễn Tuân','A','Quê ở Lý Nhân, Hà Nam.','Nam Cao sáng tác Chí Phèo năm 1941 (tên ban đầu Cái lò gạch cũ).');
SELECT pg_temp.seed_mc('VN_TV_06','TIENG_VIET_VAN_HOC','HARD',10,'Trong tiếng Việt chuẩn hiện nay có bao nhiêu thanh điệu?','6 thanh','5 thanh','4 thanh','7 thanh','A','Ngang, huyền, sắc, hỏi, ngã, nặng.','Tiếng Việt chuẩn có 6 thanh điệu giúp tạo nên sự giàu nhạc tính.');

-- 9. LE_TET_PHONG_TUC
SELECT pg_temp.seed_mc('VN_LT_01','LE_TET_PHONG_TUC','EASY',1,'Mâm ngũ quả Tết miền Nam truyền thống thường có 4 loại quả đọc chệch thành câu chúc gì?','Cầu vừa đủ xài','Cầu sung vừa đủ','Phát tài phát lộc','An khang thịnh vượng','A','Mãng cầu, dừa, đu đủ, xoài.','Người miền Nam chuộng ý nghĩa cầu mong đủ đầy, sung túc.');
SELECT pg_temp.seed_mc('VN_LT_02','LE_TET_PHONG_TUC','EASY',2,'Ngày Giỗ Tổ Hùng Vương hằng năm rơi vào ngày nào theo Âm lịch?','10/3 Âm lịch','15/8 Âm lịch','05/5 Âm lịch','01/1 Âm lịch','A','Dù ai đi ngược về xuôi...','Giỗ Tổ Hùng Vương tổ chức vào mùng 10 tháng 3 Âm lịch.');
SELECT pg_temp.seed_mc('VN_LT_03','LE_TET_PHONG_TUC','MEDIUM',6,'Tết Đoan Ngọ (mùng 5/5 Âm lịch) ở Việt Nam còn được gọi dân dã là Tết gì?','Tết giết sâu bọ','Tết trông trăng','Tết Hàn thực','Tết ông Công','A','Thường ăn cơm rượu nếp vào sáng sớm.','Người Việt có tục ăn trái cây, cơm rượu nếp để trừ sâu bọ trong người.');
SELECT pg_temp.seed_mc('VN_LT_04','LE_TET_PHONG_TUC','MEDIUM',7,'Lễ hội chùa Hương nổi tiếng diễn ra tại huyện nào của Hà Nội?','Mỹ Đức','Ba Vì','Sóc Sơn','Đông Anh','A','Khai hội từ mùng 6 tháng Giêng Âm lịch.','Chùa Hương ở huyện Mỹ Đức, nổi tiếng với suối Yến và động Hương Tích.');
SELECT pg_temp.seed_mc('VN_LT_05','LE_TET_PHONG_TUC','HARD',9,'Theo phong tục, lễ cúng tiễn ông Công ông Táo về trời diễn ra vào ngày nào?','23 tháng Chạp','30 tháng Chạp','15 tháng Giêng','10 tháng 3','A','Thường thả cá chép ra sông, hồ.','Ngày 23 tháng Chạp Âm lịch hằng năm là Tết ông Công ông Táo.');
SELECT pg_temp.seed_mc('VN_LT_06','LE_TET_PHONG_TUC','HARD',10,'Bánh trôi, bánh chay là món ăn truyền thống trong dịp Tết nào?','Tết Hàn thực (3/3 Âm lịch)','Tết Trung thu','Tết Nguyên tiêu','Tết Đoan Ngọ','A','Dịp mùng 3 tháng 3 Âm lịch.','Tết Hàn thực người Việt làm bánh trôi, bánh chay dâng cúng tổ tiên.');

-- 10. DO_MEO_DAN_GIAN
SELECT pg_temp.seed_mc('VN_DM_01','DO_MEO_DAN_GIAN','EASY',1,'Con gì đầu dê mình ốc?','Con dốc','Con ốc sên','Con dê núi','Con hà mã','A','Chơi chữ ghép âm đầu và vần.','Đầu của "dê" (d) ghép mình của "ốc" = "dốc".');
SELECT pg_temp.seed_mc('VN_DM_02','DO_MEO_DAN_GIAN','EASY',2,'Cái gì càng rửa càng bẩn?','Nước','Khăn lau','Bát đĩa','Quần áo','A','Dùng nó để rửa mọi thứ.','Nước khi dùng rửa vật bẩn sẽ trở nên đục bẩn.');
SELECT pg_temp.seed_mc('VN_DM_03','DO_MEO_DAN_GIAN','MEDIUM',6,'Bánh gì ăn được mà không có bột, không có đường?','Bánh xe','Bánh chưng','Bánh tráng','Bánh bao','A','Câu đố mẹo về từ đồng âm.','Đó là bánh xe (nghĩa bóng không ăn được) hoặc đùa vui tiếng Việt.');
SELECT pg_temp.seed_mc('VN_DM_04','DO_MEO_DAN_GIAN','MEDIUM',7,'Từ nào trong tiếng Việt có 9 chữ "h"?','Chính','Hành','Học','Hình','A','Đọc to con số kèm từ "h".','"Chín" (số 9) thêm chữ "h" đọc là "Chính"!');
SELECT pg_temp.seed_mc('VN_DM_05','DO_MEO_DAN_GIAN','HARD',9,'Cái gì luôn ở phía trước bạn nhưng bạn không bao giờ nhìn thấy?','Tương lai','Cái bóng','Con đường','Mũi chân','A','Thuộc về thời gian.','Tương lai luôn ở phía trước nhưng không ai nhìn thấy trước được.');
SELECT pg_temp.seed_mc('VN_DM_06','DO_MEO_DAN_GIAN','HARD',10,'Bệnh gì mà bác sĩ giỏi nhất cũng phải bó tay?','Gãy tay','Cảm cúm','Đau đầu','Sốt cao','A','Đúng nghĩa đen của cụm từ "bó tay".','Gãy tay thì bác sĩ phải bó bột ở tay!');
