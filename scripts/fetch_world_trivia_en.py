"""Fetch 10,000+ unique world-knowledge multiple-choice trivia questions
from Open Trivia DB and The Trivia API v2, bucketed into 3 milestones:
  - EASY   (Chặng 1: câu 1-5)
  - MEDIUM (Chặng 2: câu 6-10)
  - HARD   (Chặng 3: câu 11-15)

Outputs: g:/LinkLamGameTrangWeb/data/raw_world_trivia_en.json
"""

from __future__ import annotations

import html
import json
import random
import re
import time
import urllib.parse
import urllib.request
from pathlib import Path

OUT_DIR = Path(r"g:\LinkLamGameTrangWeb\data")
OUT_FILE = OUT_DIR / "raw_world_trivia_en.json"

OPENTDB_TO_VN_TOPIC = {
    "General Knowledge": "DO_MEO_DAN_GIAN",
    "Entertainment: Books": "TIENG_VIET_VAN_HOC",
    "Entertainment: Film": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Music": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Musicals & Theatres": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Television": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Video Games": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Board Games": "GIAI_TRI_PHIM_NHAC",
    "Science & Nature": "KHOA_HOC_CONG_NGHE",
    "Science: Computers": "KHOA_HOC_CONG_NGHE",
    "Science: Mathematics": "KHOA_HOC_CONG_NGHE",
    "Science: Gadgets": "KHOA_HOC_CONG_NGHE",
    "Mythology": "LE_TET_PHONG_TUC",
    "Sports": "THE_THAO_VN",
    "Geography": "DIA_LY_3_MIEN",
    "History": "LICH_SU_VN",
    "Politics": "LICH_SU_VN",
    "Art": "GIAI_TRI_PHIM_NHAC",
    "Celebrities": "GIAI_TRI_PHIM_NHAC",
    "Animals": "KHOA_HOC_CONG_NGHE",
    "Vehicles": "KHOA_HOC_CONG_NGHE",
    "Entertainment: Comics": "TIENG_VIET_VAN_HOC",
    "Entertainment: Japanese Anime & Manga": "GIAI_TRI_PHIM_NHAC",
    "Entertainment: Cartoon & Animations": "GIAI_TRI_PHIM_NHAC",
}

TRIVIAAPI_TO_VN_TOPIC = {
    "music": "GIAI_TRI_PHIM_NHAC",
    "sport_and_leisure": "THE_THAO_VN",
    "film_and_tv": "GIAI_TRI_PHIM_NHAC",
    "arts_and_literature": "TIENG_VIET_VAN_HOC",
    "history": "LICH_SU_VN",
    "society_and_culture": "LE_TET_PHONG_TUC",
    "science": "KHOA_HOC_CONG_NGHE",
    "geography": "DIA_LY_3_MIEN",
    "food_and_drink": "AM_THUC_DOI_SONG",
    "general_knowledge": "DO_MEO_DAN_GIAN",
}


def norm(text: str) -> str:
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9 ]+", " ", text.lower())).strip()


def http_get_json(url: str, timeout: int = 20) -> dict | list:
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (MillionaireQuizBuilder/1.0)"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def fetch_opentdb(seen: set[str], records: list[dict]) -> None:
    print("=== Fetching Open Trivia DB ===")
    token_data = http_get_json("https://opentdb.com/api_token.php?command=request")
    token = token_data.get("token", "")
    if not token:
        print("Failed to get OpenTDB token")
        return

    empty_streak = 0
    for batch in range(1, 120):
        try:
            url = f"https://opentdb.com/api.php?amount=50&type=multiple&token={token}"
            data = http_get_json(url, timeout=20)
            code = data.get("response_code", -1)
            if code == 4:
                print(f"OpenTDB token exhausted at batch {batch}.")
                break
            if code == 5:
                # Rate limited
                time.sleep(5.5)
                continue
            items = data.get("results", [])
            if not items:
                empty_streak += 1
                if empty_streak >= 3:
                    break
                time.sleep(5.2)
                continue
            empty_streak = 0
            added = 0
            for item in items:
                q_text = html.unescape(item["question"]).strip()
                correct = html.unescape(item["correct_answer"]).strip()
                incorrect = [html.unescape(x).strip() for x in item["incorrect_answers"]]
                if len(incorrect) != 3:
                    continue
                if len({correct.lower(), *[x.lower() for x in incorrect]}) != 4:
                    continue
                key = norm(q_text)
                if not key or key in seen:
                    continue
                seen.add(key)
                cat = html.unescape(item.get("category", "General Knowledge")).strip()
                diff = item.get("difficulty", "medium").upper()
                if diff not in ("EASY", "MEDIUM", "HARD"):
                    diff = "MEDIUM"
                records.append({
                    "source": "OpenTDB",
                    "category_en": cat,
                    "topic_code": OPENTDB_TO_VN_TOPIC.get(cat, "DO_MEO_DAN_GIAN"),
                    "difficulty": diff,
                    "question_en": q_text,
                    "correct_en": correct,
                    "incorrect_en": incorrect,
                    "hint_en": "",
                    "explanation_en": "",
                })
                added += 1
            print(f"  [OpenTDB #{batch:02d}] +{added} (total unique: {len(records)})", flush=True)
            if batch % 5 == 0:
                OUT_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")
            if len(records) >= 10800:
                print(f"Reached target total {len(records)}!")
                break
            time.sleep(5.1)  # OpenTDB allows 1 request / 5s per IP
        except Exception as exc:
            print(f"  [OpenTDB #{batch:02d}] error: {exc}", flush=True)
            time.sleep(6.0)


def fetch_trivia_api(seen: set[str], records: list[dict], target_total: int = 10800) -> None:
    print("=== Fetching The Trivia API v2 ===")
    categories = list(TRIVIAAPI_TO_VN_TOPIC.keys())
    difficulties = ["easy", "medium", "hard"]

    for round_idx in range(1, 35):
        round_added = 0
        for cat in categories:
            for diff in difficulties:
                if len(records) >= target_total:
                    print(f"Reached target total {target_total}!")
                    return
                try:
                    url = (
                        f"https://the-trivia-api.com/v2/questions"
                        f"?limit=50&categories={urllib.parse.quote(cat)}&difficulties={diff}"
                    )
                    items = http_get_json(url, timeout=20)
                    added = 0
                    for item in items:
                        q_obj = item.get("question", {})
                        q_text = (q_obj.get("text") if isinstance(q_obj, dict) else str(q_obj)).strip()
                        correct = str(item.get("correctAnswer", "")).strip()
                        incorrect = [str(x).strip() for x in item.get("incorrectAnswers", [])]
                        if not q_text or not correct or len(incorrect) != 3:
                            continue
                        if len({correct.lower(), *[x.lower() for x in incorrect]}) != 4:
                            continue
                        key = norm(q_text)
                        if not key or key in seen:
                            continue
                        seen.add(key)
                        hint_val = str(item.get("hint") or "").strip()
                        exp_val = str(item.get("explanation") or "").strip()
                        records.append({
                            "source": "TheTriviaAPI",
                            "category_en": cat.replace("_", " ").title(),
                            "topic_code": TRIVIAAPI_TO_VN_TOPIC.get(cat, "DO_MEO_DAN_GIAN"),
                            "difficulty": diff.upper(),
                            "question_en": q_text,
                            "correct_en": correct,
                            "incorrect_en": incorrect,
                            "hint_en": hint_val,
                            "explanation_en": exp_val,
                        })
                        added += 1
                    round_added += added
                    time.sleep(0.15)
                except Exception as exc:
                    print(f"  [TriviaAPI r{round_idx} {cat}/{diff}] error: {exc}", flush=True)
                    time.sleep(1.5)
        counts = {"EASY": 0, "MEDIUM": 0, "HARD": 0}
        for r in records:
            counts[r["difficulty"]] = counts.get(r["difficulty"], 0) + 1
        print(
            f"  [TriviaAPI round {round_idx:02d}] +{round_added} | total={len(records)} | {counts}",
            flush=True,
        )
        # Save checkpoint every round
        OUT_DIR.mkdir(parents=True, exist_ok=True)
        OUT_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")
        if round_added < 5 and round_idx >= 5:
            print("Low new yield; stopping TriviaAPI rounds.")
            break


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    records: list[dict] = []
    seen: set[str] = set()
    if OUT_FILE.exists():
        records = json.loads(OUT_FILE.read_text(encoding="utf-8"))
        seen = {norm(r["question_en"]) for r in records}
        print(f"Loaded checkpoint with {len(records)} records.")

    # Fast high-yield source first (skip if checkpoint already has >= 6000 from TriviaAPI)
    if len(records) < 6000:
        fetch_trivia_api(seen, records, target_total=10800)

    # Top up with OpenTDB (session token = guaranteed zero duplicates!)
    if len(records) < 10800:
        fetch_opentdb(seen, records)

    # Shuffle within each tier for balanced saving
    random.seed(42)
    random.shuffle(records)
    OUT_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")

    counts = {"EASY": 0, "MEDIUM": 0, "HARD": 0}
    for r in records:
        counts[r["difficulty"]] = counts.get(r["difficulty"], 0) + 1
    print(f"DONE! Saved {len(records)} unique English questions to {OUT_FILE}")
    print(f"Breakdown by milestone: {counts}")


if __name__ == "__main__":
    main()
