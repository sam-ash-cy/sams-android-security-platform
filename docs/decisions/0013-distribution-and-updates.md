# 0013. Distribution via GitHub Releases

Status: Accepted · Date: 2026-12-01

## Context
The target is "a simple app downloaded from GitHub". Play Store policy restricts apps that change system settings through ADB grants. The app also has no INTERNET permission, so it can't update itself.

## Decision
- **Primary channel:** GitHub Releases, publishing a signed `app-<brand>-release.apk` and its SHA-256 checksum.
- **Signing:**
  - One release key per brand, stored as CI secrets and never committed.
  - The APK uses signature scheme v2 and v3.
  - The README publishes each brand's signing-certificate SHA-256 so users can verify it, for example with AppVerifier.
- **Updates:**
  - Users can track releases with Obtainium (it reads GitHub Releases), or update manually.
  - The app shows its version and the catalogue version, but performs no update check.
- **F-Droid:** aim for reproducible builds so the app can later be listed in F-Droid or IzzyOnDroid. The project avoids proprietary dependencies to keep that possible.
- **Versioning:** SemVer for the app; the catalogue carries its own version in `catalogue/version.json`.
- **Licence:** decision pending for the owner. Recommendation: GPL-3.0 or Apache-2.0. All dependencies must be compatible, and Shizuku-API is MIT.

## Consequences
- No store review delays and no Google Play dependency.
- Users must allow installs from their browser or Obtainium. Under Auto Blocker this needs a temporary allowance, and the README documents it.
