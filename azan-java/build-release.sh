#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

VERSION=$(sed -n "s/.*versionName '\([^']*\)'.*/\1/p" app/build.gradle | head -1)
VERSION=${VERSION:-1.0}
KEYSTORE=azan-release.jks
PROPS=keystore.properties
OUT=dist

# A stable signing key is required: reinstalling with a different key is refused.
if [ ! -f "$PROPS" ]; then
    if [ -f "$KEYSTORE" ]; then
        echo "خطا: فایل $KEYSTORE هست ولی $PROPS نیست؛ رمز آن را بازیابی کنید." >&2
        exit 1
    fi
    PASS=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
    KEYTOOL=${JAVA_HOME:+$JAVA_HOME/bin/keytool}
    KEYTOOL=${KEYTOOL:-keytool}
    "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -alias azan \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "$PASS" -keypass "$PASS" \
        -dname "CN=Azan, O=Azan, C=IR" >/dev/null 2>&1
    chmod 600 "$KEYSTORE"
    cat > "$PROPS" <<EOF
storeFile=$KEYSTORE
storePassword=$PASS
keyAlias=azan
keyPassword=$PASS
EOF
    chmod 600 "$PROPS"
    echo "کلید امضا ساخته شد: $KEYSTORE"
    echo "این فایل و $PROPS را جای امنی نگه دارید؛ برای آپدیت‌های بعدی لازم است."
fi

./gradlew --offline clean :app:assembleRelease -PabiSplits

rm -rf "$OUT"
mkdir -p "$OUT"

for ABI in armeabi-v7a arm64-v8a universal; do
    SRC="app/build/outputs/apk/release/app-${ABI}-release.apk"
    if [ ! -f "$SRC" ]; then
        echo "خروجی پیدا نشد: $SRC" >&2
        exit 1
    fi
    cp "$SRC" "$OUT/azan-${VERSION}-${ABI}.apk"
done

SDK_DIR=$(sed -n 's/^sdk.dir=//p' local.properties)
APKSIGNER=$(ls "$SDK_DIR"/build-tools/*/apksigner 2>/dev/null | sort -V | tail -1)
if [ -n "$APKSIGNER" ]; then
    for APK in "$OUT"/*.apk; do
        "$APKSIGNER" verify --print-certs "$APK" >/dev/null
    done
    echo "امضای هر سه APK تأیید شد."
else
    echo "هشدار: apksigner پیدا نشد؛ امضا تأیید نشد." >&2
fi

(cd "$OUT" && sha256sum ./*.apk > SHA256SUMS)
ls -lh "$OUT"
