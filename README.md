# My GK Master
Quiz app — 15 categories, all questions free for everyone. No Gold/Premium; Member Card in Profile. Top bar: Search (questions/categories/history, tap a question to practice), Notifications (new questions, updates, daily/streak reminders, achievements; unread badge), Profile icon (also in bottom nav).
Question bank: `quiz-bank.json` (repo root) is fetched by installed apps on open/resume/quiz entry/every 5 minutes, cached offline, deduped with the bundled copy in assets. Add current GK there immediately; expand in verified batches toward minimum 2,000 correct questions per category. Correct answer is always first in `bn`/`en` option arrays.
Build: `./build.sh` (JDK 17 + Android SDK 34; keystore local only, gitignored — never lose it).
Releases: GitHub shows only version name + encoded `<!--MSC1:...-->` changelog; numbered Bangla changelog only in in-app update popup. Never delete versions.
