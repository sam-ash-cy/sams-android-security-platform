# 0018. App settings page, brand settings and new manifest entries

Status: Accepted · Date: 2026-12-03

## Context
Until now the app stored one preference (`setup_offered`) and had no Settings page. Unverified controls were hidden with no way to show them, and the app's own protections (Recents, screenshots, overlays) weren't configurable. The planned additions also need new manifest entries, which ADR 0010 limits: `HIDE_OVERLAY_WINDOWS`, `POST_NOTIFICATIONS`, `androidx.biometric`, and WorkManager, whose merged manifest adds permissions and two exported components. This ADR records those decisions once, so the exceptions don't pile up unrecorded.

## Decision
**Settings page (M3a).** `Route.Settings`, reached from the overflow menu (between Setup and the logs) and an "App settings" row on About. There is no bottom bar or gear, per ADR 0017. It is built from the existing rows (`SectionHeader`, `ToggleRow`, `NavRow`, `DetailRow`), not `androidx.preference`.
- Values are stored in app-internal SharedPreferences (`settings` file) by `SettingsRepository`. The key names are stable, because they appear in brand files and a later export: `hide_in_recents` (on), `block_screenshots` (off), `block_overlays` (on), `show_experimental` (off), `auto_restore_point` (on), and `theme` (`system|light|dark`). The rules live in shared core (`AppSettings`).
- Hide in Recents uses `setRecentsScreenshotEnabled(false)` on Android 13+. On older versions it falls back to `FLAG_SECURE`, which also blocks screenshots. Block screenshots sets `FLAG_SECURE`. Block overlays calls `Window.setHideOverlayWindows` on Android 12+ and needs `HIDE_OVERLAY_WINDOWS`, a normal permission granted at install.
- Show experimental lists `unverified` controls, which the deny list still covers, and re-runs the audit. Restore point before a bundle controls the bundle's automatic restore point.
- The page also has: current access with "Check again" and "Open Setup"; Theme (no dynamic colour, per ADR 0009); version and a no-telemetry statement; and "Reset app settings", which asks for confirmation and doesn't undo device changes.

**Brand `settings` block.** `Brand.settings` holds `defaults`, `locked` and `hidden`. A brand may raise a security default but never lower one. A security setting can't be locked or hidden while it is off. The version, no-telemetry, Reset and access rows can never be hidden. `AppSettings.violations` checks these rules. `RepoCatalogueTest.everyBrandIsValid` fails CI on any violation, and at runtime a block with violations is ignored and logged. Locked rows are shown disabled, with "Set by <appName>".

**Approved, to be built in later milestones:**
- M3b: biometric app lock with `androidx.biometric`, and `MainActivity` becomes a `FragmentActivity`. The lock is off by default and labelled recommended. It uses `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` with no `CryptoObject`. "Ask again before changes" and "Confirm before applying" are also part of M3b. It needs an appsec review before merge.
- M3c: notifications are off by default. `POST_NOTIFICATIONS` is requested only when the user turns a notification switch on. Background checks use WorkManager.
- **WorkManager exception to ADR 0010.** WorkManager merges `RECEIVE_BOOT_COMPLETED`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `ACCESS_NETWORK_STATE` and two exported, permission-guarded components (its diagnostics receiver and a boot or reschedule receiver). These are accepted as a recorded exception. They are guarded by system permissions and carry no app data, and the app still has no INTERNET permission. M3c will list the exact merged entries from the merged manifest.

## Consequences
- ADR 0010's "no exported components except the launcher" now has one recorded exception (WorkManager, from M3c). Any other exported component needs its own ADR.
- Settings keys are part of the brand schema and the future export format, so renaming one is a breaking change.
- Deferred to later milestones: Show advanced controls (M7, which adds the "Caution" packages), Clear log and the other Data rows, and Export/Import (M6).

## Update (M3b, 2026-12-03)
**App lock, as built.**
- New settings keys, with these defaults:
  - `lock_app` (off, recommended)
  - `lock_after` (minutes: `0|1|5|15`, default `1`)
  - `ask_before_changes` (on)
  - `confirm_before_applying` (on)

  A brand may turn the lock on and lock it, but can't lock it off. The existing `AppSettings.violations` rules cover this.
- **Dependency:** `androidx.biometric` 1.4.0. `MainActivity` is now a `FragmentActivity`. The library merges two normal permissions, `USE_BIOMETRIC` and `USE_FINGERPRINT`, and no components. See the ADR 0010 Update.
- **Prompt:** `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` with no `CryptoObject` (`security/Biometrics.kt`). The copy says "fingerprint or screen lock" only when a strong biometric is enrolled.
- **Turning the lock on:** needs one successful prompt first. Without a screen lock the switch is disabled. A lock that is on (for example, forced by a brand) stays inactive until a screen lock exists, so it can never lock the user out.
- **State:** lives in memory only (`core/AppLock.kt`), so a new process always starts locked.
  - A rotation doesn't count as leaving the app.
  - "Immediately" locks as the app leaves the screen, so the first frame back is the lock screen.
  - The PIN fallback screen doesn't re-lock the app while a prompt is open.
  - A prompt with no result stops counting after 2 minutes.
  - A trip the app starts itself (Shizuku's permission dialog, a Settings page) gets 60 seconds once.
- **While locked:** the app's screens aren't composed. A `SaveableStateHolder` keeps the back stack's state. With the lock on, Recents hides the app's screen even when Hide in Recents is off.
- **Asking again (`ui/components/ChangeGate.kt`):**
  - With "Ask again before changes" on, the app asks again before a bundle apply, a bundle undo, a single undo, Undo all, Restore, and applying a picked value that isn't the hardened one. One unlock covers the next 60 seconds.
  - Lowering the app's own protections always asks again while the lock is on: turning any security setting off, changing Lock after, and Reset.
  - Applying a single hardened value only shows the "Confirm before applying" dialog.
- **Security review:** done before merge (appsec review plus code review). Findings and fixes are in the M3b test plan.

## Update (M3c, 2026-12-03)
**Background check and notifications, as built.** Every new setting is opt-in.

**New settings keys**
| Key | Default | Values |
|---|---|---|
| `background_check` | off | |
| `check_every` | `24` | `12`, `24`, `168` hours |
| `notify_drift` | off | |
| `notify_shizuku` | off | |
| `notify_old_patch` | off | |

The notification switches appear only while the check is on, because the check is the only thing that posts notifications. Brands can't hide the new `notification_permission` row.

**Worker**
- `work/BackgroundCheckWorker.kt` is a unique periodic job (`background-check`) with a battery-not-low constraint and no network constraint. `AppContainer` schedules it or cancels it to match the settings.
- It reads only. It waits up to 5 s for Shizuku's binder, runs `ChangeManager.checkDrift()` (which logs anything changed back), and hands the log and state to `core/BackgroundChecks`.
- `core/BackgroundChecks` decides what to report:
  - settings changed back since the last check;
  - Shizuku stopped after being ready;
  - a security patch more than 90 days old, reported once per patch level.
- What each check saw is kept in the `app` prefs. It moves on even while a notification is off, so turning one on later doesn't report an old backlog.

**Notifications** (`work/Notifier.kt`)
- One channel, "Settings checks", created on first use.
- Bodies name controls and counts, never values.
- `VISIBILITY_PRIVATE` with a public version, so the lock screen shows only "Open the app to see what was found."
- Nothing is posted unless the user has allowed notifications.

**Permission**
- `POST_NOTIFICATIONS` is requested only when a notification switch is turned on (Android 13+). The switch stays off if the user refuses.
- When notifications are blocked, a banner links to the app's notification settings.

**Battery**
- The Battery row shows whether the app is exempt from battery optimisation, and opens the app's own settings page.
- The app never asks for `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.

**WorkManager 2.11.0, merged manifest** (from `processDefaultDebugMainManifest`)
- Permissions:
  - `WAKE_LOCK`
  - `ACCESS_NETWORK_STATE`
  - `RECEIVE_BOOT_COMPLETED`
  - `FOREGROUND_SERVICE`
- Exported components, both permission-guarded:
  - `androidx.work.impl.background.systemjob.SystemJobService` (`BIND_JOB_SERVICE`)
  - `androidx.work.impl.diagnostics.DiagnosticsReceiver` (`DUMP`)
- Not exported:
  - `SystemForegroundService`
  - `ForceStopRunnable$BroadcastReceiver`
  - `RescheduleReceiver`
  - Room's `MultiInstanceInvalidationService`
- This is the exception recorded above. The app still has no `INTERNET` permission, so `ACCESS_NETWORK_STATE` reads state only and can't send anything.

## Update (platform coverage M4, 2026-12-03)
- First run opens the Setup wizard's Welcome page: "Check my phone" (read-only) or "I also want to fix settings". Either choice sets `setup_offered`; leaving without choosing shows it again next time.
- Shizuku is the default route because it needs no computer. The adb command stays as a collapsed "No Shizuku? Use a computer instead" section. Getting Shizuku opens Google Play, else its GitHub releases in a browser, so the app still has no `INTERNET` permission.

## Update (platform coverage M7, 2026-12-03)
- "Show advanced controls" (`show_advanced`, off) joins Changes, above "Show experimental controls". It lists the Caution debloat packages (ADR 0015 Update M7). A brand may set, lock or hide it.

## Update (platform coverage M6, 2026-12-03)
- Settings gains a **Data** section: Export profile, Import profile (a brand may hide both with the `profiles` row) and Save audit report. ADR 0010 Update M6 records the import rules. "Clear app log" is still not built.

## Update (log retention, 2026-12-03)
- **Keep logs for** (`log_retention`: 30, 90 default, or 365 days) under Data. Both logs are pruned at start and when it changes; the App log also keeps at most 500 entries and the Audit log 2,000. `LogRetention` (`:shared:store`) never drops a snapshot `pending()` returns, so Undo and drift checks are unaffected.
- **Clear app log** and **Clear audit log** (the brand's `clear_log` row hides both). Clearing the audit log keeps changes that can still be undone and drops restore points; with the lock on it always asks (Reauth.ALWAYS).
- Both logs show 50 entries per page with Newer/Older (`Paging`). The App log now loads off the main thread.

## Update (prompts across rotation, 2026-12-03)
- `LockController.attach` builds the `BiometricPrompt` in every `MainActivity.onCreate`, and the result goes to a callback the controller holds. androidx.biometric keeps a prompt that is showing across a rotation, but only reports its result to a prompt built for the new activity. Before this, a rotation during the prompt could lose the result, so the change didn't run or the lock screen didn't open. `detach` in `onDestroy` drops the prompt, so it never keeps an old activity alive.
- `ChangeGate` is now the screen's ViewModel. The "Confirm before applying" dialog, and the work a confirmed change starts (`gate.scope`), survive a rotation. The gate holds the current activity only through a weak reference. Control detail and Audit log keep their change message there too. The restore-point dialog is saved by the point's time.
- The lock screen's error message lives in `LockController.unlockError`, so a rotation keeps it.
