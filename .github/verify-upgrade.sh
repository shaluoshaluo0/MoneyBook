#!/usr/bin/env bash
set -euo pipefail
stage=inputs
code=$(cat "$stage/code")
package=com.personal.moneybook
[[ "$(adb get-serialno)" == emulator-* ]]
[[ "$(adb shell getprop ro.boot.qemu | tr -d '\r')" == 1 || "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
installed=$(adb shell pm list packages "$package" | tr -d '\r')
[[ -z "$installed" ]] || { echo "模拟器已有同名包，停止测试"; exit 1; }

check_phase() {
  local phase=$1 expected=$2 result details
  details=$(adb shell dumpsys package "$package")
  grep -Eq "versionCode=$expected([[:space:]]|$)" <<< "$details"
  result=$(adb shell am instrument -w -e upgradePhase "$phase" \
    -e class "$package.data.UpgradePersistenceTest" \
    "$package.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
  grep -Fxq 'OK (1 test)' <<< "$result" || { echo "升级检查失败 $phase"; grep -E "FAILURES|Exception|INSTRUMENTATION_FAILED|Error" <<< "$result" || true; exit 1; }
  echo "升级检查通过 $phase versionCode=$expected"
}

previous="$stage/previous.apk"
if [[ "$code" == 6 ]]; then
  previous="$stage/test5.apk"
  echo "6a690c7ea0f5660b83d40329d298dc581bc027ca8e289275bc2266ee25468bfb  $previous" | sha256sum --check
  certs=$("$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs "$previous")
  grep -Fxq "Number of signers: 1" <<< "$certs"
  grep -Fx "Signer #1 certificate SHA-256 digest: e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2" <<< "$certs"
fi
adb install -t "$previous"
adb install -t "$stage/instrumentation.apk"
check_phase before "$((code - 1))"
adb install -r -t inputs/current.apk
check_phase after "$code"
