#!/usr/bin/env bash
# Tạo platform/platform.keystore từ cặp khoá platform của bản build Android.
#   Dùng: ./platform/make_platform_keystore.sh <thư mục chứa platform.pk8 và platform.x509.pem>
#   AOSP/emulator: <AOSP>/build/make/target/product/security
#   Xe thật: key do OEM giữ – xin team platform của hãng xe ký giúp.
set -euo pipefail
SRC="${1:?Cần đường dẫn tới thư mục chứa platform.pk8 / platform.x509.pem}"
OUT="$(cd "$(dirname "$0")" && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

openssl pkcs8 -inform DER -nocrypt -in "$SRC/platform.pk8" -out "$TMP/platform.key.pem"
openssl pkcs12 -export -in "$SRC/platform.x509.pem" -inkey "$TMP/platform.key.pem" \
  -out "$TMP/platform.p12" -name platform -password pass:android
keytool -importkeystore -noprompt \
  -srckeystore "$TMP/platform.p12" -srcstoretype PKCS12 -srcstorepass android \
  -destkeystore "$OUT/platform.keystore" -deststorepass android -destkeypass android \
  -alias platform
echo "Đã tạo $OUT/platform.keystore (alias=platform, password=android)"
