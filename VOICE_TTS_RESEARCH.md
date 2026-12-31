# Bundled voice research + implementation (2026-12-31)

Route: sherpa-onnx + Piper voices, download-on-first-use per voice pack from
GitHub Release `voice-packs-v1`, SHA-256 verified, credits/licences in pack
+ app (`app/src/main/assets/licenses/`). No phone/system TTS.
Engine: `app/src/main/java/com/mashrafe/mygkmaster/VoiceEngine.java`
(synthesis on a background thread, AudioTrack PCM16 playback, speed
0.75x–1.5x, chunk pauses between question/options/answer).
Packs: `voice-packs/` (see its README for upload + rebuild steps).

**Honest limit: these are neural synthetic voices, not human recordings.
Quality/gender/pace must be auditioned on the phone before release.**

## Versions pinned (why not latest sherpa-onnx)

- **sherpa-onnx v1.13.8** (2026-09-10), static-link-onnxruntime Android AAR
  `sherpa-onnx-static-link-onnxruntime-1.13.8.aar`
  SHA-256 `b22c3fc1b6a45666d28892bb2f7694beeb77a8362d7ebd77c1a5431ec9435471`.
  - Native libs shipped: `app/src/main/jniLibs/arm64-v8a/libsherpa-onnx-jni.so`
    24,169,352 B (SHA-256 b4a53d91…c3c4dd8) and
    `armeabi-v7a/libsherpa-onnx-jni.so` 16,437,284 B (2c0350f9…6be28).
    x86/x86_64 deliberately omitted (emulator-only, +~32MB); voice will not
    load on x86 emulators/Chromebooks.
  - Java/Kotlin classes: `app/libs/sherpa-onnx-classes.jar` (238,706 B,
    SHA-256 8af5aa64…ea95, the AAR's classes.jar) +
    `app/libs/kotlin-stdlib-1.9.24.jar` (1,718,956 B, SHA-256
    858b9026…36468; Maven SHA-1 verified). Kotlin 2.4.x stdlib produced
    metadata warnings with build-tools 34 d8; 1.9.24 dexes cleanly
    (VoiceEngine+sherpa+kotlin dex = 2.5MB, 0 warnings).
  - `build.sh` dexes `app/libs/*.jar`, packages `jniLibs` as `lib/<abi>/*.so`
    stored + `zipalign -p`. APK grows ~43MB stored; with
    `android:extractNativeLibs="true"` in the manifest and
    `COMPRESS_NATIVE_LIBS=1` it grows only ~19.6MB (deflated .so 17.1MB).
- **Not v2.0.4** (2026-12-09): v2 removed the built-in eSpeak frontend
  (`dataDir` deprecated/ignored); Piper voices then need a separate
  piper-phonemize library or lexicon files, and there is no Bangla lexicon.
  v1.13.8 is the last line with the proven in-engine eSpeak path. Revisit
  when piper-phonemize Android integration is proven for Bangla.

## Voices

- **Bangla `bn_BD-google-medium`** — one pack, both genders by speaker id.
  Source: rhasspy/piper-voices (Hugging Face)
  `bn/bn_BD/google/medium/`, late-2026 retrain (MODEL_CARD: finetuned from
  hifi_tts_92, noise_scale 0.5 / noise_w 0.333 — engine uses those).
  Upstream onnx 76,782,515 B, SHA-256
  `825dd8c2315957e0287a14b9744eca1852a688bc369ae33cf8d005b28d9e4ab1`
  (matches HF LFS oid; md5 matches voices.json). 16 speakers, 22,050 Hz.
  - Speaker gender is not labelled upstream. Identified by median F0 of the
    16 official sample mp3s + generated audio: sid 12 ≈271Hz and sid 15
    ("rm") ≈250Hz are female-pitched; the rest 142–182Hz male-pitched.
    **Pinned: male sid 0 (generated ≈136Hz), female sid 12 (≈259Hz).**
    One-line change in `VoiceEngine.Voice` if audition prefers others
    (e.g. deeper male sid 9 ≈142Hz sample, female sid 15).
  - sherpa conversion done in `voice-packs/build-voice-packs.py`:
    metadata_props appended to model.onnx (weights untouched; sherpa exits
    without sample_rate/n_speakers/language/comment/voice), tokens.txt
    generated from phoneme_id_map (method verified byte-exact against
    sherpa's own john tokens.txt). The 5 multi-codepoint diphthong tokens
    (aɪ aʊ ɔɪ eɪ oʊ, ids 161–165) are omitted because sherpa's piper
    frontend exits on multi-codepoint tokens; they are spoken as two
    phonemes (rare in training counts).
- **English male `en_US-john-medium`**, **female `en_US-kristin-medium`** —
  from k2-fsa sherpa-onnx `tts-models` release tars (already sherpa-ready:
  model+tokens+espeak-ng-data), public domain (LibriVox). Tar SHA-256:
  john `d90362cf…a5a36`, kristin `c2206f57…e6c7`. Engine noise scales are
  the Piper defaults 0.667/0.8 from their configs.
- Each pack also carries the full `espeak-ng-data` (355 files, ~18MB raw,
  ~3.5MB deflated) so packs are standalone; trimming to bn/en dicts is a
  possible later optimisation, untested.

## Packs (upload to release tag `voice-packs-v1`)

| File | Bytes | SHA-256 |
|---|---:|---|
| voice-bn-bd-google-medium.zip | 80,059,610 | bc720facaed1a4f0903b5605ed24245f9ac3f28af2945ab3eb00b4ce8f0d366e |
| voice-en-us-john-medium.zip | 67,468,663 | 495281c724a23535183a6a5d204887bab2082fed04835f9f3007a51a67465513 |
| voice-en-us-kristin-medium.zip | 67,483,677 | b0a785f76229472e3d14a841e2bd5e590cf9cf4bb66231bd501f02f0381ce764 |

Plus `voice-packs-manifest.json` + `SHA256SUMS.txt`. Deterministic zips
(fixed timestamps, sorted entries) via `voice-packs/build-voice-packs.py`.
Download URL pattern:
`https://github.com/Mashrafe0274/MyGKMaster/releases/download/voice-packs-v1/<file>`

## Verified on desktop (same sherpa-onnx v1.13.8 core, linux-x64 binary)

All three packs synthesized real sentences: Bangla male/female question+
options+answer, English john/kristin; durations/RMS sane, peak-normalisation
in engine compensates level differences (john is quiet). Speed 0.75 vs 1.5
changes duration in the right direction (English clearly; Bangla less than
the nominal ratio — SDP duration variance). Bangla digits (১৯৭১) synthesize
without error; pronunciation correctness needs human audition.
VoiceEngine.java compiles against android.jar + sherpa jar + kotlin stdlib,
and dexes with 0 warnings. **Not yet run on a phone** — Android JNI load,
AudioTrack behaviour, download/unzip on device, and voice quality are
unverified until the parent integrates and Mashrafe ভাই auditions.

## Licences (full texts in `app/src/main/assets/licenses/`)

- sherpa-onnx Apache-2.0; ONNX Runtime MIT; Kotlin stdlib Apache-2.0.
- **eSpeak NG GPL-3.0-or-later** (embedded phonemizer + espeak-ng-data in
  packs): licence text + written source offer in
  `assets/licenses/README-voice-credits.txt` (source: sherpa-onnx v1.13.8
  tag / espeak-ng upstream; app source is public on GitHub).
- Bangla voice: CC BY-SA 4.0 dataset (OpenSLR 37) + CMU Indic notice
  (retained in MODEL_CARD) + hifi_tts_92 base CC BY 4.0. Pack shared under
  CC BY-SA 4.0 as an adaptation; modification (metadata/tokens) documented
  in the pack LICENSE.txt.
- English voices: public domain (LibriVox).

## Rejected (from earlier research)

MMS CC BY-NC single voice; XTTS non-commercial/no Bangla; AI4Bharat
1.41GB/no weights licence; Kokoro no Bangla; raw eSpeak robotic.
