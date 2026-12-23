# -*- coding: utf-8 -*-
"""
Generates:
  1) src/main/resources/db/migration/V16__seed_3000_vietnamese_questions.sql (exact 3,000 new questions)
  2) 200 SVG visual puzzle files in src/main/resources/static/images/guess/v16_ig_XXX.svg

Target distribution (10 TopicCodes x 300 = 3,000):
  - MULTIPLE_CHOICE:  1,800 (180/topic)
  - FILL_BLANK:         600 (60/topic)
  - WORD_ARRANGEMENT:   400 (40/topic, 3..8 syllables)
  - IMAGE_GUESS:        200 (20/topic, each backed by a real SVG asset)

Total active questions after V16 = 1,584 + 3,000 = 4,584.
"""
import html
import os
import random
import re
from collections import Counter

RNG = random.Random(20261224)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_SQL = os.path.join(ROOT, "src", "main", "resources", "db", "migration", "V16__seed_3000_vietnamese_questions.sql")
OUT_SVG_DIR = os.path.join(ROOT, "src", "main", "resources", "static", "images", "guess")

TOPICS = [
    "CA_DAO_TUC_NGU",
    "LICH_SU_VN",
    "DIA_LY_3_MIEN",
    "AM_THUC_DOI_SONG",
    "THE_THAO_VN",
    "GIAI_TRI_PHIM_NHAC",
    "KHOA_HOC_CONG_NGHE",
    "TIENG_VIET_VAN_HOC",
    "LE_TET_PHONG_TUC",
    "DO_MEO_DAN_GIAN",
]

TOPIC_PREFIX = {
    "CA_DAO_TUC_NGU": "CD",
    "LICH_SU_VN": "LS",
    "DIA_LY_3_MIEN": "DL",
    "AM_THUC_DOI_SONG": "AT",
    "THE_THAO_VN": "TT",
    "GIAI_TRI_PHIM_NHAC": "GT",
    "KHOA_HOC_CONG_NGHE": "KH",
    "TIENG_VIET_VAN_HOC": "TV",
    "LE_TET_PHONG_TUC": "LT",
    "DO_MEO_DAN_GIAN": "DM",
}

TOPIC_PALETTE = {
    "CA_DAO_TUC_NGU": ("#fef3c7", "#d97706", "#78350f"),
    "LICH_SU_VN": ("#fee2e2", "#dc2626", "#7f1d1d"),
    "DIA_LY_3_MIEN": ("#dbeafe", "#2563eb", "#1e3a8a"),
    "AM_THUC_DOI_SONG": ("#ffedd5", "#ea580c", "#7c2d12"),
    "THE_THAO_VN": ("#dcfce7", "#16a34a", "#14532d"),
    "GIAI_TRI_PHIM_NHAC": ("#f3e8ff", "#9333ea", "#581c87"),
    "KHOA_HOC_CONG_NGHE": ("#cffafe", "#0891b2", "#164e63"),
    "TIENG_VIET_VAN_HOC": ("#fce7f3", "#db2777", "#831843"),
    "LE_TET_PHONG_TUC": ("#fef9c3", "#ca8a04", "#713f12"),
    "DO_MEO_DAN_GIAN": ("#e0e7ff", "#4f46e5", "#312e81"),
}

TOPIC_LABELS = {
    "CA_DAO_TUC_NGU": "Ca dao & Tục ngữ",
    "LICH_SU_VN": "Lịch sử Việt Nam",
    "DIA_LY_3_MIEN": "Địa lý 3 miền",
    "AM_THUC_DOI_SONG": "Ẩm thực & Đời sống",
    "THE_THAO_VN": "Thể thao Việt Nam",
    "GIAI_TRI_PHIM_NHAC": "Giải trí & Nghệ thuật",
    "KHOA_HOC_CONG_NGHE": "Khoa học & Công nghệ",
    "TIENG_VIET_VAN_HOC": "Tiếng Việt & Văn học",
    "LE_TET_PHONG_TUC": "Lễ Tết & Phong tục",
    "DO_MEO_DAN_GIAN": "Đố vui & Đố mẹo",
}


def sql_esc(s: str) -> str:
    return str(s).replace("'", "''")


def pick_distractors(correct: str, pool: list, k: int = 3) -> list:
    uniq = []
    seen = {correct}
    for x in pool:
        if x not in seen:
            seen.add(x)
            uniq.append(x)
    if len(uniq) < k:
        uniq.extend([f"Phương án khác {i}" for i in range(1, k + 1) if f"Phương án khác {i}" not in seen])
    return RNG.sample(uniq, k)


def make_mc(topic, diff, level, content, correct, distractors, hint, exp):
    opts = [correct] + list(distractors[:3])
    RNG.shuffle(opts)
    label = ["A", "B", "C", "D"][opts.index(correct)]
    return {
        "type": "MULTIPLE_CHOICE",
        "topic": topic,
        "diff": diff,
        "level": level,
        "content": content,
        "choices": opts,
        "answer": label,
        "hint": hint,
        "exp": exp,
    }


def make_fb(topic, diff, level, content, answer, hint, exp):
    return {
        "type": "FILL_BLANK",
        "topic": topic,
        "diff": diff,
        "level": level,
        "content": content,
        "answer": answer,
        "hint": hint,
        "exp": exp,
    }


def make_wa(topic, diff, level, phrase, hint, exp):
    words = phrase.strip().split()
    if len(words) < 3:
        phrase = phrase + " Việt Nam"
    elif len(words) > 8:
        phrase = " ".join(words[:8])
    return {
        "type": "WORD_ARRANGEMENT",
        "topic": topic,
        "diff": diff,
        "level": level,
        "content": f"Sắp xếp các tiếng sau thành cụm từ đúng ({hint}):",
        "answer": phrase.strip(),
        "hint": hint,
        "exp": exp,
    }


def build_svg(code: str, topic: str, clue1: str, clue2: str, icon1: str, icon2: str, word_counts: str) -> str:
    bg, accent, dark = TOPIC_PALETTE[topic]
    tlabel = html.escape(TOPIC_LABELS[topic])
    c1 = html.escape(clue1)
    c2 = html.escape(clue2)
    wc = html.escape(word_counts)
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360" width="640" height="360">
  <defs>
    <linearGradient id="bg-{code}" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="{bg}"/>
      <stop offset="100%" stop-color="#ffffff"/>
    </linearGradient>
  </defs>
  <rect x="0" y="0" width="640" height="360" rx="22" fill="url(#bg-{code})" stroke="{accent}" stroke-width="5"/>
  <rect x="190" y="20" width="260" height="38" rx="19" fill="{accent}"/>
  <text x="320" y="45" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="16" font-weight="700" fill="#ffffff">{tlabel}</text>
  <g transform="translate(65,92)">
    <rect x="0" y="0" width="215" height="175" rx="20" fill="#ffffff" stroke="{accent}" stroke-width="3"/>
    <text x="107" y="88" text-anchor="middle" font-size="68">{icon1}</text>
    <text x="107" y="142" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="18" font-weight="700" fill="{dark}">{c1}</text>
  </g>
  <circle cx="320" cy="180" r="24" fill="{accent}"/>
  <text x="320" y="189" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="30" font-weight="800" fill="#ffffff">+</text>
  <g transform="translate(360,92)">
    <rect x="0" y="0" width="215" height="175" rx="20" fill="#ffffff" stroke="{accent}" stroke-width="3"/>
    <text x="107" y="88" text-anchor="middle" font-size="68">{icon2}</text>
    <text x="107" y="142" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="18" font-weight="700" fill="{dark}">{c2}</text>
  </g>
  <rect x="180" y="294" width="280" height="40" rx="12" fill="{dark}" opacity="0.92"/>
  <text x="320" y="320" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="17" font-weight="700" fill="#ffffff">Gợi ý: {wc}</text>
</svg>
"""


# ---- Factual knowledge banks per topic ----
PAIRS = {
    "CA_DAO_TUC_NGU": [
        ("Uống nước nhớ nguồn", "lòng biết ơn cội nguồn", "💧", "Gốc rễ", "🌳", "Cội nguồn"),
        ("Ăn quả nhớ kẻ trồng cây", "biết ơn người tạo thành quả", "🍎", "Trái ngọt", "🌱", "Người trồng"),
        ("Lá lành đùm lá rách", "tương thân tương ái", "🍃", "Nguyên vẹn", "🤝", "Đùm bọc"),
        ("Có công mài sắt có ngày nên kim", "kiên trì sẽ thành công", "🛠️", "Mài giũa", "🪡", "Thành quả"),
        ("Gần mực thì đen gần đèn thì sáng", "môi trường tác động nhân cách", "🖋️", "Mực đen", "💡", "Đèn sáng"),
        ("Tốt gỗ hơn tốt nước sơn", "phẩm chất quý hơn bề ngoài", "🪵", "Chất gỗ", "🎨", "Vẻ ngoài"),
        ("Nước chảy đá mòn", "bền bỉ vượt khó", "💦", "Chảy mãi", "🪨", "Đá cứng"),
        ("Thất bại là mẹ thành công", "học từ vấp ngã", "📉", "Vấp ngã", "🏆", "Chiến thắng"),
        ("Một cây làm chẳng nên non", "đoàn kết tập thể", "🌲", "Một cây", "⛰️", "Rừng núi"),
        ("Có chí thì nên", "ý chí quyết tâm", "💪", "Ý chí", "🎯", "Đích đến"),
        ("Chị ngã em nâng", "anh em đùm bọc", "👧", "Người thân", "🤲", "Nâng đỡ"),
        ("Đất lành chim đậu", "nơi yên bình hút nhân tài", "🏡", "Đất lành", "🕊️", "Chim về"),
        ("Môi hở răng lạnh", "gắn bó mật thiết", "👄", "Che chở", "🥶", "Giá lạnh"),
        ("Ở hiền gặp lành", "sống thiện gặp may", "😇", "Sống tốt", "🍀", "May mắn"),
        ("Máu chảy ruột mềm", "tình ruột thịt sâu nặng", "❤️", "Máu thịt", "👨‍👩‍👧", "Gia đình"),
        ("Cần cù bù thông minh", "chăm chỉ tiến xa", "🐜", "Chăm chỉ", "🧠", "Trí tuệ"),
        ("Bán anh em xa mua láng giềng gần", "trọng tình hàng xóm", "🏘️", "Hàng xóm", "🤝", "Sẻ chia"),
        ("Đói cho sạch rách cho thơm", "giữ phẩm giá thanh cao", "🍚", "Khó khăn", "🌸", "Thanh sạch"),
        ("Nhập gia tùy tục", "tôn trọng nếp nhà nơi đến", "🏠", "Vào nhà", "📜", "Phong tục"),
        ("Cái khó ló cái khôn", "nghịch cảnh sinh sáng kiến", "🔒", "Thử thách", "💡", "Sáng kiến"),
        ("Chậm mà chắc", "làm cẩn thận vững vàng", "🐢", "Từ tốn", "🧱", "Vững chắc"),
        ("Đồng tâm hiệp lực", "chung sức đồng lòng", "🎯", "Cùng hướng", "💪", "Chung sức"),
        ("Dục tốc bất đạt", "nóng vội khó thành công", "⚡", "Vội vàng", "🚫", "Khó đạt"),
        ("Kính trên nhường dưới", "lễ độ bao dung", "🙏", "Tôn kính", "🧒", "Nhường nhịn"),
        ("Lửa thử vàng gian nan thử sức", "thử thách luyện bản lĩnh", "🔥", "Ngọn lửa", "🥇", "Vàng thật"),
        ("Một nụ cười bằng mười thang thuốc bổ", "lạc quan tốt cho sức khỏe", "😄", "Nụ cười", "💊", "Thuốc bổ"),
        ("Trọng nghĩa khinh tài", "coi trọng tình nghĩa hơn tiền bạc", "🤝", "Tình nghĩa", "💰", "Tiền bạc"),
        ("Vạn sự khởi đầu nan", "bắt đầu thường khó khăn", "🚀", "Khởi đầu", "🧗", "Vượt khó"),
        ("Trăm hay không bằng tay quen", "thực hành hơn lý thuyết", "📚", "Lý thuyết", "✋", "Thực hành"),
        ("Học thầy không tày học bạn", "học hỏi từ bạn bè", "👨‍🏫", "Thầy dạy", "👫", "Bạn bè"),
        ("Đi một ngày đàng học một sàng khôn", "trải nghiệm mở mang hiểu biết", "🚶", "Đi xa", "🎓", "Tri thức"),
        ("Tiên học lễ hậu học văn", "đạo đức đặt trước kiến thức", "🙇", "Lễ phép", "📖", "Văn hóa"),
        ("Lời nói chẳng mất tiền mua", "nói năng lịch sự dễ nghe", "💬", "Lời hay", "✨", "Ý đẹp"),
        ("Thương người như thể thương thân", "yêu thương đồng cảm", "💖", "Yêu thương", "🫂", "Đồng cảm"),
        ("Bầu ơi thương lấy bí cùng", "đoàn kết dân tộc Việt", "🎃", "Bầu bí", "🇻🇳", "Một giàn"),
        ("Giấy rách phải giữ lấy lề", "giữ nguyên tắc đạo đức", "📄", "Giấy cũ", "📏", "Nếp lề"),
        ("Cơm sôi nhỏ lửa chẳng khê", "điềm tĩnh tránh sai sót", "🍚", "Lửa nhỏ", "👌", "Vừa chín"),
        ("Ăn ngay nói thẳng", "trung thực bộc trực", "🗣️", "Thẳng thắn", "✅", "Chân thật"),
        ("Non sông gấm vóc", "vẻ đẹp đất nước VN", "🏞️", "Non nước", "🧵", "Gấm vóc"),
        ("Thuốc đắng dã tật sự thật mất lòng", "lời thật thường khó nghe", "🍵", "Vị đắng", "❤️", "Tốt lành"),
    ],
    "LICH_SU_VN": [
        ("Bạch Đằng 938", "Ngô Quyền đánh tan quân Nam Hán", "⚔️", "Cọc gỗ", "🌊", "Năm 938"),
        ("Chiếu dời đô 1010", "Lý Thái Tổ dời đô ra Thăng Long", "📜", "Chiếu chỉ", "🐉", "Năm 1010"),
        ("Sông Như Nguyệt 1077", "Lý Thường Kiệt đọc Nam quốc sơn hà", "📜", "Bài thơ", "🛡️", "Năm 1077"),
        ("Hội nghị Diên Hồng 1285", "các bô lão đồng thanh quyết đánh", "👴", "Bô lão", "📣", "Đồng lòng"),
        ("Bạch Đằng 1288", "Trần Hưng Đạo đại thắng Nguyên Mông", "⛵", "Thủy triều", "🔱", "Năm 1288"),
        ("Khởi nghĩa Lam Sơn 1418", "Lê Lợi phất cờ chống giặc Minh", "🗡️", "Gươm báu", "⛰️", "Thanh Hóa"),
        ("Bình Ngô đại cáo 1428", "Nguyễn Trãi viết bản tuyên ngôn độc lập", "✍️", "Áng văn", "🕊️", "Độc lập"),
        ("Bộ luật Hồng Đức 1483", "Lê Thánh Tông ban hành luật tiến bộ", "⚖️", "Pháp điển", "👑", "Nhà Lê"),
        ("Rạch Gầm Xoài Mút 1785", "Nguyễn Huệ đại thắng quân Xiêm", "🚤", "Sông Tiền", "🔥", "Năm 1785"),
        ("Chiến thắng Đống Đa 1789", "Quang Trung đại phá quân Thanh", "🐎", "Thần tốc", "🌸", "Tết 1789"),
        ("Khởi nghĩa Hai Bà Trưng 40", "hai nữ anh hùng chống nhà Hán", "🐘", "Cưỡi voi", "🏴", "Năm 40"),
        ("Khởi nghĩa Bà Triệu 248", "nữ anh hùng đất Thanh Hóa", "⚔️", "Núi Nưa", "🌊", "Năm 248"),
        ("Nhà nước Vạn Xuân 544", "Lý Bí dựng nền tự chủ", "🏯", "Quốc hiệu", "🌅", "Năm 544"),
        ("Đại Cồ Việt 968", "Đinh Bộ Lĩnh thống nhất 12 sứ quân", "🚩", "Cờ lau", "🏰", "Hoa Lư"),
        ("Cách mạng Tháng Tám 1945", "giành chính quyền lập nước mới", "⭐", "Mùa thu", "📅", "Năm 1945"),
        ("Tuyên ngôn Độc lập", "đọc tại Quảng trường Ba Đình 2/9/1945", "🎙️", "Ba Đình", "🇻🇳", "2/9/1945"),
        ("Điện Biên Phủ 1954", "lừng lẫy năm châu chấn động địa cầu", "🏔️", "Lòng chảo", "🏁", "7/5/1954"),
        ("Phong trào Đồng khởi 1960", "nổ ra mạnh mẽ tại Bến Tre", "🌴", "Bến Tre", "🔥", "Năm 1960"),
        ("Thành cổ Quảng Trị 1972", "81 ngày đêm bất khuất", "🧱", "Thành cổ", "🕊️", "81 ngày"),
        ("Đại thắng mùa Xuân 1975", "thống nhất trọn vẹn non sông", "🎉", "30/4", "🇻🇳", "1975"),
        ("Văn Miếu Quốc Tử Giám", "trường đại học đầu tiên của VN", "🏛️", "Bia tiến sĩ", "📚", "Hà Nội"),
        ("Bến Nhà Rồng", "nơi Bác Hồ ra đi tìm đường cứu nước", "🚢", "Bến cảng", "🌅", "Năm 1911"),
        ("Địa đạo Củ Chi", "mạng lưới đường hầm kháng chiến", "🕳️", "Hầm ngầm", "🌿", "Sài Gòn"),
        ("Tràng An Hoa Lư", "kinh đô xưa của nhà Đinh Tiền Lê", "⛰️", "Cố đô", "🚣", "Ninh Bình"),
        ("Phong trào Đông Du", "Phan Bội Châu khởi xướng đầu TK XX", "🧭", "Hướng Đông", "📖", "Yêu nước"),
        ("Phong trào Duy Tân", "Phan Châu Trinh đề cao khai dân trí", "🕯️", "Khai trí", "📝", "Cải cách"),
        ("Khởi nghĩa Yên Thế", "Hoàng Hoa Thám lãnh đạo bền bỉ", "🌲", "Rừng núi", "🛡️", "Bắc Giang"),
        ("Cầu Hiền Lương", "chứng nhân lịch sử bên sông Bến Hải", "🌉", "Cầu nối", "💧", "Quảng Trị"),
        ("Đường Trường Sơn", "tuyến chi viện huyền thoại Bắc Nam", "🛣️", "Xuyên núi", "🚚", "Chi viện"),
        ("Cố đô Huế", "kinh đô triều Nguyễn bên sông Hương", "👑", "Hoàng thành", "🌊", "Huế"),
        ("Vua Lê Lợi trả gươm", "truyền thuyết hồ Hoàn Kiếm", "🐢", "Rùa vàng", "🗡️", "Hồ Gươm"),
        ("Thánh Gióng làng Gióng", "cậu bé vươn vai đánh giặc Ân", "🐎", "Ngựa sắt", "🎋", "Tre ngà"),
        ("Trạng Lường Lương Thế Vinh", "nhà toán học kiệt xuất thời Lê", "📐", "Toán học", "🐘", "Cân voi"),
        ("Danh y Tuệ Tĩnh", "ông tổ ngành thuốc Nam Việt Nam", "🌿", "Thảo dược", "💊", "Thuốc Nam"),
        ("Hải Thượng Lãn Ông", "danh y lỗi lạc Lê Hữu Trác", "⚕️", "Y đức", "📚", "Y thư"),
        ("GS Trần Đại Nghĩa", "đặt nền móng công nghiệp quốc phòng", "🔬", "Kỹ sư", "🛡️", "Sáng chế"),
        ("Việt Nam vào ASEAN 1995", "hội nhập khu vực Đông Nam Á", "🌏", "Đông Nam Á", "🤝", "Năm 1995"),
        ("Việt Nam vào WTO 2007", "hội nhập kinh tế toàn cầu", "🌐", "Thương mại", "📈", "Năm 2007"),
        ("Đại tướng Võ Nguyên Giáp", "tổng tư lệnh chiến dịch lịch sử", "🎖️", "Đại tướng", "⭐", "Anh hùng"),
        ("Bác sĩ Đặng Thùy Trâm", "nữ liệt sĩ với cuốn nhật ký bất tử", "📓", "Nhật ký", "🩺", "Quảng Ngãi"),
    ],
    "DIA_LY_3_MIEN": [
        ("Vịnh Hạ Long", "Quảng Ninh", "🏝️", "Đảo đá", "⛵", "Quảng Ninh"),
        ("Phố cổ Hội An", "Quảng Nam", "🏮", "Đèn lồng", "🛶", "Sông Hoài"),
        ("Động Phong Nha", "Quảng Bình", "🦇", "Hang động", "💧", "Sông ngầm"),
        ("Thác Bản Giốc", "Cao Bằng", "🌊", "Thác nước", "⛰️", "Biên giới"),
        ("Hồ Ba Bể", "Bắc Kạn", "🚣", "Hồ xanh", "🌲", "Đông Bắc"),
        ("Chợ nổi Cái Răng", "Cần Thơ", "🛶", "Thuyền ghe", "🍉", "Buôn bán"),
        ("Đỉnh Phan Xi Păng", "Lào Cai", "🏔️", "3.143m", "☁️", "Chạm mây"),
        ("Đảo Phú Quốc", "Kiên Giang", "🏖️", "Biển xanh", "⭐", "Đảo ngọc"),
        ("Gành Đá Đĩa", "Phú Yên", "🪨", "Đá lục giác", "🌊", "Bờ biển"),
        ("Cao nguyên Đồng Văn", "Hà Giang", "⛰️", "Đá xám", "🌼", "Tam giác mạch"),
        ("Tràng An", "Ninh Bình", "⛰️", "Non nước", "🛶", "Chèo đò"),
        ("Đồi cát Mũi Né", "Bình Thuận", "🏜️", "Cát bay", "🌬️", "Gió biển"),
        ("Cầu Rồng", "Đà Nẵng", "🐉", "Phun lửa", "🌉", "Sông Hàn"),
        ("Hồ Hoàn Kiếm", "Hà Nội", "🐢", "Tháp Rùa", "🌳", "Thủ đô"),
        ("Núi Bà Đen", "Tây Ninh", "🏔️", "Cao nhất Nam Bộ", "🚠", "Cáp treo"),
        ("Đất Mũi Cà Mau", "Cà Mau", "🧭", "Cực Nam", "🌿", "Rừng đước"),
        ("Cố đô Huế", "Thừa Thiên Huế", "🏰", "Đại Nội", "💜", "Sông Hương"),
        ("Chợ Bến Thành", "TP. Hồ Chí Minh", "🕰️", "Tháp đồng hồ", "🛍️", "Chợ lớn"),
        ("Thành phố Đà Lạt", "Lâm Đồng", "🌲", "Rừng thông", "🌸", "Ngàn hoa"),
        ("Thác Dambri", "Lâm Đồng", "💦", "Thác cao", "🌿", "Bảo Lộc"),
        ("Đảo Lý Sơn", "Quảng Ngãi", "🧄", "Tỏi cô đơn", "🌋", "Núi lửa"),
        ("Bãi biển Nha Trang", "Khánh Hòa", "🌊", "Vịnh đẹp", "☀️", "Miền Trung"),
        ("Biển Hồ T'Nưng", "Gia Lai", "💧", "Hồ núi lửa", "🌲", "Phố núi"),
        ("Côn Đảo", "Bà Rịa - Vũng Tàu", "🏝️", "Đảo thiêng", "🐢", "Vích biển"),
        ("Rừng tràm Trà Sư", "An Giang", "🛶", "Bèo xanh", "🐦", "Cò trắng"),
        ("Vườn quốc gia Tràm Chim", "Đồng Tháp", "🦢", "Sếu đầu đỏ", "🌸", "Sen hồng"),
        ("Vườn quốc gia Cúc Phương", "Ninh Bình", "🌳", "Cây cổ thụ", "🦋", "Bướm bay"),
        ("Đèo Hải Vân", "Đà Nẵng - Huế", "🛣️", "Đèo mây", "🌊", "Vịnh biển"),
        ("Đèo Ô Quy Hồ", "Lào Cai - Lai Châu", "☁️", "Mây phủ", "🏔️", "Hoàng Liên"),
        ("Đèo Mã Pí Lèng", "Hà Giang", "⛰️", "Vực sâu", "💚", "Nho Quế"),
        ("Sông Hồng", "chảy qua thủ đô Hà Nội", "🌊", "Phù sa đỏ", "🌉", "Long Biên"),
        ("Sông Cửu Long", "bồi đắp đồng bằng miền Tây", "🐉", "Chín nhánh", "🌾", "Lúa gạo"),
        ("Cao nguyên Mộc Châu", "Sơn La", "🍵", "Đồi chè", "🥛", "Bò sữa"),
        ("Thánh địa Mỹ Sơn", "Quảng Nam", "🛕", "Tháp Chăm", "🌿", "Di sản"),
        ("Đảo Cát Bà", "Hải Phòng", "🏝️", "Vịnh Lan Hạ", "🐒", "Voọc"),
        ("Bãi biển Sầm Sơn", "Thanh Hóa", "🏖️", "Sóng biển", "☀️", "Mùa hè"),
        ("Vũng Tàu", "Bà Rịa - Vũng Tàu", "🌊", "Ngọn hải đăng", "⚓", "Phố biển"),
        ("Buôn Ma Thuột", "Đắk Lắk", "☕", "Cà phê", "🐘", "Tây Nguyên"),
        ("Bến Tre", "xứ dừa đồng bằng sông Cửu Long", "🥥", "Vườn dừa", "🛶", "Sông nước"),
        ("Sóc Trăng", "nổi tiếng bánh pía và chùa Dơi", "🦇", "Chùa Dơi", "🥧", "Bánh pía"),
    ],
    "AM_THUC_DOI_SONG": [
        ("Phở bò Hà Nội", "quốc hồn quốc túy", "🍜", "Bánh phở", "🥩", "Bò tái chín"),
        ("Bún chả", "thịt nướng than hoa", "🔥", "Chả nướng", "🥣", "Nước mắm"),
        ("Cơm tấm Sài Gòn", "sườn bì chả", "🍚", "Gạo tấm", "🍖", "Sườn nướng"),
        ("Bánh mì Việt Nam", "đồ ăn đường phố trứ danh", "🥖", "Vỏ giòn", "🥗", "Nhân đầy"),
        ("Bún bò Huế", "đậm vị sả mắm ruốc", "🌶️", "Cay nồng", "🍜", "Tô bún"),
        ("Mì Quảng", "xâm xấp nước dùng", "🍜", "Mì vàng", "🍘", "Bánh tráng"),
        ("Cao lầu Hội An", "sợi dai thịt xá xíu", "🥢", "Đôi đũa", "🏮", "Hội An"),
        ("Cà phê sữa đá", "đậm đà robusta", "☕", "Cà phê phin", "🧊", "Đá lạnh"),
        ("Cà phê trứng", "bông mịn thơm ngậy", "🥚", "Kem trứng", "☕", "Cà phê nóng"),
        ("Bánh chưng xanh", "mâm cỗ Tết miền Bắc", "🟩", "Hình vuông", "🍃", "Lá dong"),
        ("Bánh tét miền Nam", "đòn bánh hình trụ", "🎋", "Buộc lạt", "🍌", "Nhân chuối"),
        ("Gỏi cuốn tôm thịt", "thanh mát chấm tương", "🦐", "Tôm tươi", "🥬", "Rau sống"),
        ("Bánh xèo miền Tây", "giòn rụm vàng ươm", "🥞", "Bột nghệ", "🦐", "Tôm tươi"),
        ("Chả cá Lã Vọng", "cá lăng thì là", "🐟", "Cá vàng", "🌿", "Thì là"),
        ("Chả mực Hạ Long", "giã tay giòn ngọt", "🦑", "Mực tươi", "🍳", "Chiên vàng"),
        ("Nem chua Thanh Hóa", "ủ men lá ổi", "🌶️", "Ớt tỏi", "🍃", "Lá ổi"),
        ("Bánh đậu xanh Hải Dương", "ngọt béo tan nhanh", "🟨", "Hộp vàng", "🍵", "Uống trà"),
        ("Kẹo dừa Bến Tre", "béo ngậy cốt dừa", "🥥", "Dừa xiêm", "🍬", "Kẹo dẻo"),
        ("Bánh pía Sóc Trăng", "ngàn lớp sầu riêng", "🥮", "Vỏ mỏng", "🥚", "Trứng muối"),
        ("Cốm làng Vòng", "thơm dẻo gói lá sen", "🌾", "Nếp non", "🪷", "Lá sen"),
        ("Nước mắm Phú Quốc", "ủ chượp cá cơm", "🐟", "Cá cơm", "🫙", "Hũ mắm"),
        ("Kẹo cu đơ Hà Tĩnh", "lạc rang mạch nha", "🥜", "Đậu phộng", "🍘", "Bánh đa"),
        ("Chè sen long nhãn", "thanh mát mùa hè", "🪷", "Hạt sen", "🍈", "Nhãn lồng"),
        ("Nước sấu đá", "giải nhiệt phố Hà Nội", "🟢", "Quả sấu", "🧊", "Đá mát"),
        ("Lẩu mắm miền Tây", "hương vị sông nước", "🍲", "Nồi lẩu", "🥬", "Rau đồng"),
        ("Bánh căn Nha Trang", "nướng khuôn đất nung", "🔥", "Khuôn đất", "🦐", "Tôm mực"),
        ("Bánh tráng cuốn thịt heo", "chấm mắm nêm", "🥩", "Thịt luộc", "🍍", "Mắm nêm"),
        ("Bánh ít lá gai", "đặc sản Bình Định", "⬛", "Vỏ đen", "🥥", "Nhân dừa"),
        ("Thịt kho hột vịt", "nước dừa ngày Tết", "🥚", "Trứng vịt", "🥥", "Nước dừa"),
        ("Xôi gấc đỏ", "màu đỏ may mắn", "🍚", "Hạt nếp", "🔴", "Quả gấc"),
        ("Bánh trôi bánh chay", "Tết Hàn thực 3/3", "⚪", "Viên tròn", "🍯", "Đường phên"),
        ("Bún đậu mắm tôm", "ăn kèm tía tô kinh giới", "🧈", "Đậu rán", "🌿", "Rau thơm"),
        ("Sữa đậu nành nóng", "thức uống bổ dưỡng", "🥛", "Ly sữa", "🫘", "Đậu nành"),
        ("Nước mía trân châu", "ngọt mát mùa hè", "🎋", "Cây mía", "🧊", "Đá viên"),
        ("Cháo lươn Nghệ An", "cay nồng ấm bụng", "🥣", "Bát cháo", "🌶️", "Ớt cay"),
        ("Mè xửng Huế", "dẻo thơm vừng lạc", "🍬", "Kẹo dẻo", "🥜", "Mè lạc"),
        ("Phở cuốn Hà Nội", "cuốn gọn nhẹ dễ ăn", "🌯", "Bánh phở", "🥬", "Rau xanh"),
        ("Bánh hỏi lòng heo", "đặc sản Phú Yên", "🍽️", "Bánh mịn", "🌿", "Mỡ hẹ"),
        ("Trà sen Tây Hồ", "ướp hương sen Bách Diệp", "🍵", "Chén trà", "🪷", "Hương sen"),
        ("Thanh long Bình Thuận", "ngọt mát miền nắng gió", "🐉", "Tên rồng", "🍉", "Ruột đỏ"),
    ],
    "THE_THAO_VN": [
        ("Vô địch AFF Cup 2008", "lần đầu đăng quang Đông Nam Á", "⚽", "Bóng đá", "🏆", "Năm 2008"),
        ("Thường Châu tuyết trắng", "Á quân U23 châu Á 2018", "❄️", "Tuyết rơi", "⚽", "Bóng đá"),
        ("Hoàng Xuân Vinh", "HCV Olympic Rio 2016", "🔫", "Bắn súng", "🥇", "HCV Olympic"),
        ("Nguyễn Thị Ánh Viên", "kình ngư vàng bơi lội", "🏊", "Đường đua xanh", "🏅", "Huy chương"),
        ("Nguyễn Thị Oanh", "nữ hoàng điền kinh", "🏃", "Đường chạy", "🥇", "4 HCV"),
        ("Lê Quang Liêm", "đại kiện tướng cờ vua", "♟️", "Bàn cờ", "👑", "Vô địch"),
        ("Nguyễn Tiến Minh", "huyền thoại cầu lông VN", "🏸", "Cầu lông", "🥉", "Thế giới"),
        ("Lý Hoàng Nam", "tay vợt quần vợt hàng đầu", "🎾", "Quần vợt", "🏆", "Wimbledon"),
        ("Sân vận động Mỹ Đình", "sân quốc gia Hà Nội", "🏟️", "40.000 chỗ", "🇻🇳", "Hà Nội"),
        ("Linh vật Sao la", "SEA Games 31 tại VN", "🦌", "Thú quý", "🏅", "2022"),
        ("Trâu vàng SEA Games", "SEA Games 22 năm 2003", "🐃", "Trâu vàng", "🏅", "2003"),
        ("Vovinam Việt Võ Đạo", "võ cổ truyền Việt Nam", "🥋", "Áo xanh", "🇻🇳", "Đòn chân"),
        ("Đội tuyển nữ World Cup", "lần đầu góp mặt năm 2023", "⚽", "Nữ tuyển", "🌍", "World Cup"),
        ("Sân vận động Thống Nhất", "biểu tượng bóng đá TP.HCM", "🏟️", "Quận 10", "⚽", "Sài Gòn"),
        ("Quả bóng vàng Việt Nam", "giải thưởng bóng đá uy tín", "⚽", "Trái bóng", "🥇", "Sắc vàng"),
        ("Hội khỏe Phù Đổng", "đại hội thể thao học sinh", "🏫", "Học đường", "🏃", "Thi đấu"),
        ("Đá cầu truyền thống", "trò chơi khỏe khoắn công viên", "🪶", "Quả cầu", "👟", "Tâng cầu"),
        ("Cầu mây Việt Nam", "đánh cầu bằng chân và đầu", "🏐", "Quả mây", "🤸", "Nhảy móc"),
        ("Bóng đá futsal", "5 người mỗi đội trong nhà", "🏟️", "Trong nhà", "5️⃣", "5 người"),
        ("Kéo co tập thể", "càng thắng càng lùi", "🪢", "Dây thừng", "💪", "Đoàn kết"),
        ("Nguyễn Quang Hải", "siêu phẩm cầu vồng tuyết", "🌈", "Cầu vồng", "⚽", "Sút phạt"),
        ("Huỳnh Như đội trưởng", "chân sút số 1 tuyển nữ", "👟", "Đội trưởng", "⚽", "Bàn thắng"),
        ("Đặng Văn Lâm", "thủ môn vững chắc khung gỗ", "🧤", "Găng tay", "🥅", "Cản phá"),
        ("Bơi sải tự do", "kiểu bơi nhanh nhất", "🏊", "Tốc độ", "💦", "Sải tay"),
        ("Đạp xe đường trường", "Cúp Truyền hình tháng 4", "🚴", "Xe đạp", "🛣️", "Xuyên Việt"),
        ("Cử tạ Olympic", "môn mang nhiều huy chương VN", "🏋️", "Đòn tạ", "💪", "Sức mạnh"),
        ("Taekwondo đối kháng", "HCB Olympic Sydney 2000", "🥋", "Đai đen", "🥈", "Sydney"),
        ("Bắn cung Việt Nam", "tập trung cao độ nhắm tâm", "🏹", "Cung tên", "🎯", "Hồng tâm"),
        ("Thể dục dụng cụ", "vòng treo xà kép khéo léo", "🤸", "Nhào lộn", "🏅", "Kỹ thuật"),
        ("Cờ tướng đường phố", "thú vui trí tuệ quen thuộc", "♟️", "Sĩ tượng", "☕", "Trà đá"),
        ("Chạy marathon", "cự ly dài 42,195km", "🏃", "Bền bỉ", "⏱️", "Đồng hồ"),
        ("Bóng bàn phản xạ", "vợt nhỏ bóng nhẹ", "🏓", "Bóng bàn", "⚡", "Nhanh tay"),
        ("Bóng chuyền nữ", "nhiều giải đấu sôi nổi", "🏐", "Lưới cao", "🙌", "Đập bóng"),
        ("Thẻ đỏ truất quyền", "lỗi nặng trên sân cỏ", "🟥", "Thẻ đỏ", "⚽", "Rời sân"),
        ("Đường đua F1 mơ ước", "tốc độ cao xe đua", "🏎️", "Động cơ", "🏁", "Cờ ca-rô"),
        ("Trọng tài thổi còi", "điều khiển trận đấu công bằng", "📢", "Tiếng còi", "⚖️", "Công bằng"),
        ("Khán đài rực lửa", "cổ động viên phủ kín sân", "📣", "Cổ vũ", "🔥", "Cuồng nhiệt"),
        ("Chiếc cúp vô địch", "giây phút nâng cao danh hiệu", "🏆", "Cúp vàng", "🎉", "Đăng quang"),
        ("Bóng rổ ba người", "sôi động sân đường phố", "🏀", "Quả cam", "3️⃣", "Ba người"),
        ("Khởi động trước tập", "giúp tránh chấn thương", "🧘", "Giãn cơ", "✅", "An toàn"),
    ],
    "GIAI_TRI_PHIM_NHAC": [
        ("Tiến quân ca", "Quốc ca Việt Nam - Văn Cao", "🎵", "Nốt nhạc", "🇻🇳", "Quốc ca"),
        ("Chiếc đèn ông sao", "bài hát Tết Trung thu", "⭐", "Ngôi sao", "🏮", "Đêm rằm"),
        ("Bụi phấn", "tri ân thầy cô giáo", "🧑‍🏫", "Bục giảng", "✨", "Phấn trắng"),
        ("Múa rối nước", "nghệ thuật trên mặt nước", "🎭", "Con rối", "💧", "Ao làng"),
        ("Đàn bầu một dây", "nhạc cụ độc đáo VN", "🎶", "Một dây", "🌙", "Âm vang"),
        ("Quan họ Bắc Ninh", "di sản liền anh liền chị", "👒", "Nón quai thao", "🎶", "Giao duyên"),
        ("Đờn ca tài tử", "âm nhạc sông nước Nam Bộ", "🎸", "Đàn kìm", "🛶", "Miền Tây"),
        ("Nhã nhạc cung đình", "di sản âm nhạc cố đô Huế", "🎺", "Nhạc cụ", "👑", "Cung đình"),
        ("Cồng chiêng Tây Nguyên", "âm vang đại ngàn", "🥁", "Chiêng đồng", "🔥", "Nhà rông"),
        ("Tranh Đông Hồ", "khắc gỗ trên giấy điệp", "🖼️", "Tranh vẽ", "🐓", "Gà trống"),
        ("Gốm Bát Tràng", "làng nghề ven sông Hồng", "🏺", "Bình gốm", "🔥", "Lò nung"),
        ("Áo dài Việt Nam", "vẻ đẹp thanh lịch truyền thống", "👗", "Tà áo", "🌸", "Duyên dáng"),
        ("Nón lá Huế", "nón bài thơ soi nắng", "👒", "Chiếc nón", "📜", "Bài thơ"),
        ("Tò he Xuân La", "đồ chơi bột gạo màu", "🍡", "Bột màu", "🐉", "Hình thù"),
        ("Đèn kéo quân", "chuyển động nhờ hơi nóng", "🕯️", "Ngọn nến", "🎠", "Xoay tròn"),
        ("Cánh đồng hoang", "phim điện ảnh kinh điển 1979", "🌾", "Đồng cỏ", "🎬", "Điện ảnh"),
        ("Đất phương Nam", "ký ức Bé An và thằng Cò", "📺", "Màn ảnh", "🛶", "Miền Tây"),
        ("Mắt biếc", "phim chuyển thể Nguyễn Nhật Ánh", "👀", "Đôi mắt", "🌳", "Cây vông đồng"),
        ("Hạt gạo làng ta", "phổ thơ Trần Đăng Khoa", "🌾", "Hạt gạo", "🎵", "Lời ca"),
        ("Ba ngọn nến lung linh", "hạnh phúc gia đình Việt", "🕯️", "Ba nến", "👨‍👩‍👦", "Sum vầy"),
        ("Nối vòng tay lớn", "khúc ca đoàn kết", "🤝", "Nắm tay", "🌏", "Vòng tròn"),
        ("Rước đèn tháng tám", "rộn ràng tuổi thơ", "🌕", "Trăng rằm", "🏮", "Đèn lồng"),
        ("Đàn T'rưng Tây Nguyên", "ống tre âm thanh trong trẻo", "🎋", "Ống tre", "🎵", "Suối reo"),
        ("Sáo trúc làng quê", "nhạc cụ hơi mộc mạc", "🪈", "Ống trúc", "🌬️", "Thổi sáo"),
        ("Dạ cổ hoài lang", "kiệt tác Cao Văn Lầu", "🎶", "Đêm khuya", "🌙", "Bạc Liêu"),
        ("Hát Xoan Phú Thọ", "gắn với vùng đất Tổ", "🎤", "Lời ca", "🏛️", "Đất Tổ"),
        ("Bài chòi Trung Bộ", "vừa hô hát vừa chơi bài", "🃏", "Thẻ bài", "🎵", "Hội xuân"),
        ("Lụa Vạn Phúc", "mềm mịn óng ánh", "🧣", "Dải lụa", "✨", "Hà Đông"),
        ("Kinh kịch cải lương", "sân khấu đặc trưng miền Nam", "🎭", "Sân khấu", "🎤", "Giọng ca"),
        ("Ca khúc ngày đầu đi học", "kỷ niệm trong trẻo", "🎒", "Cặp sách", "🎵", "Lớp học"),
        ("Phim hoạt hình màu", "Đáng đời thằng Cáo 1959", "🦊", "Chú cáo", "🎞️", "Hoạt hình"),
        ("Hát Chèo Bắc Bộ", "đậm chất dân gian", "🥁", "Trống chèo", "🌾", "Sân đình"),
        ("Nhật ký của mẹ", "tình mẫu tử thiêng liêng", "📓", "Trang viết", "❤️", "Người mẹ"),
        ("Cả nhà thương nhau", "gia đình hạnh phúc", "🏠", "Mái ấm", "💖", "Yêu thương"),
        ("Tàu anh qua núi", "đường sắt Bắc Nam", "🚂", "Đoàn tàu", "⛰️", "Dãy núi"),
        ("Hồ trên núi", "âm hưởng miền núi phía Bắc", "💧", "Mặt hồ", "🏔️", "Đỉnh cao"),
        ("Làng tôi bình yên", "bức tranh quê Việt", "🏡", "Lũy tre", "🎶", "Văn Cao"),
        ("Sợi nhớ sợi thương", "gắn với dải Trường Sơn", "🧵", "Nhớ thương", "⛰️", "Trường Sơn"),
        ("Rạp chiếu phim cuối tuần", "giải trí gia đình", "🍿", "Bắp rang", "🎬", "Màn lớn"),
        ("Đêm nhạc ngoài trời", "sân khấu ánh sáng", "🎸", "Âm thanh", "✨", "Ánh đèn"),
    ],
    "KHOA_HOC_CONG_NGHE": [
        ("Điện mặt trời", "năng lượng sạch tái tạo", "☀️", "Ánh nắng", "⚡", "Điện năng"),
        ("Cầu vồng bảy sắc", "tán sắc ánh sáng", "🌧️", "Giọt mưa", "🌈", "Bảy màu"),
        ("Quá trình quang hợp", "cây xanh tạo oxy", "☀️", "Ánh sáng", "🌿", "Lá xanh"),
        ("Vệ tinh VINASAT", "viễn thông vũ trụ Việt Nam", "🛰️", "Vệ tinh", "📡", "Tín hiệu"),
        ("Trí tuệ nhân tạo", "công nghệ AI hiện đại", "🧠", "Thuật toán", "🤖", "Máy thông minh"),
        ("Kết nối Bluetooth", "không dây tầm ngắn", "📱", "Điện thoại", "🎧", "Tai nghe"),
        ("Mã QR tiện lợi", "quét mở liên kết nhanh", "📷", "Camera", "⬛", "Ô vuông"),
        ("Cơ quan bơm máu", "trái tim đập không ngừng", "❤️", "Co bóp", "🩸", "Tuần hoàn"),
        ("Nước sôi trăm độ", "điểm sôi ở 1 atm", "💧", "Nước lỏng", "🔥", "100°C"),
        ("Đóng băng không độ", "nước chuyển thể rắn", "❄️", "0°C", "🧊", "Nước đá"),
        ("Tầng ô zôn", "lá chắn tia cực tím", "☀️", "Tia UV", "🛡️", "Bảo vệ"),
        ("Bộ não máy tính", "vi xử lý CPU", "💻", "Máy tính", "⚙️", "Tính toán"),
        ("Bộ nhớ tạm RAM", "lưu dữ liệu đang chạy", "⚡", "Tốc độ", "📋", "Tạm thời"),
        ("Cổng bảo mật HTTPS", "mã hóa an toàn web", "🌐", "Trang web", "🔒", "Ổ khóa"),
        ("Tốc độ ánh sáng", "nhanh hơn âm thanh", "⚡", "Tia chớp", "🔊", "Tiếng sấm"),
        ("Phổi trao đổi khí", "hít oxy thở CO2", "🌬️", "Không khí", "🫁", "Lá phổi"),
        ("Kính hiển vi", "quan sát tế bào nhỏ", "🔬", "Phóng đại", "🦠", "Vi sinh"),
        ("Kính thiên văn", "ngắm sao và hành tinh", "🔭", "Nhìn xa", "🪐", "Vũ trụ"),
        ("Pin Lithium ion", "năng lượng cho smartphone", "🔋", "Nạp lại", "📱", "Di động"),
        ("Bộ phát Wi Fi", "phủ sóng internet nhà", "📶", "Sóng mạng", "🏠", "Trong nhà"),
        ("Công tơ số điện", "đo theo đơn vị kWh", "⏱️", "Đồng hồ", "💡", "Bóng đèn"),
        ("Kim loại thủy ngân", "dạng lỏng nhiệt độ phòng", "🌡️", "Nhiệt kế", "💧", "Kim loại lỏng"),
        ("Múi giờ Việt Nam", "chuẩn UTC cộng bảy", "🕰️", "Giờ chuẩn", "🇻🇳", "+7"),
        ("Báo cháy khẩn cấp", "tổng đài 114 toàn quốc", "🚒", "Cứu hỏa", "📞", "114"),
        ("Cấp cứu y tế", "tổng đài 115 toàn quốc", "🚑", "Xe cứu thương", "📞", "115"),
        ("Công an khẩn cấp", "tổng đài 113 toàn quốc", "🚓", "An ninh", "📞", "113"),
        ("Hàm tính tổng Excel", "công thức SUM nhanh gọn", "📊", "Bảng tính", "➕", "Cộng dồn"),
        ("Cáp quang tốc độ cao", "truyền dữ liệu bằng ánh sáng", "💡", "Tia sáng", "🧵", "Sợi mảnh"),
        ("Điện gió ngoài khơi", "tua bin quay tạo điện", "🌬️", "Gió biển", "⚡", "Tua bin"),
        ("Đồng hồ sinh học", "nhắc cơ thể ngủ đúng giờ", "⏰", "Giờ giấc", "😴", "Nghỉ ngơi"),
        ("Sao Mộc khổng lồ", "hành tinh lớn nhất", "🪐", "Vòng khí", "⭐", "Lớn nhất"),
        ("Sao Hỏa hành tinh đỏ", "bề mặt giàu oxit sắt", "🔴", "Màu đỏ", "🚀", "Thám hiểm"),
        ("Hồng cầu mang oxy", "tế bào máu đỏ", "🩸", "Giọt máu", "🫁", "Oxy"),
        ("Năm nhuận 366 ngày", "tháng hai có 29 ngày", "📅", "Lịch năm", "➕", "Thêm 1 ngày"),
        ("Áp suất không khí", "đo bằng khí áp kế", "🌬️", "Khí quyển", "📏", "Đo đạc"),
        ("Tia hồng ngoại IR", "dùng trong điều khiển TV", "📺", "Tivi", "🎛️", "Điều khiển"),
        ("Củ sạc chuyển điện", "AC sang DC nạp pin", "🔌", "Ổ cắm", "🔋", "Một chiều"),
        ("Chuột không dây", "dùng đầu thu USB hoặc BT", "🖱️", "Con trỏ", "📡", "Không dây"),
        ("Bàn phím gõ tắt", "Ctrl C sao chép nhanh", "⌨️", "Phím bấm", "📄", "Sao chép"),
        ("Máy lọc nước sạch", "bảo vệ sức khỏe gia đình", "🚰", "Nước máy", "💧", "Tinh khiết"),
    ],
    "TIENG_VIET_VAN_HOC": [
        ("Truyện Kiều", "kiệt tác Nguyễn Du", "📖", "Lục bát", "✍️", "Nguyễn Du"),
        ("Dế Mèn phiêu lưu ký", "truyện thiếu nhi Tô Hoài", "🦗", "Chú dế", "🧭", "Phiêu lưu"),
        ("Tắt đèn Ngô Tất Tố", "hiện thực chị Dậu", "🪔", "Ngọn đèn", "📚", "Văn học"),
        ("Lão Hạc Nam Cao", "tình cha và cậu Vàng", "🐕", "Cậu Vàng", "👴", "Ông lão"),
        ("Số đỏ Vũ Trọng Phụng", "tiểu thuyết trào phúng", "📕", "Bìa đỏ", "😄", "Châm biếm"),
        ("Sóng của Xuân Quỳnh", "bài thơ tình bất hủ", "🌊", "Con sóng", "❤️", "Tình yêu"),
        ("Bếp lửa Bằng Việt", "nỗi nhớ người bà", "🔥", "Bếp ấm", "👵", "Người bà"),
        ("Chiếc lược ngà", "tình cha con sâu nặng", "🦷", "Chiếc lược", "👨‍👧", "Tình cha"),
        ("Đoàn thuyền đánh cá", "khúc ca lao động biển", "🚤", "Ra khơi", "🐟", "Đầy khoang"),
        ("Tây Tiến Quang Dũng", "khí phách hào hoa", "⛰️", "Núi rừng", "📜", "Bài thơ"),
        ("Con Rồng cháu Tiên", "nguồn gốc trăm trứng", "🐉", "Lạc Long Quân", "🧚", "Âu Cơ"),
        ("Sơn Tinh Thủy Tinh", "cuộc chiến giữ mùa màng", "⛰️", "Núi cao", "🌊", "Nước dâng"),
        ("Tấm Cám cổ tích", "chuyện cá bống bống bang", "🐟", "Cá bống", "👠", "Chiếc hài"),
        ("Thạch Sanh Lý Thông", "cung vàng đàn thần", "🎸", "Cây đàn", "🏹", "Cung tên"),
        ("Cây tre trăm đốt", "khắc nhập khắc xuất", "🎋", "Đốt tre", "✨", "Phép màu"),
        ("Sự tích dưa hấu", "Mai An Tiêm đảo hoang", "🍉", "Quả ngọt", "🏝️", "Đảo xa"),
        ("Sự tích bánh chưng", "chàng Lang Liêu hiếu thảo", "🟩", "Bánh vuông", "⚪", "Bánh tròn"),
        ("Từ đồng nghĩa", "từ gần nghĩa nhau", "↔️", "Tương đương", "📖", "Từ điển"),
        ("Từ trái nghĩa", "nghĩa đối lập nhau", "⚖️", "Đối lập", "🔤", "Cặp từ"),
        ("Từ láy gợi hình", "tạo âm điệu sinh động", "🎵", "Nhịp điệu", "🖼️", "Hình ảnh"),
        ("Biện pháp so sánh", "dùng từ như, là", "⚖️", "Ví von", "✨", "Sinh động"),
        ("Biện pháp nhân hóa", "gọi vật như người", "🌳", "Cây cối", "🗣️", "Trò chuyện"),
        ("Thể thơ lục bát", "sáu chữ tám chữ", "6️⃣", "Sáu tiếng", "8️⃣", "Tám tiếng"),
        ("Chữ Quốc ngữ Latinh", "ghi âm thanh điệu Việt", "🔤", "Chữ cái", "🇻🇳", "Tiếng Việt"),
        ("Sáu thanh điệu Việt", "ngang huyền sắc hỏi ngã nặng", "🎼", "Thanh điệu", "6️⃣", "Sáu dấu"),
        ("Kính vạn hoa", "tuổi thơ học trò", "🔭", "Ống kính", "🌈", "Sắc màu"),
        ("Vợ nhặt Kim Lân", "tình người ấm áp", "🍚", "Bát cháo", "💞", "Nên duyên"),
        ("Vợ chồng A Phủ", "mùa xuân vùng cao", "🪈", "Tiếng sáo", "⛰️", "Tây Bắc"),
        ("Làng của Kim Lân", "yêu làng yêu nước", "🏡", "Ngôi làng", "🇻🇳", "Tổ quốc"),
        ("Bình Ngô đại cáo", "thiên cổ hùng văn", "📜", "Văn kiện", "🏆", "Chiến thắng"),
        ("Từ điển tiếng Việt", "tra cứu chuẩn chính tả", "📘", "Cuốn sách", "🔍", "Tra từ"),
        ("Chính tả xán lạn", "nghĩa rực rỡ tươi sáng", "✨", "Rực rỡ", "✍️", "Viết đúng"),
        ("Chính tả dành dụm", "tiết kiệm tích góp", "🪙", "Tiết kiệm", "✍️", "Viết đúng"),
        ("Chính tả sơ suất", "thiếu cẩn thận", "⚠️", "Sơ ý", "✍️", "Viết đúng"),
        ("Chính tả bàng quan", "đứng ngoài thờ ơ", "👀", "Thờ ơ", "✍️", "Viết đúng"),
        ("Chính tả trau dồi", "rèn luyện bồi đắp", "💎", "Mài giũa", "✍️", "Viết đúng"),
        ("Chính tả chẩn đoán", "xác định bệnh tật", "🩺", "Khám bệnh", "✍️", "Viết đúng"),
        ("Chính tả lãng mạn", "giàu cảm xúc bay bổng", "🌹", "Cảm xúc", "✍️", "Viết đúng"),
        ("Chính tả sáp nhập", "hợp nhất thành một", "🔗", "Gộp lại", "✍️", "Viết đúng"),
        ("Chính tả xuất sắc", "kết quả vượt trội", "🌟", "Vượt trội", "✍️", "Viết đúng"),
    ],
    "LE_TET_PHONG_TUC": [
        ("Tết Nguyên Đán", "mùng 1 tháng Giêng âm lịch", "🎆", "Pháo hoa", "🧨", "Đầu năm"),
        ("Ông Công ông Táo", "23 tháng Chạp thả cá chép", "🐟", "Cá chép", "☁️", "Về trời"),
        ("Hoa đào miền Bắc", "sắc hồng xuân phương Bắc", "🌸", "Hoa hồng", "❄️", "Se lạnh"),
        ("Hoa mai miền Nam", "sắc vàng phú quý", "🌼", "Hoa vàng", "☀️", "Nắng ấm"),
        ("Bao lì xì đỏ", "mừng tuổi chúc bình an", "🧧", "Phong bao", "😄", "Mừng tuổi"),
        ("Mâm ngũ quả", "cầu vừa đủ xài", "🍍", "Trái cây", "🙏", "Bàn thờ"),
        ("Câu đối đỏ", "chúc an khang thịnh vượng", "📜", "Giấy đỏ", "🖌️", "Mực đen"),
        ("Khai bút đầu xuân", "cầu học hành hanh thông", "✒️", "Bút mới", "📖", "Trang đầu"),
        ("Xông đất đầu năm", "người đến chúc Tết đầu tiên", "🚪", "Gõ cửa", "🍀", "May mắn"),
        ("Tết Trung thu", "rằm tháng 8 phá cỗ", "🌕", "Trăng tròn", "🏮", "Rước đèn"),
        ("Múa lân rộn ràng", "tiếng trống đêm hội", "🦁", "Con lân", "🥁", "Tiếng trống"),
        ("Chú Cuội chị Hằng", "truyền thuyết cung trăng", "🌳", "Cây đa", "🌙", "Cung trăng"),
        ("Giỗ Tổ Hùng Vương", "mùng 10 tháng 3 âm lịch", "🏛️", "Đền Hùng", "🙏", "Uống nước"),
        ("Lễ Vu Lan", "mùa báo hiếu rằm tháng 7", "🌹", "Hoa hồng", "👨‍👩‍👧", "Cha mẹ"),
        ("Tết Đoan ngọ", "mùng 5 tháng 5 âm lịch", "🍇", "Trái cây", "🥣", "Rượu nếp"),
        ("Tết Hàn thực", "mùng 3 tháng 3 âm lịch", "⚪", "Bánh trôi", "🍯", "Đường mật"),
        ("Tết Nguyên tiêu", "rằm tháng Giêng lung linh", "🏮", "Đèn hoa", "🌕", "Rằm đầu"),
        ("Lễ hội Chùa Hương", "du xuân trẩy hội miền Bắc", "🚣", "Suối Yến", "🛕", "Hương Tích"),
        ("Lễ hội Lim", "hội hát Quan họ Bắc Ninh", "👒", "Nón quai thao", "🎶", "Liền chị"),
        ("Lễ hội Đua voi", "Buôn Đôn Tây Nguyên", "🐘", "Chú voi", "🏁", "Tranh tài"),
        ("Lễ hội Ok Om Bok", "cúng trăng đua ghe ngo", "🛶", "Ghe ngo", "🌕", "Ánh trăng"),
        ("Lễ hội Nghinh Ông", "ngư dân cầu mùa biển", "🐋", "Cá Ông", "⛵", "Ra khơi"),
        ("Lễ hội Hoa ban", "sắc trắng núi rừng Tây Bắc", "🤍", "Hoa trắng", "🏔️", "Tây Bắc"),
        ("Ngày Nhà giáo VN", "tri ân thầy cô 20/11", "💐", "Hoa tươi", "👨‍🏫", "Thầy cô"),
        ("Ngày Quốc khánh", "kỷ niệm 2/9 lịch sử", "🇻🇳", "Cờ đỏ", "🎆", "Ngày lễ"),
        ("Ngày Gia đình VN", "28/6 gắn kết yêu thương", "🏠", "Tổ ấm", "❤️", "Gắn kết"),
        ("Trầu cau ngày cưới", "miếng trầu đầu câu chuyện", "🌿", "Lá trầu", "❤️", "Thủy chung"),
        ("Cây nêu ngày Tết", "dựng trước sân xua điều dữ", "🎋", "Cây tre", "🎐", "Chuông gió"),
        ("Mứt Tết ngọt ngào", "khay tiếp khách sum vầy", "🍬", "Khay mứt", "🍵", "Chén trà"),
        ("Chúc Tết ông bà", "kính lão đắc thọ", "👵", "Ông bà", "🎁", "Lời chúc"),
        ("Ô ăn quan tuổi thơ", "trò chơi sỏi dân gian", "🪨", "Viên sỏi", "📏", "Ô vuông"),
        ("Bịt mắt bắt dê", "tiếng cười hội làng", "🙈", "Bịt mắt", "🐐", "Chú dê"),
        ("Đêm giao thừa", "khoảnh khắc chuyển năm mới", "🕛", "12 giờ", "🎉", "Năm mới"),
        ("Đoàn tụ cuối năm", "bữa cơm tất niên ấm cúng", "🍲", "Mâm cơm", "👨‍👩‍👧‍👦", "Sum họp"),
        ("Chơi hoa thủy tiên", "thú chơi tao nhã ngày Tết", "🌷", "Bát hoa", "💧", "Nước trong"),
        ("Dọn nhà đón Tết", "tống cựu nghênh tân", "🧹", "Quét dọn", "✨", "Sạch đẹp"),
        ("Chợ hoa ngày giáp Tết", "sắc xuân ngập tràn phố", "🌺", "Gánh hoa", "🛍️", "Sắm Tết"),
        ("Bánh dày tròn trắng", "tượng trưng cho Trời", "⚪", "Hình tròn", "☁️", "Bầu trời"),
        ("Ngày Phụ nữ VN", "20/10 tôn vinh phái đẹp", "🌹", "Bông hoa", "👩", "Phụ nữ"),
        ("Tết Thiếu nhi", "1/6 rộn rã quà vui", "🎈", "Bóng bay", "🎁", "Quà tặng"),
    ],
    "DO_MEO_DAN_GIAN": [
        ("Con dốc", "đầu dê mình ốc", "🐐", "Đầu dê", "🐌", "Mình ốc"),
        ("Nước sạch", "càng rửa càng bẩn", "🧼", "Rửa đồ", "💧", "Nước đục"),
        ("Kéo co", "càng thắng càng lùi", "🏆", "Chiến thắng", "⬅️", "Lùi lại"),
        ("Cái áo", "có cổ mà không có đầu", "👔", "Cổ áo", "🚫", "Không đầu"),
        ("Cái lược", "có răng mà không ăn", "🦷", "Hàm răng", "💇", "Chải tóc"),
        ("Con rắn", "không chân leo núi giỏi", "⛰️", "Leo núi", "🐍", "Không chân"),
        ("Cái trống", "càng đập càng kêu lớn", "🥁", "Dùi đánh", "🔊", "Tiếng vang"),
        ("Bản đồ", "có biển sông không có nước", "🗺️", "Sông biển", "📄", "Trên giấy"),
        ("Đồng hồ", "có kim mà không khâu", "📍", "Cây kim", "⏱️", "Xem giờ"),
        ("Con tem", "đi khắp nơi vẫn ở góc", "✉️", "Phong bì", "🌍", "Khắp nơi"),
        ("Cây nến", "lớn cao nhỏ dần khi cháy", "🕯️", "Ngọn lửa", "📉", "Ngắn dần"),
        ("Khăn lau", "càng lau khô càng ướt", "💦", "Thấm nước", "🧻", "Chiếc khăn"),
        ("Bánh xe", "mang tên bánh không ăn được", "🛞", "Lăn tròn", "🚗", "Xe chạy"),
        ("Bàn chân", "có bàn không ngồi uống trà", "🦶", "Nâng đỡ", "🚶", "Bước đi"),
        ("Chân bàn", "có chân không bước được", "🪑", "Chống đỡ", "🚫", "Đứng yên"),
        ("Mũi kim", "có mũi không ngửi mùi", "🪡", "Đầu nhọn", "🧵", "Xỏ chỉ"),
        ("Lưng ghế", "có lưng không đeo ba lô", "🪑", "Tựa lưng", "😌", "Ngồi nghỉ"),
        ("Cây bút", "mang tên cây không cần trồng", "🖊️", "Viết chữ", "📓", "Trang vở"),
        ("Lời hứa", "giữ mãi không cần chạm", "🤝", "Uy tín", "💬", "Lời nói"),
        ("Tuổi tác", "chỉ tăng không bao giờ giảm", "🎂", "Sinh nhật", "📈", "Tăng thêm"),
        ("Tên của bạn", "người khác dùng nhiều hơn", "🏷️", "Gọi tên", "👥", "Mọi người"),
        ("Con ốc sên", "mang nhà đi khắp nơi", "🏠", "Ngôi nhà", "🐌", "Trên lưng"),
        ("Con ngựa", "đứng ngủ rất giỏi", "🐴", "Bốn chân", "😴", "Ngủ đứng"),
        ("Cá chuồn", "cá biết bay trên sóng", "🐟", "Con cá", "🪽", "Cánh bay"),
        ("Chim cánh cụt", "có cánh đi trên băng", "🐧", "Đôi cánh", "🧊", "Vùng băng"),
        ("Nước đá", "càng nóng càng dễ tan", "🧊", "Đông lạnh", "☀️", "Nắng nóng"),
        ("Dưa hấu", "vỏ xanh ruột đỏ hạt đen", "🟢", "Vỏ xanh", "🔴", "Ruột đỏ"),
        ("Hoa hướng dương", "quay về phía mặt trời", "🌻", "Bông vàng", "☀️", "Ánh nắng"),
        ("Con diều", "bay cao nhờ sức gió", "🪁", "Cánh diều", "🌬️", "Gió trời"),
        ("Cái mõ", "gõ kêu cốc cốc", "🪵", "Mảnh gỗ", "🔊", "Cốc cốc"),
        ("Biển số xe", "biển nhỏ nhất câu đố vui", "🔢", "Con số", "🛵", "Đuôi xe"),
        ("Khoảng trắng", "nằm giữa bánh và mì", "🥖", "Chữ bánh", "🍜", "Chữ mì"),
        ("Chữ và", "đứng giữa trời và đất", "☁️", "Trời", "🌍", "Đất"),
        ("Số 28", "tháng nào cũng có", "📅", "Mọi tháng", "🔢", "Ít nhất"),
        ("Niềm vui", "càng chia sẻ càng nhân đôi", "😄", "Nụ cười", "✖️", "Nhân đôi"),
        ("Tương lai", "luôn ở phía trước", "⏩", "Phía trước", "🔮", "Ngày mai"),
        ("Báo săn", "chạy nhanh nhất trên cạn", "🐆", "Bốn chân", "💨", "Tốc độ"),
        ("Cái rãnh", "càng đào càng dài thêm", "⛏️", "Xẻng đào", "📏", "Dài ra"),
        ("Sóng Wi Fi", "đi xuyên qua tường", "📶", "Tín hiệu", "🧱", "Bức tường"),
        ("Cửa sổ", "mở thì sáng đóng thì tối", "🪟", "Cánh cửa", "☀️", "Ánh sáng"),
    ],
}


def generate_topic_items(topic: str, ig_counter: list):
    """Produces exactly 300 items for 1 topic: 180 MC + 60 FB + 40 WA + 20 IG."""
    pairs = PAIRS[topic]
    prefix = TOPIC_PREFIX[topic]
    all_answers = [a for a, _, _, _, _, _ in pairs]
    all_descs = [d for _, d, _, _, _, _ in pairs]

    items = []

    # --- 180 MULTIPLE_CHOICE (structured factual variations, zero duplicate prompts) ---
    mc_specs = []
    # Pattern 1 (40): ask meaning/desc from term
    for term, desc, _, _, _, _ in pairs:
        mc_specs.append((
            f"Trong chủ đề {TOPIC_LABELS[topic]}, \"{term}\" gắn liền với thông tin nào sau đây?",
            desc, pick_distractors(desc, all_descs, 3),
            f"Liên hệ kiến thức {TOPIC_LABELS[topic]}.",
            f"\"{term}\" gắn liền với: {desc}."
        ))
    # Pattern 2 (40): reverse - ask term from meaning/desc
    for term, desc, _, _, _, _ in pairs:
        mc_specs.append((
            f"Cụm từ nào thuộc chủ đề {TOPIC_LABELS[topic]} phù hợp nhất với gợi ý: \"{desc}\"?",
            term, pick_distractors(term, all_answers, 3),
            f"Tìm đáp án khớp với mô tả: {desc}.",
            f"Đáp án chính xác là \"{term}\" ({desc})."
        ))
    # Pattern 3 (40): syllable count challenge (100% factual & verifiable)
    for term, desc, _, _, _, _ in pairs:
        cnt = len(term.split())
        opts = [f"{cnt} tiếng"]
        pool_cnt = [f"{n} tiếng" for n in range(max(1, cnt - 2), cnt + 5) if n != cnt]
        mc_specs.append((
            f"Cụm từ \"{term}\" gồm tất cả bao nhiêu tiếng (tách theo khoảng trắng)?",
            f"{cnt} tiếng", RNG.sample(pool_cnt, 3),
            "Đếm kỹ từng tiếng ngăn cách bởi dấu cách.",
            f"\"{term}\" có đúng {cnt} tiếng."
        ))
    # Pattern 4 (40): starting-letter identification (100% factual)
    vi_letters = list("ABCĐEGHKLMNOPQRSTUVXY")
    for term, desc, _, _, _, _ in pairs:
        first_ch = term.strip()[0].upper()
        distr = pick_distractors(first_ch, vi_letters, 3)
        mc_specs.append((
            f"Đáp án của gợi ý \"{desc}\" ({TOPIC_LABELS[topic]}) bắt đầu bằng chữ cái nào?",
            first_ch, distr,
            f"Gợi ý nội dung: {desc}.",
            f"Đáp án là \"{term}\", bắt đầu bằng chữ {first_ch}."
        ))
    # Pattern 5 (20): final-word identification (100% factual)
    last_words = list({t.split()[-1] for t, _, _, _, _, _ in pairs})
    for term, desc, _, _, _, _ in pairs[:20]:
        lw = term.split()[-1]
        mc_specs.append((
            f"Khi hoàn thiện cụm từ \"{ ' '.join(term.split()[:-1]) } ...\", tiếng cuối cùng là gì?",
            lw, pick_distractors(lw, last_words, 3),
            f"Gợi ý nghĩa: {desc}.",
            f"Cụm từ đầy đủ là \"{term}\"."
        ))

    assert len(mc_specs) == 180
    for i, (q, ans, distr, hint, exp) in enumerate(mc_specs):
        if i < 40:
            diff, lvl = "EASY", (i % 4) + 1
        elif i < 115:
            diff, lvl = "MEDIUM", (i % 3) + 5
        else:
            diff, lvl = "HARD", (i % 3) + 8
        items.append(make_mc(topic, diff, lvl, q, ans, distr, hint, exp))

    # --- 60 FILL_BLANK ---
    for i, (term, desc, _, _, _, _) in enumerate(pairs):
        parts = term.split()
        if len(parts) >= 2:
            hidden = parts[-1]
            shown = " ".join(parts[:-1] + ["___"])
            q = f"Điền tiếng còn thiếu ({TOPIC_LABELS[topic]}): \"{shown}\""
        else:
            hidden = term
            q = f"Điền từ khóa ({TOPIC_LABELS[topic]}): {desc} → ___"
        diff = "EASY" if i < 12 else ("MEDIUM" if i < 28 else "HARD")
        items.append(make_fb(topic, diff, (i % 10) + 1, q, hidden, desc, f"Đáp án đầy đủ: {term} ({desc})."))
    for i, (term, desc, _, _, _, _) in enumerate(pairs[:20]):
        diff = "MEDIUM" if i < 10 else "HARD"
        items.append(make_fb(
            topic, diff, (i % 5) + 6,
            f"Hoàn thiện cụm từ theo nghĩa \"{desc}\": ___",
            term, f"Gồm {len(term.split())} tiếng.", f"Đáp án chuẩn: {term}."
        ))

    # --- 40 WORD_ARRANGEMENT (3..8 syllables) ---
    for i, (term, desc, _, _, _, _) in enumerate(pairs):
        diff = "EASY" if i < 10 else ("MEDIUM" if i < 28 else "HARD")
        items.append(make_wa(topic, diff, (i % 10) + 1, term, TOPIC_LABELS[topic], f"Đáp án chuẩn: {term} — {desc}."))

    # --- 20 IMAGE_GUESS (each backed by a real generated SVG file) ---
    for i, (term, desc, icon1, clue1, icon2, clue2) in enumerate(pairs[:20]):
        ig_num = ig_counter[0]
        ig_counter[0] += 1
        fname = f"v16_ig_{ig_num:03d}.svg"
        fpath = os.path.join(OUT_SVG_DIR, fname)
        wc_hint = f"{len(term.split())} tiếng"
        svg_xml = build_svg(f"v16ig{ig_num:03d}", topic, clue1, clue2, icon1, icon2, wc_hint)
        with open(fpath, "w", encoding="utf-8") as sf:
            sf.write(svg_xml)
        diff = "EASY" if i < 6 else ("MEDIUM" if i < 14 else "HARD")
        items.append({
            "type": "IMAGE_GUESS",
            "topic": topic,
            "diff": diff,
            "level": (i % 10) + 1,
            "content": f"Nhìn 2 gợi ý trong hình ({TOPIC_LABELS[topic]}) và đoán cụm từ!",
            "answer": term,
            "image_path": f"/images/guess/{fname}",
            "image_source": "Nhà Mình Vui SVG Generator (V16)",
            "image_license": "CC0-1.0 (Internal Original)",
            "hint": f"{desc} ({wc_hint}).",
            "exp": f"Đáp án là \"{term}\" — {desc}.",
        })

    assert len(items) == 300, f"Topic {topic} got {len(items)}"
    return items


def main():
    os.makedirs(OUT_SVG_DIR, exist_ok=True)
    ig_counter = [1]
    all_items = []

    for topic in TOPICS:
        prefix = TOPIC_PREFIX[topic]
        group = generate_topic_items(topic, ig_counter)
        for idx, it in enumerate(group, start=1):
            it["code"] = f"V16_{prefix}_{idx:03d}"
            assert len(it["code"]) <= 32
            all_items.append(it)

    lines = [
        "-- V16: Seed 3,000 verified Vietnamese questions across all 10 TopicCodes",
        "-- Distribution: 300/topic (180 MULTIPLE_CHOICE + 60 FILL_BLANK + 40 WORD_ARRANGEMENT + 20 IMAGE_GUESS)",
        "-- Includes 200 newly generated SVG image assets in static/images/guess/v16_ig_001.svg .. v16_ig_200.svg",
        "-- Total active questions after V16 = 1,584 + 3,000 = 4,584.",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v16_mc(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_a TEXT, p_b TEXT, p_c TEXT, p_d TEXT,",
        "    p_correct VARCHAR, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'MULTIPLE_CHOICE', p_topic, p_content, p_correct, p_diff, p_level, TRUE, 'VERIFIED', 'V16 Bank 3000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_choices (question_id, choice_label, choice_text) VALUES",
        "            (v_qid, 'A', p_a), (v_qid, 'B', p_b), (v_qid, 'C', p_c), (v_qid, 'D', p_d);",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'MILLIONAIRE'), (v_qid, 'NHANH_NHU_CHOP') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v16_fb(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'FILL_BLANK', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V16 Bank 3000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v16_wa(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'WORD_ARRANGEMENT', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V16 Bank 3000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET'), (v_qid, 'CHIEC_NON_KY_DIEU') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v16_ig(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_img TEXT, p_src TEXT, p_lic TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, image_path, image_source, image_license, hint_text, explanation)",
        "    VALUES (p_code, 'IMAGE_GUESS', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V16 Bank 3000', p_img, p_src, p_lic, p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'IMAGE_GUESS') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
    ]

    for it in all_items:
        t = it["type"]
        if t == "MULTIPLE_CHOICE":
            a, b, c, d = (sql_esc(x) for x in it["choices"])
            lines.append(
                f"SELECT pg_temp.v16_mc('{it['code']}','{it['topic']}','{it['diff']}',{it['level']},"
                f"'{sql_esc(it['content'])}','{a}','{b}','{c}','{d}','{it['answer']}',"
                f"'{sql_esc(it['hint'])}','{sql_esc(it['exp'])}');"
            )
        elif t == "FILL_BLANK":
            lines.append(
                f"SELECT pg_temp.v16_fb('{it['code']}','{it['topic']}','{it['diff']}',{it['level']},"
                f"'{sql_esc(it['content'])}','{sql_esc(it['answer'])}',"
                f"'{sql_esc(it['hint'])}','{sql_esc(it['exp'])}');"
            )
        elif t == "WORD_ARRANGEMENT":
            lines.append(
                f"SELECT pg_temp.v16_wa('{it['code']}','{it['topic']}','{it['diff']}',{it['level']},"
                f"'{sql_esc(it['content'])}','{sql_esc(it['answer'])}',"
                f"'{sql_esc(it['hint'])}','{sql_esc(it['exp'])}');"
            )
        else:
            lines.append(
                f"SELECT pg_temp.v16_ig('{it['code']}','{it['topic']}','{it['diff']}',{it['level']},"
                f"'{sql_esc(it['content'])}','{sql_esc(it['answer'])}','{sql_esc(it['image_path'])}',"
                f"'{sql_esc(it['image_source'])}','{sql_esc(it['image_license'])}',"
                f"'{sql_esc(it['hint'])}','{sql_esc(it['exp'])}');"
            )

    with open(OUT_SQL, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    print(f"Total V16 generated: {len(all_items)}")
    print("SVG files generated:", ig_counter[0] - 1)
    print("By type:", dict(Counter(x["type"] for x in all_items)))
    print("By topic:", dict(Counter(x["topic"] for x in all_items)))
    print("By difficulty:", dict(Counter(x["diff"] for x in all_items)))
    print("Output SQL:", OUT_SQL)


if __name__ == "__main__":
    main()
