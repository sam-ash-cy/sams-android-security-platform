# Module: executors (`:android:executors`)

Android implementations of the core read and write contracts: settings reads and writes, platform facts, and the argv-only shell runner.

## What it owns
- Reading public settings and platform facts for the audit (tier `none`).
- Writing settings through the app's own `WRITE_SECURE_SETTINGS` grant (tier `write_secure_settings`). No shell is spawned.
- Running allowlisted commands as the shell user (tier `shizuku`), given a process spawner.
- The `QUERY_ADVANCED_PROTECTION_MODE` permission, declared here where it is used and merged into the app.

## What it does not own
- Building commands or deciding what to write. Argv comes from `SettingCommands` and `ShellCommands` in `:shared:core`.
- Snapshots, read-back policy and undo (`:shared:store`).
- Shizuku itself. `ShellExecutor` takes a spawn function; the app passes `ShizukuAccess::newProcess` from `:android:privilege`.
- Opening Settings screens. The app does that from the control page.

## Depends on / used by
- Depends on: `:shared:core`. Tests use JUnit.
- Used by: `:android:app` (only `AppContainer` imports it, so screens never call an executor directly).
- Android library, `minSdk` 30, `compileSdk` 36.

## Key types and entry points
Package `sams.security.executors`.
- `AndroidStateSource`: the `StateSource` for the audit. Reads settings and answers the facts in `Evaluator.knownFacts` (screen lock, patch age, WebView package, NFC, device admins, Advanced Protection) and `hasFeature`. Never writes.
- `SettingsReader`: tier-none reads of a `setting` mechanism.
- `SettingsWriter`: the `SettingsAccess` implementation. `run(argv)` re-parses the argv with `SettingCommands.parse`, so the allowlist and deny list are checked again before any write. `read` calls the provider's `GET_<namespace>` directly, because `Settings.*.getString` can return a stale cached value right after a write. It waits briefly after a write so system listeners that reset a key act before the read-back.
- `ShellExecutor`: the `ShellRunner` implementation. It re-checks every argv with `ShellAllowlist.parse` right before it spawns, and never uses a shell string. It drains stdout and stderr on their own threads and bounds the wait with a timeout, because `Process.waitFor(timeout)` fails on Shizuku's remote process (ADR 0006, M3 update).

## How to test
```sh
./gradlew :android:executors:testDebugUnitTest
```
`ShellExecutorTest` covers running an allowlisted argv as-is, stderr and exit codes, refusing anything off the allowlist without spawning, and timeouts. The settings classes need a device; there are no unit tests for them.

## Related ADRs
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0006 Privilege tiers and executors](../decisions/0006-privilege-tiers-and-executors.md)
- [0007 Apply, verify, revert](../decisions/0007-apply-verify-revert-model.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)

Note: ADR 0004 lists separate Settings, Shell, Package, AppOps, Permission, NetPolicy and Intent executors. As built there are four classes: package, app-op, permission, netpolicy and sensor commands all run through `ShellExecutor`, and intents are opened by the app.
