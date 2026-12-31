My GK Master voice credits and licences
=======================================

The app's voices are synthetic (computer-generated with neural text-to-speech
models), not recordings of a human reading your text. No phone/system TTS is
used. Voice packs are downloaded on first use; each pack also contains its
own MODEL_CARD and LICENSE.txt.

Speech engine
-------------
* sherpa-onnx v1.13.8 (k2-fsa) — Apache License 2.0.
  Full text: sherpa-onnx-apache-2.0.txt
  Source: https://github.com/k2-fsa/sherpa-onnx (tag v1.13.8)
* ONNX Runtime (statically linked inside libsherpa-onnx-jni.so) — MIT License.
  Full text: onnxruntime-mit.txt
  Source: https://github.com/microsoft/onnxruntime
* Kotlin standard library 1.9.24 (JetBrains) — Apache License 2.0.
  Full text: kotlin-stdlib-apache-2.0.txt
  Source: https://github.com/JetBrains/kotlin

Phonemizer: eSpeak NG (GPL-3.0-or-later) — source offer
-------------------------------------------------------
sherpa-onnx embeds eSpeak NG for text-to-phoneme conversion.
eSpeak NG is licensed under the GNU General Public License version 3 or
later. Full text: espeak-ng-gpl-3.0.txt

Written offer for corresponding source code: the complete corresponding
source code of eSpeak NG as embedded in sherpa-onnx v1.13.8 is available
from https://github.com/k2-fsa/sherpa-onnx (tag v1.13.8, which vendors
eSpeak NG) and upstream at https://github.com/espeak-ng/espeak-ng .
This app's own source code is public at
https://github.com/Mashrafe0274/MyGKMaster . If you cannot obtain the
eSpeak NG source from those locations, contact the developer through that
repository and the corresponding source will be provided.

Voices (Piper)
--------------
* Bangla male/female: bn_BD-google-medium, 16 speakers (this app uses
  speaker 0 for male and speaker 12 for female), from rhasspy/piper-voices.
  Training data: Google Bengali speech data, OpenSLR 37
  (http://www.openslr.org/37/), CC BY-SA 4.0
  (full legal code: cc-by-sa-4.0.txt); CMU Indic data
  (http://festvox.org/cmu_indic/index.html) under the CMU licence reproduced
  in piper-bn_BD-google-medium-MODEL_CARD.txt — that copyright notice is
  retained. Base model hifi_tts_92 (Hi-Fi TTS reader 92), CC BY 4.0.
  Modification: sherpa-onnx metadata appended to the model file and
  tokens.txt generated from the upstream config; model weights unchanged.
  The Bangla pack is shared under CC BY-SA 4.0 to the extent it is an
  adaptation of the CC BY-SA 4.0 data.
* English male: en_US-john-medium (Piper). Training data: LibriVox
  (https://librivox.org), public domain.
  See piper-en_US-john-medium-MODEL_CARD.txt.
* English female: en_US-kristin-medium (Piper). Training data: LibriVox
  (https://librivox.org), public domain.
  See piper-en_US-kristin-medium-MODEL_CARD.txt.

eSpeak NG data files (espeak-ng-data) inside each voice pack are part of
eSpeak NG and covered by the GPL-3.0-or-later terms above.
