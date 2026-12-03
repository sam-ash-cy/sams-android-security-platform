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
- **Licence:** MIT (chosen by the owner for 1.0.0, 2026-12-03), so anyone can reuse the code. All dependencies must be compatible, and Shizuku-API is MIT.

## Consequences
- No store review delays and no Google Play dependency.
- Users must allow installs from their browser or Obtainium. Under Auto Blocker this needs a temporary allowance, and the README documents it.

## Update (M6, 2026-12-02)
- The release workflow creates a **draft** release; the owner reviews the assets and publishes it by hand.
- Assets are named `app-<brand>-release-<tag>.apk`, each with a `.sha256` and a `.cert.txt` (apksigner output), plus one `SHA256SUMS.txt`.
- `versionName` comes from the tag (local builds use the latest release tag, else `1.0.0`). `versionCode` is `major*10^7 + minor*10^5 + patch*100 + stage`, where stage is a pre-release's trailing number (1-98) or 99 for the final release, so `v1.0.0` updates over `v1.0.0-rc2`.
- Release builds disable the Gradle cache so a cached artefact can't reach a signed APK.
