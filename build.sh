#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to Android SDK}"
BT="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
PLATFORM="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
RTC="${RTC_DIR:?Set RTC_DIR to unpacked WebRTC Android AAR}"
mkdir -p out/classes out/gen out/dex out/native
rm -rf out/classes/* out/gen/* out/dex/* out/native/*

"$BT/aapt2" compile --dir res -o out/resources.zip
"$BT/aapt2" link -I "$PLATFORM" --manifest AndroidManifest.xml --java out/gen -A assets -o out/base.apk out/resources.zip
if [ -n "${ECJ_JAR:-}" ]; then
 java -jar "$ECJ_JAR" -1.8 -proc:none -bootclasspath "$PLATFORM:$BT/core-lambda-stubs.jar" -classpath "$RTC/classes.jar" -d out/classes $(find src out/gen -name '*.java')
else
 javac -source 8 -target 8 -classpath "$PLATFORM:$RTC/classes.jar" -d out/classes $(find src out/gen -name '*.java')
fi
(cd out/classes && zip -qr ../classes.jar .)
"$BT/d8" --min-api 30 --lib "$PLATFORM" --output out/dex out/classes.jar "$RTC/classes.jar"
cp out/base.apk out/unsigned.apk
(cd out/dex && zip -q ../unsigned.apk classes*.dex)
mkdir -p out/native/lib
cp -a "$RTC/jni/." out/native/lib/
(cd out/native && zip -q -r ../unsigned.apk lib)
"$BT/zipalign" -f -p 4 out/unsigned.apk out/aligned.apk
if [ ! -f out/debug.keystore ]; then keytool -genkeypair -keystore out/debug.keystore -storepass android -keypass android -alias dive -dname 'CN=Dive Android Debug' -keyalg RSA -keysize 2048 -validity 10000; fi
"$BT/apksigner" sign --v2-signing-enabled true --v3-signing-enabled true --ks out/debug.keystore --ks-pass pass:android --key-pass pass:android --out out/Dive_Android.apk out/aligned.apk
"$BT/apksigner" verify --verbose --print-certs out/Dive_Android.apk
