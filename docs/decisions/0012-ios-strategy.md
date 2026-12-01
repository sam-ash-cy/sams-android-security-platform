# 0012. iOS strategy

Status: Proposed (not started) · Date: 2026-12-01

## Context
iOS gives apps no shell, no settings writes, no way to disable packages and no app-op control. There are only a few deep links into Settings (`App-prefs:` is private and can be rejected at review), plus some read APIs.

Configuration profiles (`.mobileconfig`) can set some controls when the user installs the profile, without MDM: DNS-over-HTTPS, Wi-Fi, VPN, and some restrictions that only apply to supervised devices.

## Decision
When iOS starts:
- **Reuse:** the `shared/*` KMP modules (catalogue, engine, store) compiled as an XCFramework, with an `ios/` SwiftUI shell built on the same design tokens (ADR 0009).
- **iOS control types:**
  - `info`: audit through public APIs, such as passcode set (`LAContext`), biometrics, Lockdown Mode (no API, so the user confirms), and OS version.
  - `intent`: open Settings (`UIApplication.openSettingsURLString`) plus a short step-by-step guide, which the user confirms.
  - `profile`: generate a signed `.mobileconfig` for DNS and other profile-capable controls. The user installs it in Settings.
- **Catalogue:** iOS controls go in the same files with `"platforms": ["ios"]` (for example Lockdown Mode, Stolen Device Protection, USB Accessories while locked, Advanced Data Protection and Significant Locations).
- **Distribution:** TestFlight or the App Store. Sideloading is not practical for most users.

## Consequences
- The iOS app is honestly a checklist plus a profile generator, not a toggler, and the UI must make that clear.
- Nothing in `shared/*` may assume shell access. That is enforced by the module boundary (ADR 0004).
- Work needs a Mac and an Apple developer account, so it is deferred until the Android v1 ships.
