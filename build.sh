#!/usr/bin/env bash
# Builds BatteryCountdown.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1)"
PLATFORM="$SDK/platforms/$(ls "$SDK/platforms" | sort -V | tail -1)"
ANDROID_JAR="$PLATFORM/android.jar"
JAVAC="${JAVAC:-/opt/android-studio/jbr/bin/javac}"
KEYTOOL="${KEYTOOL:-/opt/android-studio/jbr/bin/keytool}"
export JAVA_HOME="${JAVA_HOME:-/opt/android-studio/jbr}"

rm -rf build && mkdir -p build/classes build/dex build/gen

echo "== aapt2 compile + link"
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" --manifest AndroidManifest.xml \
  -R build/res.zip --java build/gen --auto-add-overlay

echo "== javac"
"$JAVAC" -source 11 -target 11 -Xlint:-options -encoding UTF-8 \
  -classpath "$ANDROID_JAR" -d build/classes $(find src build/gen -name '*.java')

echo "== d8"
"$BT/d8" --min-api 30 --release --lib "$ANDROID_JAR" --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)

echo "== zipalign"
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

if [ ! -f debug.keystore ]; then
  "$KEYTOOL" -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=BatteryCountdown" >/dev/null
fi

echo "== apksigner"
"$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out BatteryCountdown.apk build/aligned.apk
"$BT/apksigner" verify BatteryCountdown.apk
ls -la BatteryCountdown.apk
