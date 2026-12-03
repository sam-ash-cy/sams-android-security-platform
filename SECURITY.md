# Security policy

## Supported versions

Only the latest release gets security fixes. Update through [GitHub Releases](https://github.com/sam-ash-cy/sams-android-security-platform/releases) or Obtainium.

## Reporting a vulnerability

Please report it privately, not in a public issue:

1. Open the repository's **Security** tab.
2. Choose **Report a vulnerability** ([direct link](https://github.com/sam-ash-cy/sams-android-security-platform/security/advisories/new)).

Include the app version (Settings → About this app), the phone model and Android version, what happens, and the steps to reproduce it.

You'll get a reply within 7 days. Once a fix is released, the advisory is published with credit to you, unless you'd rather stay anonymous.

## In scope

- Anything that lets another app, a web page or a nearby device change a setting through this app, or read what it stores.
- A way around the app lock, the deny-list guard on Shizuku commands, or the checks on imported profiles.
- A release APK that doesn't match its published checksum or signing certificate.

## Out of scope

- Settings the app reports as not hardened: that's the app working as intended.
- Anything that needs root, or someone who already holds the unlocked phone with USB debugging allowed.
- Bugs in Android, One UI or Shizuku themselves; report those to Google, Samsung or the Shizuku project.

How the app is built to stay safe is described in the [security model](docs/security-model.md).
