#!/usr/bin/env bash
set -euo pipefail
export JAVA_HOME="${JAVA_HOME_17_X64:?}"
export PATH="$JAVA_HOME/bin:$PATH"
code=$(sed -n 's/^moneybookTestVersionCode=//p' gradle.properties)
[[ "$code" =~ ^[0-9]+$ ]] && ((code >= 3)) || exit 1
stage="$RUNNER_TEMP/moneybook-input"
mkdir -m 700 "$stage"
printf '%s\n' "$code" > "$stage/code"

bash ./gradlew --no-daemon -PmoneybookTestVersionCode="$((code - 1))" assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk "$stage/previous.apk"
bash ./gradlew --no-daemon assembleDebug assembleDebugAndroidTest
cp app/build/outputs/apk/debug/app-debug.apk "$stage/current.apk"
cp app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk "$stage/tests.apk"
