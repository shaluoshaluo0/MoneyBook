#!/usr/bin/env bash
set -euo pipefail
bash ./gradlew assembleRelease lintRelease testReleaseUnitTest
python3 .github/check-tests.py release
test -s app/build/reports/lint-results-release.xml
test -s app/build/outputs/mapping/release/mapping.txt
apk=app/build/outputs/apk/release/app-release-unsigned.apk
tools="$ANDROID_HOME/build-tools/35.0.0"
test -s "$apk"
if "$tools/apksigner" verify "$apk" >/dev/null 2>&1; then
  echo '正式构建必须保持未签名'
  exit 1
fi
python3 .github/release-audit.py "$apk" --report
