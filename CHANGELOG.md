# Changelog

All notable changes are listed here. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- Screenshots in the README, a security policy (`SECURITY.md`), a contribution guide (`CONTRIBUTING.md`), and issue and pull request templates.

## [1.0.1] - 2026-12-03

The 1.0.0 release, published earlier the same day as `org.hardening.app`, was withdrawn; its tag can't be reused. 1.0.1 is the first release under the new name.

First stable release of **Sams Android Security** (`com.sams.androidsecurity`; "Sams Security" on the home screen). Android 11+ (tested on a Samsung Galaxy S24 FE, One UI 8.5, Android 16). Offline: the app has no internet permission.

### Added

- **Audit.** Reads 180 security and privacy settings and shows which are hardened, which are not, and which you need to check yourself. Covers the lock screen, debugging and installs, app permissions, preinstalled apps, radios and Wi-Fi, DNS and VPN, sensors and telemetry, Android protections, Samsung protections and account checklists.
- **Fix with one switch.** Writes settings with `WRITE_SECURE_SETTINGS` or Shizuku and reads them back to confirm. When only Android's Settings app can make a change, the switch opens the right Settings page.
- **Shizuku.** A setup wizard, an access status page, and an allowlisted shell executor for per-app permissions, app ops, debloat and radios, with a deny-list guard.
- **Bundles.** Recommended, Maximum, Privacy, Debloat (safe) and Stop background scanning, each with a preview before anything changes.
- **Undo.** Every change is saved first. Undo one change, a bundle or everything, or go back to a restore point. A history screen lists every change.
- **Drift checks.** An optional background check notices when a change no longer holds, for example after an OS update, and warns about old security patches. Settings groups it as how often it runs and which notifications to send.
- **App lock.** Optional biometric or screen-lock protection, with a confirmation before changes are applied.
- **Data.** Profile export and import (imports can only strengthen settings), a Markdown audit report, a RethinkDNS domain blocklist export, and the app and audit logs with a retention setting.
- **Translations ready.** All app text lives in `strings.xml`.
- **Signed releases.** CI builds and signs each release from a tag, checks the v3 signature, and publishes SHA-256 checksums. Signing secrets are kept per brand in a GitHub Environment. Obtainium can follow the releases.
- **Rebrandable.** The app name and home-screen label come from the brand file, and the package ID and link scheme from `gradle.properties`, so a rename needs no code change.
- **Licence.** Released under the MIT licence.

[Unreleased]: https://github.com/sam-ash-cy/sams-android-security-platform/compare/v1.0.1...HEAD
[1.0.1]: https://github.com/sam-ash-cy/sams-android-security-platform/releases/tag/v1.0.1
