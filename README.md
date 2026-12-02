# sams-android-security-platform

A simple, offline Android app that **audits security, privacy and attack-surface settings and lets you toggle them** with one switch each. It targets Samsung One UI 8 / Android 16 first (Galaxy S24 FE), and the architecture supports white-labelling and a future iOS version.

Status: **v1.0 release candidate** (Android). iOS is in progress.

## How it works
- **Audit:** reads about 110 controls and compares each with its hardened value.
- **Toggle:** sets the control if the app has the access to, verifies it by reading it back, and lets you undo it. Controls that only Settings can change open the right screen for you to confirm.
- **Access tiers:**
  - None: read-only.
  - A one-time ADB grant of WRITE_SECURE_SETTINGS: hidden settings.
  - Shizuku: per-app permissions, debloating and radios.
- **Privacy:** no internet permission, no telemetry, no accounts.

## Install
1. Download `app-<brand>-release-<tag>.apk` and `SHA256SUMS.txt` from [GitHub Releases](../../releases).
2. Check the file: `sha256sum -c SHA256SUMS.txt --ignore-missing` (PowerShell: `Get-FileHash <apk> -Algorithm SHA256`, then compare).
3. Check the signer: `apksigner verify --print-certs <apk>` must show the certificate SHA-256 in the table below. On the phone, [AppVerifier](https://github.com/soupslurpr/AppVerifier) does the same.
4. Allow installs from your browser or Obtainium. Under Samsung Auto Blocker, turn it off for the install and back on after.

| Brand | Package | Signing certificate SHA-256 |
|-------|---------|-----------------------------|
| default (Hardening) | `org.hardening.app` | _published with v1.0.0_ |
| sample (Device Guard) | `org.hardening.app.sample` | _published with v1.0.0_ |

### Updates with Obtainium
Add the app in [Obtainium](https://github.com/ImranR98/Obtainium) with this repository's URL as the source. Under *Filter APKs by regular expression* enter `app-default-release` (or your brand's id) so it picks the right APK. The app itself never checks for updates: it has no internet permission.

## Build
Needs JDK 17 and the Android SDK (`ANDROID_HOME` or `local.properties`).
```
./gradlew build                                  # every brand: lint, unit tests, debug and unsigned release APKs
./gradlew :android:app:assembleSampleDebug        # one brand
./tools/manage-android-app.ps1 build-and-open -Flavor sample   # build, install and open on the emulator
```

### Brands (white-label)
Each `catalogue/brands/<id>.json` becomes a Gradle product flavor (ADR 0008): `appName`, `applicationIdSuffix`, an optional `accent` (`{"light": "#RRGGBB", "dark": "#RRGGBB"}`, used only for state), `hiddenCategories`, `hiddenControls` and `defaultBundle`. The id must be lowercase letters and digits and match the file name. Tests check every brand against the catalogue.

### Releases
Pushing a tag `vX.Y.Z` runs `.github/workflows/release.yml`: it tests, builds and signs one APK per brand, verifies the v2/v3 signature, writes SHA-256 checksums and opens a **draft** release for review. Keys live only in repository secrets, one set per brand (`<BRAND>_KEYSTORE_BASE64`, `<BRAND>_KEYSTORE_PASSWORD`, `<BRAND>_KEY_ALIAS`, `<BRAND>_KEY_PASSWORD`, where `<BRAND>` is the id in upper case). Local release builds are unsigned unless the `SIGNING_*` environment variables are set.

## Docs
- [Architecture decisions](docs/decisions/README.md): stack, modules, privilege model, white-labelling, iOS, distribution and roadmap.
- Research:
  - [Android security toggle catalogue](reports/Android%20security%20toggle%20catalogue.md): the full control list.
  - [Samsung audit app advanced controls](reports/Samsung%20audit%20app%20advanced%20controls.md).
  - [Samsung S24 FE hardening](reports/Samsung%20S24%20FE%20hardening.md).
- Raw research notes are in `research_notes/`.
