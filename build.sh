#!/usr/bin/env bash
set -euo pipefail

# 可通过环境变量指定本机 JDK / Android SDK；不在仓库中保存机器路径或签名凭据。
: "${JAVA_HOME:=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

: "${ANDROID_SDK_ROOT:=${ANDROID_HOME:-}}"
if [[ -z "$ANDROID_SDK_ROOT" ]]; then
  echo "错误：请设置 ANDROID_SDK_ROOT（或 ANDROID_HOME）。" >&2
  exit 1
fi

: "${BUILD_TOOLS_VERSION:=34.0.0}"
: "${ANDROID_PLATFORM:=34}"
: "${MIN_SDK_VERSION:=26}"
: "${TARGET_SDK_VERSION:=34}"
: "${VERSION_CODE:=6}"
: "${VERSION_NAME:=1.3.1}"

BT="$ANDROID_SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION"
PLAT="$ANDROID_SDK_ROOT/platforms/android-$ANDROID_PLATFORM/android.jar"
ROOT="$(cd "$(dirname "$0")" && pwd)"
SRC="$ROOT/app/src/main"
J3="$ROOT/third_party/jump3r/src/main/java/de/sciss/jump3r"
OUT="$ROOT/build"

for tool in aapt2 d8 zipalign apksigner; do
  [[ -x "$BT/$tool" ]] || { echo "找不到构建工具：$BT/$tool" >&2; exit 1; }
done
[[ -f "$PLAT" ]] || { echo "找不到 Android 平台：$PLAT" >&2; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/gen" "$OUT/dex"

echo "== aapt2 compile"
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/res.zip"

echo "== aapt2 link"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLAT" \
  --manifest "$SRC/AndroidManifest.xml" -R "$OUT/res.zip" \
  --java "$OUT/gen" --min-sdk-version "$MIN_SDK_VERSION" \
  --target-sdk-version "$TARGET_SDK_VERSION" \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
  --auto-add-overlay

echo "== javac"
find "$SRC/java" "$OUT/gen" "$J3/lowlevel" "$J3/mp3" "$J3/mpg" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -bootclasspath "$PLAT" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== d8"
"$BT/d8" --release --lib "$PLAT" --min-api "$MIN_SDK_VERSION" \
  --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "== package"
(cd "$OUT/dex" && zip -q "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$ROOT/格式大师-v${VERSION_NAME}-unsigned.apk"

# 默认只生成未签名 APK。签名必须由发布者自行提供私钥和密码。
if [[ -n "${SIGNING_KEYSTORE:-}" ]]; then
  : "${SIGNING_KEY_ALIAS:?设置 SIGNING_KEY_ALIAS}"
  : "${SIGNING_STORE_PASSWORD:?设置 SIGNING_STORE_PASSWORD}"
  SIGNED="$ROOT/格式大师-v${VERSION_NAME}.apk"
  args=(sign --ks "$SIGNING_KEYSTORE" --ks-key-alias "$SIGNING_KEY_ALIAS"
        --ks-pass "env:SIGNING_STORE_PASSWORD"
        --min-sdk-version "$MIN_SDK_VERSION"
        --v1-signing-enabled true --v2-signing-enabled true
        --out "$SIGNED")
  if [[ -n "${SIGNING_KEY_PASSWORD:-}" ]]; then
    args+=(--key-pass "env:SIGNING_KEY_PASSWORD")
  fi
  "$BT/apksigner" "${args[@]}" "$ROOT/格式大师-v${VERSION_NAME}-unsigned.apk"
  "$BT/apksigner" verify --print-certs "$SIGNED"
  echo "已签名：$SIGNED"
else
  echo "未设置 SIGNING_KEYSTORE：仅生成未签名 APK。"
  echo "如需签名，请按 README 中的环境变量说明操作。"
fi
