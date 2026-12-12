#!/usr/bin/env bash
# Measures cold start of the installed app twice: without precompiled code (as right after a
# sideload, before Android compiles anything) and with the baseline profile applied (what
# ProfileInstaller gives the app shortly after install). Prints the medians to the job summary.
# Informational only: it never fails the build.
set -u
PKG=com.aistudio.luminatv.xqpkzm
ACT="$PKG/com.example.MainActivity"
RUNS=${RUNS:-7}

measure() {
  local label="$1" times=()
  for i in $(seq 1 "$RUNS"); do
    adb shell am force-stop "$PKG"
    sleep 1
    local t
    t=$(adb shell am start -W -n "$ACT" 2>/dev/null | tr -d '\r' | awk -F': ' '/TotalTime/ {print $2}')
    [ -n "$t" ] && times+=("$t")
    sleep 3
  done
  local sorted median
  sorted=$(printf '%s\n' "${times[@]}" | sort -n)
  median=$(printf '%s\n' "$sorted" | awk '{a[NR]=$1} END {if (NR) print a[int((NR+1)/2)]; else print "?"}')
  echo "$label: median ${median} ms (runs: $(echo $sorted | tr '\n' ' '))"
  eval "MEDIAN_$2=$median"
}

echo "== Cold start without precompiled code =="
adb shell cmd package compile --reset "$PKG" >/dev/null 2>&1 || true
measure "Without profile" NOPROF

echo "== Cold start with the baseline profile =="
# What ProfileInstaller does on a real device after install, forced now instead of waiting.
adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE "$PKG/androidx.profileinstaller.ProfileInstallReceiver" >/dev/null 2>&1 || true
sleep 2
adb shell cmd package compile -f -m speed-profile "$PKG" || true
measure "With profile" PROF

STATUS=$(adb shell dumpsys package dexopt 2>/dev/null | tr -d '\r' | grep -A4 "\[$PKG\]" | grep -m1 -o 'status=[^]]*' || true)
{
  echo "### Startup benchmark (emulator, cold start, median of $RUNS)"
  echo "| Build state | Median |"
  echo "|---|---|"
  echo "| Without precompiled code | ${MEDIAN_NOPROF:-?} ms |"
  echo "| With baseline profile | ${MEDIAN_PROF:-?} ms |"
  echo ""
  echo "Compiler state after profile: ${STATUS:-unknown}"
} | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"
exit 0
