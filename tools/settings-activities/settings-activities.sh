#!/bin/sh
# Lists Settings activities with intent filters and their actions (ADR 0011). ADB only, read-only.
# POSIX twin of settings-activities.ps1 (list mode).
#   settings-activities.sh [regex] [package]     e.g. settings-activities.sh 'security|lock'
# Env: ANDROID_SERIAL picks the device.
set -eu
filter=${1:-.}
pkg=${2:-com.android.settings}
printf '%s' "$pkg" | grep -Eq '^[A-Za-z0-9._]{1,100}$' || { echo "bad package: $pkg" >&2; exit 2; }

adb shell dumpsys package "$pkg" | tr -d '\r' | awk '
  /^Activity Resolver Table:/ { t = 1; next }
  t && /^[^ ]/ { exit }
  t && $3 == "filter" && $2 ~ /\// { c = $2; next }
  t && c != "" && $1 == "Action:" { gsub(/"/, "", $2); if (!seen[c SUBSEP $2]++) a[c] = a[c] (a[c] ? ", " : "") $2 }
  END { for (k in a) print k "\t" a[k] }
' | sort | grep -E -- "$filter" || echo "no match for '$filter'"
echo "Build: $(adb shell getprop ro.build.fingerprint | tr -d '\r')"
