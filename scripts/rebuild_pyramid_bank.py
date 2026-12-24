"""Rebuild the Ai là triệu phú world-trivia bank as a TRUE pyramid:
  EASY (Chặng 1: câu 1-5)   >   MEDIUM (Chặng 2: câu 6-10)   >   HARD (Chặng 3: câu 11-15)

Strict difficulty integrity:
  - Never downgrade HARD/MEDIUM questions into EASY.
  - Move niche categories (Video Games, Comics, Board Games, Musicals, Anime/Manga)
    OUT of EASY into MEDIUM so Chặng 1 stays genuinely familiar, Ai là triệu phú style.
  - Save unused genuine MEDIUM & HARD questions into reserve_extra_medium_hard.json
    so nothing already collected & translated is wasted.
"""

from __future__ import annotations

import csv
import json
import random
import re
from collections import Counter, defaultdict
from pathlib import Path

import sys
sys.path.insert(0, str(Path(__file__).parent))
import translate_and_export_10k as tr  # reuse cache + gtx translator + CATEGORY_VN

RAW_FILE = Path(r"g:\LinkLamGameTrangWeb\data\raw_world_trivia_en.json")
OUT_DIR = Path(r"g:\LinkLamGameTrangWeb\data\millionaire_10k")
OLD_SQL = Path(r"g:\LinkLamGameTrangWeb\src\main\resources\db\migration\V20__seed_world_trivia_10000_millionaire.sql")
NEW_SQL = Path(r"g:\LinkLamGameTrangWeb\src\main\resources\db\migration\V20__seed_world_trivia_pyramid_millionaire.sql")

# Categories that are too niche / fandom-specific to belong in Chặng 1 (EASY Q1-5)
NICHE_OUT_OF_EASY = {
    "Entertainment: Video Games",
    "Entertainment: Comics",
    "Entertainment: Board Games",
    "Entertainment: Musicals & Theatres",
    "Entertainment: Japanese Anime & Manga",
}


def stratified_sample(items: list[dict], target_count: int, seed: int) -> tuple[list[dict], list[dict]]:
    """Select target_count items evenly across categories; return (selected, reserve)."""
    if len(items) <= target_count:
        return list(items), []

    rng = random.Random(seed)
    by_cat: dict[str, list[dict]] = defaultdict(list)
    for it in items:
        by_cat[it["category_en"]].append(it)
    for lst in by_cat.values():
        rng.shuffle(lst)

    selected: list[dict] = []
    reserve: list[dict] = []

    # Round-robin across categories sorted by size descending for maximum diversity
    cat_keys = sorted(by_cat.keys(), key=lambda k: (-len(by_cat[k]), k))
    idx_map = {k: 0 for k in cat_keys}

    while len(selected) < target_count:
        progressed = False
        for k in cat_keys:
            if len(selected) >= target_count:
                break
            i = idx_map[k]
            if i < len(by_cat[k]):
                selected.append(by_cat[k][i])
                idx_map[k] = i + 1
                progressed = True
        if not progressed:
            break

    for k in cat_keys:
        i = idx_map[k]
        if i < len(by_cat[k]):
            reserve.extend(by_cat[k][i:])

    rng.shuffle(selected)
    return selected, reserve


def main() -> None:
    records = json.loads(RAW_FILE.read_text(encoding="utf-8"))
    print(f"Loaded {len(records)} raw English questions.", flush=True)

    # Translate any newly added EASY strings (fast thanks to cache!)
    tr.translate_all_strings(records)

    rng = random.Random(2026)
    seen_vi: set[str] = set()
    clean_easy: list[dict] = []
    clean_medium: list[dict] = []
    clean_hard: list[dict] = []
    moved_niche_to_med = 0

    for r in records:
        q_vi = tr._cache.get(r["question_en"], r["question_en"]).strip()
        correct_vi = tr._cache.get(r["correct_en"], r["correct_en"]).strip()
        incorrect_vi = [tr._cache.get(x, x).strip() for x in r["incorrect_en"]]
        if not q_vi or not correct_vi or len(incorrect_vi) != 3:
            continue

        choices_raw = [(correct_vi, True, r["correct_en"])] + [
            (inc_vi, False, inc_en) for inc_vi, inc_en in zip(incorrect_vi, r["incorrect_en"])
        ]
        used_lower: set[str] = set()
        choices_clean: list[tuple[str, bool]] = []
        valid = True
        for text_vi, is_ok, text_en in choices_raw:
            cand = text_vi
            if not cand or cand.lower() in used_lower:
                cand = text_en
            if not cand or cand.lower() in used_lower:
                valid = False
                break
            used_lower.add(cand.lower())
            choices_clean.append((cand, is_ok))
        if not valid:
            continue

        qk = tr.norm_vi(q_vi)
        if qk in seen_vi:
            continue
        seen_vi.add(qk)

        rng.shuffle(choices_clean)
        labels = ["A", "B", "C", "D"]
        cmap = {}
        ans = ""
        for lbl, (txt, is_ok) in zip(labels, choices_clean):
            cmap[lbl] = txt
            if is_ok:
                ans = lbl

        cat_en = r["category_en"]
        cat_vn = tr.CATEGORY_VN.get(cat_en, cat_en)
        diff = r["difficulty"]
        item = {
            "source": r["source"],
            "category_en": cat_en,
            "category_vn": cat_vn,
            "topic_code": r["topic_code"],
            "difficulty_orig": diff,
            "difficulty": diff,
            "question": q_vi,
            "choiceA": cmap["A"],
            "choiceB": cmap["B"],
            "choiceC": cmap["C"],
            "choiceD": cmap["D"],
            "answer": ans,
            "answer_text": cmap[ans],
            "question_en": r["question_en"],
            "answer_en": r["correct_en"],
        }

        if diff == "EASY":
            if cat_en in NICHE_OUT_OF_EASY:
                item["difficulty"] = "MEDIUM"
                clean_medium.append(item)
                moved_niche_to_med += 1
            else:
                clean_easy.append(item)
        elif diff == "MEDIUM":
            clean_medium.append(item)
        else:
            clean_hard.append(item)

    print(
        f"After quality audit (moved {moved_niche_to_med} niche items from EASY -> MEDIUM): "
        f"EASY={len(clean_easy)}, MEDIUM={len(clean_medium)}, HARD={len(clean_hard)}",
        flush=True,
    )

    # Enforce TRUE Ai là triệu phú pyramid: EASY > MEDIUM > HARD
    target_easy = len(clean_easy)
    target_medium = round(target_easy * 0.72)   # ~72% of EASY
    target_hard = round(target_easy * 0.45)     # ~45% of EASY

    sel_easy = clean_easy
    rng.shuffle(sel_easy)
    sel_medium, res_medium = stratified_sample(clean_medium, target_medium, seed=101)
    sel_hard, res_hard = stratified_sample(clean_hard, target_hard, seed=202)

    assert len(sel_easy) > len(sel_medium) > len(sel_hard), "Pyramid invariant violated!"

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    milestone_defs = [
        (sel_easy, "EASY", 1, range(1, 6), "WLP_M1_", "milestone_1_easy_q1_5.json", "Chặng 1 (Câu 1–5): Dễ (nhiều nhất)"),
        (sel_medium, "MEDIUM", 2, range(6, 11), "WLP_M2_", "milestone_2_medium_q6_10.json", "Chặng 2 (Câu 6–10): Trung bình – Khá khó"),
        (sel_hard, "HARD", 3, range(11, 16), "WLP_M3_", "milestone_3_hard_q11_15.json", "Chặng 3 (Câu 11–15): Khó – Rất khó (ít nhất)"),
    ]

    all_active: list[dict] = []
    stats_milestones = {}
    topic_cnt = Counter()
    cat_cnt = Counter()

    for items, diff, m_num, lvl_range, prefix, fname, label_vn in milestone_defs:
        levels = list(lvl_range)
        final_items = []
        for idx, it in enumerate(items, start=1):
            lvl = levels[(idx - 1) % len(levels)]
            code = f"{prefix}{idx:04d}"
            entry = {
                "code": code,
                "milestone": m_num,
                "milestoneLabel": label_vn,
                "difficulty": diff,
                "level": lvl,
                "topicCode": it["topic_code"],
                "categoryVn": it["category_vn"],
                "categoryEn": it["category_en"],
                "question": it["question"],
                "choiceA": it["choiceA"],
                "choiceB": it["choiceB"],
                "choiceC": it["choiceC"],
                "choiceD": it["choiceD"],
                "answer": it["answer"],
                "answerText": it["answer_text"],
                "source": it["source"],
                "questionEn": it["question_en"],
                "answerEn": it["answer_en"],
                "explanation": f"Đáp án đúng là {it['answer']}: {it['answer_text']}. (Chủ đề: {it['category_vn']})",
            }
            final_items.append(entry)
            all_active.append(entry)
            topic_cnt[entry["topicCode"]] += 1
            cat_cnt[entry["categoryVn"]] += 1

        (OUT_DIR / fname).write_text(
            json.dumps(
                {
                    "milestone": m_num,
                    "label": label_vn,
                    "difficulty": diff,
                    "levels": levels,
                    "total": len(final_items),
                    "questions": final_items,
                },
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )
        stats_milestones[fname] = {
            "label": label_vn,
            "count": len(final_items),
            "percent": round(len(final_items) * 100.0 / (len(sel_easy) + len(sel_medium) + len(sel_hard)), 1),
            "levels": f"{levels[0]}-{levels[-1]}",
        }

    # Save reserve bank (so zero collected/translated questions are lost!)
    reserve_all = []
    for idx, it in enumerate(res_medium + res_hard, start=1):
        reserve_all.append({
            "code": f"WLP_RES_{idx:04d}",
            "difficulty": it["difficulty"],
            "topicCode": it["topic_code"],
            "categoryVn": it["category_vn"],
            "categoryEn": it["category_en"],
            "question": it["question"],
            "choiceA": it["choiceA"],
            "choiceB": it["choiceB"],
            "choiceC": it["choiceC"],
            "choiceD": it["choiceD"],
            "answer": it["answer"],
            "answerText": it["answer_text"],
            "source": it["source"],
            "questionEn": it["question_en"],
            "answerEn": it["answer_en"],
        })
    reserve_path = OUT_DIR / "reserve_extra_medium_hard.json"
    reserve_path.write_text(
        json.dumps(
            {
                "note": "Kho dự phòng câu hỏi Trung bình & Khó đã dịch sang tiếng Việt, tách riêng để giữ tỷ lệ hình tháp chuẩn (Dễ > Trung bình > Khó) trong bộ chính.",
                "total": len(reserve_all),
                "mediumReserve": len(res_medium),
                "hardReserve": len(res_hard),
                "questions": reserve_all,
            },
            ensure_ascii=False,
            indent=2,
        ),
        encoding="utf-8",
    )

    # Export combined active CSV (UTF-8-SIG for Excel)
    csv_path = OUT_DIR / "all_questions_pyramid.csv"
    fieldnames = [
        "code", "milestone", "difficulty", "level", "topicCode", "categoryVn",
        "question", "choiceA", "choiceB", "choiceC", "choiceD",
        "answer", "answerText", "explanation", "source", "questionEn", "answerEn",
    ]
    with csv_path.open("w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        for row in all_active:
            writer.writerow({k: row[k] for k in fieldnames})

    # Export index summary
    index_data = {
        "distributionRule": "PYRAMID: EASY > MEDIUM > HARD (strictly verified, zero hard questions moved to EASY)",
        "movedNicheOutOfEasyToMedium": moved_niche_to_med,
        "totalActivePyramidQuestions": len(all_active),
        "totalReserveMediumHardQuestions": len(reserve_all),
        "totalUniqueWorldQuestionsTranslated": len(all_active) + len(reserve_all),
        "milestones": stats_milestones,
        "byTopicCode": dict(topic_cnt.most_common()),
        "byCategoryVn": dict(cat_cnt.most_common()),
    }
    (OUT_DIR / "README_INDEX.json").write_text(
        json.dumps(index_data, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    # Remove old flat V20 SQL so Flyway only sees one V20 migration
    if OLD_SQL.exists():
        OLD_SQL.unlink()

    # Write clean pyramid V20 SQL migration
    sql_lines = [
        f"-- V20: Seed {len(all_active)} unique Vietnamese world-knowledge trivia questions (TRUE PYRAMID: EASY > MEDIUM > HARD)",
        f"-- EASY (levels 1-5): {len(sel_easy)} | MEDIUM (levels 6-10): {len(sel_medium)} | HARD (levels 11-15): {len(sel_hard)}",
        "-- Strict difficulty integrity: niche categories removed from EASY; zero HARD/MEDIUM downgraded to EASY.",
        f"-- Additional {len(reserve_all)} translated MEDIUM/HARD questions kept in data/millionaire_10k/reserve_extra_medium_hard.json",
        "",
        "CREATE OR REPLACE FUNCTION pg_temp.v20_mc(",
        "    p_code VARCHAR, p_topic VARCHAR, p_diff VARCHAR, p_level INT,",
        "    p_content TEXT, p_a TEXT, p_b TEXT, p_c TEXT, p_d TEXT,",
        "    p_correct VARCHAR, p_hint TEXT, p_exp TEXT, p_src TEXT",
        ") RETURNS VOID AS $$",
        "DECLARE v_qid BIGINT;",
        "BEGIN",
        "    INSERT INTO questions (code, type, topic_code, content, primary_answer, difficulty, level, active, verification_status, source_info, hint_text, explanation)",
        "    VALUES (p_code, 'MULTIPLE_CHOICE', p_topic, p_content, p_correct, p_diff, p_level, TRUE, 'VERIFIED', p_src, p_hint, p_exp)",
        "    ON CONFLICT (code) DO NOTHING RETURNING id INTO v_qid;",
        "    IF v_qid IS NOT NULL THEN",
        "        INSERT INTO question_choices (question_id, choice_label, choice_text) VALUES",
        "            (v_qid, 'A', p_a), (v_qid, 'B', p_b), (v_qid, 'C', p_c), (v_qid, 'D', p_d);",
        "        INSERT INTO question_game_modes (question_id, game_mode) VALUES",
        "            (v_qid, 'MILLIONAIRE'), (v_qid, 'NHANH_NHU_CHOP') ON CONFLICT DO NOTHING;",
        "    END IF;",
        "END; $$ LANGUAGE plpgsql;",
        "",
    ]
    for row in all_active:
        # Respect PostgreSQL CHECK (level BETWEEN 1 AND 10) from V9__levels_and_special.sql
        if row["difficulty"] == "EASY":
            db_level = min(row["level"], 4)
        elif row["difficulty"] == "MEDIUM":
            db_level = {6: 5, 7: 6, 8: 7, 9: 8, 10: 8}.get(row["level"], 6)
        else:
            db_level = 9 if row["level"] <= 12 else 10
        hint = f"Chủ đề: {row['categoryVn']}"
        src = f"World Trivia Pyramid ({row['source']})"
        sql_lines.append(
            "SELECT pg_temp.v20_mc("
            f"{tr.sql_escape(row['code'])},"
            f"{tr.sql_escape(row['topicCode'])},"
            f"{tr.sql_escape(row['difficulty'])},"
            f"{db_level},"
            f"{tr.sql_escape(row['question'])},"
            f"{tr.sql_escape(row['choiceA'])},"
            f"{tr.sql_escape(row['choiceB'])},"
            f"{tr.sql_escape(row['choiceC'])},"
            f"{tr.sql_escape(row['choiceD'])},"
            f"{tr.sql_escape(row['answer'])},"
            f"{tr.sql_escape(hint)},"
            f"{tr.sql_escape(row['explanation'])},"
            f"{tr.sql_escape(src)}"
            ");"
        )
    NEW_SQL.write_text("\n".join(sql_lines) + "\n", encoding="utf-8")

    # Remove old non-pyramid CSV if present
    old_csv = OUT_DIR / "all_questions_10k.csv"
    if old_csv.exists():
        old_csv.unlink()

    print("=" * 60)
    print(json.dumps(index_data, ensure_ascii=False, indent=2))
    print(f"SQL migration written to: {NEW_SQL}")


if __name__ == "__main__":
    main()
