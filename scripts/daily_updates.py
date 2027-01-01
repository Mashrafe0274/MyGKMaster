#!/usr/bin/env python3
"""Daily Update (প্রতিদিনের আপডেট) helper.
Usage: python3 scripts/daily_updates.py counts|validate|sync
- daily-updates.json (repo root, remote) + app/src/main/assets/daily-updates.json (bundled)
- Every item also becomes an MCQ in quiz-bank.json (dedupe by qBn+qEn).
Daily workflow: every day 9:00 am add ALL verified job-exam-relevant
events/info from previous day 9:00 am to today 9:00 am — NOT one per day,
every exam-relevant event of that day, multiple per day. Date each item,
run sync, push both JSON files.
Serial system: oldest item = serial 1 at the bottom, newest on top; each
new day's batch is added on top continuing the serial (sync assigns the
next serials to items without one, in date order — never renumber old
items, never reuse a serial). Display order is DATE descending, then serial descending within the date (strict; serial alone must never reorder dates). Standing rule: every daily item automatically enters its own category MCQ pool (MCQ/Model Test/exam/search/statistics) via sync and in-app merge; never ask again.
Backfill 2010 -> 2026-12-30 9:00 am continues in verified batches."""
import json, pathlib, sys, collections, datetime
ROOT = pathlib.Path(__file__).resolve().parent.parent
DAILY = ROOT / "daily-updates.json"
ASSETS = ROOT / "app/src/main/assets/daily-updates.json"
BANK = ROOT / "quiz-bank.json"
BANK_ASSETS = ROOT / "app/src/main/assets/quiz-bank.json"
REQ = ["id","date","catBn","catEn","titleBn","titleEn","qBn","qEn","aBn","aEn",
       "detailBn","detailEn","bn","en"]  # source optional; banned sources never allowed
BANNED_SOURCES = ("the daily star", "প্রথম আলো", "prothom alo")

def load(p):
    return json.loads(p.read_text(encoding="utf-8"))

def items():
    return load(DAILY).get("items", [])

def validate():
    its, errs, seen = items(), [], set()
    seen_qbn, seen_qen = set(), set()
    for i, d in enumerate(its):
        for k in REQ:
            if k not in d or d[k] in ("", None):
                errs.append(f"{i} {d.get('id','?')}: missing {k}")
        if d.get("id") in seen:
            errs.append(f"dup id {d.get('id')}")
        seen.add(d.get("id"))
        if d.get("qBn", "").strip() in seen_qbn:
            errs.append(f"dup qBn {d.get('id')}")
        if d.get("qEn", "").strip().lower() in seen_qen:
            errs.append(f"dup qEn {d.get('id')}")
        seen_qbn.add(d.get("qBn", "").strip())
        seen_qen.add(d.get("qEn", "").strip().lower())
        if any(b in d.get("source", "").lower() for b in BANNED_SOURCES):
            errs.append(f"{d.get('id')}: banned source (The Daily Star / Prothom Alo)")
        if len(d.get("bn", [])) != 4 or len(d.get("en", [])) != 4:
            errs.append(f"{d.get('id')}: options must be 4+4")
        elif d["bn"][0] != d["aBn"] or d["en"][0] != d["aEn"]:
            errs.append(f"{d.get('id')}: correct answer must be first")
        if not ("2010-01-01" <= d.get("date","") <= "2099-12-31"):
            errs.append(f"{d.get('id')}: bad date {d.get('date')}")
    serials=[d["serial"] for d in its if isinstance(d.get("serial"),int)]
    if len(serials)!=len(set(serials)):
        errs.append("duplicate serial")
    if serials and sorted(serials)!=list(range(1,max(serials)+1)):
        errs.append(f"serial gap: have {len(serials)} of 1..{max(serials)}")
    by_serial = sorted((d for d in its if isinstance(d.get("serial"), int)),
                       key=lambda d: d["serial"])
    for a, b in zip(by_serial, by_serial[1:]):
        if b["date"] < a["date"]:
            errs.append(f"serial-date inversion: {a['serial']}={a['date']} -> {b['serial']}={b['date']}")
    print(f"items={len(its)} invalid={len(errs)}")
    for e in errs[:30]:
        print(" ", e)
    return 1 if errs else 0

def counts():
    its = items()
    by_year = collections.Counter(d["date"][:4] for d in its)
    by_cat = collections.Counter(d["catEn"] for d in its)
    print("total", len(its))
    print("range", min((d["date"] for d in its), default="-"),
          "->", max((d["date"] for d in its), default="-"))
    serials=[d["serial"] for d in its if isinstance(d.get("serial"),int)]
    print("serial", (min(serials),max(serials)) if serials else None,
          "with serial", len(serials), "of", len(its))
    print("by category", dict(by_cat))
    print("by year", dict(sorted(by_year.items())))

def sync():
    if validate():
        return 1
    data = load(DAILY)
    # assign continuing serials to new items (oldest existing = 1)
    nxt = max((d["serial"] for d in data["items"]
               if isinstance(d.get("serial"), int)), default=0)
    for d in sorted((d for d in data["items"]
                     if not isinstance(d.get("serial"), int)),
                    key=lambda d: d["date"]):
        nxt += 1
        # put serial right after id for readability
        items = list(d.items())
        d.clear(); d["id"] = items[0][1]; d["serial"] = nxt
        for k, v in items[1:]:
            d[k] = v
    # Monotonic version (Dhaka timestamp): the app compares it to
    # decide bundled-vs-cache, so it MUST rise on every sync —
    # a constant version let a stale cache/bundle win after updates.
    now = datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=6)))
    data["version"] = max(int(data.get("version", 0)) + 1,
                          int(now.strftime("%Y%m%d%H%M")))
    data["updated"] = now.strftime("%Y-%m-%d")
    data["items"] = sorted(data["items"],
                           key=lambda d: (d["date"], d["serial"], d["id"]),
                           reverse=True)
    text = json.dumps(data, ensure_ascii=False, indent=1)
    DAILY.write_text(text + "\n", encoding="utf-8")
    ASSETS.write_text(text + "\n", encoding="utf-8")
    bank = load(BANK)
    by_qbn = {q["qBn"].strip(): q for q in bank["questions"]}
    by_qen = {q["qEn"].strip().lower(): q for q in bank["questions"]}
    added = 0
    for d in data["items"]:
        q = {"catBn": d["catBn"], "catEn": d["catEn"],
             "qBn": d["qBn"], "qEn": d["qEn"],
             "bn": d["bn"], "en": d["en"],
             "exp": d["detailBn"] + (f"\nSource: {d['source']}" if d.get("source") else ""),
             "expEn": d["detailEn"]}
        existing = by_qbn.get(d["qBn"].strip()) or by_qen.get(d["qEn"].strip().lower())
        if existing is not None:
            existing.update(q)  # category/correction always follows daily item
            existing.pop("gold", None)
        else:
            bank["questions"].append(q); added += 1
        by_qbn[d["qBn"].strip()] = existing or q
        by_qen[d["qEn"].strip().lower()] = existing or q
    bank["version"] = max(int(bank.get("version", 0)) + 1,
                          int(now.strftime("%Y%m%d%H%M")))
    bank["updated"] = now.strftime("%Y-%m-%d")
    btext = json.dumps(bank, ensure_ascii=False, indent=1)
    BANK.write_text(btext + "\n", encoding="utf-8")
    BANK_ASSETS.write_text(btext + "\n", encoding="utf-8")
    print(f"daily items={len(data['items'])} mcq added={added} bank total={len(bank['questions'])}")
    return 0

if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "counts"
    sys.exit({"counts": lambda: counts() or 0, "validate": validate,
              "sync": sync}.get(cmd, lambda: 2)())
