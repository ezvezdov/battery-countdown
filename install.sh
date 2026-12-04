#!/usr/bin/env bash
# Installs the APK and grants everything it needs via adb (no root required).
set -euo pipefail
cd "$(dirname "$0")"
PKG=dev.lowbattery.countdown

adb wait-for-device
adb install -r BatteryCountdown.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb shell appops set $PKG SYSTEM_ALERT_WINDOW allow
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow || true
adb shell appops set $PKG RUN_ANY_IN_BACKGROUND allow || true
adb shell appops set $PKG RUN_IN_BACKGROUND allow || true
adb shell dumpsys deviceidle whitelist +$PKG
adb shell am start -n $PKG/.MainActivity
echo "Installed and started."
