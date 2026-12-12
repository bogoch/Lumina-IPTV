#!/usr/bin/env bash
# Installs the APK, opens the app and fails if it crashes or dies within 25 seconds.
# Catches R8/shrinking mistakes (missing classes, stripped resources) that unit tests cannot see.
set -u
APK="$1"
PKG=com.aistudio.luminatv.xqpkzm
adb install -r "$APK" || exit 1
adb logcat -c
adb shell am start -W -n "$PKG/com.example.MainActivity" || exit 1
sleep 25
adb logcat -d > smoke-logcat.txt
CRASH=$(grep -A 40 "FATAL EXCEPTION" smoke-logcat.txt | grep -B 2 -A 40 "Process: $PKG" || true)
if [ -n "$CRASH" ]; then
  echo "::error title=App crashed on startup::$(echo "$CRASH" | head -n 3 | tr '\n' ' ')"
  echo "$CRASH"
  exit 1
fi
if [ -z "$(adb shell pidof "$PKG" | tr -d '\r')" ]; then
  echo "::error title=App not running::The app process died after launch."
  grep -i "$PKG\|AndroidRuntime" smoke-logcat.txt | tail -n 80
  exit 1
fi
echo "Smoke test passed: app is running with no crash."
