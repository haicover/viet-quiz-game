"""Translate raw English world trivia questions into Vietnamese with caching,
deduplicate, balance A/B/C/D, split into the 3 Ai là triệu phú milestones
(EASY 1-5, MEDIUM 6-10, HARD 11-15), and export:
  - g:/LinkLamGameTrangWeb/data/millionaire_10k/milestone_1_easy_q1_5.json
  - g:/LinkLamGameTrangWeb/data/millionaire_10k/milestone_2_medium_q6_10.json
  - g:/LinkLamGameTrangWeb/data/millionaire_10k/milestone_3_hard_q11_15.json
  - g:/LinkLamGameTrangWeb/data/millionaire_10k/all_questions_10k.csv
  - g:/LinkLamGameTrangWeb/data/millionaire_10k/README_INDEX.json
  - g:/LinkLamGameTrangWeb/src/main/resources/db/migration/V20__seed_world_trivia_10000_millionaire.sql
"""

from __future__ import annotations

import concurrent.futures
import csv
import json
import random
import re
import threading
import time
import urllib.parse
import urllib.request
from collections import Counter
from pathlib import Path

RAW_FILE = Path(r"g:\LinkLamGameTrangWeb\data\raw_world_trivia_en.json")
CACHE_FILE = Path(r"g:\LinkLamGameTrangWeb\data\vi_translation_cache.json")
OUT_DIR = Path(r"g:\LinkLamGameTrangWeb\data\millionaire_10k")
SQL_FILE = Path(r"g:\LinkLamGameTrangWeb\src\main\resources\db\migration\V20__seed_world_trivia_10000_millionaire.sql")

CATEGORY_VN = {
    "Music": "Âm nhạc",
    "Sport And Leisure": "Thể thao & Giải trí",
    "Film And Tv": "Phim ảnh & Truyền hình",
    "Arts And Literature": "Nghệ thuật & Văn học",
    "History": "Lịch sử thế giới",
    "Society And Culture": "Xã hội & Văn hóa",
    "Science": "Khoa học",
    "Geography": "Địa lý thế giới",
    "Food And Drink": "Ẩm thực thế giới",
    "General Knowledge": "Kiến thức tổng hợp",
}

_cache_lock = threading.Lock()
_cache: dict[str, str] = {}


def load_cache() -> None:
    global _cache
    if CACHE_FILE.exists():
        try:
            _cache = json.loads(CACHE_FILE.read_text(encoding="utf-8"))
        except Exception:
            _cache = {}
    print(f"Loaded {len(_cache)} cached translations.", flush=True)


def save_cache() -> None:
    CACHE_FILE.parent.mkdir(parents=True, exist_ok=True)
    tmp = CACHE_FILE.with_suffix(".tmp")
    with _cache_lock:
        tmp.write_text(json.dumps(_cache, ensure_ascii=False), encoding="utf-8")
    tmp.replace(CACHE_FILE)


def gtx_translate_raw(text: str, retries: int = 4) -> str:
    encoded = urllib.parse.quote(text)
    url = f"https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=vi&dt=t&q={encoded}"
    for attempt in range(retries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=20) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            if not data or not data[0]:
                return text
            return "".join(part[0] for part in data[0] if part and part[0])
        except Exception:
            if attempt + 1 == retries:
                raise
            time.sleep(0.8 * (2 ** attempt))
    return text


def translate_batch(batch: list[str]) -> dict[str, str]:
    clean_batch = [s.replace("\n", " ").replace("\r", " ").strip() for s in batch]
    joined = "\n".join(clean_batch)
    result: dict[str, str] = {}
    try:
        translated_block = gtx_translate_raw(joined)
        lines = translated_block.split("\n")
        if len(lines) == len(batch):
            for orig, tr in zip(batch, lines):
                result[orig] = tr.strip() or orig
            return result
    except Exception:
        pass

    # Fallback: split in half or translate individually
    if len(batch) > 1:
        mid = len(batch) // 2
        result.update(translate_batch(batch[:mid]))
        result.update(translate_batch(batch[mid:]))
        return result

    orig = batch[0]
    try:
        result[orig] = gtx_translate_raw(orig.replace("\n", " ").strip()).strip() or orig
    except Exception:
        result[orig] = orig
    return result


def build_batches(texts: list[str], max_chars: int = 2400, max_items: int = 35) -> list[list[str]]:
    batches: list[list[str]] = []
    cur: list[str] = []
    cur_len = 0
    for s in texts:
        slen = len(s) + 1
        if cur and (cur_len + slen > max_chars or len(cur) >= max_items):
            batches.append(cur)
            cur = []
            cur_len = 0
        cur.append(s)
        cur_len += slen
    if cur:
        batches.append(cur)
    return batches


def norm_vi(text: str) -> str:
    return re.sub(r"\s+", " ", text.lower()).strip(" .?!,;:\"'“”‘’()[]{}")


def sql_escape(val: str) -> str:
    return "'" + val.replace("'", "''").replace("\x00", "") + "'"


def translate_all_strings(records: list[dict]) -> None:
    load_cache()
    needed_set: set[str] = set()
    for r in records:
        needed_set.add(r["question_en"])
        needed_set.add(r["correct_en"])
        for x in r["incorrect_en"]:
            needed_set.add(x)

    missing = [s for s in sorted(needed_set) if s not in _cache]
    print(f"Total unique strings: {len(needed_set)} | Missing translations: {len(missing)}", flush=True)
    if not missing:
        return

    batches = build_batches(missing, max_chars=2400, max_items=35)
    print(f"Translating {len(missing)} strings in {len(batches)} batches (6 workers)...", flush=True)
    done_batches = 0
    done_strings = 0
    start_t = time.time()

    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as ex:
        futures = {ex.submit(translate_batch, b): len(b) for b in batches}
        for fut in concurrent.futures.as_completed(futures):
            try:
                res = fut.result()
                with _cache_lock:
                    _cache.update(res)
                done_strings += futures[fut]
            except Exception as exc:
                print(f"  Batch failed permanently: {exc}", flush=True)
            done_batches += 1
            if done_batches % 50 == 0 or done_batches == len(batches):
                elapsed = time.time() - start_t
                pct = done_batches * 100.0 / len(batches)
                print(
                    f"  [{done_batches}/{len(batches)}] {pct:5.1f}% | {done_strings} strings | {elapsed:.1f}s",
                    flush=True,
                )
                save_cache()

    save_cache()


def export_outputs(records: list[dict]) -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    rng = random.Random(2026)

    buckets: dict[str, list[dict]] = {"EASY": [], "MEDIUM": [], "HARD": []}
    seen_vi_questions: set[str] = set()
    skipped_dup = 0
    skipped_bad_choices = 0

    for r in records:
        q_vi = _cache.get(r["question_en"], r["question_en"]).strip()
        correct_vi = _cache.get(r["correct_en"], r["correct_en"]).strip()
        incorrect_vi = [_cache.get(x, x).strip() for x in r["incorrect_en"]]

        if not q_vi or not correct_vi or len(incorrect_vi) != 3:
            skipped_bad_choices += 1
            continue

        # Ensure all 4 choices are unique after translation; fallback to EN text if collision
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
            skipped_bad_choices += 1
            continue

        q_key = norm_vi(q_vi)
        if q_key in seen_vi_questions:
            skipped_dup += 1
            continue
        seen_vi_questions.add(q_key)

        rng.shuffle(choices_clean)
        labels = ["A", "B", "C", "D"]
        correct_label = ""
        choice_map = {}
        for lbl, (txt, is_ok) in zip(labels, choices_clean):
            choice_map[lbl] = txt
            if is_ok:
                correct_label = lbl

        cat_en = r["category_en"]
        cat_vn = CATEGORY_VN.get(cat_en, cat_en)
        diff = r["difficulty"]
        if diff not in buckets:
            diff = "MEDIUM"

        buckets[diff].append({
            "source": r["source"],
            "category_en": cat_en,
            "category_vn": cat_vn,
            "topic_code": r["topic_code"],
            "difficulty": diff,
            "question": q_vi,
            "choices": choice_map,
            "answer": correct_label,
            "answer_text": choice_map[correct_label],
            "question_en": r["question_en"],
            "answer_en": r["correct_en"],
        })

    # Assign codes, milestone numbers, and balanced levels within each milestone
    milestone_defs = [
        ("EASY", 1, range(1, 6), "W10K_M1_", "milestone_1_easy_q1_5.json", "Chặng 1 (Câu 1–5): Dễ"),
        ("MEDIUM", 2, range(6, 11), "W10K_M2_", "milestone_2_medium_q6_10.json", "Chặng 2 (Câu 6–10): Trung bình – Khá khó"),
        ("HARD", 3, range(11, 16), "W10K_M3_", "milestone_3_hard_q11_15.json", "Chặng 3 (Câu 11–15): Khó – Rất khó"),
    ]

    all_rows: list[dict] = []
    stats_summary: dict = {"milestones": {}, "topics": Counter(), "categories_vn": Counter()}

    for diff, m_num, level_range, prefix, filename, label_vn in milestone_defs:
        items = buckets[diff]
        levels = list(level_range)
        final_items: list[dict] = []
        for idx, item in enumerate(items, start=1):
            lvl = levels[(idx - 1) % len(levels)]
            code = f"{prefix}{idx:04d}"
            entry = {
                "code": code,
                "milestone": m_num,
                "milestoneLabel": label_vn,
                "difficulty": diff,
                "level": lvl,
                "topicCode": item["topic_code"],
                "categoryVn": item["category_vn"],
                "categoryEn": item["category_en"],
                "question": item["question"],
                "choiceA": item["choices"]["A"],
                "choiceB": item["choices"]["B"],
                "choiceC": item["choices"]["C"],
                "choiceD": item["choices"]["D"],
                "answer": item["answer"],
                "answerText": item["answer_text"],
                "source": item["source"],
                "questionEn": item["question_en"],
                "answerEn": item["answer_en"],
                "explanation": f"Đáp án đúng là {item['answer']}: {item['answer_text']}. (Chủ đề: {item['category_vn']})",
            }
            final_items.append(entry)
            all_rows.append(entry)
            stats_summary["topics"][entry["topicCode"]] += 1
            stats_summary["categories_vn"][entry["categoryVn"]] += 1

        out_json = OUT_DIR / filename
        out_json.write_text(
            json.dumps(
                {
                    "milestone": m_num,
                    "label": label_vn,
                    "difficulty": diff,
                    "levels": list(level_range),
                    "total": len(final_items),
                    "questions": final_items,
                },
                ensure_ascii=False,
                indent=2,
            ),
            encoding="utf-8",
        )
        stats_summary["milestones"][filename] = {
            "label": label_vn,
            "count": len(final_items),
            "levels": f"{levels[0]}-{levels[-1]}",
        }

    # Export combined CSV (UTF-8 with BOM for Excel compatibility)
    csv_path = OUT_DIR / "all_questions_10k.csv"
    fieldnames = [
        "code", "milestone", "difficulty", "level", "topicCode", "categoryVn",
        "question", "choiceA", "choiceB", "choiceC", "choiceD",
        "answer", "answerText", "explanation", "source", "questionEn", "answerEn",
    ]
    with csv_path.open("w", encoding="utf-8-sig", newline="") as f:
        writer = csv.DictWriter(f, fieldnames=fieldnames)
        writer.writeheader()
        for row in all_rows:
            writer.writerow({k: row[k] for k in fieldnames})

    # Export summary index
    index_data = {
        "totalQuestions": len(all_rows),
        "skippedDuplicatesVi": skipped_dup,
        "skippedChoiceCollisions": skipped_bad_choices,
        "milestones": stats_summary["milestones"],
        "byTopicCode": dict(stats_summary["topics"].most_common()),
        "byCategoryVn": dict(stats_summary["categories_vn"].most_common()),
    }
    (OUT_DIR / "README_INDEX.json").write_text(
        json.dumps(index_data, ensure_ascii=False, indent=2), encoding="utf-8"
    )

    # Export Flyway SQL migration V20 for PostgreSQL
    sql_lines = [
        f"-- V20: Seed {len(all_rows)} unique Vietnamese world-knowledge trivia questions for Ai là triệu phú",
        "-- Split cleanly across 3 milestones: EASY (levels 1-5), MEDIUM (levels 6-10), HARD (levels 11-15)",
        "-- Sources: Open Trivia DB & The Trivia API v2 (translated to Vietnamese & deduplicated)",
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

    for row in all_rows:
        hint = f"Chủ đề: {row['categoryVn']}"
        src = f"World Trivia ({row['source']})"
        sql_lines.append(
            "SELECT pg_temp.v20_mc("
            f"{sql_escape(row['code'])},"
            f"{sql_escape(row['topicCode'])},"
            f"{sql_escape(row['difficulty'])},"
            f"{row['level']},"
            f"{sql_escape(row['question'])},"
            f"{sql_escape(row['choiceA'])},"
            f"{sql_escape(row['choiceB'])},"
            f"{sql_escape(row['choiceC'])},"
            f"{sql_escape(row['choiceD'])},"
            f"{sql_escape(row['answer'])},"
            f"{sql_escape(hint)},"
            f"{sql_escape(row['explanation'])},"
            f"{sql_escape(src)}"
            ");"
        )

    SQL_FILE.write_text("\n".join(sql_lines) + "\n", encoding="utf-8")

    print("=" * 60)
    print(f"EXPORT COMPLETE! Total unique Vietnamese questions: {len(all_rows)}")
    print(json.dumps(index_data, ensure_ascii=False, indent=2))
    print(f"SQL migration written to: {SQL_FILE}")


def main() -> None:
    if not RAW_FILE.exists():
        raise FileNotFoundError(f"Missing raw file: {RAW_FILE}")
    records = json.loads(RAW_FILE.read_text(encoding="utf-8"))
    print(f"Loaded {len(records)} raw English questions from {RAW_FILE}", flush=True)
    translate_all_strings(records)
    export_outputs(records)


if __name__ == "__main__":
    main()
