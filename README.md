# Sams Android Security

An offline Android app that checks your phone's security and privacy settings and lets you fix each one with a switch. Every change can be undone.

[![ci](https://github.com/sam-ash-cy/sams-android-security-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/sam-ash-cy/sams-android-security-platform/actions/workflows/ci.yml) [![release](https://img.shields.io/github/v/release/sam-ash-cy/sams-android-security-platform)](https://github.com/sam-ash-cy/sams-android-security-platform/releases/latest) [![licence](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)

| Overview | A check | Bundle preview | Setup |
|---|---|---|---|
| <img src="docs/images/overview.png" width="200" alt="Overview: how many settings are hardened, with bundles to apply"> | <img src="docs/images/control.png" width="200" alt="A check's page: its state, what it does and how to change it"> | <img src="docs/images/bundle-preview.png" width="200" alt="A bundle preview listing what it would change before anything changes"> | <img src="docs/images/setup.png" width="200" alt="Setup: the access the app has and how to give it more"> |

> **Status: 1.0.1, the first stable release.** See the [changelog](CHANGELOG.md). Built and tested first on a Samsung Galaxy S24 FE (One UI 8.5, Android 16). Other Android 11+ phones work, but Samsung-specific checks only apply to Samsung phones. iOS is planned, not started.

## What it does

- **Checks your phone.** It reads 180 settings and shows which are hardened, which are not, and which you need to check yourself.
- **Fixes them with one switch.** If the app has the access, it makes the change and reads it back to confirm. If only Android's Settings app can change it, the switch opens the right Settings page.
- **Bundles.** Apply a preset in one go: Recommended, Maximum, Privacy, Debloat (safe) or Stop background scanning. You see every change before anything happens.
- **Undo.** Every change is saved first. Undo one change, undo a whole bundle, undo all, or go back to a restore point.
- **Notices when settings change back.** After an update, or if you change something in Settings, the app tells you which of its changes no longer hold.
- **Optional extras.** App lock with your fingerprint or screen lock, a background check, and notifications. All are off until you turn them on.

What it covers: lock screen, debugging and installs, app permissions, preinstalled apps (debloat), radios and Wi-Fi, DNS and VPN, sensors and telemetry, Android protections, Samsung protections and account checklists.

## Privacy

- **No internet permission.** The app cannot send anything anywhere. CI fails any build that adds it.
- No accounts, analytics, ads or crash reporting.
- Everything the app stores stays in its private storage, and Android backup is off.

## Install

1. Download `app-default-release-v1.0.1.apk` (or the latest version) and `SHA256SUMS.txt` from [GitHub Releases](../../releases).
2. Check the file:
   ```bash
   sha256sum -c SHA256SUMS.txt --ignore-missing
   ```
3. Check who signed it. The certificate SHA-256 must match the table below. On the phone, [AppVerifier](https://github.com/soupslurpr/AppVerifier) does the same check.
   ```bash
   apksigner verify --print-certs app-default-release-v1.0.1.apk
   ```
4. Open the APK on the phone and allow installs from your browser. On Samsung, Auto Blocker stops installs from outside the Galaxy Store: turn it off for the install and back on afterwards.

| App | Package | Signing certificate SHA-256 |
|-----|---------|-----------------------------|
| Sams Android Security | `com.sams.androidsecurity` | `18:EF:4F:23:86:0F:27:0A:AE:60:6F:E6:85:26:7C:3A:29:89:F8:75:3B:70:6D:88:A8:B3:C6:0B:DF:BD:48:60` |

`apksigner` prints the certificate in lower case without colons: `18ef4f23860f270aae606fe685267c3a2989f8753b706d88a8b3c60bdfbd4860`. It stays the same for every release.

The v1.0.1 APK itself has SHA-256 `d4d55a503e81bb725881ca0274e09da8452f50d137fbe2810b312cf40ae300eb`. That changes with each release; `SHA256SUMS.txt` on the release page always has the current one.

## Update

The app never checks for updates, because it has no internet permission. Either:

- **Obtainium (automatic):** add this repository's URL in [Obtainium](https://github.com/ImranR98/Obtainium). Under *Filter APKs by regular expression* enter `app-default-release` so it picks the right APK.
- **By hand:** download the new APK from Releases and install it over the old one. Your settings and undo history are kept.

## Give the app access (optional)

Without setup the app is **read-only**: it checks settings and opens Settings pages. Two kinds of access let it make changes. The in-app **Setup** page walks you through both.

| Access | How you get it | What it unlocks |
|--------|----------------|-----------------|
| Read-only | Nothing to do | Checking settings, opening Settings pages |
| Secure settings | Run one `adb` command from a computer, once. Or press a button in Setup if Shizuku is running | Changing hidden system settings |
| [Shizuku](https://shizuku.rikka.app/) | Install Shizuku, start it with Wireless debugging, allow this app | Changing app permissions, turning off preinstalled apps, limiting background data, camera and mic switches |

The one-time command (the app shows it with your package name filled in):

```bash
adb shell pm grant com.sams.androidsecurity android.permission.WRITE_SECURE_SETTINGS
```

Step by step: [Getting access](docs/user-guides/access-and-shizuku.md).

## How it keeps your phone safe

- **Allowlisted commands only.** The app can run only a fixed list of commands, checked again just before each one runs. The settings catalogue can't add a command.
- **A built-in deny list.** It never disables critical packages (lock, Knox, updates, Find My Mobile, Play Services, telephony), never writes keys such as `device_provisioned`, and never turns off ADB for you.
- **Reads back every change.** A change only shows as done once the app has read the new value back. If Android refuses it, you are told.
- **No root.** The app never asks for root.
- **Minimal permissions.** The full list and the reasons are in [Security model](docs/security-model.md).

## Documentation

- [User guides](docs/user-guides/README.md): checks and bundles, access and Shizuku, Settings, app lock, background check, Audit log and undo.
- [Docs index](docs/README.md): modules, architecture decisions, test plans and research.
- [Architecture decisions](docs/decisions/README.md).

## Build from source

You need JDK 17 and the Android SDK (`ANDROID_HOME` or `local.properties`).

```bash
./gradlew build
```

This runs lint and unit tests (including the catalogue and deny-list checks) and builds every brand. One brand only:

```bash
./gradlew :android:app:assembleDefaultDebug
```

More in [Building, brands and releases](docs/development.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for how to report bugs, suggest checks and send changes. Most new checks are a JSON entry in `catalogue/controls/`, with no Kotlin needed. See [Catalogue](docs/modules/catalogue-data.md). Samsung settings keys are found with the tools in `tools/` ([runbook](tools/on-device-runbook.md)).

## Security

Found a vulnerability? Please report it privately through the [Security tab](https://github.com/sam-ash-cy/sams-android-security-platform/security/advisories/new), not in an issue. See [SECURITY.md](SECURITY.md).

## Licence

[MIT](LICENSE). Anyone may use, copy, change, share and sell it, as long as the licence notice stays with it.

## Acknowledgements

- [Shizuku](https://github.com/RikkaApps/Shizuku) (Shizuku-API, MIT) for shell-level access without root.
- AndroidX, Jetpack Compose and Kotlin.
- Blocklist sources named in the app: HaGeZi and Quad9.
