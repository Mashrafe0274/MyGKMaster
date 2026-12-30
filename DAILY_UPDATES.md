# প্রতিদিনের আপডেট (Daily Update)
- Core: Bangladesh grade 10–20 job MCQ preparation.
- File: `daily-updates.json` (repo root = remote, fetched on open/resume/refresh/pull-refresh, cached offline; bundled copy `app/src/main/assets/daily-updates.json`).
- Daily workflow: every day 9:00 am add verified job-exam-relevant info from previous day 9:00 am to today 9:00 am; date each item correctly; notification shows +count; each item also becomes MCQ in `quiz-bank.json` (সাম্প্রতিক বাংলাদেশ/বিশ্ব).
- Backfill: 2010-01-01 → 2026-12-30 9:00 am, verified batches. First batch 2026-12-30: 183 items (Bangladesh 98, World 85), range 2010-01-12 → 2026-08-21. Backfill continues — never claim complete before verified.
- Helper: `python3 scripts/daily_updates.py counts|validate|sync` (sync sorts newest first, copies to assets, merges MCQs deduped).
- Item format: id, date, catBn/catEn, titleBn/titleEn, qBn/qEn, aBn/aEn, detailBn/detailEn, source, bn[4]/en[4] correct first.
