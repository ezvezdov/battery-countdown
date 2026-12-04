#!/usr/bin/env bash
# Installs the APK and grants everything it needs via adb (no root required).
# Usage: ./install.sh [path/to/BatteryCountdown.apk]   (default: the freshly built one)
set -euo pipefail
APK="$(realpath "${1:-$(dirname "$0")/BatteryCountdown.apk}")"
PKG=dev.lowbattery.countdown
[ -f "$APK" ] || { echo "APK not found: $APK (run ./build.sh first)" >&2; exit 1; }

adb wait-for-device
adb install -r "$APK"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow || true
adb shell appops set $PKG RUN_ANY_IN_BACKGROUND allow || true
adb shell appops set $PKG RUN_IN_BACKGROUND allow || true
adb shell dumpsys deviceidle whitelist +$PKG
adb shell am start -n $PKG/.MainActivity
echo "Installed and started."
