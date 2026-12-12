#!/usr/bin/env bash
set -euo pipefail
stage="$RUNNER_TEMP/moneybook-input"
code=$(cat "$stage/code")
package=com.personal.moneybook
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
installed=$(adb shell pm list packages "$package" | tr -d '\r')
[[ -z "$installed" ]] || { echo "模拟器已有同名包，停止测试"; exit 1; }

check_phase() {
  local phase=$1 expected=$2 result details
  details=$(adb shell dumpsys package "$package")
  grep -Eq "versionCode=$expected([[:space:]]|$)" <<< "$details"
  result=$(adb shell am instrument -w -e upgradePhase "$phase" \
    -e class "$package.data.UpgradePersistenceTest" \
    "$package.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')
  grep -Fxq 'OK (1 test)' <<< "$result" || { echo "升级检查失败 $phase"; exit 1; }
  echo "升级检查通过 $phase versionCode=$expected"
}

adb install -t "$stage/base.apk"
adb install -t "$stage/signed-tests.apk"
check_phase before "$((code - 1))"
adb install -r -t app/build/delivery/app-debug.apk
check_phase after "$code"
