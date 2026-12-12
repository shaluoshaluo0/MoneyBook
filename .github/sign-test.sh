#!/usr/bin/env bash
set +x
set -euo pipefail
umask 077
: "${TEST_STORE_B64:?缺少测试密钥库}" "${TEST_STORE_PASSWORD:?缺少测试密钥库密码}"
export -n TEST_STORE_B64 TEST_STORE_PASSWORD
expected=e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2
tools="$ANDROID_HOME/build-tools/35.0.0"
stage=inputs
store=$(mktemp "$RUNNER_TEMP/moneybook.XXXXXXXX")
trap 'rm -f -- "$store"' EXIT
printf '%s' "$TEST_STORE_B64" | base64 --decode > "$store"
unset TEST_STORE_B64
code=$(cat "$stage/code")
[[ "$code" =~ ^[0-9]+$ ]] && ((code > 3)) || exit 1

sign_and_check() {
  local src=$1 dst=$2 package=$3 version=$4 info certs
  info=$("$tools/aapt2" dump badging "$src")
  [[ "$info" == "package: name='$package' "* ]] || exit 1
  if [[ -n "$version" ]]; then
    [[ "$info" == "package: name='$package' versionCode='$version' versionName='0.1.0-test.$version' "* ]] || exit 1
    if grep -Eq "android\.permission\.(INTERNET|MANAGE_EXTERNAL_STORAGE|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE)'" <<< "$info"; then
      exit 1
    fi
  fi
  TEST_STORE_PASSWORD="$TEST_STORE_PASSWORD" "$tools/apksigner" sign --ks "$store" --ks-type PKCS12 --ks-key-alias moneybook-test \
    --ks-pass env:TEST_STORE_PASSWORD --key-pass env:TEST_STORE_PASSWORD \
    --alignment-preserved true --v1-signing-enabled false --v2-signing-enabled true \
    --v3-signing-enabled true --v4-signing-enabled false --out "$dst" "$src"
  certs=$("$tools/apksigner" verify --verbose --print-certs "$dst")
  grep -Fxq "Number of signers: 1" <<< "$certs"
  grep -Fxq "Signer #1 certificate SHA-256 digest: $expected" <<< "$certs"
  echo "已验证 $package $version 证书 SHA-256 $expected"
}

sign_and_check "$stage/previous.bin" "$stage/previous.apk" com.personal.moneybook "$((code - 1))"
sign_and_check "$stage/current.bin" "$stage/current.apk" com.personal.moneybook "$code"
sign_and_check "$stage/instrumentation.bin" "$stage/instrumentation.apk" com.personal.moneybook.test ""
unset TEST_STORE_PASSWORD
sha256sum inputs/current.apk > "$RUNNER_TEMP/current.sha256"
