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

test "$code" = 32
if [[ ${1:-} == fresh ]]; then
  adb install -t inputs/current.apk
  adb install -t inputs/instrumentation.apk
  check_phase fresh "$code"
  adb shell run-as "$package" mkdir -p files
  adb shell -T run-as "$package" sh -c "'cat > files/stage5.zip'" < "$RUNNER_TEMP/stage5.zip"
  check_phase restoreFixture "$code"
  # 仅在新建的隔离模拟器内，待三个写入路径进入未提交状态后强制关闭。
  adb shell am instrument -w -e upgradePhase interruptWrite -e class "$package.data.UpgradePersistenceTest" "$package.test/androidx.test.runner.AndroidJUnitRunner" > "$RUNNER_TEMP/interrupt.log" &
  writer=$!
  for i in {1..60}; do
    if adb shell run-as "$package" test -f files/interrupt-ready; then break; fi
    sleep 1
  done
  adb shell run-as "$package" test -f files/interrupt-ready
  adb shell am force-stop "$package"
  wait "$writer" || true
  check_phase verifyInterrupted "$code"
  exit 0
fi
previous="$stage/test6.apk"
adb install -t "$previous"
adb install -t "$stage/instrumentation.apk"
check_phase before 6
adb install -r -t inputs/test7.apk
check_phase after 7
adb install -r -t inputs/test8.apk
check_phase after 8
adb install -r -t inputs/test9.apk
check_phase after 9
adb install -r -t inputs/test10.apk
check_phase after 10
adb install -r -t inputs/test11.apk
check_phase after 11
adb install -r -t inputs/test12.apk
check_phase after 12
adb install -r -t inputs/test13.apk
check_phase after 13
adb install -r -t inputs/test14.apk
check_phase after 14
adb install -r -t inputs/test15.apk
check_phase after 15
adb install -r -t inputs/test16.apk
check_phase after 16
adb install -r -t inputs/test17.apk
check_phase after 17
adb install -r -t inputs/test18.apk
check_phase after 18
adb install -r -t inputs/test19.apk
check_phase after 19
# test.20 没有签名交付，直接升级至用户实际安装的 test.21。
adb install -r -t inputs/test21.apk
check_phase after 21
adb install -r -t inputs/test22.apk
check_phase after 22
adb install -r -t inputs/test23.apk
check_phase after 23
adb install -r -t inputs/test24.apk
check_phase after 24
adb install -r -t inputs/test25.apk
check_phase after 25
adb install -r -t inputs/test26.apk
check_phase after 26
adb install -r -t inputs/test27.apk
check_phase after 27
adb install -r -t inputs/test28.apk
check_phase after 28
adb install -r -t inputs/test29.apk
check_phase after 29
adb install -r -t inputs/test30.apk
check_phase after 30
adb install -r -t inputs/test31.apk
check_phase after 31
check_phase setTheme 31
adb install -r -t inputs/current.apk
check_phase after "$code"
check_phase checkTheme "$code"

check_phase exportFixture "$code"
adb exec-out run-as "$package" cat files/stage5.zip > "$RUNNER_TEMP/stage5.zip"
unzip -t "$RUNNER_TEMP/stage5.zip"
