#!/usr/bin/env bash
set -euo pipefail

# 仅在本次临时模拟器内采集崩溃栈，保留 Gradle 的失败退出码。
[[ "$(adb get-serialno)" == emulator-* ]]
adb shell wm size 1440x3120
adb shell wm density 560
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb shell settings put secure show_ime_with_hard_keyboard 0
adb shell wm size
adb shell wm density
adb shell getprop ro.build.version.release
adb logcat -b crash -c
# 仅输出测试步骤及日期格语义，不收集表单、账单或其他应用日志。
trap 'adb logcat -d -s MoneyBookDateTest:D || true' EXIT
bash ./gradlew connectedDebugAndroidTest || {
  result=$?
  adb logcat -b crash -d -t 100 || true
  exit "$result"
}
