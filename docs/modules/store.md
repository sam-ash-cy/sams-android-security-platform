# Module: store (`:shared:store`)

Applies, verifies and undoes changes, and keeps the only persistent history: snapshots, restore points and the app log.

## What it owns
- The apply, read back, revert flow of ADR 0007, for settings and for Shizuku-tier controls.
- The snapshot history, including restore points (`CHECKPOINT`) and restores.
- Drift detection: changes that Android, an update or the user put back outside the app.
- Bundle planning and bundle apply/undo.
- The app log of problems (`EventLog`).

## What it does not own
- Building or checking commands. Every argv comes from `SettingCommands` or `ShellCommands` in `:shared:core`.
- Running commands. It calls the `SettingsAccess` and `ShellRunner` interfaces; `:android:executors` implements them.
- Deciding the device's tier or which controls are visible. The app passes those in.

## Depends on / used by
- Depends on: `:shared:core` (as `api`), `kotlinx-serialization-json`.
- Used by: `:android:app`.
- Kotlin Multiplatform, `jvm()` target only. The interfaces are in `commonMain`; the file-backed implementations are in `jvmMain`.

## Key types and entry points
Package `sams.security.store`.
- `ChangeManager`: settings changes. `apply`, `revert`, `revertAll` ("Undo all", newest first), `createRestorePoint`, `restoreTo`, `checkDrift`. The snapshot is stored before any write, and a change it could not undo is refused.
- `ShellChangeManager`: the same flow for package, app-op, permission, netpolicy and sensor controls. `state(control)` is read-only and feeds the audit.
- `ChangeResult`: `Verified`, `Rejected` (the system kept another value; the old one was put back) or `Failed`.
- `SnapshotStore`, `Snapshot`, `SnapshotKind` (`APPLY`, `REVERT`, `REJECTED`, `CHECKPOINT`, `RESTORE`). `pending()` gives the changes that can still be undone.
- `InMemorySnapshotStore` for tests; `FileSnapshotStore` for the app. It writes one JSON file through a temp file and an atomic rename. An unreadable file is moved aside, never deleted, because undo depends on it.
- `EventLog`, `LogEntry`, `LogLevel`; `FileEventLog` keeps the newest entries in one JSON file. A broken log is replaced, since nothing depends on it to undo.
- `LogRetention`: age and count limits for both logs. `prune(now, maxAgeMs)` and `clear()` on both stores. The audit history never drops a snapshot `pending()` returns, so Undo still works after pruning or clearing.
- `BundlePlanner.plan(...)` returns a `BundleStep` per control: apply, already hardened, or skipped with a reason. Nothing touches the device.
- `BundleRunner.apply(steps, title, bundleId)` writes each step through `ChangeManager`, tagging each APPLY snapshot with `bundleId`, and makes a restore point first. `undo(bundleId)` and `undoable(bundleId)` cover only pending changes with that tag, so a change made by hand to the same control is left alone.

## How to test
```sh
./gradlew :shared:store:jvmTest
```
Tests use fake devices: a settings map that can silently refuse keys, and a fake shell that answers `pm`, `cmd appops`, `cmd netpolicy` and `dumpsys sensor_privacy` the way Android does.

## Related ADRs
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0006 Privilege tiers and executors](../decisions/0006-privilege-tiers-and-executors.md)
- [0007 Apply, verify, revert](../decisions/0007-apply-verify-revert-model.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)
- [0018 App settings and onboarding](../decisions/0018-app-settings-and-onboarding.md)

Note: ADR 0004 describes "expect/actual file storage". The code uses plain interfaces with `jvmMain` implementations instead. Profile export and import (ADR 0007) are not built yet.
