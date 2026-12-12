#!/usr/bin/env bash
set -euo pipefail
code=$(sed -n 's/^moneybookTestVersionCode=//p' gradle.properties)
[[ "$code" =~ ^[0-9]+$ ]] && ((code >= 3)) || exit 1
stage="$RUNNER_TEMP/moneybook-input"
mkdir -m 700 "$stage"
printf '%s\n' "$code" > "$stage/code"
printf '%s\n' "$GITHUB_SHA" > "$stage/commit"
bash ./gradlew assembleDebugAndroidTest
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk "$stage/instrumentation.bin"

build_unsigned() {
  bash ./gradlew -PmoneybookUnsigned=true -PmoneybookTestVersionCode="$1" assembleDebug
  local apk=app/build/outputs/apk/debug/app-debug-unsigned.apk
  test -s "$apk"
  if "$ANDROID_HOME/build-tools/35.0.0/apksigner" verify "$apk" >/dev/null 2>&1; then
    echo "检测到应用签名，拒绝交付中间文件"
    exit 1
  fi
  cp "$apk" "$stage/$2.bin"
}

build_unsigned "$((code - 1))" previous
build_unsigned "$code" current
cd "$stage"
sha256sum *.bin code commit
