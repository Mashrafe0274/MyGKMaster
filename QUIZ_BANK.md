# Quiz Bank
- File: `quiz-bank.json` (root = remote, `app/src/main/assets/quiz-bank.json` = bundled; keep both in sync on release).
- Format per question: catBn, catEn, qBn, qEn, bn[4] + en[4] with correct answer FIRST, optional exp.
- Categories (19): বাংলাদেশ, বিশ্ব, বিজ্ঞান, খেলা, ইতিহাস, সাহিত্য, সাধারণ, ইসলাম, সাম্প্রতিক বাংলাদেশ, সাম্প্রতিক বিশ্ব, প্রযুক্তি, কঠিন বিজ্ঞান, বিশ্ব ভূগোল, কঠিন সাহিত্য, কঠিন সাধারণ, বাংলা, English, গণিত, ICT. Current total 2,883 (v2.7).
- Target: minimum 2,000 correct per category, verified batches only; current GK added immediately to root file.
- Helper: `python3 scripts/quiz_bank.py counts|validate|add new.json`
