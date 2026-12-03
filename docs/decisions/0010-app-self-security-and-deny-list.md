# 0010. App self-security and deny list

Status: Accepted · Date: 2026-12-01

## Context
An app that holds WRITE_SECURE_SETTINGS and shell-level access through Shizuku is a high-value target. One bad catalogue entry could brick the phone, lock out the owner or break OTA updates.

## Decision
**The app's own attack surface**
- No INTERNET permission. Updates come from GitHub Releases, which the user installs manually (ADR 0013).
- No exported components except the launcher activity.
- Shell commands are built only from a fixed allowlist of verb templates compiled into the app:
  - `settings get|put|delete`
  - `pm disable-user --user 0` / `pm enable` / `pm revoke` / `pm grant` / `pm set-permission-flags`
  - `cmd appops get|set`
  - `cmd netpolicy`
  - `cmd wifi|nfc|bluetooth_manager|location|sensor_privacy` (listed sub-verbs only)
  - `dumpsys` (read only)

  Arguments are checked against strict regexes for package names, keys and values. Catalogue data can never supply a raw command.
- The catalogue ships inside the APK and is signature-protected along with it. No catalogue is loaded at runtime from external storage.
- `android:allowBackup="false"`. The snapshot store is internal-only.
- Release builds run R8, keep no debug logging and do not log setting values.

**Hard deny list (enforced in code, overriding both catalogue and brand)**
- **Packages that must never be disabled:**
  - Lock and Knox: `com.samsung.android.kgclient`, Knox core and keychain, `com.samsung.android.ucs.agent.boot`, `rampart` (Auto Blocker).
  - Security and recovery: `sm.devicesecurity`, `fmm` (Find My Mobile).
  - Updates: OTA (`wssyncmldm`, `soagent`), `configupdater`.
  - System and setup: setup wizards, SystemUI, Settings.
  - Google and accounts: Play Store, Play Services and GSF, Samsung Account.
  - Telephony and IMS.
  - Connectivity and input: `softap.resources`, `nsflp2`, the Samsung keyboard (`honeyboard`).
  - Packages that crash-loop when disabled: `diagmonagent` (use the Settings toggle instead), `scpm`.
- **Settings keys that must never be written:** `device_provisioned`, `user_setup_complete`, `secure_frp_mode`, `hidden_api_policy*`, package-verifier keys, any `device_config` flags, and raw radio state keys (`wifi_on`, `bluetooth_on`, `airplane_mode_on`).
- **Actions:**
  - Never run `pm uninstall` without `--user 0`. Debloating uses `disable-user` only.
  - Never mass-reset appops.
  - Never disable ADB from within the app.
  - Never grant accessibility or notification-listener access to any app. A shell write would bypass Android's restricted-settings protection, which is a known malware technique.

A unit test asserts that no catalogue entry or bundle in any brand touches an item on the deny list.

## Consequences
- The app is safe by construction, and a malicious or broken catalogue PR fails CI.
- Some aggressive debloating is deliberately impossible.
- Every PR runs `/security-review`.

## Update (P1 fixes, 2026-12-03)
- `dumpsys` is allowlisted for `sensor_privacy` only, the one service the app parses. The earlier `^[a-z_]{2,40}$` pattern would have allowed `dumpsys account` or `notification`. A new service name needs its own entry and parser.
- New permission `QUERY_ADVANCED_PROTECTION_MODE` (normal, granted at install), declared in `android/executors`' manifest, where it is used, and merged into the app. It lets the app read whether Android 16 Advanced Protection is on through `AdvancedProtectionManager`, and nothing else. `android.advanced-protection` is now an `info` control with a Settings fallback; on Android 15 and earlier the read returns nothing and the control is hidden by `minOs` anyway.

## Update (M3b app lock, 2026-12-03)
`androidx.biometric` merges two normal permissions, both granted at install: `USE_BIOMETRIC` and `USE_FINGERPRINT` (the deprecated pre-Android 9 name, declared by the library). It adds no components. Both permissions are used only for the optional app lock (ADR 0018).

## Update (M3c background check, 2026-12-03)
New permission: `POST_NOTIFICATIONS`. It is a runtime permission on Android 13+, requested only when the user turns on a notification (ADR 0018). WorkManager is the recorded exception in ADR 0018, which lists the four permissions and two permission-guarded exported components it merges. Every other "no exported components" rule here still applies. There is still no `INTERNET` permission.

## Update (M6 export and import, 2026-12-03)
- Files go through the Storage Access Framework (`CreateDocument`, `OpenDocument`). No storage permission and no new components. The picker is another app's screen, so the lock gets its grace first.
- **Import is a new input boundary.** `Profiles.import` (`:shared:core`) refuses a file over 256 KB (read capped, never loaded whole), any unknown field (strict JSON), another `format`, a newer `version`, or more than 1000 controls. Each entry must name a control shown on this phone that the app itself can write, outside the deny list. A `value` must be one of that control's `options`, and `ChangeManager` checks it again when writing. Invalid ids and setting names are never echoed back.
- **A profile can only strengthen.** Controls are previewed as a bundle ("Imported profile") and applied only from there, through the usual gate. App settings come from a fixed list (no lock, lock time, background check or notifications), can't turn a protection off, and can't change a brand-locked or brand-hidden setting. A brand may hide Export and Import (`profiles` row).
- The import is kept in memory only, and the Markdown audit report lists checks and statuses, never values read from the phone.
- Review follow-up (2026-12-03): each import gets its own preview id, so a preview left open from an earlier import can't apply a later one; the dialog lists every app setting with its new value; more than 50 settings entries refuse the file; left-out entries are logged as one capped warning. App settings in a profile: everything in `Profiles.importableSettings`, which includes the check interval (`check_every`) but not turning the check on.
