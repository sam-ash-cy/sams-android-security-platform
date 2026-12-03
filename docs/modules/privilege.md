# Module: privilege (`:android:privilege`)

Detects the app's privilege tier and is the only module that talks to Shizuku.

## What it owns
- Tier detection: `shizuku`, `write_secure_settings` or `none`.
- Shizuku state, its permission request, and starting processes as the shell user.
- The Shizuku dependency (Shizuku-API `api` and `provider`), approved in ADR 0003 for this module only.
- Manifest entries merged into the app:
  - a `<queries>` entry for `moe.shizuku.privileged.api`, so the app can tell "not installed" from "not running" under Android 11 package visibility;
  - `rikka.shizuku.ShizukuProvider`, exported but guarded by `INTERACT_ACROSS_USERS_FULL`, which only the system and shell hold. Shizuku hands its binder to the app through it.

## What it does not own
- What commands run. Callers must pass argv built by `ShellAllowlist.argv`; `ShellExecutor` in `:android:executors` re-checks it.
- Settings writes. Those use the app's own `WRITE_SECURE_SETTINGS` grant, even at tier `shizuku`.
- The `settings_ui` tier. It is always available, so nothing detects it.

## Depends on / used by
- Depends on: `:shared:core`, `kotlinx-coroutines-core` (as `api`, for `StateFlow`), Shizuku-API and Shizuku provider.
- Used by: `:android:app`. The app passes `ShizukuAccess::newProcess` to `ShellExecutor`, and a few screens read `ShizukuState`.
- Android library, `minSdk` 30, `compileSdk` 36.

## Key types and entry points
Package `sams.security.privilege`.
- `TierDetector.current()`: `SHIZUKU` when Shizuku is ready, else `WRITE_SECURE_SETTINGS` when the grant is held, else `NONE`. `canWriteSettings()` checks the grant on its own, because settings writes need it at every tier.
- `ShizukuAccess`: `start()` listens for Shizuku starting, stopping and permission answers; `refresh()`, `isReady()`, `requestPermission()`, and a `StateFlow` of `ShizukuState`. `openAppIntent()` and `getAppIntents()` (Google Play, then GitHub releases) give Setup the intents to open or install Shizuku; the app starts them, so this module needs no `INTERNET` permission.
- `ShizukuAccess.newProcess(argv)`: starts the argv as the shell user with no shell parsing. It calls Shizuku's `newProcess` by reflection, because API 13 made it private and a UserService would add a second process and AIDL for the same call. The method is looked up on first use, so a missing method can't crash app start.
- `ShizukuState`: `NOT_INSTALLED`, `NOT_RUNNING`, `UNSUPPORTED` (older than v11), `PERMISSION_NEEDED`, `PERMISSION_DENIED`, `READY`.

Keeping Shizuku here means replacing it later touches one module.

## How to test
There are no unit tests in this module yet. Its behaviour needs a device or emulator with Shizuku. The Gradle task, should tests be added, is:
```sh
./gradlew :android:privilege:testDebugUnitTest
```

## Related ADRs
- [0003 Tech stack](../decisions/0003-tech-stack-kotlin-multiplatform.md)
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0006 Privilege tiers and executors](../decisions/0006-privilege-tiers-and-executors.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)

Note: ADR 0004 says this module holds "WriteSecureSettings + Shizuku providers". As built it only detects the `write_secure_settings` grant; the writer is `SettingsWriter` in `:android:executors`. ADR 0010 allows no exported component except the launcher; `ShizukuProvider` is exported (permission-guarded) and no ADR records it as an exception.
