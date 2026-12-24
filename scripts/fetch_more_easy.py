"""Fetch ALL remaining genuine EASY questions from The Trivia API v2 and Open Trivia DB
and merge them into g:/LinkLamGameTrangWeb/data/raw_world_trivia_en.json (no duplicates).
"""

from __future__ import annotations

import html
import json
import re
import time
import urllib.parse
import urllib.request
from pathlib import Path

RAW_FILE = Path(r"g:\LinkLamGameTrangWeb\data\raw_world_trivia_en.json")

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


def main() -> None:
    records = json.loads(RAW_FILE.read_text(encoding="utf-8"))
    seen = {norm(r["question_en"]) for r in records}
    easy_before = sum(1 for r in records if r["difficulty"] == "EASY")
    print(f"Loaded {len(records)} records (EASY before: {easy_before})", flush=True)

    # 1. Targeted EASY-only rounds on The Trivia API v2
    cats = list(TRIVIAAPI_TO_VN_TOPIC.keys())
    print("=== Fetching more EASY from The Trivia API v2 ===", flush=True)
    for rnd in range(1, 22):
        rnd_added = 0
        for cat in cats:
            try:
                url = (
                    f"https://the-trivia-api.com/v2/questions"
                    f"?limit=50&categories={urllib.parse.quote(cat)}&difficulties=easy"
                )
                items = http_get_json(url, timeout=20)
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
                    records.append({
                        "source": "TheTriviaAPI",
                        "category_en": cat.replace("_", " ").title(),
                        "topic_code": TRIVIAAPI_TO_VN_TOPIC.get(cat, "DO_MEO_DAN_GIAN"),
                        "difficulty": "EASY",
                        "question_en": q_text,
                        "correct_en": correct,
                        "incorrect_en": incorrect,
                        "hint_en": "",
                        "explanation_en": "",
                    })
                    rnd_added += 1
                time.sleep(0.12)
            except Exception as exc:
                print(f"  [TriviaAPI easy r{rnd} {cat}] err: {exc}", flush=True)
                time.sleep(1.0)
        easy_now = sum(1 for r in records if r["difficulty"] == "EASY")
        print(f"  [TriviaAPI EASY round {rnd:02d}] +{rnd_added} | EASY total={easy_now}", flush=True)
        RAW_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")
        if rnd_added <= 5 and rnd >= 5:
            print("  Low yield on TriviaAPI EASY, moving to OpenTDB EASY.", flush=True)
            break

    # 2. Fetch ALL remaining EASY from OpenTDB using a fresh session token
    print("=== Fetching ALL EASY from Open Trivia DB ===", flush=True)
    token = http_get_json("https://opentdb.com/api_token.php?command=request").get("token", "")
    if token:
        for batch in range(1, 50):
            try:
                url = f"https://opentdb.com/api.php?amount=50&difficulty=easy&type=multiple&token={token}"
                data = http_get_json(url, timeout=20)
                code = data.get("response_code", -1)
                if code == 4:
                    print(f"  OpenTDB EASY exhausted at batch {batch}.", flush=True)
                    break
                if code == 5:
                    time.sleep(5.5)
                    continue
                added = 0
                for item in data.get("results", []):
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
                    records.append({
                        "source": "OpenTDB",
                        "category_en": cat,
                        "topic_code": OPENTDB_TO_VN_TOPIC.get(cat, "DO_MEO_DAN_GIAN"),
                        "difficulty": "EASY",
                        "question_en": q_text,
                        "correct_en": correct,
                        "incorrect_en": incorrect,
                        "hint_en": "",
                        "explanation_en": "",
                    })
                    added += 1
                easy_now = sum(1 for r in records if r["difficulty"] == "EASY")
                print(f"  [OpenTDB EASY #{batch:02d}] +{added} | EASY total={easy_now}", flush=True)
                if batch % 5 == 0:
                    RAW_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")
                time.sleep(5.1)
            except Exception as exc:
                print(f"  [OpenTDB EASY #{batch:02d}] err: {exc}", flush=True)
                time.sleep(6.0)

    RAW_FILE.write_text(json.dumps(records, ensure_ascii=False), encoding="utf-8")
    counts = {"EASY": 0, "MEDIUM": 0, "HARD": 0}
    for r in records:
        counts[r["difficulty"]] = counts.get(r["difficulty"], 0) + 1
    print(f"DONE! Total={len(records)} | {counts}", flush=True)


if __name__ == "__main__":
    main()
