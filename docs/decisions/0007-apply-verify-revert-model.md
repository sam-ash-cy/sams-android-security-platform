# 0007. Apply, verify, revert model

Status: Accepted · Date: 2026-12-01

## Decision
Every write goes through five steps:
1. **Snapshot:** save the current value (or package or appop state) to the local store with the control id, a timestamp and the OS build fingerprint.
2. **Write:** apply the change through the executor.
3. **Read back:** check the result after a short delay.
   - Mark the control `Verified` only if the value read back matches `hardened`.
   - One UI silently rejects some keys. When that happens, show "Rejected by system" and flip the toggle back.
4. **Revert:** restore the snapshot with `settings put`, `pm enable`, or `appops set` back to the old mode. "Undo all" replays the snapshots newest first.
5. **Re-audit:** run on app start and whenever the build fingerprint changes. OTA updates can re-enable packages and reset keys.

For Settings-only controls the app stores the user's confirmation with a timestamp. After an OS update the item shows as "Confirm again".

The app must never run a mass reset, such as `appops reset` across all packages or bulk `pm` operations.

The store can export and import its data as JSON, so a hardened profile can move between devices. The file contains control ids and values only, with no personal data.

## Consequences
- Every toggle can be undone, and the UI never claims a state it hasn't read back.
- The snapshot store is the app's only persistent data.

## Update (M2)
- Writes use the `settings put|delete` argv from `SettingCommands` (shared core), which goes through `ShellAllowlist.argv()` and the deny list. The tier `write_secure_settings` executor (`SettingsWriter`) re-parses and re-validates that argv, then writes through `Settings.*.putString` or the provider's delete call. No shell is spawned.
- The snapshot is written to `filesDir/snapshots.json` (`FileSnapshotStore`, atomic rename) before each write. An unreadable file is renamed aside, never deleted.
- A change is refused before any write if the current value could not be restored through the allowlist (for example, it contains a character the value regex rejects).
- Read-back waits 400 ms after each write, so system listeners that reset a key can act first. It reads through the provider's `GET_<namespace>` call: `Settings.*.getString` can return a stale value from its in-process cache, and a plain table query doesn't follow keys moved between tables. A mismatch is reported as "Rejected by system" only when a fresh read confirms the old value is back; otherwise the change stays pending so Undo can still restore it.
- Android won't delete System keys. When a System key is unset, Undo restores the control's `default`; a control without one is not applied.
- Value to write: the single exact `hardened` value, or the bound of a range (`<=60000` writes `60000`). Controls that list several exact values (`dns.private-dns-mode`, `dev.http-proxy-off`) are not written by the app, because it can't know which value the user wants; they fall back to Settings.
- History shows apply, undo and rejected events. "Undo" restores the original value from the first pending snapshot, even after repeated applies.
- A key the app is not allowed to read (a hidden key, `SecurityException`) is never written, because it can't be verified or undone. On the emulator this affects `data_roaming` and `lockscreen_show_controls`; they need Shizuku-tier reads (M3).

## Update (M5)
- A bundle preview plans each control before anything changes (`BundlePlanner`): apply, already hardened, or skipped with a reason (not on this device, needs access, needs Shizuku, change in Settings, audit only, export the list). Apply writes each control through `ChangeManager`, so every write keeps its own snapshot and read-back. A bundle's Undo restores pending changes to its controls, newest first; changes to other controls are left alone. "Undo all" is unchanged.
- Bundles apply Shizuku-tier controls with a fixed target (packages, sensors, app-ops with a package) through M3's `ShellChangeManager` when Shizuku is ready. Per-app controls are skipped with "choose the app on its page". Settings keys still need the app's own secure settings grant, even at tier `shizuku`.
- Blocklists are exported as text (copy or the share sheet); the app keeps no INTERNET permission. Private DNS hostnames are shown for the user to type, never written, and a hostname set in Private DNS is flagged as overriding a DNS-filtering VPN.
- Deferred from the M5 roadmap row: profile export and import (moved to M6 or later).
## Update (restore points and app log)
- A restore point is a `checkpoint` entry in the snapshot history, with a label. One is saved before each bundle, and the user can save one from the Audit log. Restoring puts every control changed after it back to the `before` of its first later change. Settings writes are recorded as `restore` snapshots first, so a restore can itself be undone; Shizuku changes go back through `ShellChangeManager.revert`.
- After every audit, the app compares each pending change with the phone. A setting that no longer holds the value the app wrote (reset by Android, an update, or the user in Settings) is logged once as "changed back outside this app".
- The app log (`events.json`, app-internal, newest 500 kept) holds only problems: rejected or failed changes and undos, partly failed restores, settings changed back, failed audits, a restore point or history entry that couldn't be saved, a bundle that stopped part way, a failed Shizuku grant, and a Settings or share screen that couldn't be opened. The same problem twice in a row is logged once. A change that can't be saved to the history is reported as a failure, never a crash. Successful changes stay in the Audit log only. While unseen problems exist, every page shows a banner linking to the log.
## Update (platform coverage M1b, 2026-12-03)
- The audit reads Shizuku-tier controls with a fixed target while Shizuku is ready: preinstalled packages (`pm list packages`) and the camera and microphone kill switches (`dumpsys sensor_privacy`). It uses `ShellChangeManager.state`, which runs read verbs only. A package that is disabled or not installed passes; an enabled one fails. Kill switches are on-demand, so their state is reported as information and not scored.
- While Shizuku isn't running these controls show "Not checked: Shizuku not running" and are left out of the score. Per-app controls (app-ops, permissions, background data with no fixed app) are never read by the audit, because no app has been chosen.
- The drift check after each audit now covers Shizuku changes too. A Shizuku change is compared only while Shizuku can read it; an unreadable state is "not checked", never "changed back".
## Update (platform coverage M2, 2026-12-03)
- The app stores the build fingerprint in its preferences (`build_fingerprint`). On the first start after it changes, it logs "Android was updated" at info level (no banner). The audit runs on every start and every return to the app, so no separate re-audit is needed; the drift check then logs any change the update reset.
- Settings-only controls (an `intent` mechanism, or `info` with no source) show "I've changed it in Settings" on their page. A confirmation is stored per control as `<epochMs>|<fingerprint>` in the app-internal `confirmations` preferences file. While the fingerprint matches, the control reads "You confirmed you changed this in Settings". After an OS update it reads "Confirm again: Android was updated since you confirmed this", with a "Confirm again" button. "Not changed after all" clears it.
- Confirmations never change the score: these controls stay "check yourself", because the app only scores what it has read.

## Update (bundle undo scope, 2026-12-03)
- `Snapshot` has an optional `bundleId`. `BundleRunner.apply` sets it on each APPLY snapshot a bundle writes; changes made on a control's page leave it null.
- A bundle's Undo now restores only pending changes with its own `bundleId`. Before this it restored every pending change to the bundle's controls, including ones made by hand. Those stay for the control's page or the audit log's Undo and Undo all.
- If a bundle writes a control that already had a pending change made by hand, the hand change stays pending (it holds the original value), so bundle Undo leaves that control alone.
- Files written before this have no `bundleId` and load as null (`ignoreUnknownKeys` and a default). An older build reading a newer file ignores the field.
- Each import gets its own bundle id (`profile-<epochMs>`), so a later import's preview can't undo an earlier one's changes.
