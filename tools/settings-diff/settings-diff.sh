#!/bin/sh
# Finds the settings keys behind a UI toggle (ADR 0011). ADB only, read-only on the device.
# POSIX twin of settings-diff.ps1.
#   settings-diff.sh run [label]          snapshot, flip one toggle, snapshot, diff
#   settings-diff.sh snapshot <name>
#   settings-diff.sh diff <before> <after>
# Env: ANDROID_SERIAL picks the device, OUT_DIR the snapshot folder (default: ./out next to this script).
# Snapshots can hold device identifiers: keep them local; printed values of identifier keys are masked.
set -eu

here=$(cd "$(dirname "$0")" && pwd)
out=${OUT_DIR:-"$here/out"}
sensitive='^(android_id|bluetooth_(address|name)|device_name|wifi_.*ssid|.*_token|.*account.*|.*imei.*|.*serial.*)='

safe_name() { printf '%s' "$1" | grep -Eq '^[A-Za-z0-9_-]{1,40}$' || { echo "bad name: $1" >&2; exit 2; }; }

snapshot() {
  safe_name "$1"; d="$out/$1"; mkdir -p "$d"
  for ns in global secure system; do adb shell settings list "$ns" | tr -d '\r' | sort > "$d/$ns.txt"; done
  for svc in lock_settings device_policy; do adb shell dumpsys "$svc" | tr -d '\r' > "$d/dumpsys-$svc.txt" || true; done
  adb shell getprop ro.build.fingerprint | tr -d '\r' > "$d/fingerprint.txt"
  echo "Saved snapshot '$1' to $d"
}

mask() { sed -E "s/$sensitive.*/\\1=<masked>/"; }

diff_snaps() {
  safe_name "$1"; safe_name "$2"; a="$out/$1"; b="$out/$2"
  [ -f "$a/secure.txt" ] && [ -f "$b/secure.txt" ] || { echo "missing snapshot" >&2; exit 2; }
  echo "== Settings changes (build $(cat "$b/fingerprint.txt")) =="
  for ns in global secure system; do
    comm -23 "$a/$ns.txt" "$b/$ns.txt" | mask | sed "s|^|- $ns/|"
    comm -13 "$a/$ns.txt" "$b/$ns.txt" | mask | sed "s|^|+ $ns/|"
  done
  for f in "$a"/dumpsys-*.txt; do
    g="$b/$(basename "$f")"; [ -f "$g" ] || continue
    echo "== $(basename "$f" .txt) (first 20 changed lines) =="
    diff "$f" "$g" | grep -E '^[<>]' | head -n 20 || true
  done
  echo "Turn each '+' key into a catalogue entry with confidence 'partial' and source 'settings-diff on <build>'."
}

case "${1:-run}" in
  snapshot) snapshot "${2:?name}" ;;
  diff) diff_snaps "${2:?before}" "${3:?after}" ;;
  run)
    snapshot before
    printf 'Flip ONE toggle on the phone now, then press Enter: '; read -r _
    snapshot after
    diff_snaps before after ;;
  *) echo "usage: $0 run|snapshot <name>|diff <before> <after>" >&2; exit 2 ;;
esac
