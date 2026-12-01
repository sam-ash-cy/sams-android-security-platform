# 0011. Samsung key discovery workflow

Status: Accepted · Date: 2026-12-01

## Context
Samsung doesn't document settings keys for its own features: Auto Blocker and Maximum restrictions, Theft protection, Identity check, Secure lock settings, "Process data only on device", Send diagnostic data, Quick Share and Maintenance mode. Samsung's Settings activity names for One UI 8 are unpublished too, so their deep links are unconfirmed.

## Decision
1. **Diff tool:** `tools/settings-diff` (a POSIX shell script plus a PowerShell version, using ADB only):
   - Dump `settings list global|secure|system` and the relevant `dumpsys` output.
   - The user flips one toggle in Settings.
   - Dump again, diff, and print a candidate catalogue entry.
2. **Activity dump:** `tools/settings-activities` runs `dumpsys package com.android.settings` and lists exported activities and intent filters for deep links.
3. **Promotion rule:** a Samsung key moves from `settings_ui` to `setting` only when all three hold:
   - The diff is reproduced on at least 2 builds.
   - A write followed by a read-back changes the behaviour the UI shows.
   - The change survives a reboot.

   Until then the control remains an `intent` that the user confirms.
4. **Runtime safety:** before launching any Samsung deep link, the app checks it resolves (`resolveActivity`) and falls back to the nearest public `android.settings.*` action.
5. **Record findings:** each discovered key goes into the catalogue with `confidence: partial` and a source line naming the build fingerprint.

## Consequences
- The app is useful on day one through confirmed Settings intents, and grows as keys are verified.
- The S24 FE (One UI 8, Android 16) is the reference device. Other Samsung models are added as people contribute diffs.
