#!/usr/bin/env bash
set -euo pipefail

# 仅在本次临时模拟器内采集崩溃栈，保留 Gradle 的失败退出码。
adb logcat -b crash -c
# 仅输出测试选中的日期格语义，不收集表单、账单或其他应用日志。
trap 'adb logcat -d -s MoneyBookDateTest:D || true' EXIT
bash ./gradlew connectedDebugAndroidTest || {
  result=$?
  adb logcat -b crash -d -t 100 || true
  exit "$result"
}
