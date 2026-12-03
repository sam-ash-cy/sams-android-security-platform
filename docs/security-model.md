# Security model

This app changes system settings, so it must not become the weak point itself. This page lists what it can touch, what stops it doing harm, and what it does not protect against. The decisions behind it are in [ADR 0010](decisions/0010-app-self-security-and-deny-list.md) and [ADR 0006](decisions/0006-privilege-tiers-and-executors.md).

## What we protect against

| Threat | What stops it |
|--------|---------------|
| The app leaks data | It has no `INTERNET` permission, so it cannot open a network socket. CI fails if any app manifest adds it. |
| A bad catalogue entry runs an arbitrary command | Catalogue data can only name a shell verb from a list compiled into the app. It can never supply a command. |
| A change bricks the phone or locks the owner out | A deny list in code blocks critical packages and settings keys. It overrides the catalogue and every brand. |
| A change silently fails | Every write is read back. A change shows as done only when the new value is confirmed. |
| A change can't be undone | The old value is saved before each write. Undo works per change, per bundle, for all changes or from a restore point. |
| Someone else uses the unlocked phone to change settings | Optional app lock with fingerprint or screen lock, and an optional prompt before each change. |
| Another app draws over the screen to trick a tap | The app hides other apps' overlays over its own window (`HIDE_OVERLAY_WINDOWS`). |

## What we do not protect against

- **A compromised phone.** If the OS or Shizuku is compromised, this app can't help.
- **Root.** The app never asks for root and does not defend a rooted phone.
- **The adb grant itself.** `WRITE_SECURE_SETTINGS` lets the app write hidden settings. The deny list limits which ones, but the grant is powerful. Only grant it to a build you verified (see [Install](../README.md#install)).
- **Settings only the Settings app can change.** For those the app opens the right Settings page. It can't confirm what you did there until it reads the setting again.

## Permissions

The app manifests declare these. Libraries add a few more when the app is built.

| Permission | Why | How it's granted |
|------------|-----|------------------|
| `WRITE_SECURE_SETTINGS` | Write hidden system settings | Only by `adb shell pm grant`, or from Setup when Shizuku is running. Never by the app alone. |
| `HIDE_OVERLAY_WINDOWS` | Stop overlays over the app's window | Normal permission, granted at install |
| `POST_NOTIFICATIONS` | Background check notifications | Asked only when you turn notifications on |
| `QUERY_ADVANCED_PROTECTION_MODE` | Read whether Android's Advanced Protection is on | Normal permission, read-only |
| `USE_BIOMETRIC`, `USE_FINGERPRINT` | App lock | Added by AndroidX Biometric |
| `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` | Background check scheduling | Added by AndroidX WorkManager |

No `INTERNET`. CI checks the source manifests on every push and release:

```bash
! grep -rq 'android.permission.INTERNET' android/*/src/main/AndroidManifest.xml
```

This grep reads only the source manifests, not the merged one. A library that adds `INTERNET` would not be caught by this check alone.

## Exported components

| Component | Who can call it |
|-----------|-----------------|
| Main activity | The launcher. It also takes `samssecurity://` links, but is not `BROWSABLE`, so web pages can't open it. |
| Shizuku provider | Only callers holding `INTERACT_ACROSS_USERS_FULL` (Shizuku itself). |
| WorkManager job service | Only the system (`BIND_JOB_SERVICE`). |
| WorkManager diagnostics receiver | Only callers holding `DUMP`. |

## Shell allowlist

Shizuku runs commands as the shell user, which is powerful. So the app runs only verbs from a fixed list. Each argument must match a pattern at its position (package name, settings key, value and so on). The list is checked when the catalogue loads and again just before each command runs.

The verbs cover: `settings get/put/delete`, `pm disable-user/enable/grant/revoke`, `cmd appops get/set`, background-data restriction, Wi-Fi scan, NFC, Bluetooth, location, the camera and mic switches, and a few read-only `dumpsys` and `pm list` calls. `dumpsys` is limited to the services the app actually parses.

## Deny list

Enforced in code before every write. A catalogue entry or brand can't override it.

- **Packages never disabled or stripped of permissions:** lock and Knox, device security and Find My Mobile, system updates, System UI, Settings, setup wizards, Play Store and Play Services, Samsung account, telephony and IMS, the Samsung keyboard, packages that crash-loop when disabled, and Shizuku itself.
- **Settings keys never written:** `device_provisioned`, `user_setup_complete`, `secure_frp_mode`, `hidden_api_policy*`, the package verifier keys, `wifi_on`, `bluetooth_on`, `airplane_mode_on`, `adb_enabled`, and the accessibility and notification-listener lists.
- **Grants never made:** accessibility and notification-listener binding, because they would bypass Android's restricted-settings protection.

A unit test runs every catalogue control against the deny list, so a bad entry fails the build.

## Data at rest

Everything stays in the app's private storage. Android backup is off (`allowBackup="false"`, plus data-extraction rules), so the undo history isn't copied to the cloud or another phone.

## Release signing

Each brand has its own signing key, held only as CI secrets. Release CI verifies the v2 and v3 signatures and publishes the certificate with each APK. See [Building, brands and releases](development.md#releases).

## Reporting a vulnerability

<!-- PLACEHOLDER: no SECURITY.md yet. Add a private reporting channel and link it here. -->
_Not set up yet._
