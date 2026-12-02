# 0006. Privilege tiers and executors

Status: Accepted · Date: 2026-12-01

## Context
The Android 16 AOSP `SettingsProvider` checks Global and Secure writes against WRITE_SECURE_SETTINGS only, with no per-key allowlist. So a one-time `pm grant` of that permission gives the app the same settings-write rights as the shell.

Shizuku, which runs as shell uid 2000, is still needed for:
- Appops and runtime permissions.
- `pm disable-user`.
- Radios, through `cmd wifi`, `cmd nfc`, `cmd bluetooth_manager` and `cmd location`.
- `cmd netpolicy` and `cmd sensor_privacy`.
- Reading @hide keys that are not @Readable.

Samsung's strongest features (Auto Blocker, Theft protection, the 2G block, Advanced Protection) have no public keys, so they are Settings-only.

## Decision
The app detects four tiers at runtime and shows the current one in the UI header:

| Tier | How the user gets it | What it unlocks |
|------|---------------------|-----------------|
| `none` | Default | Reading public settings, listing packages, opening Settings screens |
| `write_secure_settings` | A guided, one-time `adb shell pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS` | Writing Global, Secure and System keys |
| `shizuku` | The Shizuku app is running and the user has granted permission | Appops, permissions, disabling packages, radios, netpolicy, sensor privacy, hidden reads |
| `settings_ui` | Always available | Opening the exact Settings screen; the user confirms the change |

The shared core defines the executor contract:
```kotlin
interface Executor {
    fun supports(mechanism: Mechanism): Boolean
    suspend fun read(control: Control): ReadResult   // Value(v) | Unknown(reason)
    suspend fun write(control: Control, value: String): WriteResult
}
```
`PrivilegeProvider` picks the executor for each control. If the required tier is missing, the toggle falls back to the control's `fallback`, usually a Settings intent.

Rules from the research:
- **Use `cmd` for radios.** Writing `wifi_on`, `bluetooth_on` or `airplane_mode_on` doesn't change the radio.
- **Setup flow:** Auto Blocker can block USB ADB. The setup screen therefore guides the user through wireless-debugging pairing, then tells them to turn wireless debugging off again.
- **Never switch off ADB from inside the app**, because that kills Shizuku. Turning ADB off is shown as the user's final manual step.
- **Treat UserManager restrictions as normal results.** They can block the less-safe value of a key, so a rejected write is reported, not treated as an error.

## Consequences
- The same catalogue works at every tier and degrades honestly.
- Shizuku code is isolated in `:android:privilege`, so replacing it later touches one module.

## Update (M2)
- The manifest declares `WRITE_SECURE_SETTINGS` (with `tools:ignore="ProtectedPermissions"`) so the one-time `pm grant` works. The setup screen shows the command for the installed package id, and how to revoke it.
- M2 uses a narrower synchronous contract, `SettingsAccess` (read plus run of a validated argv), instead of the general `Executor` interface above. The general interface and `PrivilegeProvider` arrive with the M3 executors, which need more than settings.

## Update (M3)
- Shizuku-API 13.1.5 (`api` + `provider`) lives in `:android:privilege` only (`ShizukuAccess`). Commands run through Shizuku's `newProcess`, called by reflection because API 13 made it private. A UserService would add a second process and AIDL for the same argv-only call. If a later Shizuku removes `newProcess`, move to a UserService inside `:android:privilege`.
- As in M2, the contract is narrower than `Executor`: `ShellRunner` (core) runs an argv; `ShellExecutor` (`:android:executors`) re-checks every argv with `ShellAllowlist.parse` (allowlist + deny list) right before it spawns, and never uses a shell string.
- `ShellChangeManager` (store) snapshots, writes, reads back and undoes `package`, `appop`, `permission` and `netpolicy` controls in the same snapshot store as settings. Controls without a `pkg` apply to an app the user names; their snapshot id is `<control>@<package>`.
- New allowlisted reads: `pm list packages -U|-d --user 0 <pkg>`, `dumpsys package <pkg>`, `cmd netpolicy list restrict-background-blacklist`. Writes whose first argument is a package (now including `appops set`) are refused for deny-listed packages. Shizuku itself is on the deny list.
- At tier `shizuku`, Setup can grant the app WRITE_SECURE_SETTINGS through Shizuku, so settings writes need no computer.
- The camera and microphone kill switches (`sensor_privacy`) are applied, read back and undone at this tier. Undo uses the new verbs `cmd sensor_privacy disable 0 camera|microphone`. Read-back parses the software toggle (`toggle_type=1`) for user 0 from `dumpsys sensor_privacy`, where `state_type` 1 means on and 2 means off. When a sensor has no entry, it was never turned on. Output in any other format is treated as unreadable, so nothing is written. The format was checked on an Android 16 (SDK 36) emulator. Confirm it on One UI before marking these controls verified. Radios in the catalogue are still Settings intents.
- `ShellExecutor` does not use `Process.waitFor(timeout)`. Its default implementation polls `exitValue()` and expects `IllegalThreadStateException`, but Shizuku's remote process throws `IllegalArgumentException`, so every command failed. The executor blocks on `waitFor()` on a worker thread instead, bounded by `Future.get(timeout)`, and drains stdout and stderr on their own threads.
- Tested on an emulator with Shizuku 13.6.0 started over adb:
  - debloat (disable package), permission revoke and both kill switches applied and read back, and Undo all restored them;
  - the Setup grant button worked;
  - an app-op the app doesn't declare (`SYSTEM_ALERT_WINDOW` on Chrome) is correctly reported as rejected.
