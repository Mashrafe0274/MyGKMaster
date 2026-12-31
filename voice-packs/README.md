# Voice packs — ready to upload (do not commit the zips)

Upload these 4 files as assets of GitHub release tag **`voice-packs-v1`**
on `Mashrafe0274/MyGKMaster` (the app downloads from
`https://github.com/Mashrafe0274/MyGKMaster/releases/download/voice-packs-v1/<file>`):

| File | Bytes | SHA-256 |
|---|---:|---|
| voice-bn-bd-google-medium.zip | 80,059,610 | bc720facaed1a4f0903b5605ed24245f9ac3f28af2945ab3eb00b4ce8f0d366e |
| voice-en-us-john-medium.zip | 67,468,663 | 495281c724a23535183a6a5d204887bab2082fed04835f9f3007a51a67465513 |
| voice-en-us-kristin-medium.zip | 67,483,677 | b0a785f76229472e3d14a841e2bd5e590cf9cf4bb66231bd501f02f0381ce764 |
| voice-packs-manifest.json | — | (also SHA256SUMS.txt) |

The SHA-256 values are hard-coded in `VoiceEngine.java`; if a pack is ever
rebuilt, update the manifest, this table and VoiceEngine together, and use a
new release tag (never replace assets under the same tag silently).

**Git:** `voice-packs/*.zip` and `voice-packs/.work/` must NOT be committed
(~215MB). Add to `.gitignore`:

```
voice-packs/*.zip
voice-packs/.work/
```

## Pack layout (flat zip root)

`model.onnx`, `tokens.txt`, `espeak-ng-data/…`, `MODEL_CARD`, `LICENSE.txt`,
`pack.json`. The app unpacks to `filesDir/voice-packs/<packId>/`
(`bn`, `en-male`, `en-female`) after SHA-256 verification.

## Rebuilding

`build-voice-packs.py` rebuilds the packs deterministically from upstream
files placed in `voice-packs/.work/`:

- `bn_BD-google-medium.onnx` + `.onnx.json` (as `bn.json`) + `MODEL_CARD`
  (as `bn_MODEL_CARD`) from
  https://huggingface.co/rhasspy/piper-voices/tree/main/bn/bn_BD/google/medium
  (onnx SHA-256 825dd8c2315957e0287a14b9744eca1852a688bc369ae33cf8d005b28d9e4ab1,
  the late-2026 hifi_tts_92 retrain — check MODEL_CARD says hifi_tts_92)
- extracted `vits-piper-en_US-john-medium/` and
  `vits-piper-en_US-kristin-medium/` from
  https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models

See `../VOICE_TTS_RESEARCH.md` for the full design, licences and limits.
