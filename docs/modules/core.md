# Module: core (`:shared:core`)

The shared domain model and the pure rules every other module builds on: controls, tiers, the deny list, the shell allowlist, scoring and the app's own settings rules.

## What it owns
- The catalogue model: `Control`, `Mechanism` (one case per mechanism type), `Tier`, `Risk`, `Confidence`, `Namespace`, `ControlFile`, `Bundle`, `Brand`, `Accent`, `DomainListFile`.
- The read-only audit: `StateSource`, `Evaluator`, `Finding`, `Status`, `Score`, `ShellState`.
- Command safety: `DenyList`, `ShellAllowlist`, `SettingCommands`, `ShellCommands`. Every argv in the app is built here, so catalogue data can never supply a raw command.
- Executor contracts: `SettingsAccess` (tier `write_secure_settings`) and `ShellRunner` (tier `shizuku`).
- Rules with no platform code, kept here so they can be tested off-device: `AppSettings` (keys, defaults, brand `violations`), `AppLock`, `Confirmations`, `BackgroundChecks`, `DomainRules`, `ValueText`.

## What it does not own
- Loading or validating catalogue files. That is `:shared:catalogue`.
- Snapshots, undo and the app log. That is `:shared:store`.
- Any Android or iOS API. ADR 0004 forbids platform imports in `shared/*`; Android implements the interfaces in `:android:executors`.

## Depends on / used by
- Depends on: `kotlinx-serialization-json` only.
- Used by: `:shared:catalogue` and `:shared:store` (both as `api`), `:android:executors`, `:android:privilege`. `:android:app` gets it through catalogue and store.
- Kotlin Multiplatform with a single `jvm()` target. Code lives in `commonMain`; tests in `jvmTest`.

## Key types and entry points
Package `sams.security.core`.
- `Control`, `Mechanism`: the JSON shape of a catalogue entry (see [catalogue-data](catalogue-data.md)).
- `Evaluator.evaluate(controls, source)` returns one `Finding` per control. `Evaluator.score` gives pass / (pass + fail).
- `Evaluator.knownFacts`: the only `info.source` facts allowed besides `setting:<ns>:<key>`. A platform `StateSource` must answer them.
- `DenyList.check(control)`: every executor calls it before a write. `DenyList.violation` is also used by catalogue validation.
- `ShellAllowlist.argv` / `ShellAllowlist.parse`: build and re-check an argv from a named verb. Unknown verbs and bad arguments throw.
- `SettingCommands.put|delete|restore`, `hardenedValue`, `unwritableReason`: the only way to build `settings` writes.
- `ShellCommands`: targets (`ShellTarget`, `ShellKind`), read and write argv, and output parsers for package, app-op, permission, netpolicy and sensor controls.
- `AppSettings.violations(brandSettings)`: a brand may raise a security default, never lower it.
- `AppLock`: in-memory lock state, so a new process always starts locked.
- `Profiles.export` / `encode` / `import`: the profile file (`format` `hardening-profile`, `version` 1). Import checks an untrusted file and returns an `ImportedProfile` (a bundle, picked options, app settings, rejected entries); it can only strengthen (ADR 0010 Update M6).

## How to test
```sh
./gradlew :shared:core:jvmTest
```
Tests cover the evaluator, deny list, domain rules, value text, confirmations, app settings, app lock and background checks.

## Related ADRs
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0005 Control catalogue as data](../decisions/0005-control-catalogue-as-data.md)
- [0006 Privilege tiers and executors](../decisions/0006-privilege-tiers-and-executors.md)
- [0007 Apply, verify, revert](../decisions/0007-apply-verify-revert-model.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)
- [0018 App settings and onboarding](../decisions/0018-app-settings-and-onboarding.md)

Note: ADR 0006 sketches a general `Executor` interface and a `PrivilegeProvider`. Neither exists. The code uses the narrower `SettingsAccess` and `ShellRunner` contracts, as the ADR's M2 and M3 updates record.
