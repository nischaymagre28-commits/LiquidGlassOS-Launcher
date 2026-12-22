#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="/opt/android-sdk"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"

OUT="$ROOT/build"
GEN="$OUT/gen"
OBJ="$OUT/obj"
DEX="$OUT/dex"
APK_UNSIGNED="$OUT/LiquidGlassOS-unsigned.apk"
APK_ALIGNED="$OUT/LiquidGlassOS-aligned.apk"
APK_SIGNED="$ROOT/LiquidGlassOS-Launcher.apk"
KEYSTORE="$OUT/liquidglass-release.jks"

rm -rf "$GEN" "$OBJ" "$DEX" "$APK_UNSIGNED" "$APK_ALIGNED" "$APK_SIGNED"
mkdir -p "$GEN" "$OBJ" "$DEX"

echo "[1/6] Compiling resources with aapt2..."
"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$OUT/res.zip"

echo "[2/6] Linking resources & generating R.java..."
"$BT/aapt2" link \
    -o "$APK_UNSIGNED" \
    -I "$PLATFORM" \
    --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
    --java "$GEN" \
    --auto-add-overlay \
    "$OUT/res.zip"

echo "[3/6] Compiling Java sources..."
find "$ROOT/app/src/main/java" "$GEN" -name "*.java" > "$OUT/sources.txt"
javac --release 11 \
    -encoding UTF-8 \
    -cp "$PLATFORM" \
    -d "$OBJ" \
    @"$OUT/sources.txt"

echo "[4/6] Dexing bytecode with d8 (min-api 26)..."
find "$OBJ" -name "*.class" > "$OUT/classes.txt"
"$BT/d8" \
    --release \
    --min-api 26 \
    --lib "$PLATFORM" \
    --output "$DEX" \
    @"$OUT/classes.txt"

echo "[5/6] Packaging classes.dex & aligning APK..."
(cd "$DEX" && zip -q -u "$APK_UNSIGNED" classes.dex)
"$BT/zipalign" -f -p 4 "$APK_UNSIGNED" "$APK_ALIGNED"

echo "[6/6] Signing APK (v1 + v2 + v3 universal Android signature)..."
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -v \
        -keystore "$KEYSTORE" \
        -alias liquidglass \
        -keyalg RSA \
        -keysize 2048 \
        -validity 10000 \
        -storepass liquidglass123 \
        -keypass liquidglass123 \
        -dname "CN=LiquidGlass OS, OU=Launcher, O=LiquidGlass, L=India, S=IN, C=IN" >/dev/null 2>&1
fi

"$BT/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-key-alias liquidglass \
    --ks-pass pass:liquidglass123 \
    --key-pass pass:liquidglass123 \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$APK_SIGNED" \
    "$APK_ALIGNED"

echo "=== VERIFICATION ==="
"$BT/apksigner" verify --print-certs "$APK_SIGNED" | head -n 8
ls -lh "$APK_SIGNED"
sha256sum "$APK_SIGNED"
