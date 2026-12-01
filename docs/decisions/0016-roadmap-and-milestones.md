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
| **M6 White-label and release v1.0** | Brand flavor generator, a second sample brand, signed release CI, a README with checksums, Obtainium instructions | `v1.0.0` is on GitHub Releases with verified signatures |
| **M7 iOS (proposed)** | Shared XCFramework, SwiftUI shell, `info`/`intent`/`profile` mechanisms | See ADR 0012 |

Backlog after v1:
- A DISA STIG and CIS mapping view.
- Exportable audit reports (Markdown or PDF).
- A Quick Settings tile for the mic and camera kill switches.
- A scheduled re-audit through WorkManager, with no network.
- More OEM catalogues, such as Pixel and OnePlus.
