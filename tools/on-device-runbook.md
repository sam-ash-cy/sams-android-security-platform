# M4 on-device runbook (Samsung discovery, ADR 0011)

Run these on the reference phone (Galaxy S24 FE, One UI 8). All tools only read the device; nothing is written or launched.

## Setup
1. Phone: Settings > About phone > Software information, tap Build number 7 times. Then Developer options > USB debugging on.
2. Auto Blocker blocks USB commands: turn it off for the session, back on afterwards.
3. Plug in over USB, accept the RSA prompt, then check: `adb devices` shows one `device`.

## 1. Check the catalogue deep links
```powershell
./tools/settings-activities/settings-activities.ps1 verify
```
`OK` = resolves on this build; `MISS` = the guessed Samsung component doesn't exist. For each MISS, find the real one:
```powershell
./tools/settings-activities/settings-activities.ps1 list -Package com.android.settings -Filter 'samsung|autoblock|theft|lock|fmm|intelligence'
```
Put the real component in `catalogue/controls/samsung-protections.json` and re-run `verify`. `OK` only means the activity exists; it may not be exported. Confirm each OK component opens from outside Settings (this launches the screen on the phone):
```powershell
adb shell am start -n 'com.android.settings/<component class>'
```
"Permission Denial ... not exported" means the app can't use it either. Keep the fallback action. If the screen opens, add the build fingerprint `verify` printed to `sources`.

## 2. Find the key behind each toggle
For each toggle (Auto Blocker, Maximum restrictions, Theft detection, Offline lock, Identity check, Remote lock, Lock network and security, Auto factory reset, Lockdown, Pattern visible, Find options, Process data only on device):
```powershell
./tools/settings-diff/settings-diff.ps1 run -Label autoblocker-on
```
Flip only that toggle when asked, press Enter, then flip it back. Paste the printed candidate entry into the catalogue with `confidence: partial`. Snapshots stay in `tools/settings-diff/out/` (git-ignored; they contain device identifiers, so don't share them).

## 3. Promote a key (all three must hold)
- The same diff on a second build (after an update, or another Samsung phone).
- Write then read back changes the UI:
  `adb shell settings put <ns> <key> <value>`, `adb shell settings get <ns> <key>`, check the Settings screen.
- It survives `adb reboot`.

Only then change the mechanism from `intent` to `setting`.

On macOS/Linux run `sh tools/settings-diff/settings-diff.sh run` and `sh tools/settings-activities/settings-activities.sh '<regex>'` (same flow, `ANDROID_SERIAL` picks the device; the shell twin has no `verify`).
