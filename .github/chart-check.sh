#!/usr/bin/env bash
set -euo pipefail
package=com.personal.moneybook
[[ "$(adb get-serialno)" == emulator-* ]]
[[ -z "$(adb shell pm list packages "$package")" ]]
adb shell wm size 1080x2340
adb shell wm density 400
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb install -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p evidence
run_test() {
  adb shell am instrument -w -e class "$package.ChartLifecycleTest#$1" "$package.test/androidx.test.runner.AndroidJUnitRunner" | tee "evidence/$1.txt"
  grep -F 'OK (1 test)' "evidence/$1.txt"
}
run_test video &
test_pid=$!
for i in {1..90}; do
  if adb shell run-as "$package" test -f files/ready; then break; fi
  sleep 1
done
adb shell run-as "$package" test -f files/ready
adb shell screenrecord --size 720x1560 --bit-rate 5000000 --time-limit 90 /sdcard/charts.mp4 &
recorder=$!
sleep 1
adb shell run-as "$package" touch files/go
wait "$test_pid"
adb shell pkill -INT screenrecord
wait "$recorder"
adb pull /sdcard/charts.mp4 evidence/charts.mp4
test "$(stat -c %s evidence/charts.mp4)" -gt 50000
adb exec-out run-as "$package" cat files/video.csv > evidence/video.csv
run_test rapidExit
adb exec-out run-as "$package" cat files/stress.csv > evidence/stress.csv
