#!/usr/bin/env bash
set -euo pipefail
[[ "$(adb get-serialno)" == emulator-* ]]
[[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" == 26 ]]
adb shell wm size 720x1280
adb shell wm density 320
adb shell settings put system font_scale 1.3
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell run-as com.personal.moneybook mkdir -p files
adb shell am instrument -w -e additionalTestOutputDir /data/data/com.personal.moneybook/files -e class 'com.personal.moneybook.ManagementUiTest#firstAccount' com.personal.moneybook.test/androidx.test.runner.AndroidJUnitRunner | tee "$RUNNER_TEMP/small-screen.txt"
for name in prompt create entry; do
  adb exec-out run-as com.personal.moneybook cat "files/29_$name.png" > "small-$name.png"
done
grep -F 'OK (1 test)' "$RUNNER_TEMP/small-screen.txt"
