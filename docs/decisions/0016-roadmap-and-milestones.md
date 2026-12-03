# 0016. Roadmap and milestones

Status: Accepted · Date: 2026-12-01

Each milestone ends with tests passing, `/security-review`, and a tagged pre-release.

| Milestone | Scope | Done when |
|-----------|-------|-----------|
| **M0 Scaffold** | Gradle KMP project, the modules from ADR 0004, version catalog, monochrome theme, CI (lint, unit tests, build), JSON schema, empty catalogue, default brand | `./gradlew build` passes in CI, and an APK installs and opens |
| **M1 Read-only audit** | Catalogue loader, `setting`/`intent`/`info` mechanisms, Overview and Category screens, about 30 controls | The S24 FE shows correct states for all 30 controls at tier `none` |
| **M2 Write and revert** | WRITE_SECURE_SETTINGS setup screen, snapshot store, verify by reading back, Undo and Undo all, History screen | Every W control applies, verifies and reverts on the device |
| **M3 Shizuku** | `:android:privilege` Shizuku provider; shell, appop, permission, package and netpolicy executors with the allowlist; deny-list guard | Per-app permissions, debloat and radios work and revert, with deny-list tests green |
| **M4 Samsung discovery** | `tools/settings-diff` and `tools/settings-activities`, plus verified Samsung deep links and keys | Each Samsung control has a confirmed deep link, and any key found is promoted per ADR 0011 |
| **M5 Bundles and blocklists** | Bundles with a preview, RethinkDNS blocklist export, the Private DNS lint, profile export and import | Applying "Maximum" on a fresh device works, and Undo all restores it |
| **M6 White-label and release v1.0** | Brand flavor generator, a second sample brand (removed before release, see ADR 0008), signed release CI, a README with checksums, Obtainium instructions | `v1.0.0` is on GitHub Releases with verified signatures |
| **M7 iOS (proposed)** | Shared XCFramework, SwiftUI shell, `info`/`intent`/`profile` mechanisms | See ADR 0012 |

Backlog after v1:
- A DISA STIG and CIS mapping view.
- Exportable audit reports (Markdown or PDF).
- A Quick Settings tile for the mic and camera kill switches.
- A scheduled re-audit through WorkManager, with no network.
- More OEM catalogues, such as Pixel and OnePlus.

## Update (P1 fixes, 2026-12-03)
- M3's "radios work and revert" is not met: `cmd nfc`, `cmd wifi`, `cmd bluetooth_manager` and `cmd location` syntax is unconfirmed on One UI 8.5, so no radio is written through Shizuku. `radio.nfc-off` now reads NFC through `NfcAdapter.isEnabled` and is changed in Settings (tier `settings_ui`). `sensor.location` is report-only and changed in Settings. The `nfc.state`, `location.set`, `wifi.*` and `bluetooth.state` verbs stay allowlisted but unused until a device check confirms their syntax.
- `install.device-admins` reads its list from `DevicePolicyManager.getActiveAdmins` (no permission) and is no longer hidden as `unverified`.
- A catalogue test now requires that tier `shizuku` is never used for `intent` or `info` controls, and that the controls ADR 0015 names exist.
## Update (platform coverage M1b and M2, 2026-12-03)
- M1b: the audit reads packages and kill switches through Shizuku while it runs, and the drift check covers Shizuku changes (ADR 0007). Advanced Protection is read through `AdvancedProtectionManager` (ADR 0010). Test plan: `docs/test-plans/platform-coverage-m1b-m2.md`.
- M2: "Confirm again" for Settings-only controls after an OS update, and an "Android was updated" log entry (ADR 0007).
- Next: M3 (in-app Settings page, ADR 0018) starts only after review of M1a–M2.
