#!/usr/bin/env python3
"""Build My GK Master voice packs (download-on-first-use) from upstream files
already downloaded into voice-packs/.work/ . See VOICE_TTS_RESEARCH.md.

Upstream inputs expected in .work/:
  bn_BD-google-medium.onnx   rhasspy/piper-voices (HF) bn/bn_BD/google/medium
  bn.json                    its .onnx.json
  bn_MODEL_CARD              its MODEL_CARD
  vits-piper-en_US-john-medium/     extracted k2-fsa sherpa-onnx tts-models tar
  vits-piper-en_US-kristin-medium/  extracted k2-fsa sherpa-onnx tts-models tar

Output: deterministic .zip packs + voice-packs-manifest.json + SHA256SUMS.txt
in voice-packs/. Pack layout (flat root):
  model.onnx  tokens.txt  espeak-ng-data/...  MODEL_CARD  LICENSE.txt  pack.json
"""
import hashlib, json, os, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
WORK = os.path.join(HERE, ".work")
ZIP_DATE = (2026, 12, 31, 0, 0, 0)


def sha256_bytes(b):
    return hashlib.sha256(b).hexdigest()


def sha256_file(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def _varint(n):
    out = b""
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out += bytes([b | 0x80])
        else:
            out += bytes([b])
            return out


def _field_bytes(num, payload):
    return _varint((num << 3) | 2) + _varint(len(payload)) + payload


def add_onnx_metadata(model_bytes, props):
    """Append metadata_props (ModelProto field 14) entries.

    sherpa-onnx requires sample_rate/n_speakers/language/comment/voice
    metadata; the raw Piper Bangla .onnx has none. Appending repeated
    field-14 entries is valid protobuf and leaves weights untouched.
    """
    out = model_bytes
    for k, v in props:
        entry = _field_bytes(1, k.encode()) + _field_bytes(2, v.encode())
        out += _field_bytes(14, entry)
    return out


def bn_tokens():
    cfg = json.load(open(os.path.join(WORK, "bn.json"), encoding="utf-8"))
    lines, skipped = [], []
    for ph, ids in cfg["phoneme_id_map"].items():
        if len(ph) != 1:
            # sherpa-onnx piper frontend exits on multi-codepoint tokens;
            # diphthong clusters (aɪ aʊ ɔɪ eɪ oʊ, ids 161-165) are spoken
            # as two phonemes instead. Rare in training data.
            skipped.append(ph)
            continue
        lines.append(f"{ph} {ids[0]}")
    return ("\n".join(lines) + "\n").encode("utf-8"), skipped


BN_LICENSE = """Bangla voice pack licence
=========================
Voice: bn_BD-google-medium (Piper, rhasspy/piper-voices), 16 speakers.
Training data: Google Bengali speech data, OpenSLR 37
(http://www.openslr.org/37/), licensed CC BY-SA 4.0
(https://creativecommons.org/licenses/by-sa/4.0/); CMU Indic data
(http://festvox.org/cmu_indic/index.html) under the CMU licence reproduced
in MODEL_CARD in this pack (keep that copyright notice).
Base model: hifi_tts_92 (Hi-Fi TTS reader 92), CC BY 4.0.
Modification by My GK Master: sherpa-onnx metadata entries appended to
model.onnx and tokens.txt generated from the upstream .onnx.json
(multi-codepoint diphthong tokens omitted); weights unchanged.
This pack is distributed under CC BY-SA 4.0 to the extent the model is an
adaptation of the CC BY-SA 4.0 data. Full CC BY-SA 4.0 legal code ships in
the app under assets/licenses/cc-by-sa-4.0.txt.
Synthetic voice: audio is computer-generated, not a human recording.
"""

EN_LICENSE = """English voice pack licence
==========================
Voice: {name} (Piper, rhasspy/piper-voices via k2-fsa/sherpa-onnx
tts-models). Training data: LibriVox (https://librivox.org), public domain.
See MODEL_CARD in this pack.
Synthetic voice: audio is computer-generated, not a human recording.
"""

PACKS = [
    {
        "id": "bn",
        "file": "voice-bn-bd-google-medium.zip",
        "voice": "bn_BD-google-medium",
        "language": "bn_BD",
        "speakers": {"male": 0, "female": 12},
        "num_speakers": 16,
        "sample_rate": 22050,
        "noise_scale": 0.5,
        "noise_scale_w": 0.333,
        "licence": "CC BY-SA 4.0 (OpenSLR 37) + CMU Indic notice; base hifi_tts_92 CC BY 4.0",
    },
    {
        "id": "en-male",
        "file": "voice-en-us-john-medium.zip",
        "voice": "en_US-john-medium",
        "language": "en_US",
        "speakers": {"male": 0},
        "num_speakers": 1,
        "sample_rate": 22050,
        "noise_scale": 0.667,
        "noise_scale_w": 0.8,
        "licence": "Public domain (LibriVox)",
    },
    {
        "id": "en-female",
        "file": "voice-en-us-kristin-medium.zip",
        "voice": "en_US-kristin-medium",
        "language": "en_US",
        "speakers": {"female": 0},
        "num_speakers": 1,
        "sample_rate": 22050,
        "noise_scale": 0.667,
        "noise_scale_w": 0.8,
        "licence": "Public domain (LibriVox)",
    },
]


def espeak_entries(src_dir):
    base = os.path.join(src_dir, "espeak-ng-data")
    for root, dirs, files in os.walk(base):
        dirs.sort()
        for fn in sorted(files):
            full = os.path.join(root, fn)
            arc = "espeak-ng-data/" + os.path.relpath(full, base)
            yield arc, full


def build(pack):
    entries = []  # (arcname, bytes) or (arcname, path) with is_path flag
    john_dir = os.path.join(WORK, "vits-piper-en_US-john-medium")
    if pack["id"] == "bn":
        raw = open(os.path.join(WORK, "bn_BD-google-medium.onnx"), "rb").read()
        model = add_onnx_metadata(raw, [
            ("model_type", "vits"), ("comment", "piper"),
            ("language", "Bengali"), ("voice", "bn"),
            ("has_espeak", "1"), ("n_speakers", "16"),
            ("sample_rate", "22050"),
        ])
        entries.append(("model.onnx", model, False))
        tokens, skipped = bn_tokens()
        print("bn tokens skipped (clusters):", skipped)
        entries.append(("tokens.txt", tokens, False))
        entries.append(("MODEL_CARD", os.path.join(WORK, "bn_MODEL_CARD"), True))
        entries.append(("LICENSE.txt", BN_LICENSE.encode(), False))
        espeak_src = john_dir
    else:
        name = "john" if pack["id"] == "en-male" else "kristin"
        d = os.path.join(WORK, f"vits-piper-en_US-{name}-medium")
        entries.append(("model.onnx", os.path.join(d, f"en_US-{name}-medium.onnx"), True))
        entries.append(("tokens.txt", os.path.join(d, "tokens.txt"), True))
        entries.append(("MODEL_CARD", os.path.join(d, "MODEL_CARD"), True))
        entries.append(("LICENSE.txt",
                        EN_LICENSE.format(name=pack["voice"]).encode(), False))
        espeak_src = d
    pack_json = {k: pack[k] for k in
                 ("id", "voice", "language", "speakers", "num_speakers",
                  "sample_rate", "noise_scale", "noise_scale_w", "licence")}
    pack_json["engine"] = "sherpa-onnx v1.13.8 (Piper VITS, eSpeak NG frontend)"
    entries.append(("pack.json",
                    (json.dumps(pack_json, indent=2, ensure_ascii=False) + "\n").encode(),
                    False))
    for arc, full in espeak_entries(espeak_src):
        entries.append((arc, full, True))
    entries.sort(key=lambda e: e[0])

    out_path = os.path.join(HERE, pack["file"])
    with zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as z:
        for arc, data, is_path in entries:
            info = zipfile.ZipInfo(arc, ZIP_DATE)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, open(data, "rb").read() if is_path else data)
    return out_path


def main():
    manifest = {"release_tag": "voice-packs-v1", "packs": []}
    sums = []
    for pack in PACKS:
        path = build(pack)
        size = os.path.getsize(path)
        digest = sha256_file(path)
        print(pack["file"], size, digest)
        manifest["packs"].append({
            "id": pack["id"], "file": pack["file"], "voice": pack["voice"],
            "size_bytes": size, "sha256": digest,
            "speakers": pack["speakers"], "licence": pack["licence"],
            "url": "https://github.com/Mashrafe0274/MyGKMaster/releases/"
                   f"download/voice-packs-v1/{pack['file']}",
        })
        sums.append(f"{digest}  {pack['file']}")
    with open(os.path.join(HERE, "voice-packs-manifest.json"), "w") as f:
        json.dump(manifest, f, indent=2, ensure_ascii=False)
        f.write("\n")
    with open(os.path.join(HERE, "SHA256SUMS.txt"), "w") as f:
        f.write("\n".join(sums) + "\n")


if __name__ == "__main__":
    main()
