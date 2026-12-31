#!/usr/bin/env bash
# Build My GK Master APK without Gradle.
# Needs: JDK 17 + Android SDK platform 34 + build-tools 34.0.0
# Locally they live in ../step-counter-app/tools. On GitHub Actions preinstalled.
set -euo pipefail
cd "$(dirname "$0")"
if [ -d tools/jdk17 ]; then export JAVA_HOME="$PWD/tools/jdk17"; fi
if [ -d tools/android-sdk ]; then export ANDROID_HOME="$PWD/tools/android-sdk"; fi
if [ ! -d "${JAVA_HOME:-/nonexistent}" ] && [ -d ../step-counter-app/tools/jdk17 ]; then
  export JAVA_HOME="$PWD/../step-counter-app/tools/jdk17"
fi
if [ ! -d "${ANDROID_HOME:-/nonexistent}" ] && [ -d ../step-counter-app/tools/android-sdk ]; then
  export ANDROID_HOME="$PWD/../step-counter-app/tools/android-sdk"
fi
: "${JAVA_HOME:?Set JAVA_HOME to a JDK 17}"
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/34.0.0"
PLATFORM="$ANDROID_HOME/platforms/android-34/android.jar"
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
echo "== aapt2 compile/link =="
find app/src/main/res -type f > "$OUT/res-files.txt"
"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLATFORM" \
  --manifest app/src/main/AndroidManifest.xml --java "$OUT/gen" -A app/src/main/assets \
  --min-sdk-version 26 --target-sdk-version 34 "$OUT/res.zip"
echo "== javac =="
find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
# Voice engine (sherpa-onnx): classes jar + Kotlin stdlib in app/libs are
# compile classpath and get dexed into the APK below. See VOICE_TTS_RESEARCH.md.
shopt -s nullglob; LIB_JARS=( app/libs/*.jar ); shopt -u nullglob
JAVAC_CP="$PLATFORM"
for j in "${LIB_JARS[@]}"; do JAVAC_CP="$JAVAC_CP:$j"; done
javac -encoding UTF-8 -source 11 -target 11 -classpath "$JAVAC_CP" -d "$OUT/classes" @"$OUT/sources.txt"
echo "== d8 =="
find "$OUT/classes" -name '*.class' -print0 > "$OUT/classes.list"
mapfile -d '' CLASS_FILES < "$OUT/classes.list"
[ "${#CLASS_FILES[@]}" -gt 0 ] || { echo "ERROR: no .class files"; exit 1; }
"$BT/d8" --lib "$PLATFORM" --min-api 26 --output "$OUT/dex" "${CLASS_FILES[@]}" "${LIB_JARS[@]}"
echo "== package =="
shopt -s nullglob; DEX_FILES=( "$OUT"/dex/classes*.dex ); shopt -u nullglob
[ "${#DEX_FILES[@]}" -gt 0 ] || { echo "ERROR: d8 produced no dex"; exit 1; }
echo "dex files: ${DEX_FILES[*]##*/}"
cp "$OUT/unsigned.apk" "$OUT/app.apk"
( cd "$OUT/dex" && zip -q ../app.apk classes*.dex )
# Voice engine native libs under lib/<abi>/. Default: stored uncompressed so
# Android can load them straight from the APK (zipalign -p page-aligns them
# below); APK grows ~40.6MB. If AndroidManifest gets
# android:extractNativeLibs="true", build with COMPRESS_NATIVE_LIBS=1 to
# deflate them instead (APK grows only ~17.1MB; extracted at install).
if [ -d app/src/main/jniLibs ]; then
  rm -rf "$OUT/lib"; mkdir -p "$OUT/lib"
  for abi_dir in app/src/main/jniLibs/*/; do
    abi="$(basename "$abi_dir")"
    mkdir -p "$OUT/lib/$abi"
    cp "$abi_dir"/*.so "$OUT/lib/$abi/"
  done
  if [ "${COMPRESS_NATIVE_LIBS:-0}" = "1" ]; then
    ( cd "$OUT" && zip -q -6 -r app.apk lib )
  else
    ( cd "$OUT" && zip -q -0 -r app.apk lib )
  fi
  echo "native libs: $(find "$OUT/lib" -name '*.so' | sort | tr '\n' ' ')"
fi
APK_ENTRIES="$(jar tf "$OUT/app.apk")"
for d in "${DEX_FILES[@]}"; do
  grep -qx "${d##*/}" <<<"$APK_ENTRIES" || { echo "ERROR: ${d##*/} missing from APK"; exit 1; }
done
if [ -d app/src/main/jniLibs ]; then
  for so in app/src/main/jniLibs/*/*.so; do
    entry="lib/${so#app/src/main/jniLibs/}"
    grep -qx "$entry" <<<"$APK_ENTRIES" || { echo "ERROR: $entry missing from APK"; exit 1; }
  done
fi
echo "== sign (existing keystore only — signature continuity) =="
# debug.keystore is LOCAL ONLY (gitignored, never committed).
# Same key = installed copies can update. Never silently swap keys.
KS=debug.keystore
if [ ! -f "$KS" ]; then
  if [ "${ALLOW_NEW_KEYSTORE:-0}" != "1" ]; then
    echo "ERROR: $KS missing. Refusing to generate a new signing key." >&2
    echo "  Restore the original keystore, or ALLOW_NEW_KEYSTORE=1 for a deliberate reset." >&2
    exit 1
  fi
  keytool -genkeypair -keystore "$KS" -alias androiddebugkey \
    -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=My GK Master,C=BD"
fi
# -p page-aligns stored .so files (voice engine native libs)
"$BT/zipalign" -f -p 4 "$OUT/app.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out MyGKMaster.apk "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose MyGKMaster.apk | head -5
EXPECTED_CERT_SHA256="1c424f320efb38fa0413b9fb3216f7b8ff362b31535e1cfc8e0bd77292adee34"
ACTUAL_CERT_SHA256="$("$BT/apksigner" verify --print-certs MyGKMaster.apk | sed -n 's/^Signer #1 certificate SHA-256 digest: //p' | head -1)"
echo "signer SHA-256: $ACTUAL_CERT_SHA256"
if [ -n "$EXPECTED_CERT_SHA256" ] && [ "${ALLOW_NEW_KEYSTORE:-0}" != "1" ] && [ "$ACTUAL_CERT_SHA256" != "$EXPECTED_CERT_SHA256" ]; then
  echo "ERROR: signer certificate changed! expected $EXPECTED_CERT_SHA256 actual $ACTUAL_CERT_SHA256" >&2
  exit 1
fi
ls -lh MyGKMaster.apk
echo "APK: $PWD/MyGKMaster.apk"
