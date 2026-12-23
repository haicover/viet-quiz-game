# -*- coding: utf-8 -*-
"""
Generates:
  1) src/main/resources/db/migration/V17__seed_to_5000_questions.sql
     - Adds exact 416 new questions to bring total active count from 4,584 -> 5,000:
       * MULTIPLE_CHOICE:  259  (total 2,800)
       * FILL_BLANK:        19  (total 1,000)
       * WORD_ARRANGEMENT:  69  (total   800)
       * IMAGE_GUESS:       69  (total   400, backed by 69 new SVG files)
     - Also creates a dedicated `media_questions` table for future AUDIO/VIDEO question bank.
  2) 69 SVG visual puzzle files in src/main/resources/static/images/guess/v17_ig_001.svg .. v17_ig_069.svg
"""
import html
import os
import random
from collections import Counter

RNG = random.Random(20261225)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_SQL = os.path.join(ROOT, "src", "main", "resources", "db", "migration", "V17__seed_to_5000_questions.sql")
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

# Verified world geography + units + science + VN facts
COUNTRIES_CAPITALS = [
    ("Việt Nam", "Hà Nội"), ("Thái Lan", "Bangkok"), ("Lào", "Viêng Chăn"),
    ("Campuchia", "Phnôm Pênh"), ("Indonesia", "Jakarta"), ("Malaysia", "Kuala Lumpur"),
    ("Singapore", "Singapore"), ("Philippines", "Manila"), ("Myanmar", "Naypyidaw"),
    ("Brunei", "Bandar Seri Begawan"), ("Nhật Bản", "Tokyo"), ("Hàn Quốc", "Seoul"),
    ("Trung Quốc", "Bắc Kinh"), ("Ấn Độ", "New Delhi"), ("Hàn Quốc (cảng lớn)", "Busan"),
    ("Pháp", "Paris"), ("Anh", "London"), ("Đức", "Berlin"), ("Ý", "Rome"),
    ("Tây Ban Nha", "Madrid"), ("Bồ Đào Nha", "Lisbon"), ("Hà Lan", "Amsterdam"),
    ("Bỉ", "Brussels"), ("Thụy Sĩ", "Bern"), ("Áo", "Vienna"), ("Ba Lan", "Warsaw"),
    ("Hy Lạp", "Athens"), ("Thụy Điển", "Stockholm"), ("Na Uy", "Oslo"),
    ("Đan Mạch", "Copenhagen"), ("Phần Lan", "Helsinki"), ("Nga", "Moscow"),
    ("Mỹ", "Washington, D.C."), ("Canada", "Ottawa"), ("Mexico", "Mexico City"),
    ("Brazil", "Brasília"), ("Argentina", "Buenos Aires"), ("Chile", "Santiago"),
    ("Colombia", "Bogotá"), ("Peru", "Lima"), ("Úc", "Canberra"),
    ("New Zealand", "Wellington"), ("Ai Cập", "Cairo"), ("Nam Phi", "Pretoria"),
    ("Kenya", "Nairobi"), ("Thổ Nhĩ Kỳ", "Ankara"), ("Ả Rập Xê Út", "Riyadh"),
    ("UAE", "Abu Dhabi"), ("Israel", "Jerusalem"), ("Pakistan", "Islamabad"),
]
# Filter pure country-capital pairs
COUNTRIES_CAPITALS = [p for p in COUNTRIES_CAPITALS if "cảng lớn" not in p[0]]

PROVINCE_SPECIALS = [
    ("Thái Nguyên", "Chè Tân Cương"), ("Nam Định", "Phở bò truyền thống"),
    ("Thái Bình", "Bánh cáy Làng Nguyễn"), ("Bắc Giang", "Vải thiều Lục Ngạn"),
    ("Hưng Yên", "Nhãn lồng tiến vua"), ("Lạng Sơn", "Vịt quay mắc mật"),
    ("Tuyên Quang", "Cam sành Hàm Yên"), ("Yên Bái", "Ruộng bậc thang Mù Cang Chải"),
    ("Hòa Bình", "Thủy điện sông Đà"), ("Vĩnh Phúc", "Tam Đảo mây mờ"),
    ("Phú Thọ", "Đền Hùng đất Tổ"), ("Quảng Trị", "Cầu Hiền Lương lịch sử"),
    ("Hà Tĩnh", "Cam bù Hương Sơn"), ("Bình Phước", "Hạt điều rang muối"),
    ("Tây Ninh", "Bánh tráng phơi sương"), ("Đồng Nai", "Vườn quốc gia Cát Tiên"),
    ("Long An", "Gạo Nàng thơm Chợ Đào"), ("Vĩnh Long", "Bưởi năm roi"),
    ("Trà Vinh", "Dừa sáp Cầu Kè"), ("Bạc Liêu", "Cánh đồng điện gió"),
    ("Hậu Giang", "Chợ nổi Ngã Bảy"), ("Ninh Thuận", "Nho xanh Phan Rang"),
    ("Lâm Đồng", "Dâu tây Đà Lạt"), ("Đắk Nông", "Hồ Tà Đùng tuyệt đẹp"),
    ("Kon Tum", "Nhà rông gỗ cao"), ("Gia Lai", "Cà phê phố núi Pleiku"),
    ("Quảng Nam", "Đèn lồng Hội An"), ("Khánh Hòa", "Yến sào Nha Trang"),
    ("Phú Yên", "Cá ngừ đại dương"), ("Bình Định", "Bánh hỏi cháo lòng"),
]


def sql_esc(s: str) -> str:
    return str(s).replace("'", "''")


def pick_distractors(correct: str, pool: list, k: int = 3) -> list:
    uniq = []
    seen = {correct}
    for x in pool:
        if x not in seen:
            seen.add(x)
            uniq.append(x)
    return RNG.sample(uniq, k)


def make_mc(topic, diff, level, content, correct, distractors, hint, exp):
    opts = [correct] + list(distractors[:3])
    RNG.shuffle(opts)
    label = ["A", "B", "C", "D"][opts.index(correct)]
    return ("MULTIPLE_CHOICE", topic, diff, level, content, opts, label, hint, exp)


def build_svg(code: str, topic: str, title: str, clue1: str, clue2: str, icon1: str, icon2: str, wc: str) -> str:
    bg, accent, dark = TOPIC_PALETTE[topic]
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360" width="640" height="360">
  <rect x="0" y="0" width="640" height="360" rx="22" fill="{bg}" stroke="{accent}" stroke-width="5"/>
  <rect x="170" y="18" width="300" height="40" rx="20" fill="{accent}"/>
  <text x="320" y="44" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="16" font-weight="700" fill="#ffffff">{html.escape(title)}</text>
  <g transform="translate(65,92)">
    <rect x="0" y="0" width="215" height="175" rx="20" fill="#ffffff" stroke="{accent}" stroke-width="3"/>
    <text x="107" y="88" text-anchor="middle" font-size="66">{icon1}</text>
    <text x="107" y="142" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="17" font-weight="700" fill="{dark}">{html.escape(clue1)}</text>
  </g>
  <circle cx="320" cy="180" r="24" fill="{accent}"/>
  <text x="320" y="189" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="28" font-weight="800" fill="#ffffff">+</text>
  <g transform="translate(360,92)">
    <rect x="0" y="0" width="215" height="175" rx="20" fill="#ffffff" stroke="{accent}" stroke-width="3"/>
    <text x="107" y="88" text-anchor="middle" font-size="66">{icon2}</text>
    <text x="107" y="142" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="17" font-weight="700" fill="{dark}">{html.escape(clue2)}</text>
  </g>
  <rect x="175" y="294" width="290" height="40" rx="12" fill="{dark}"/>
  <text x="320" y="320" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="17" font-weight="700" fill="#ffffff">Gợi ý: {html.escape(wc)}</text>
</svg>
"""


def main():
    os.makedirs(OUT_SVG_DIR, exist_ok=True)
    mc_items = []
    fb_items = []
    wa_items = []
    ig_items = []

    # ---- 259 MULTIPLE_CHOICE ----
    capitals = [c for _, c in COUNTRIES_CAPITALS]
    countries = [co for co, _ in COUNTRIES_CAPITALS]
    for i, (co, cap) in enumerate(COUNTRIES_CAPITALS):
        mc_items.append(make_mc(
            "DIA_LY_3_MIEN", "EASY" if i < 12 else ("MEDIUM" if i < 32 else "HARD"), (i % 10) + 1,
            f"Thủ đô của quốc gia {co} là thành phố nào?",
            cap, pick_distractors(cap, capitals, 3),
            f"Thủ đô hành chính của {co}.",
            f"Thủ đô của {co} là {cap}."
        ))
    for i, (co, cap) in enumerate(COUNTRIES_CAPITALS[:40]):
        mc_items.append(make_mc(
            "DIA_LY_3_MIEN", "MEDIUM" if i < 20 else "HARD", (i % 10) + 1,
            f"Thành phố {cap} là thủ đô của quốc gia nào?",
            co, pick_distractors(co, countries, 3),
            "Nhớ bản đồ địa lý thế giới.",
            f"{cap} là thủ đô của {co}."
        ))

    specs = [s for _, s in PROVINCE_SPECIALS]
    provs = [p for p, _ in PROVINCE_SPECIALS]
    for i, (p, s) in enumerate(PROVINCE_SPECIALS):
        mc_items.append(make_mc(
            "AM_THUC_DOI_SONG", "EASY" if i < 10 else ("MEDIUM" if i < 22 else "HARD"), (i % 10) + 1,
            f"Đặc sản/điểm nổi bật gắn với tỉnh {p} là gì?",
            s, pick_distractors(s, specs, 3),
            f"Địa phương: {p}.", f"{p} nổi tiếng với {s}."
        ))
    for i, (p, s) in enumerate(PROVINCE_SPECIALS):
        mc_items.append(make_mc(
            "AM_THUC_DOI_SONG", "MEDIUM" if i < 18 else "HARD", (i % 10) + 1,
            f"\"{s}\" là niềm tự hào nổi tiếng của tỉnh nào?",
            p, pick_distractors(p, provs, 3),
            "Đặc sản vùng miền Việt Nam.", f"{s} gắn liền với tỉnh {p}."
        ))

    # Math / unit conversions / mental logic (110 MC to hit exact 259!)
    needed_mc = 259 - len(mc_items)
    assert needed_mc == 110, f"Expected 110 more MC, got {needed_mc}"
    math_templates = []
    # 55 multiplication/division/squares factual MC
    for n in range(11, 32):
        ans = str(n * n)
        distr = [str((n * n) + d) for d in (-11, 10, 21) if (n * n) + d > 0]
        math_templates.append(("KHOA_HOC_CONG_NGHE", "MEDIUM", 6,
            f"Giá trị bình phương của {n} (tức {n} × {n}) bằng bao nhiêu?",
            ans, distr[:3], "Tính nhanh phép nhân cùng số.", f"{n} × {n} = {ans}."))
    for h in range(1, 25):
        ans = f"{h * 60} phút"
        distr = [f"{(h * 60) + d} phút" for d in (30, 60, 90)]
        math_templates.append(("KHOA_HOC_CONG_NGHE", "EASY" if h <= 6 else "MEDIUM", 4,
            f"{h} giờ đổi ra phút bằng bao nhiêu?",
            ans, distr[:3], "1 giờ = 60 phút.", f"{h} × 60 = {h * 60} phút."))
    for km in range(2, 30):
        ans = f"{km * 1000} m"
        distr = [f"{km * 100} m", f"{(km + 1) * 1000} m", f"{km * 500} m"]
        math_templates.append(("KHOA_HOC_CONG_NGHE", "EASY" if km <= 8 else "MEDIUM", 5,
            f"{km} ki-lô-mét (km) bằng bao nhiêu mét (m)?",
            ans, distr, "1 km = 1.000 m.", f"{km} km = {km * 1000} m."))
    for kg in range(2, 25):
        ans = f"{kg * 1000} g"
        distr = [f"{kg * 100} g", f"{(kg + 2) * 1000} g", f"{kg * 500} g"]
        math_templates.append(("KHOA_HOC_CONG_NGHE", "MEDIUM", 5,
            f"{kg} ki-lô-gam (kg) bằng bao nhiêu gam (g)?",
            ans, distr, "1 kg = 1.000 g.", f"{kg} kg = {kg * 1000} g."))
    for p in range(2, 16):
        ans = str(2 ** p)
        distr = [str(2 ** p - 2), str(2 ** p + 4), str(2 ** (p - 1))]
        math_templates.append(("KHOA_HOC_CONG_NGHE", "HARD", 9,
            f"Trong hệ nhị phân & tin học, 2 lũy thừa {p} (2^{p}) bằng bao nhiêu?",
            ans, distr, "Nhân đôi liên tiếp từ 2^1 = 2.", f"2^{p} = {ans}."))
    for topic, diff, lvl, q, ans, distr, hint, exp in math_templates[:needed_mc]:
        mc_items.append(make_mc(topic, diff, lvl, q, ans, distr, hint, exp))

    # ---- 19 FILL_BLANK (total 981 + 19 = 1,000) ----
    for i, (p, s) in enumerate(PROVINCE_SPECIALS[:19]):
        fb_items.append((
            "FILL_BLANK", "AM_THUC_DOI_SONG", "MEDIUM", (i % 6) + 4,
            f"Điền tên tỉnh nổi tiếng với \"{s}\": ___.",
            p, f"Đặc sản vùng miền Việt Nam.", f"Đáp án: {p} ({s})."
        ))

    # ---- 69 WORD_ARRANGEMENT (total 731 + 69 = 800) ----
    wa_pool = []
    for p, s in PROVINCE_SPECIALS:
        wa_pool.append(("AM_THUC_DOI_SONG", f"{s} {p}", "Đặc sản vùng miền Việt Nam"))
    for co, cap in COUNTRIES_CAPITALS:
        wa_pool.append(("DIA_LY_3_MIEN", f"Thủ đô {cap} nước {co}", "Thủ đô các quốc gia"))
    for i, (topic, phrase, hint) in enumerate(wa_pool[:69]):
        words = phrase.split()
        if len(words) > 8:
            phrase = " ".join(words[:8])
        elif len(words) < 3:
            phrase = phrase + " Việt Nam"
        wa_items.append((
            "WORD_ARRANGEMENT", topic, "EASY" if i < 20 else ("MEDIUM" if i < 50 else "HARD"), (i % 10) + 1,
            f"Sắp xếp các tiếng sau thành cụm từ đúng ({hint}):",
            phrase, hint, f"Cụm từ đúng: {phrase}."
        ))

    # ---- 69 IMAGE_GUESS (total 331 + 69 = 400, backed by 69 new SVGs) ----
    ig_sources = []
    for p, s in PROVINCE_SPECIALS:
        ig_sources.append(("AM_THUC_DOI_SONG", p, "📍", "Địa danh", "🎁", s, f"Tỉnh gắn với {s}."))
    for co, cap in COUNTRIES_CAPITALS[:39]:
        ig_sources.append(("DIA_LY_3_MIEN", cap, "🌍", co, "🏛️", "Thủ đô", f"Thủ đô của quốc gia {co}."))
    assert len(ig_sources) == 69

    for i, (topic, ans, ic1, c1, ic2, c2, hint) in enumerate(ig_sources, start=1):
        fname = f"v17_ig_{i:03d}.svg"
        fpath = os.path.join(OUT_SVG_DIR, fname)
        wc = f"{len(ans.split())} tiếng"
        with open(fpath, "w", encoding="utf-8") as sf:
            sf.write(build_svg(f"v17ig{i:03d}", topic, TOPIC_LABELS[topic], c1, c2, ic1, ic2, wc))
        ig_items.append((
            "IMAGE_GUESS", topic, "EASY" if i <= 20 else ("MEDIUM" if i <= 50 else "HARD"), (i % 10) + 1,
            f"Nhìn 2 gợi ý trong hình ({TOPIC_LABELS[topic]}) và đoán tên!",
            ans, f"/images/guess/{fname}", "Nhà Mình Vui SVG Generator (V17)",
            "CC0-1.0 (Internal Original)", f"{hint} ({wc}).", f"Đáp án: {ans}."
        ))

    lines = [
        "-- V17: Add exact 416 new questions to bring total active questions from 4,584 -> 5,000",
        "-- Totals after V17: MULTIPLE_CHOICE=2800, FILL_BLANK=1000, WORD_ARRANGEMENT=800, IMAGE_GUESS=400",
        "-- Also prepares dedicated media_questions table for future AUDIO / VIDEO bank.",
        "",
        "CREATE TABLE IF NOT EXISTS media_questions (",
        "    id BIGSERIAL PRIMARY KEY,",
        "    code VARCHAR(32) NOT NULL UNIQUE,",
        "    media_type VARCHAR(16) NOT NULL CHECK (media_type IN ('AUDIO', 'VIDEO')),",
        "    topic_code VARCHAR(32) NOT NULL DEFAULT 'GIAI_TRI_PHIM_NHAC',",
        "    media_path VARCHAR(255) NOT NULL,",
        "    media_license VARCHAR(128) NOT NULL,",
        "    duration_seconds INT NOT NULL DEFAULT 15,",
        "    content TEXT NOT NULL,",
        "    primary_answer VARCHAR(255) NOT NULL,",
        "    hint_text TEXT,",
        "    explanation TEXT NOT NULL,",
        "    difficulty VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),",
        "    active BOOLEAN NOT NULL DEFAULT FALSE,",
        "    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()",
        ");",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v17_mc(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_a TEXT, p_b TEXT, p_c TEXT, p_d TEXT,",
        "    p_correct VARCHAR, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'MULTIPLE_CHOICE', p_topic, p_content, p_correct, p_diff, p_level, TRUE, 'VERIFIED', 'V17 Bank 5000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_choices (question_id, choice_label, choice_text) VALUES",
        "            (v_qid, 'A', p_a), (v_qid, 'B', p_b), (v_qid, 'C', p_c), (v_qid, 'D', p_d);",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'MILLIONAIRE'), (v_qid, 'NHANH_NHU_CHOP') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v17_fb(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'FILL_BLANK', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V17 Bank 5000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v17_wa(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'WORD_ARRANGEMENT', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V17 Bank 5000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET'), (v_qid, 'CHIEC_NON_KY_DIEU') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v17_ig(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_img TEXT, p_src TEXT, p_lic TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, image_path, image_source, image_license, hint_text, explanation)",
        "    VALUES (p_code, 'IMAGE_GUESS', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V17 Bank 5000', p_img, p_src, p_lic, p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'IMAGE_GUESS') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
    ]

    for i, (_, topic, diff, lvl, q, opts, label, hint, exp) in enumerate(mc_items, start=1):
        a, b, c, d = (sql_esc(x) for x in opts)
        lines.append(
            f"SELECT pg_temp.v17_mc('V17_MC_{i:03d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{a}','{b}','{c}','{d}','{label}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (_, topic, diff, lvl, q, ans, hint, exp) in enumerate(fb_items, start=1):
        lines.append(
            f"SELECT pg_temp.v17_fb('V17_FB_{i:03d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (_, topic, diff, lvl, q, ans, hint, exp) in enumerate(wa_items, start=1):
        lines.append(
            f"SELECT pg_temp.v17_wa('V17_WA_{i:03d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (_, topic, diff, lvl, q, ans, img, src, lic, hint, exp) in enumerate(ig_items, start=1):
        lines.append(
            f"SELECT pg_temp.v17_ig('V17_IG_{i:03d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(img)}','{sql_esc(src)}','{sql_esc(lic)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )

    with open(OUT_SQL, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    print(f"V17 generated: MC={len(mc_items)}, FB={len(fb_items)}, WA={len(wa_items)}, IG={len(ig_items)}, Total={len(mc_items)+len(fb_items)+len(wa_items)+len(ig_items)}")
    print("Output SQL:", OUT_SQL)


if __name__ == "__main__":
    main()
