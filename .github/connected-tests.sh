#!/usr/bin/env bash
set -euo pipefail

# 仅在本次临时模拟器内采集崩溃栈，保留 Gradle 的失败退出码。
adb logcat -b crash -c
bash ./gradlew connectedDebugAndroidTest || {
  result=$?
  adb logcat -b crash -d -t 100 || true
  exit "$result"
}
