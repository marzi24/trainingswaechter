#!/usr/bin/env bash
# Wird im Emulator-Schritt von .github/workflows/screenshots.yml ausgeführt.
set -x
PKG=de.marcel.trainingswaechter
adb wait-for-device
adb shell setprop persist.sys.timezone Europe/Berlin || true
adb shell cmd alarm set-timezone Europe/Berlin || true
adb shell settings put system system_locales de-DE || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
python3 tools/screens.py || true
mkdir -p screens
adb logcat -d -b crash > screens/absturz-log.txt || true
adb logcat -d | grep -E "AndroidRuntime|trainingswaechter|FATAL" | tail -300 > screens/log.txt || true
