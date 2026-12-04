#!/usr/bin/env bash
# Builds BatteryCountdown.apk without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
set -euo pipefail
cd "$(dirname "$0")"

die() { echo "error: $*" >&2; exit 1; }

# --- Android SDK: $ANDROID_HOME / $ANDROID_SDK_ROOT, or the default Android Studio location
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
  for d in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do [ -d "$d" ] && SDK="$d" && break; done
fi
[ -d "$SDK/build-tools" ] || die "Android SDK not found; set ANDROID_HOME"
BT="$SDK/build-tools/${BUILD_TOOLS:-$(ls "$SDK/build-tools" | sort -V | tail -1)}"
PLATFORM="$SDK/platforms/${PLATFORM:-$(ls "$SDK/platforms" | sort -V | tail -1)}"
ANDROID_JAR="$PLATFORM/android.jar"
[ -f "$ANDROID_JAR" ] || die "no SDK platform found in $SDK/platforms (install API 34 or newer)"

# --- JDK 17+: $JAVA_HOME, javac on PATH, or the JDK bundled with Android Studio
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/javac" ]; then
  if command -v javac >/dev/null; then
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
  else
    for d in /opt/android-studio/jbr "$HOME/android-studio/jbr" \
             "/Applications/Android Studio.app/Contents/jbr/Contents/Home"; do
      [ -x "$d/bin/javac" ] && JAVA_HOME="$d" && break
    done
  fi
fi
[ -x "${JAVA_HOME:-}/bin/javac" ] || die "JDK not found; install JDK 17+ or set JAVA_HOME"
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
JAVAC="$JAVA_HOME/bin/javac"
KEYTOOL="$JAVA_HOME/bin/keytool"
echo "SDK: $SDK  (build-tools $(basename "$BT"), $(basename "$PLATFORM"))"
echo "JDK: $JAVA_HOME"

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

# Signing key: created on first build and kept out of git (see .gitignore).
# Keep it to be able to install updates over an existing installation.
if [ ! -f debug.keystore ]; then
  "$KEYTOOL" -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=BatteryCountdown" >/dev/null
fi

# apksigner prints harmless "restricted method" warnings on new JDKs; hide just those.
quiet() { { "$@" 2>&1 1>&3 | { grep -v -e '^WARNING' -e '^$' >&2 || true; }; } 3>&1; }

echo "== apksigner"
quiet "$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out BatteryCountdown.apk build/aligned.apk
quiet "$BT/apksigner" verify BatteryCountdown.apk
ls -la BatteryCountdown.apk
