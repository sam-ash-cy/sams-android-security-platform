# Samsung One UI 8 / 8.5 (Android 16) security and privacy toggles: Galaxy S24 FE, non-root

Scope: user-facing toggles in the Settings app that affect security, privacy or attack surface, with the Settings path, what each does, a recommended hardened value, side effects and a deep-link intent. Research date: 2026-12-01. Research budget: about 15 web calls.

Legend for the "Verified" column:
- **V**: path or behaviour confirmed by a cited source.
- **P**: partly confirmed. The feature is cited, but the exact One UI 8 path or label is inferred from an older or adjacent version.
- **U**: unverified. It comes from general platform knowledge and needs to be checked on the device.

Legend for intents:
- `android.settings.*` constants are public AOSP `Settings.ACTION_*` values and are stable.
- Anything written as `com.android.settings/...` (a Samsung activity) is **unverified**. Confirm it on the device with `adb shell dumpsys package com.android.settings | grep -i <name>` or `adb shell cmd package query-activities -a android.intent.action.MAIN`. Samsung renames classes between One UI releases, so the app should fall back to the parent public action ([search result](https://jooojub.github.io/en/snippets/content/2026-03-31-stash-adb-package-list-and-resolve-activity)).

## What toggles exist, where they live, and what the hardened value is

### Takeaway
More than 90 security-relevant toggles exist across about 12 menus. Seven of them are high-leverage "bundle" switches that set many items at once:
- Auto Blocker with Maximum restrictions (Samsung)
- Theft protection with Identity check
- Advanced Protection (Google, Android 16)
- Secure lock settings
- Lock network and security
- Process data only on device
- Private DNS

Only about 25 screens have a public `android.settings.*` intent. Samsung-only screens need device-verified component names.

### Cited Findings

**Auto Blocker** (Samsung UK support)
- Standard mode does four things:
  - blocks apps from unauthorised sources (Play Store and Galaxy Store still allowed)
  - blocks commands sent over the USB cable
  - blocks malware images in messaging apps
  - blocks non-official software updates

  — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/)
- Maximum restrictions adds seven items:
  - turns on App protection
  - blocks device admin apps and work profiles
  - blocks 2G networks
  - blocks auto-reconnection to non-secure Wi-Fi
  - blocks hyperlinks and previews in messages
  - blocks shared albums
  - removes location data when sharing pictures

  — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/)
- On 8.5, Maximum restrictions adds nothing for USB beyond standard mode. The One UI 9 beta blocks USB connections completely. — [Android Authority (search summary; page returned 403 to fetch)](https://www.androidauthority.com/one-ui-8-5-auto-blocker-auto-turn-on-apk-teardown-3599873)

**Theft protection** (Samsung UK support)
- Path: Security and privacy > Lost device protection > Theft protection.
- It contains Theft detection lock, Offline device lock, Identity check (with Safe Places), a one-hour security delay, and Remote lock. — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/how-to-use-security-settings/)
- The security delay covers these changes: turning off Identity check, changing biometrics, other lock screen changes, turning off Find My Mobile, and editing Safe Places. — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/how-to-use-security-settings/)
- One UI 8.5 extends Identity check to Secure Folder, private Gallery albums, USB connection settings and Auto Blocker. These come from leak and teardown reports. — [SamMobile](https://www.sammobile.com/news/one-ui-8-5-secure-more-settings-identity-check/), [Android Authority](https://www.androidauthority.com/samsung-one-ui-8-5-identity-check-upgrade-3617235/)

**Advanced Protection** (Google support)
- What it enables:
  - Play Protect, which cannot be turned off
  - blocks unknown apps, and updates to apps from unknown sources
  - MTE for supported apps
  - accessibility restricted to verified tools
  - Theft detection lock and Offline device lock
  - inactivity reboot after 72 hours locked
  - USB protection while locked
  - Failed authentication lock and restricted watch unlock
  - Messages scam and spam protection, and warnings about unsafe links
  - 2G network protection
  - Phone app caller ID and spam
  - Safe Browsing Live Threat Protection
  - Chrome HTTPS-first, with the JavaScript optimizer and WebGPU turned off

  Optional expert features: Wi-Fi auto-connect off for Open, WEP and OWE networks; Intrusion Logging; account enrolment. It requires a screen lock. — [Google support](https://support.google.com/android/answer/16339980?hl=en)
- Path: Security and privacy > Other settings > Advanced Protection. It is a single switch. — [Computerworld](https://www.computerworld.com/article/4004401/android-16-advanced-protection-security.html)

**Secure lock settings** (Samsung support pages)
- Auto factory reset wipes the device after 15 failed unlock attempts. — [Samsung NZ](https://www.samsung.com/nz/support/mobile-devices/what-are-the-secure-lock-settings)
- Lock network and security keeps network and security functions locked while the phone is locked. — [Samsung US ANS00091485](https://www.samsung.com/us/support/answer/ANS00091485)
- One UI 9 hardens lockout timing, with a permanent lock at the 13th failed attempt. On devices updated from earlier versions it applies only after a factory reset, so it is **not One UI 8 behaviour**. — [Samsung US](https://www.samsung.com/us/support/answer/ANS10013252/)

**Other menus**
- Maintenance mode is at Settings > Battery and device care > Maintenance mode. It hides personal data and allows only preinstalled apps. — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/what-is-maintenance-mode-and-how-to-use-it-on-your-galaxy-phone-or-tablet)
- Allow 2G:
  - It appears in Samsung mobile network options. — [Samsung US](https://www.samsung.com/us/support/answer/ANS00089062/)
  - Carriers can hide it. — [Samsung community, user claim](https://r2.community.samsung.com/t5/Galaxy-S/One-ui-7-2G-connectivity/m-p/19650605/highlight/true)
  - AOSP renames it "2G network protection" in Android 16 and adds a per-SIM entry in Safety Center. — [AOSP](https://source.android.com/docs/security/features/cellular-security/toggle-2g)
- Process data only on device:
  - It lives under Settings > Galaxy AI, or Advanced intelligence on S24-era builds.
  - Turning it on degrades or disables cloud-dependent AI tools.

  — [AT&T](https://www.att.com/device-support/article/139921/samsung/s25-ultra/), [9to5Google](https://9to5google.com/2025/02/20/how-to-turn-on-galaxy-ai-on-device-processing/)
- Public intent strings below come from the AOSP `Settings` reference. — [developer.android.com](https://developer.android.com/reference/android/provider/Settings)

### Master table

Abbreviations: SP = Settings > Security and privacy; AB = SP > Auto Blocker; TP = SP > Lost device protection > Theft protection; OSS = SP > More security settings (older name: Other security settings); LS = Settings > Lock screen and AOD; SLS = LS > Secure lock settings; CON = Settings > Connections; MCS = CON > More connection settings; PRV = SP > Privacy (or Settings > Privacy on some builds); LOC = Settings > Location; G = Settings > Google; AF = Settings > Advanced features; DEV = Developer options. "Harden" is the recommended value.

| # | Toggle | Path | What it does | Harden | Side effects | Intent / deep link | Verified |
|---|---|---|---|---|---|---|---|
| 1 | Auto Blocker (master) | AB | Standard four protections: sideload, USB commands, message images, unofficial firmware | ON | Sideloading needs AB turned off temporarily | `android.settings.SECURITY_SETTINGS` (fallback); Samsung activity unknown, U | V |
| 2 | Maximum restrictions | AB | Enables items 3 to 9 | ON (high-risk users) | Loses links in Messages, shared albums, 2G | none public | V |
| 3 | App protection (via Max) | AB | Scans apps for malicious activity | ON | Minor battery use | none | V |
| 4 | Block device admin apps / work profiles | AB Max | Prevents activating device admin apps and work profiles | ON unless MDM is used | Breaks corporate enrolment | none | V |
| 5 | Block 2G | AB Max | Stops 2G attaches (IMSI-catcher downgrade) | ON | No service where only 2G exists | none | V |
| 6 | Block auto-reconnect to non-secure Wi-Fi | AB Max | No auto-joining of open networks | ON | Manual reconnects | none | V |
| 7 | Block hyperlinks and previews | AB Max | Hides URLs and previews in messages | ON | Usability loss | none | V |
| 8 | Block shared albums | AB Max | Turns off Gallery shared albums | ON | Feature loss | none | V |
| 9 | Remove location data when sharing pictures | AB Max | Strips GPS EXIF in Messages and Gallery shares | ON | none | none | V |
| 10 | Block USB commands | AB | No data or commands from USB peers | ON | ADB and file transfer blocked while on | none | V |
| 11 | Block non-official software updates | AB | Only Samsung-authorised firmware | ON | none | none | V |
| 12 | Find My Mobile ("Allow this phone to be found") | SP > Lost device protection | Samsung remote locate, lock, wipe | ON | Samsung account linkage | U | V |
| 13 | Send last location | SP > Lost device protection > Find My Mobile | Uploads location when battery is low | ON | Privacy trade-off | U | P |
| 14 | Offline finding | SP > Lost device protection > Find My Mobile | Locate via nearby Galaxy devices | ON (anti-theft) or OFF (privacy) | Mesh BLE beacons | U | P |
| 15 | Theft detection lock | TP | ML snatch detection, then locks | ON | Rare false locks | U | V |
| 16 | Offline device lock | TP | Locks if kept offline | ON | none | U | V |
| 17 | Identity check | TP | Biometric plus one-hour delay for sensitive changes outside Safe Places | ON | Delays your own changes when away | U | V |
| 18 | Safe Places | TP > Identity check | Exempt locations | Minimal or none | Needs location permission | U | V |
| 19 | Remote lock | TP | Lock with phone number and challenge | ON | none | U | V |
| 20 | Google Theft protection | G > All services > Theft protection | Google-side theft features | ON | none | U | V |
| 21 | Google Find My Device | G > All services > Find my device | Google locate and wipe; offline network option | ON; network mode "with network in high-traffic areas only" | Crowd network participation | U | V (toggle) / P (network modes) |
| 22 | Advanced Protection | SP > Other settings > Advanced Protection | Google bundle (see findings) | ON (high-risk users) | Locks sub-settings, blocks sideloading, USB data while locked | Android 16 action name not confirmed, U; fallback `android.settings.SECURITY_SETTINGS` | V |
| 23 | Intrusion Logging | Advanced Protection > expert | E2EE forensic logs in the cloud | ON for high-risk users | Cloud storage | U | V |
| 24 | Wi-Fi auto-connect to open/WEP/OWE off | Advanced Protection > expert | | ON | Manual joins | U | V |
| 25 | App security / Google Play Protect "Scan apps" | SP > App security, or Play Store > Play Protect | Malware scanning | ON | none | U (Play Store deep link) | P |
| 26 | Improve harmful app detection | Play Protect settings | Uploads unknown apps to Google | Your choice (ON for security, OFF for privacy) | App upload | U | U |
| 27 | Samsung app security scan (McAfee-based Device protection) | SP > App security | Samsung malware scan | ON | none | U | P |
| 28 | Software update: auto download over Wi-Fi | SP > Updates > Software update | Prompt patching | ON | Data and battery use | U | P |
| 29 | Google Play system update | SP > Updates | Mainline modules | Keep current | none | U | P |
| 30 | Passkeys / password manager provider | SP > Passkeys, or General management > Passwords, passkeys and autofill | Choose credential provider | Use one trusted provider only | none | `android.settings.CREDENTIAL_PROVIDER` (API 34), U on Samsung | U |
| 31 | Samsung Pass | SP > Samsung Pass | Biometric sign-ins and autofill | Optional; if ON, require biometrics | Cloud-synced credentials | U | P |
| 32 | Secure Folder | SP > Secure Folder | Knox-isolated space | ON with a separate lock | Duplicate apps | U | P |
| 33 | Secure Folder: auto lock "when screen turns off" | Secure Folder settings | | Immediate or screen off | none | U | U |
| 34 | Secure Folder: hide icon / separate lock type | Secure Folder settings | | Separate password | none | U | U |
| 35 | Secure Wi-Fi | SP > Secure Wi-Fi (or CON > Wi-Fi > advanced) | Samsung VPN on untrusted Wi-Fi | ON automatically for unsecure networks, if you trust Samsung's VPN | Quota and region limits | U | P |
| 36 | Private Share | SP (or the app) | Expiring, non-forwardable shares | Use for sensitive files | none | U | P |
| 37 | SIM card lock (SIM PIN) | OSS > Set up SIM card lock | PIN required at boot / SIM swap | ON | PIN at every boot; PUK risk | U (AOSP `.Settings$IccLockSettingsActivity`, Samsung unknown) | P |
| 38 | View / install / clear certificates (credential storage) | OSS > View security certificates / User certificates / Install from device storage / Clear credentials | User CAs can MITM TLS | Remove unknown user CAs; don't install | Breaks corporate proxies if removed | `android.credentials.INSTALL` (install only) | P |
| 39 | Trust agents (Extend Unlock / Smart Lock) | OSS > Trust agents | Allows agents that keep the device unlocked | All OFF | Less convenience | U | P ([manual](https://manualslib.com/manual/1215098/Samsung-Galaxy-S6.html?page=220)) |
| 40 | Pin windows (App pinning) | OSS > Pin windows | Pins one app | ON, with "ask for PIN before unpinning" | none | U | P |
| 41 | Ask for PIN before unpinning | OSS > Pin windows | | ON | none | U | U |
| 42 | Device admin apps | OSS > Device admin apps | Lists admin-privileged apps | Deactivate unknown ones | MDM breakage | `android.app.action.ADD_DEVICE_ADMIN` (per-app only), U for the list | P |
| 43 | Install unknown apps (per app) | OSS > Install unknown apps, or Apps > Special access | Sideload permission per source | All OFF | Can't sideload | `android.settings.MANAGE_UNKNOWN_APP_SOURCES` (API 26) | V (intent) |
| 44 | Strong Protection | OSS > Strong protection | Encrypts device data with an extra key (Samsung) | ON if offered | Unclear | U | **U (not found in any source)** |
| 45 | Samsung Blockchain Keystore / Knox Vault status | OSS | Hardware keystore info | n/a | | U | U |
| 46 | Usage data access | Apps > Special access > Usage data access | Lets apps read usage history | Minimal | none | `android.settings.USAGE_ACCESS_SETTINGS` | P |
| 47 | Appear on top (overlay) | Apps > Special access | Overlay or tapjacking risk | Minimal | none | `android.settings.action.MANAGE_OVERLAY_PERMISSION` (API 23) | V (intent) |
| 48 | Notification access (listeners) | Apps > Special access | Reads all notifications, including OTPs | Minimal | none | `android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` (API 22) | V (intent) |
| 49 | All files access | Apps > Special access | Broad storage access | Minimal | none | `android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION` (API 30) | U (from memory) |
| 50 | Modify system settings | Apps > Special access | | Minimal | none | `android.settings.action.MANAGE_WRITE_SETTINGS` (API 23) | U (from memory) |
| 51 | Accessibility services (installed apps) | Settings > Accessibility > Installed apps | Full UI control; abused by banking malware | OFF unless needed | none | `android.settings.ACCESSIBILITY_SETTINGS` (API 5) | V (intent) |
| 52 | Maintenance mode | Battery and device care > Maintenance mode | Hides user data for repairs | Use before any repair | Data made in the mode is deleted | U | V |
| 53 | Permission manager | PRV > Permission manager | Per-permission app list | Review; deny location, mic, camera where not needed | none | `android.intent.action.MANAGE_PERMISSIONS` (system-only on recent Android, U for third parties) | P |
| 54 | Remove permissions if app is unused | Apps > app > "Remove permissions if app is unused" | Auto-revoke | ON | none | `android.intent.action.AUTO_REVOKE_PERMISSIONS` (API 30), U | U |
| 55 | Permissions used in last 24 hours (privacy dashboard) | PRV | Audit | Review | none | `android.intent.action.REVIEW_PERMISSION_USAGE`, U | P |
| 56 | Camera access (global) | PRV > Controls and alerts, or Quick panel | Kill switch for camera | OFF when not needed | Camera apps fail | none public | P |
| 57 | Microphone access (global) | PRV > Controls and alerts | Kill switch for mic | OFF when not needed | Calls still work, but app mic is blocked | none public | P |
| 58 | Alert when clipboard accessed | PRV > Controls and alerts | Toast on clipboard read | ON | Noisy | none public | P |
| 59 | Show passwords (briefly) | PRV, or Settings > General > ... | Shows typed characters | OFF | none | none | P |
| 60 | Android System Intelligence | PRV > Android System Intelligence | On-device suggestions | OFF or limited | Lose smart suggestions | U | U |
| 61 | Customisation Service | PRV > Customisation Service (Samsung account) | Samsung personalised ads and content | OFF | none | U | P |
| 62 | Send diagnostic data | PRV > Send diagnostic data | Samsung telemetry | OFF | none | U | P |
| 63 | Delete advertising ID | G > Ads | Zeroes the ad ID | Delete | none | U (`com.google.android.gms` ads settings activity) | P |
| 64 | Samsung marketing information / Samsung privacy | PRV > Samsung | | OFF | none | U | U |
| 65 | Google usage and diagnostics | G > Usage & diagnostics (via Privacy > Other privacy settings) | Telemetry to Google | OFF | none | U | P |
| 66 | Google Location Accuracy | LOC > Location services > Google Location Accuracy | Wi-Fi and cell-based location uploaded to Google | OFF unless needed | Slower GPS fix | U | P |
| 67 | Location (master) | LOC | | OFF when not needed | Maps, Find My | `android.settings.LOCATION_SOURCE_SETTINGS` (API 1) | V (intent) |
| 68 | Wi-Fi scanning | LOC > Location services | Scans with Wi-Fi off | OFF | Lower location accuracy | U | P |
| 69 | Bluetooth scanning | LOC > Location services | BLE scans with BT off | OFF | Weaker Find My offline | U | P |
| 70 | Emergency Location Service (ELS) | LOC > Location services | Sends location when an emergency number is dialled | ON (safety) | none | U | P |
| 71 | Google Location History / Timeline | G or Maps | | OFF | none | U | P |
| 72 | Show notification content on lock screen | Notifications > Lock screen notifications, or LS | Hide or show content | "Hide content" | Less glanceable | `android.settings.LOCK_SCREEN_SETTINGS` (U) | P |
| 73 | Show notifications on lock screen (per app) | Notifications > app | | OFF for sensitive apps | none | `android.settings.APP_NOTIFICATION_SETTINGS` (API 26) | V (intent) |
| 74 | Auto factory reset | SLS | Wipe after 15 failed attempts | ON (if backed up) | Data-loss risk from a toddler or prank | U | V |
| 75 | Lock network and security | SLS | Network and security functions locked while the device is locked | ON | Quick panel limited | U | V |
| 76 | Lock instantly with side key | SLS | | ON | none | U | P |
| 77 | Auto-lock when screen turns off (timer) | SLS | Grace period | Immediately | none | U | P |
| 78 | Show Lockdown option | SLS | Power-menu lockdown (disables biometrics) | ON | none | U | V ([Verizon](https://www.verizon.com/support/knowledge-base-306160/)) |
| 79 | Make pattern visible | SLS (pattern only) | | OFF | none | U | V (Verizon) |
| 80 | Smart Lock / Extend Unlock | SLS > Smart Lock, or OSS > Trust agents | On-body, trusted places, trusted devices | All OFF | Convenience loss | U | P |
| 81 | Screen lock type | LS > Screen lock type | Use a 6+ digit PIN or an alphanumeric password | Password | none | `android.app.action.SET_NEW_PASSWORD` | P (intent stable AOSP) |
| 82 | Biometrics / face recognition | SP > Biometrics | Samsung face unlock is camera-based and spoofable | Fingerprint only; face OFF | none | `android.settings.BIOMETRIC_ENROLL` (API 30) | P |
| 83 | Wi-Fi auto-reconnect (per network) | CON > Wi-Fi > network > Auto reconnect | | OFF for public networks | Manual reconnect | `android.settings.WIFI_SETTINGS` | P |
| 84 | Turn on Wi-Fi automatically | CON > Wi-Fi > ... > Intelligent Wi-Fi | | OFF | none | `android.settings.WIFI_SETTINGS` | P |
| 85 | Hotspot 2.0 / Passpoint | CON > Wi-Fi > Intelligent Wi-Fi (or Advanced settings) | Auto-connects to Passpoint networks | OFF | none | `android.settings.WIFI_SETTINGS` | U |
| 86 | Notify about open networks / Wi-Fi network suggestions | CON > Wi-Fi > advanced | | OFF | none | | U |
| 87 | Randomised MAC (per network) | CON > Wi-Fi > network > MAC address type | | Randomised (use non-persistent where offered) | Captive portal re-login | | P |
| 88 | Bluetooth | CON > Bluetooth | BT attack surface | OFF when idle | none | `android.settings.BLUETOOTH_SETTINGS` | V (intent) |
| 89 | NFC and contactless payments | CON > NFC and contactless payments | | OFF when not paying | Wallet | `android.settings.NFC_SETTINGS`; payments: `android.settings.NFC_PAYMENT_SETTINGS` | V (intent) |
| 90 | Nearby device scanning | MCS | Scans for Galaxy devices | OFF | No proximity pairing | U | P |
| 91 | Quick Share: "Who can share" | Quick panel or CON > Quick Share | Contacts only, Everyone 10 min, or Off | Contacts only, or Off | none | U | P |
| 92 | Allow 2G / 2G network protection | CON > Mobile networks (carrier-dependent) | | 2G OFF | Coverage loss | `android.settings.NETWORK_OPERATOR_SETTINGS` / `android.settings.DATA_ROAMING_SETTINGS` (approximate) | V (existence) / P (path) |
| 93 | Data roaming | CON > Mobile networks | | OFF | none | `android.settings.DATA_ROAMING_SETTINGS` (API 3) | V (intent) |
| 94 | Private DNS | MCS > Private DNS | DoT to a resolver of your choice | Hostname, e.g. `dns.quad9.net` or a filtering resolver | Captive portals | No public action; `com.android.settings/.Settings$NetworkDashboardActivity` or a Samsung MCS activity, U | P |
| 95 | VPN: Always-on + "Block connections without VPN" | MCS > VPN > (gear) | Kill switch | ON if a VPN is used | Breaks connectivity when the VPN is down | `android.settings.VPN_SETTINGS` | P |
| 96 | Ethernet | MCS > Ethernet | USB-Ethernet | n/a | | U | U |
| 97 | Mobile Hotspot | CON > Mobile Hotspot and Tethering | | OFF; WPA3, hide network if used | none | `com.android.settings/.TetherSettings` (U) | P |
| 98 | Auto Hotspot (share with Samsung account devices) | Mobile Hotspot > Auto Hotspot | | OFF | none | U | P |
| 99 | Wi-Fi Direct | CON > Wi-Fi > Wi-Fi Direct | | Don't leave connected | none | U | P |
| 100 | Process data only on device | AF > Advanced intelligence, or Settings > Galaxy AI | Blocks cloud AI processing | ON | Some AI tools disabled | U | V |
| 101 | Developer options (master) | Settings > Developer options | | OFF | none | `android.settings.APPLICATION_DEVELOPMENT_SETTINGS` (API 3) | V (intent) |
| 102 | USB debugging / Wireless debugging | DEV | ADB surface | OFF | none | same | P |
| 103 | Revoke USB debugging authorisations | DEV | | Revoke | none | same | P |
| 104 | OEM unlocking | DEV | Allows bootloader unlock (trips Knox) | OFF | none | same | P |
| 105 | Default USB configuration | DEV | | No data transfer / charging only | none | same | P |
| 106 | Accounts: auto sync data | Accounts and backup > Manage accounts | | Minimise | none | `android.settings.SYNC_SETTINGS` | U |
| 107 | Samsung Cloud / Google backup | Accounts and backup | Backup E2EE? (Google backups are E2EE with the screen lock; Samsung has an optional "Enhanced Data Protection" on One UI 6.1+) | Enable E2EE where offered | | U | **U (E2EE claims not sourced here)** |
| 108 | Default apps (browser, SMS, phone, assistant) | Apps > Choose default apps | Default handlers get sensitive roles | Trusted apps only | | `android.settings.MANAGE_DEFAULT_APPS_SETTINGS` (API 24) | U (from memory) |
| 109 | Safety Center / Security and privacy hub | SP | Aggregated status | n/a | | `android.settings.PRIVACY_SETTINGS` (API 5), `android.settings.SECURITY_SETTINGS` (API 1); Safety Center `android.intent.action.SAFETY_CENTER` (API 33, U on Samsung) | V/P |

### Inferences
- An app should rely first on stable public actions: `SECURITY_SETTINGS`, `PRIVACY_SETTINGS`, `LOCATION_SOURCE_SETTINGS`, `WIFI_SETTINGS`, `BLUETOOTH_SETTINGS`, `NFC_SETTINGS`, `VPN_SETTINGS`, `APPLICATION_DEVELOPMENT_SETTINGS`, `MANAGE_UNKNOWN_APP_SOURCES`, `ACCESSIBILITY_SETTINGS`, `ACTION_NOTIFICATION_LISTENER_SETTINGS`, `MANAGE_OVERLAY_PERMISSION`, `DATA_ROAMING_SETTINGS`, `BIOMETRIC_ENROLL`. For Samsung-only screens, use Settings search deep links or component names discovered on the device, and guard every launch with `resolveActivity`.
- Auto Blocker Maximum restrictions overlaps heavily with Advanced Protection. On an S24 FE both can be on. The combination with the most coverage is Advanced Protection plus Auto Blocker Max plus Identity check.
- Many toggles are readable without root through `Settings.Global` / `Settings.Secure` (e.g. `adb_enabled`, `development_settings_enabled`, `private_dns_mode`/`private_dns_specifier`, `install_non_market_apps` (legacy), `wifi_networks_available_notification_on`). Treat this as unverified for Samsung-specific keys.

### Gaps
- No public `Settings.ACTION_*` constant for Private DNS. The Android 16 Advanced Protection intent name was not confirmed.
- "Strong Protection" under More security settings could not be found in any source. It may be mislabelled, or it may only exist on some builds.
- No authoritative One UI 8 component (activity) list was found. Every Samsung `com.android.settings/.Settings$...` name must be dumped from the device.
- The exact One UI 8 location of Wi-Fi scanning, Bluetooth scanning, Hotspot 2.0 and Nearby device scanning was taken from older-version knowledge (P/U).
- The final One UI 8.5 Identity check scope comes from leaks and teardowns, not release notes.
- The Android Authority 8.5 Auto Blocker article returned 403 and only a search summary was used.
- Samsung Cloud Enhanced Data Protection and the Google backup E2EE claims were not sourced in this pass.
