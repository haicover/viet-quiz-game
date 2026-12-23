# -*- coding: utf-8 -*-
"""
Generates:
  1) src/main/resources/db/migration/V18__seed_to_10000_questions.sql
     Adds exact 5,000 new verified questions to bring total active count from 5,000 -> 10,000:
       * MULTIPLE_CHOICE:  3,200  (total 6,000)
       * FILL_BLANK:       1,000  (total 2,000)
       * WORD_ARRANGEMENT:   600  (total 1,400)
       * IMAGE_GUESS:        200  (total   600, backed by 200 new SVG files)
  2) 200 SVG visual puzzle files in src/main/resources/static/images/guess/v18_ig_001.svg .. v18_ig_200.svg
"""
import html
import os
import random

RNG = random.Random(20261226)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_SQL = os.path.join(ROOT, "src", "main", "resources", "db", "migration", "V18__seed_to_10000_questions.sql")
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

ELEMENTS = [
    ("H", "Hydro"), ("He", "Heli"), ("Li", "Liti"), ("Be", "Beri"), ("B", "Bo"),
    ("C", "Cacbon"), ("N", "Nitơ"), ("O", "Oxy"), ("F", "Flo"), ("Ne", "Neon"),
    ("Na", "Natri"), ("Mg", "Magie"), ("Al", "Nhôm"), ("Si", "Silic"), ("P", "Photpho"),
    ("S", "Lưu huỳnh"), ("Cl", "Clo"), ("Ar", "Argon"), ("K", "Kali"), ("Ca", "Canxi"),
    ("Fe", "Sắt"), ("Cu", "Đồng"), ("Zn", "Kẽm"), ("Ag", "Bạc"), ("Au", "Vàng"),
    ("Hg", "Thủy ngân"), ("Pb", "Chì"), ("Sn", "Thiếc"), ("I", "Iốt"), ("Pt", "Bạch kim"),
    ("Ti", "Titan"), ("Cr", "Crom"), ("Mn", "Mangan"), ("Co", "Coban"), ("Ni", "Niken"),
    ("Br", "Brom"), ("Ba", "Bari"), ("W", "Vonfram"), ("U", "Urani"), ("Rn", "Radon"),
]

# Vietnamese license plate prefixes (official well-known codes)
PLATE_CODES = [
    ("29", "Hà Nội"), ("30", "Hà Nội"), ("15", "Hải Phòng"), ("14", "Quảng Ninh"),
    ("24", "Lào Cai"), ("23", "Hà Giang"), ("11", "Cao Bằng"), ("12", "Lạng Sơn"),
    ("19", "Phú Thọ"), ("20", "Thái Nguyên"), ("99", "Bắc Ninh"), ("34", "Hải Dương"),
    ("89", "Hưng Yên"), ("17", "Thái Bình"), ("18", "Nam Định"), ("35", "Ninh Bình"),
    ("36", "Thanh Hóa"), ("37", "Nghệ An"), ("38", "Hà Tĩnh"), ("73", "Quảng Bình"),
    ("74", "Quảng Trị"), ("75", "Thừa Thiên Huế"), ("43", "Đà Nẵng"), ("92", "Quảng Nam"),
    ("76", "Quảng Ngãi"), ("77", "Bình Định"), ("78", "Phú Yên"), ("79", "Khánh Hòa"),
    ("86", "Bình Thuận"), ("49", "Lâm Đồng"), ("47", "Đắk Lắk"), ("81", "Gia Lai"),
    ("82", "Kon Tum"), ("51", "TP. Hồ Chí Minh"), ("59", "TP. Hồ Chí Minh"), ("72", "Bà Rịa - Vũng Tàu"),
    ("70", "Tây Ninh"), ("60", "Đồng Nai"), ("61", "Bình Dương"), ("62", "Long An"),
    ("63", "Tiền Giang"), ("71", "Bến Tre"), ("65", "Cần Thơ"), ("67", "An Giang"),
    ("68", "Kiên Giang"), ("66", "Đồng Tháp"), ("83", "Sóc Trăng"), ("94", "Bạc Liêu"),
    ("69", "Cà Mau"), ("84", "Trà Vinh"),
]

SYN_ANT_PAIRS = [
    ("chăm chỉ", "siêng năng", "lười biếng"), ("dũng cảm", "can đảm", "nhút nhát"),
    ("thật thà", "trung thực", "gian dối"), ("khiêm tốn", "nhún nhường", "kiêu ngạo"),
    ("lạc quan", "tích cực", "bi quan"), ("gọn gàng", "ngăn nắp", "bừa bộn"),
    ("bình tĩnh", "điềm tĩnh", "nóng nảy"), ("đoàn kết", "gắn bó", "chia rẽ"),
    ("tiết kiệm", "dành dụm", "lãng phí"), ("nhân hậu", "hiền lành", "độc ác"),
    ("thành công", "đạt được", "thất bại"), ("yên tĩnh", "tĩnh lặng", "ồn ào"),
    ("rộng rãi", "thoáng đãng", "chật hẹp"), ("sạch sẽ", "tinh tươm", "bẩn thỉu"),
    ("sáng sủa", "rạng rỡ", "u tối"), ("nhanh nhẹn", "lanh lợi", "chậm chạp"),
    ("kiên trì", "bền bỉ", "nản chí"), ("giản dị", "mộc mạc", "cầu kỳ"),
    ("tự tin", "vững vàng", "rụt rè"), ("hạnh phúc", "sung sướng", "đau khổ"),
    ("ấm áp", "dịu dàng", "lạnh lẽo"), ("mạnh mẽ", "vững chãi", "yếu ớt"),
    ("sâu sắc", "thâm thúy", "hời hợt"), ("rõ ràng", "minh bạch", "mập mờ"),
    ("chắc chắn", "vững chắc", "lung lay"), ("tươi vui", "rạng ngời", "u sầu"),
    ("cẩn thận", "tỉ mỉ", "cẩu thả"), ("trung thành", "thủy chung", "phản bội"),
    ("tài giỏi", "xuất sắc", "kém cỏi"), ("đậm đà", "mặn mà", "nhạt nhẽo"),
]


def sql_esc(s: str) -> str:
    return str(s).replace("'", "''")


def to_roman(num: int) -> str:
    vals = [(1000,"M"),(900,"CM"),(500,"D"),(400,"CD"),(100,"C"),(90,"XC"),
            (50,"L"),(40,"XL"),(10,"X"),(9,"IX"),(5,"V"),(4,"IV"),(1,"I")]
    out = []
    for v, sym in vals:
        while num >= v:
            out.append(sym)
            num -= v
    return "".join(out)


def num_distractors(ans: int, spread=(1, 2, 3, 5, 10), k=3) -> list:
    cands = []
    for d in spread:
        for sign in (1, -1):
            v = ans + sign * d
            if v > 0 and v != ans and v not in cands:
                cands.append(v)
    while len(cands) < k:
        v = ans + len(cands) + 7
        if v != ans and v not in cands:
            cands.append(v)
    return [str(x) for x in RNG.sample(cands, k)]


def make_mc(topic, diff, level, content, correct, distractors, hint, exp):
    opts = [str(correct)] + [str(d) for d in distractors[:3]]
    # guarantee unique choices
    seen = set()
    uniq = []
    for o in opts:
        if o not in seen:
            seen.add(o)
            uniq.append(o)
    extra = 1
    while len(uniq) < 4:
        cand = f"{correct} ({extra})"
        if cand not in seen:
            seen.add(cand)
            uniq.append(cand)
        extra += 1
    RNG.shuffle(uniq)
    label = ["A", "B", "C", "D"][uniq.index(str(correct))]
    return (topic, diff, level, content, uniq, label, hint, exp)


def build_svg(code: str, topic: str, title: str, big_text: str, sub_text: str, icon: str) -> str:
    bg, accent, dark = TOPIC_PALETTE[topic]
    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360" width="640" height="360">
  <rect x="0" y="0" width="640" height="360" rx="22" fill="{bg}" stroke="{accent}" stroke-width="5"/>
  <rect x="170" y="22" width="300" height="38" rx="19" fill="{accent}"/>
  <text x="320" y="47" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="16" font-weight="700" fill="#ffffff">{html.escape(title)}</text>
  <rect x="90" y="88" width="460" height="176" rx="22" fill="#ffffff" stroke="{accent}" stroke-width="3"/>
  <text x="320" y="156" text-anchor="middle" font-size="60">{icon}</text>
  <text x="320" y="222" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="28" font-weight="800" fill="{dark}">{html.escape(big_text)}</text>
  <rect x="150" y="290" width="340" height="40" rx="12" fill="{dark}"/>
  <text x="320" y="316" text-anchor="middle" font-family="Segoe UI, Arial, sans-serif" font-size="16" font-weight="700" fill="#ffffff">{html.escape(sub_text)}</text>
</svg>
"""


def main():
    os.makedirs(OUT_SVG_DIR, exist_ok=True)
    mc = []
    fb = []
    wa = []
    ig = []

    # ------------------------------------------------------------------
    # 1. MULTIPLE_CHOICE: EXACTLY 3,200 questions
    # ------------------------------------------------------------------
    # A) Multiplication table & mental math (1,200 MC)
    for a in range(11, 51):       # 40 values
        for b in range(2, 32):    # 30 values -> 40*30 = 1,200
            ans = a * b
            diff = "EASY" if ans <= 120 else ("MEDIUM" if ans <= 500 else "HARD")
            lvl = 2 if diff == "EASY" else (6 if diff == "MEDIUM" else 9)
            mc.append(make_mc(
                "DO_MEO_DAN_GIAN" if (a + b) % 2 == 0 else "KHOA_HOC_CONG_NGHE",
                diff, lvl,
                f"Tính nhẩm nhanh: {a} × {b} bằng bao nhiêu?",
                str(ans), num_distractors(ans, (a, b, 10, 12, 20)),
                "Tách số tròn chục để nhân nhanh.",
                f"{a} × {b} = {ans}."
            ))

    # B) Division exact facts (500 MC)
    div_cnt = 0
    for b in range(2, 27):
        for q in range(3, 23):
            a = b * q
            diff = "EASY" if q <= 8 else ("MEDIUM" if q <= 15 else "HARD")
            lvl = 3 if diff == "EASY" else (6 if diff == "MEDIUM" else 8)
            mc.append(make_mc(
                "KHOA_HOC_CONG_NGHE", diff, lvl,
                f"Phép chia {a} ÷ {b} cho kết quả là bao nhiêu?",
                str(q), num_distractors(q, (1, 2, 3, 5)),
                f"Kiểm tra ngược: {b} × ? = {a}.",
                f"{a} ÷ {b} = {q} (vì {b} × {q} = {a})."
            ))
            div_cnt += 1
            if div_cnt >= 500:
                break
        if div_cnt >= 500:
            break

    # C) Percentages (400 MC)
    pct_cnt = 0
    for pct in (10, 20, 25, 50, 75):
        for base in range(20, 1620, 20):  # 80 values -> 5*80 = 400
            ans = (base * pct) // 100
            diff = "EASY" if pct in (10, 50) else ("MEDIUM" if pct in (20, 25) else "HARD")
            lvl = 3 if diff == "EASY" else (6 if diff == "MEDIUM" else 9)
            mc.append(make_mc(
                "AM_THUC_DOI_SONG", diff, lvl,
                f"Khi tính toán đời sống, {pct}% của {base:,} bằng bao nhiêu?".replace(",", "."),
                str(ans), num_distractors(ans, (5, 10, 20, 50)),
                f"Lấy {base} nhân {pct} rồi chia 100.",
                f"{pct}% của {base} = {ans}."
            ))
            pct_cnt += 1

    # D) Rectangle area & perimeter (400 MC)
    geo_cnt = 0
    for w in range(2, 22):       # 20
        for h in range(w + 1, w + 11):  # 10 -> 200 area + 200 perim = 400
            area = w * h
            perim = 2 * (w + h)
            mc.append(make_mc(
                "KHOA_HOC_CONG_NGHE", "EASY" if area < 60 else ("MEDIUM" if area < 200 else "HARD"),
                4 if area < 60 else (6 if area < 200 else 8),
                f"Hình chữ nhật dài {h} cm, rộng {w} cm có diện tích là bao nhiêu?",
                f"{area} cm²", [f"{x} cm²" for x in num_distractors(area, (2, 4, w, h))],
                "Diện tích = dài × rộng.", f"{h} × {w} = {area} cm²."
            ))
            mc.append(make_mc(
                "KHOA_HOC_CONG_NGHE", "EASY" if perim < 40 else "MEDIUM",
                3 if perim < 40 else 6,
                f"Hình chữ nhật dài {h} cm, rộng {w} cm có chu vi là bao nhiêu?",
                f"{perim} cm", [f"{x} cm" for x in num_distractors(perim, (2, 4, 6, 8))],
                "Chu vi = (dài + rộng) × 2.", f"({h} + {w}) × 2 = {perim} cm."
            ))
            geo_cnt += 2

    # E) Roman numerals (200 MC)
    for n in range(1, 201):
        rom = to_roman(n)
        diff = "EASY" if n <= 30 else ("MEDIUM" if n <= 100 else "HARD")
        lvl = 2 if diff == "EASY" else (6 if diff == "MEDIUM" else 9)
        mc.append(make_mc(
            "LICH_SU_VN", diff, lvl,
            f"Trong chữ số La Mã, ký hiệu \"{rom}\" biểu thị số tự nhiên nào?",
            str(n), num_distractors(n, (1, 2, 5, 10)),
            "I=1, V=5, X=10, L=50, C=100.",
            f"Số La Mã {rom} tương ứng với số {n}."
        ))

    # F) Celsius <-> Kelvin conversions (150 MC)
    for c in range(0, 150):
        k = c + 273
        mc.append(make_mc(
            "KHOA_HOC_CONG_NGHE", "MEDIUM" if c < 80 else "HARD", 6 if c < 80 else 9,
            f"Nhiệt độ {c}°C quy đổi xấp xỉ sang thang Kelvin (T = t + 273) bằng bao nhiêu?",
            f"{k} K", [f"{x} K" for x in num_distractors(k, (10, 20, 100, 273))],
            "Cộng thêm 273 vào độ C.", f"{c}°C + 273 = {k} K."
        ))

    # G) Vietnam License Plate codes (50 MC)
    prov_names = list({p for _, p in PLATE_CODES})
    for code, prov in PLATE_CODES:
        distr = RNG.sample([p for p in prov_names if p != prov], 3)
        mc.append(make_mc(
            "DIA_LY_3_MIEN", "MEDIUM", 6,
            f"Biển số xe đầu số \"{code}\" là của tỉnh/thành phố nào?",
            prov, distr, "Mã biển số hành chính Việt Nam.",
            f"Đầu số {code} thuộc {prov}."
        ))

    # H) Vietnamese Synonym / Antonym (60 MC)
    syns = [s for _, s, _ in SYN_ANT_PAIRS]
    ants = [a for _, _, a in SYN_ANT_PAIRS]
    for w, syn, ant in SYN_ANT_PAIRS:
        mc.append(make_mc(
            "TIENG_VIET_VAN_HOC", "EASY", 3,
            f"Từ nào ĐỒNG NGHĨA với từ \"{w}\"?",
            syn, RNG.sample([x for x in syns if x != syn], 3),
            "Tìm từ cùng trường nghĩa tích cực/tương đương.",
            f"\"{syn}\" đồng nghĩa với \"{w}\"."
        ))
        mc.append(make_mc(
            "TIENG_VIET_VAN_HOC", "MEDIUM", 6,
            f"Từ nào TRÁI NGHĨA với từ \"{w}\"?",
            ant, RNG.sample([x for x in ants if x != ant], 3),
            "Tìm từ mang ý nghĩa đối lập.",
            f"\"{ant}\" trái nghĩa với \"{w}\"."
        ))

    # I) Chemical elements (80 MC)
    el_names = [n for _, n in ELEMENTS]
    el_syms = [s for s, _ in ELEMENTS]
    for sym, name in ELEMENTS:
        mc.append(make_mc(
            "KHOA_HOC_CONG_NGHE", "MEDIUM", 7,
            f"Ký hiệu hóa học \"{sym}\" là của nguyên tố nào?",
            name, RNG.sample([x for x in el_names if x != name], 3),
            "Bảng tuần hoàn hóa học cơ bản.", f"{sym} là ký hiệu của {name}."
        ))
        mc.append(make_mc(
            "KHOA_HOC_CONG_NGHE", "HARD", 9,
            f"Nguyên tố hóa học \"{name}\" có ký hiệu là gì?",
            sym, RNG.sample([x for x in el_syms if x != sym], 3),
            "Gồm 1–2 chữ cái chuẩn IUPAC.", f"{name} có ký hiệu {sym}."
        ))

    # J) Pad remaining to exact 3,200 with clean m <-> cm / lít <-> ml / giờ <-> phút (160 MC)
    need = 3200 - len(mc)
    assert need == 160, f"Expected 160 remaining MC, got {need}"
    for m in range(1, 161):
        ans = f"{m * 100} cm"
        mc.append(make_mc(
            "KHOA_HOC_CONG_NGHE", "EASY" if m <= 50 else "MEDIUM", 3 if m <= 50 else 5,
            f"Đổi đơn vị độ dài: {m} mét (m) bằng bao nhiêu xăng-ti-mét (cm)?",
            ans, [f"{m * 10} cm", f"{m * 1000} cm", f"{(m + 1) * 100} cm"],
            "1 mét = 100 cm.", f"{m} m = {m * 100} cm."
        ))

    assert len(mc) == 3200, f"MC got {len(mc)}"

    # ------------------------------------------------------------------
    # 2. FILL_BLANK: EXACTLY 1,000 questions
    # ------------------------------------------------------------------
    # 500 arithmetic / squares / Roman / elements / plate codes / syn-ant
    for n in range(1, 201):
        fb.append((
            "KHOA_HOC_CONG_NGHE", "EASY" if n <= 50 else "MEDIUM", (n % 10) + 1,
            f"Điền số tự nhiên tương ứng với chữ số La Mã \"{to_roman(n)}\": ___.",
            str(n), "I=1, V=5, X=10, L=50, C=100.", f"{to_roman(n)} = {n}."
        ))
    for i, (code, prov) in enumerate(PLATE_CODES):
        fb.append((
            "DIA_LY_3_MIEN", "MEDIUM", (i % 8) + 3,
            f"Biển số xe đầu số {code} thuộc tỉnh/thành phố: ___.",
            prov, "Mã biển số Việt Nam.", f"Đầu số {code} là của {prov}."
        ))
    for i, (sym, name) in enumerate(ELEMENTS):
        fb.append((
            "KHOA_HOC_CONG_NGHE", "MEDIUM", (i % 6) + 5,
            f"Tên nguyên tố có ký hiệu hóa học \"{sym}\" là: ___.",
            name, "Bảng tuần hoàn hóa học.", f"{sym} = {name}."
        ))
    for i, (w, syn, ant) in enumerate(SYN_ANT_PAIRS):
        fb.append((
            "TIENG_VIET_VAN_HOC", "EASY", (i % 5) + 1,
            f"Điền từ đồng nghĩa với \"{w}\": ___.",
            syn, "Từ cùng trường nghĩa.", f"Đáp án: {syn}."
        ))
        fb.append((
            "TIENG_VIET_VAN_HOC", "MEDIUM", (i % 5) + 5,
            f"Điền từ trái nghĩa với \"{w}\": ___.",
            ant, "Từ đối lập nghĩa.", f"Đáp án: {ant}."
        ))
    # Fill remaining FILL_BLANK with clean exact conversions (minutes->seconds, km->m, kg->g, lít->ml)
    rem_fb = 1000 - len(fb)
    for k in range(1, rem_fb + 1):
        if k <= 250:
            fb.append((
                "KHOA_HOC_CONG_NGHE", "EASY" if k <= 80 else "MEDIUM", (k % 10) + 1,
                f"Đổi đơn vị: {k} lít bằng ___ ml.",
                str(k * 1000), "1 lít = 1.000 ml.", f"{k} lít = {k * 1000} ml."
            ))
        elif k <= 500:
            sec = k - 250
            fb.append((
                "KHOA_HOC_CONG_NGHE", "EASY" if sec <= 80 else "MEDIUM", (sec % 10) + 1,
                f"Đổi đơn vị thời gian: {sec} phút bằng ___ giây.",
                str(sec * 60), "1 phút = 60 giây.", f"{sec} phút = {sec * 60} giây."
            ))
        else:
            x = k - 500
            fb.append((
                "DO_MEO_DAN_GIAN", "MEDIUM" if x <= 100 else "HARD", (x % 10) + 1,
                f"Tính nhẩm nhanh: {x} × 11 bằng ___.",
                str(x * 11), "Nhân nhanh với 11.", f"{x} × 11 = {x * 11}."
            ))
    assert len(fb) == 1000, f"FB got {len(fb)}"

    # ------------------------------------------------------------------
    # 3. WORD_ARRANGEMENT: EXACTLY 600 questions (3..8 words)
    # ------------------------------------------------------------------
    wa_raw = []
    for code, prov in PLATE_CODES:
        wa_raw.append(("DIA_LY_3_MIEN", f"Biển số {code} tỉnh {prov}", "Mã biển số Việt Nam"))
    for sym, name in ELEMENTS:
        wa_raw.append(("KHOA_HOC_CONG_NGHE", f"Nguyên tố {name} ký hiệu {sym}", "Hóa học cơ bản"))
    for w, syn, ant in SYN_ANT_PAIRS:
        wa_raw.append(("TIENG_VIET_VAN_HOC", f"Đồng nghĩa {w} là {syn}", "Từ đồng nghĩa"))
        wa_raw.append(("TIENG_VIET_VAN_HOC", f"Trái nghĩa {w} là {ant}", "Từ trái nghĩa"))
    for n in range(1, 201):
        wa_raw.append(("LICH_SU_VN", f"Số La Mã {to_roman(n)} là {n}", "Chữ số La Mã"))
    for m in range(1, 260):
        if len(wa_raw) >= 600:
            break
        wa_raw.append(("KHOA_HOC_CONG_NGHE", f"{m} mét bằng {m * 100} cm", "Quy đổi đơn vị"))
    for i, (topic, phrase, hint) in enumerate(wa_raw[:600]):
        words = phrase.split()
        if len(words) > 8:
            phrase = " ".join(words[:8])
        elif len(words) < 3:
            phrase = phrase + " Việt Nam"
        wa.append((topic, "EASY" if i < 180 else ("MEDIUM" if i < 440 else "HARD"), (i % 10) + 1,
                   f"Sắp xếp các tiếng sau thành câu đúng ({hint}):", phrase, hint, f"Đáp án chuẩn: {phrase}."))
    assert len(wa) == 600, f"WA got {len(wa)}"

    # ------------------------------------------------------------------
    # 4. IMAGE_GUESS: EXACTLY 200 questions backed by 200 real SVGs
    # ------------------------------------------------------------------
    ig_sources = []
    for code, prov in PLATE_CODES:
        ig_sources.append(("DIA_LY_3_MIEN", prov, "Biển số Việt Nam", f"Đầu số: {code}", "Đoán tên tỉnh/thành phố", "🚗"))
    for sym, name in ELEMENTS:
        ig_sources.append(("KHOA_HOC_CONG_NGHE", name, "Nguyên tố Hóa học", f"Ký hiệu: {sym}", "Đoán tên nguyên tố", "⚗️"))
    for n in range(1, 111):
        if len(ig_sources) >= 200:
            break
        ig_sources.append(("LICH_SU_VN", str(n), "Chữ số La Mã", to_roman(n), "Đoán số tự nhiên tương ứng", "🏛️"))
    assert len(ig_sources) == 200

    for i, (topic, ans, title, big_text, sub_text, icon) in enumerate(ig_sources, start=1):
        fname = f"v18_ig_{i:03d}.svg"
        fpath = os.path.join(OUT_SVG_DIR, fname)
        with open(fpath, "w", encoding="utf-8") as sf:
            sf.write(build_svg(f"v18ig{i:03d}", topic, title, big_text, sub_text, icon))
        ig.append((
            topic, "EASY" if i <= 60 else ("MEDIUM" if i <= 140 else "HARD"), (i % 10) + 1,
            f"Nhìn hình ({title}) và nhập đáp án đúng!",
            ans, f"/images/guess/{fname}", "Nhà Mình Vui SVG Generator (V18)",
            "CC0-1.0 (Internal Original)", f"{sub_text}.", f"Đáp án là \"{ans}\" ({big_text})."
        ))

    # ------------------------------------------------------------------
    # Write SQL migration (batched VALUES for super fast Flyway execution)
    # ------------------------------------------------------------------
    lines = [
        "-- V18: Add exact 5,000 new verified questions to bring total active questions from 5,000 -> 10,000",
        "-- Totals after V18: MULTIPLE_CHOICE=6000, FILL_BLANK=2000, WORD_ARRANGEMENT=1400, IMAGE_GUESS=600",
        "-- Includes 200 newly generated SVG image assets in static/images/guess/v18_ig_001.svg .. v18_ig_200.svg",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v18_mc(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_a TEXT, p_b TEXT, p_c TEXT, p_d TEXT,",
        "    p_correct VARCHAR, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'MULTIPLE_CHOICE', p_topic, p_content, p_correct, p_diff, p_level, TRUE, 'VERIFIED', 'V18 Bank 10000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_choices (question_id, choice_label, choice_text) VALUES",
        "            (v_qid, 'A', p_a), (v_qid, 'B', p_b), (v_qid, 'C', p_c), (v_qid, 'D', p_d);",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'MILLIONAIRE'), (v_qid, 'NHANH_NHU_CHOP') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v18_fb(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'FILL_BLANK', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V18 Bank 10000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v18_wa(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'WORD_ARRANGEMENT', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V18 Bank 10000', p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'VUA_TIENG_VIET'), (v_qid, 'CHIEC_NON_KY_DIEU') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v18_ig(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_ans TEXT, p_img TEXT, p_src TEXT, p_lic TEXT, p_hint TEXT, p_exp TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, image_path, image_source, image_license, hint_text, explanation)",
        "    VALUES (p_code, 'IMAGE_GUESS', p_topic, p_content, p_ans, p_diff, p_level, TRUE, 'VERIFIED', 'V18 Bank 10000', p_img, p_src, p_lic, p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'IMAGE_GUESS') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
    ]

    for i, (topic, diff, lvl, q, opts, label, hint, exp) in enumerate(mc, start=1):
        a, b, c, d = (sql_esc(x) for x in opts)
        lines.append(
            f"SELECT pg_temp.v18_mc('V18_MC_{i:04d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{a}','{b}','{c}','{d}','{label}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (topic, diff, lvl, q, ans, hint, exp) in enumerate(fb, start=1):
        lines.append(
            f"SELECT pg_temp.v18_fb('V18_FB_{i:04d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (topic, diff, lvl, q, ans, hint, exp) in enumerate(wa, start=1):
        lines.append(
            f"SELECT pg_temp.v18_wa('V18_WA_{i:04d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )
    for i, (topic, diff, lvl, q, ans, img, src, lic, hint, exp) in enumerate(ig, start=1):
        lines.append(
            f"SELECT pg_temp.v18_ig('V18_IG_{i:04d}','{topic}','{diff}',{lvl},"
            f"'{sql_esc(q)}','{sql_esc(ans)}','{sql_esc(img)}','{sql_esc(src)}','{sql_esc(lic)}','{sql_esc(hint)}','{sql_esc(exp)}');"
        )

    with open(OUT_SQL, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")

    print(f"V18 generated: MC={len(mc)}, FB={len(fb)}, WA={len(wa)}, IG={len(ig)}, Total={len(mc)+len(fb)+len(wa)+len(ig)}")
    print("Output SQL:", OUT_SQL)


if __name__ == "__main__":
    main()
