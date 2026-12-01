# sams-android-security-platform

A simple, offline Android app that **audits security, privacy and attack-surface settings and lets you toggle them** with one switch each. It targets Samsung One UI 8 / Android 16 first (Galaxy S24 FE), and the architecture supports white-labelling and a future iOS version.

Status: **planning**. No code has been written yet.

## How it works
- **Audit:** reads about 110 controls and compares each with its hardened value.
- **Toggle:** sets the control if the app has the access to, verifies it by reading it back, and lets you undo it. Controls that only Settings can change open the right screen for you to confirm.
- **Access tiers:**
  - None: read-only.
  - A one-time ADB grant of WRITE_SECURE_SETTINGS: hidden settings.
  - Shizuku: per-app permissions, debloating and radios.
- **Privacy:** no internet permission, no telemetry, no accounts.

## Docs
- [Architecture decisions](docs/decisions/README.md): stack, modules, privilege model, white-labelling, iOS, distribution and roadmap.
- Research:
  - [Android security toggle catalogue](reports/Android%20security%20toggle%20catalogue.md): the full control list.
  - [Samsung audit app advanced controls](reports/Samsung%20audit%20app%20advanced%20controls.md).
  - [Samsung S24 FE hardening](reports/Samsung%20S24%20FE%20hardening.md).
- Raw research notes are in `research_notes/`.
