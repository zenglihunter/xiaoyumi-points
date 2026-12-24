#!/usr/bin/env bash
set -euo pipefail

# Build script for 小玉米积分 (com.xiaoyumi.points) standalone offline APK
# Requirements: JDK 11+ (javac, keytool), Android SDK build-tools 35.0.0 & platforms/android-35, python3

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
APP_DIR="$ROOT_DIR/android/app"
OUT="$ROOT_DIR/android/build_out"

SDK="${ANDROID_HOME:-/opt/android-sdk}"
BUILD_TOOLS="${ANDROID_BUILD_TOOLS:-$SDK/build-tools/35.0.0}"
PLATFORM="${ANDROID_PLATFORM:-$SDK/platforms/android-35/android.jar}"

VERSION_CODE="${VERSION_CODE:-46}"
VERSION_NAME="${VERSION_NAME:-1.0.6}"

KEYSTORE="${KEYSTORE_PATH:-$ROOT_DIR/android/debug.keystore}"
KS_PASS="${KEYSTORE_PASS:-android}"
KS_ALIAS="${KEY_ALIAS:-androiddebugkey}"
KEY_PASS="${KEY_PASS:-android}"

APK_OUT="${APK_OUT:-$ROOT_DIR/xiaoyumi-points-v${VERSION_NAME}.apk}"

rm -rf "$OUT"
mkdir -p "$OUT/compiled_res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "1) Compiling resources..."
"$BUILD_TOOLS/aapt2" compile --dir "$APP_DIR/src/main/res" -o "$OUT/compiled_res/res.zip"

echo "2) Linking resources and assets..."
"$BUILD_TOOLS/aapt2" link \
  -I "$PLATFORM" \
  --manifest "$APP_DIR/src/main/AndroidManifest.xml" \
  -A "$APP_DIR/src/main/assets" \
  -0 mp3 \
  --min-sdk-version 24 \
  --target-sdk-version 35 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  --java "$OUT/gen" \
  -o "$OUT/unaligned.apk" \
  "$OUT/compiled_res/res.zip"

echo "3) Compiling Java sources..."
javac -source 11 -target 11 \
  -encoding UTF-8 \
  -classpath "$PLATFORM" \
  -d "$OUT/classes" \
  "$OUT/gen/com/xiaoyumi/points/R.java" \
  "$APP_DIR/src/main/java/com/xiaoyumi/points/MainActivity.java"

echo "4) Converting bytecode to DEX..."
"$BUILD_TOOLS/d8" --lib "$PLATFORM" --min-api 24 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "5) Packaging classes.dex..."
cp "$OUT/unaligned.apk" "$OUT/with_dex.apk"
python3 - <<PY
import zipfile
with zipfile.ZipFile("$OUT/with_dex.apk", "a", compression=zipfile.ZIP_DEFLATED) as zf:
    zf.write("$OUT/dex/classes.dex", "classes.dex")
PY

echo "6) Aligning APK..."
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/with_dex.apk" "$OUT/aligned.apk"

if [ ! -f "$KEYSTORE" ]; then
  echo "7) Generating keystore at $KEYSTORE..."
  keytool -genkeypair -v \
    -keystore "$KEYSTORE" \
    -storepass "$KS_PASS" \
    -alias "$KS_ALIAS" \
    -keypass "$KEY_PASS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Xiaoyumi Points, O=Xiaoyumi, C=CN"
fi

echo "8) Signing APK..."
"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass "pass:$KS_PASS" \
  --ks-key-alias "$KS_ALIAS" \
  --key-pass "pass:$KEY_PASS" \
  --out "$APK_OUT" \
  "$OUT/aligned.apk"

echo "9) Verifying APK signature..."
"$BUILD_TOOLS/apksigner" verify --print-certs "$APK_OUT"
ls -lh "$APK_OUT"
