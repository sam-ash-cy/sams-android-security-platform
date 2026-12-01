# Catalogue 150 controls, then automate only forty

An audit-and-toggle app for a non-root Galaxy S24 FE on One UI 8 / Android 16 can **check about 150 security, privacy and attack-surface controls**. It can only **set about 40 of them by itself**, and those are almost all AOSP `Settings.Global`/`Secure`/`System` keys, AppOps, runtime permissions, `cmd` radio commands and `pm disable-user`. The privilege model is simple. A one-time `pm grant … WRITE_SECURE_SETTINGS` (WSS) gives the app **exactly the same write power over Global and Secure as the shell uid**, because SettingsProvider checks only WSS plus a UserManager restriction veto, and no per-key allowlist exists ([SettingsProvider L1553-1566](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#1557)). Shizuku (uid 2000) adds AppOps, `pm`, `cmd wifi/nfc/bluetooth_manager`, `cmd netpolicy`, `cmd sensor_privacy`, and reads of `@hide` keys that a normal app cannot read. Samsung's strongest switches have **no public settings keys** and must ship as guided deep links with a "user confirms" state: Auto Blocker with Maximum restrictions, Theft protection with Identity check, Secure lock settings, Process data only on device, Send diagnostic data, and Quick Share visibility. The same goes for Google's Advanced Protection and for every account-level control. Confidence is uneven. The AOSP keys and `cmd` permission lists are **verified against android16-release source**, and the Samsung UI items are verified against Samsung support pages. **No command in this catalogue has been run on a real One UI 8 device**, so the first device run must read every write back before the app trusts it. The deny list is short and firm: never touch provisioning/FRP keys, Knox/kgclient/FMM/OTA/Play Services packages, or Samsung's diagnostic agent, and never use the shell's power to *add* accessibility services.

## How to read the tables

Each row gives the **mechanism**: a deep link (`android.settings.*` public actions are stable, while Samsung `com.android.settings/...` components are unverified and must be resolved on the device), a settings key (`G:` Global, `S:` Secure, `Y:` System), a shell/Shizuku command, a package, or a domain. The **tier** is one of four. **None** means a normal app can read the value or open the screen. **WSS** means a one-time adb grant is needed to write. **Shizuku** means a uid-2000 binder or `cmd` call is needed. **UI** means only the user can change it and the app can only deep-link and record that the user confirmed it. Shell and WSS have the same Global/Secure write power. Reading `@hide` keys that lack `@Readable` (`uwb_enabled`, `clipboard_show_access_notifications`, `credential_service`, `always_on_vpn_app`, `adaptive_connectivity_enabled`) fails for apps but works for shell, because uids below 10000 skip the read check ([SettingsProvider L2296-2390](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#2340)).

**Reversibility** is R (one-step undo by the app), R-snap (undo needs a saved snapshot of the prior value or list), U-only (the user must undo it in Settings) or Destructive. The **confidence** codes have three values. **V** means verified against a cited primary source (AOSP source, Google/Samsung docs, the UAD list). **P** means the feature is cited but the One UI 8 path, label or command was inferred. **U** means unverified prior knowledge. One more rule applies everywhere. Hardening values always pass the UserManager restriction veto, which blocks only *loosening* values such as `adb_enabled=1` under DISALLOW_DEBUGGING_FEATURES or `location_mode≠0` under DISALLOW_CONFIG_LOCATION ([UserRestrictionsUtils L780-905](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/core/java/com/android/server/pm/UserRestrictionsUtils.java#780)). An MDM-locked device can therefore stop the app from *reverting* a change. That is a reason to snapshot before every write.

## Bundle switches do the most work, and none of them is scriptable

Two vendor bundles each set roughly ten controls at once, so the app should check them first. **Auto Blocker** in standard mode blocks unauthorised app sources, USB commands, malicious images in messaging apps and unofficial firmware. **Maximum restrictions** adds App protection and blocks device-admin apps and work profiles, 2G, auto-reconnect to non-secure Wi-Fi, hyperlinks and previews in messages, and shared albums. It also strips location from shared photos ([Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/)). **Advanced Protection** (Android 16) turns on, among other things, Play Protect permanently, unknown-source blocking, MTE in supported apps, verified-only accessibility, theft and offline lock, a 72-hour inactivity reboot, USB blocking while locked, 2G blocking and Chrome HTTPS-first. It also locks those sub-settings so the user cannot change them individually ([Google Help](https://support.google.com/android/answer/16339980?hl=en)). Google's page does not mention Samsung. Its presence on One UI 8 is an inference from it being a Play Services/AOSP feature, so the app must probe for it.

Auto Blocker matters for onboarding too. Because it blocks USB commands, **Shizuku has to be started over wireless debugging**, and the app should report its own dependency, debugging being on, as a finding ([Knox whitepaper](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Auto Blocker (master) | Deep link fallback `android.settings.SECURITY_SETTINGS`; Samsung activity unknown | UI | On | Sideloading and USB ADB need it turned off temporarily | U-only | V |
| Maximum restrictions | Same screen | UI | On (high-risk users) | No message links or previews, no shared albums, 2G lost, MDM enrolment blocked | U-only | V |
| Advanced Protection (device) | Security and privacy > Other settings > Advanced Protection; action name unconfirmed | UI | On (high-risk users) | Locks all sub-settings; blocks sideloads and USB data while locked | U-only | V (feature) / P (One UI) |
| AP expert: Intrusion Logging | Inside Advanced Protection | UI | On (high-risk users) | Encrypted logs stored in the cloud | U-only | V |
| AP expert: no auto-connect to Open/WEP/OWE Wi-Fi | Inside Advanced Protection | UI | On | Manual joins | U-only | V |
| Auto Blocker / AP state detection | Diff `settings list global/secure/system` before and after toggling on the device | Shizuku (read) | — | None (read only) | — | U (keys undocumented) |

## Lock screen and authentication: half are plain AOSP keys

The lock-screen notification and controls keys are the safest automatic writes in the catalogue. They are `@Readable`, they take booleans, and they exist on Android 14, 15 and 16. The **credential itself** (PIN quality, biometrics) is UI-only by design, and the app should only send the user to `SET_NEW_PASSWORD` or `BIOMETRIC_ENROLL`. The DISA Samsung Android 15 STIG backs most of these values: minimum length 6, no trust agents, face unlock off, notification content hidden, auto-wipe after at most 10 failures, screen timeout at most 15 minutes ([DISA STIG COBO V1R3](https://cyber.trackr.live/stig/Samsung_Android_OS_15_with_Knox_3.x_COBO/1/3)). Samsung's Auto factory reset fixes the threshold at 15 failed attempts rather than the STIG's 10 ([Samsung NZ](https://www.samsung.com/nz/support/mobile-devices/what-are-the-secure-lock-settings)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Lock screen notifications shown | `S: lock_screen_show_notifications` | WSS | 0 (or 1 with content hidden) | Nothing on the lock screen | R | V |
| Sensitive content on lock screen | `S: lock_screen_allow_private_notifications` | WSS | 0 | Less glanceable | R | V |
| Inline reply from lock screen | `S: lock_screen_allow_remote_input` | WSS | 0 | Must unlock to reply | R | V |
| Silent notifications on lock screen | `S: lock_screen_show_silent_notifications` | WSS | 0 | — | R | V |
| Device controls / wallet in locked power menu | `S: power_menu_locked_show_content` | WSS | 0 | Must unlock to use | R | V |
| Device controls on lock screen | `S: lockscreen_show_controls`, `S: lockscreen_allow_trivial_controls` (@hide) | WSS (read: Shizuku) | 0 / 0 | Smart-home shortcuts need unlock | R | V |
| Lock delay after screen off | `S: lock_screen_lock_after_timeout` (ms); Samsung UI: Secure lock settings > Auto lock | WSS | 0-5000 | — | R-snap | V (key) / P (Samsung honours it) |
| Screen timeout | `Y: screen_off_timeout` | WSS | 30000-60000 | — | R-snap | V |
| Stay awake while charging | `G: stay_on_while_plugged_in` | WSS | 0 | — | R-snap | V |
| Pinning requires credential to exit | `S: lock_to_app_exit_locked` | WSS | 1 | — | R | V |
| Bug report in power menu | `S: bugreport_in_power_menu` | WSS | 0 | — | R | V |
| Accessibility shortcut on lock screen | `S: accessibility_shortcut_on_lock_screen` | WSS | 0 | Users who rely on it lose it | R | V |
| Show passwords while typing | `Y: show_password` (TEXT_SHOW_PASSWORD) | WSS | 0 | — | R | P |
| Screen lock type / strength | `android.app.action.SET_NEW_PASSWORD`; read via `KeyguardManager.isDeviceSecure` | UI (read: None) | 6+ digit PIN or password | — | U-only | P |
| Face recognition | `android.settings.BIOMETRIC_ENROLL` | UI | Off; fingerprint only | — | U-only | P |
| Trust agents / Extend Unlock | More security settings > Trust agents | UI | All off | Convenience | U-only | P |
| Auto factory reset | Lock screen > Secure lock settings | UI | On (if backed up) | Wipe after 15 failed attempts | U-only | V |
| Lock network and security | Secure lock settings ([Samsung US](https://www.samsung.com/us/support/answer/ANS00091485)) | UI | On | Quick panel limited when locked | U-only | V |
| Lock instantly with side key | Secure lock settings | UI | On | — | U-only | P |
| Show Lockdown option | Secure lock settings ([Verizon](https://www.verizon.com/support/knowledge-base-306160/)) | UI | On | — | U-only | V |
| Make pattern visible | Secure lock settings | UI | Off | — | U-only | V |
| App pinning + ask PIN before unpin | More security settings > Pin windows | UI | On | — | U-only | P |
| SIM card lock | More security settings > SIM card lock | UI | On | PIN at every boot; PUK risk | U-only | P |

## Theft and loss: turn on everything that locks, choose on finding networks

Theft protection sits at Security and privacy > Lost device protection. It bundles Theft detection lock, Offline device lock, Identity check with Safe Places, a one-hour security delay and Remote lock. The delay covers turning Identity check off, biometric and lock changes, turning Find My Mobile off, and editing Safe Places ([Samsung UK](https://www.samsung.com/uk/support/mobile-devices/how-to-use-security-settings/)). The **finding networks are a real privacy-versus-recovery choice**, so the app should offer them as profiles rather than impose one value. Google's Find Hub has three tiers: off ("Without network"), busy places only (the default) and everywhere. Google can auto-enrol a device into the default after about two days ([Google Help](https://support.google.com/android/answer/14796936); [Android Authority](https://www.androidauthority.com/google-find-hub-automatic-enrollment-opt-out-apk-teardown-3587297/)). Samsung's offline finding has an option to encrypt the offline location ([Samsung US](https://www.samsung.com/us/support/answer/ANS10004549/)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Theft detection lock | Lost device protection > Theft protection | UI | On | Rare false locks | U-only | V |
| Offline device lock | Same | UI | On | — | U-only | V |
| Identity check | Same | UI | On | Delays your own sensitive changes away from Safe Places | U-only | V |
| Safe Places | Identity check | UI | None or minimal | Needs location | U-only | V |
| Remote lock | Theft protection | UI | On | — | U-only | V |
| Samsung Find "Allow this phone to be found" | Settings > Samsung account > Lost device protection | UI | On | Links the device to the Samsung account | U-only | V |
| Samsung offline finding + encrypt offline location | Same | UI | On + encrypt (anti-theft) or Off (privacy) | Takes part in a BLE mesh | U-only | V |
| Send last location | Find My Mobile | UI | On | Uploads location when battery is low | U-only | P |
| Samsung remote unlock | Same screen | UI | Off | Account compromise could unlock the phone | U-only | U |
| Google Find Hub + network level | Settings > Google > All services > Find Hub | UI | On; network "Without network" (privacy) or "Busy places" | Crowd participation | U-only | V |
| Google Theft protection | Settings > Google > All services > Theft protection | UI | On | — | U-only | V |
| Maintenance mode | Battery and device care > Maintenance mode ([Samsung UK](https://www.samsung.com/uk/support/mobile-devices/what-is-maintenance-mode-and-how-to-use-it-on-your-galaxy-phone-or-tablet)) | UI (one-step, situational) | Use before any repair | Data made in the mode is deleted | U-only | V |

## Debug, install and integrity surface: high value, all reversible

Developer and ADB state is the clearest "audit and fix" category. The keys are `@Readable`, so even a no-privilege app can report them. Turning them **off** is always allowed. An app running over Shizuku must warn that `adb_enabled=0` kills its own channel. The legacy `install_non_market_apps` key is inert since Android 8. Unknown-source access is now a per-app AppOp, covered in the next section. Restricted settings (Android 13+), mandatory since Android 15, blocks sideloaded apps from accessibility and notification-listener access until the user overrides it, and Enhanced Confirmation Mode tracks that state through the `ACCESS_RESTRICTED_SETTINGS` op ([Android Authority](https://androidauthority.com/android-15-restricted-settings-sideloading-3481098); [AOSP commit](https://android.googlesource.com/platform/frameworks/base/+/f8c229dbcdfd)). Malware such as SecuriDropper gets around it through session installers ([TechRepublic](https://www.techrepublic.com/fr/article/securidropper-malware-bypasses-android-13-restrictions/)), so the app should audit it rather than rely on it.

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Developer options | `G: development_settings_enabled`; `android.settings.APPLICATION_DEVELOPMENT_SETTINGS` | WSS (read: None) | 0 | Hides dev options; Settings also turns ADB off | R | V |
| USB debugging | `G: adb_enabled` | WSS | 0 | Breaks Shizuku-over-ADB | R (unless MDM) | V |
| Wireless debugging | `G: adb_wifi_enabled` | WSS | 0 | Breaks Shizuku | R | V |
| ADB authorisation auto-revoke | `G: adb_allowed_connection_time` (ms) | WSS | 86400000 (1 day) or the 7-day default | Re-pair more often | R-snap | V (key) / U (value) |
| Revoke USB debugging authorisations | Developer options button | UI | Revoke | — | Destructive (re-pair) | P |
| OEM unlocking | Developer options; read `ro.boot.flash.locked`, `ro.boot.verifiedbootstate` via getprop | UI (read: Shizuku) | Off; locked/green | — | U-only | P |
| Default USB configuration | Developer options | UI | No data transfer | — | U-only | P |
| Verify ADB installs | `G: verifier_verify_adb_installs` | WSS | 1 | — | R | V |
| Crash reports to installer | `G: send_action_app_error` | WSS | 0 | — | R | V |
| Debug app / wait for debugger | `G: debug_app`, `G: wait_for_debugger` | WSS | "" / 0 | — | R-snap | V |
| GPU debug layers | `G: enable_gpu_debug_layers`, `G: gpu_debug_app` | WSS | 0 / "" | — | R-snap | V |
| Hidden API policy | `G: hidden_api_policy` | WSS | Unset (delete key) | — | R-snap | V |
| Mock location app | AppOp `android:mock_location` deny; legacy `S: mock_location` 0 | Shizuku | Deny for all apps | Breaks GPS spoofers | R-snap | V/P |
| WebView provider | `G: webview_provider` | WSS (audit) | Trusted Google/Samsung WebView | Wrong value breaks every in-app browser | R-snap | V |
| Global HTTP proxy | `G: http_proxy`, `G: global_http_proxy_host` | WSS | Empty / `:0` | Breaks intentional proxies | R-snap | V |
| User CA certificates | `/data/misc/user/0/cacerts-added`; More security settings > User certificates | Shizuku (read; SELinux unverified) / UI to remove | None unexpected | Removing breaks corporate TLS inspection | U-only | P |
| Device admins / device or profile owner | `dumpsys device_policy` | Shizuku (read) | Only Find My Mobile / Google expected | Removing MDM breaks enrolment | U-only | U |
| Installer source per app | `pm list packages -i -3` | Shizuku (read) | Play or Galaxy Store | — | — | U |
| Patch level age | `Build.VERSION.SECURITY_PATCH` | None (read) | Under 90 days | — | — | U |
| Software update auto-download / Play system update | Security and privacy > Updates | UI | On / current | Data use | U-only | P |
| Play Protect scan + "improve harmful app detection" | Play Store > Play Protect | UI | Scan on; upload is a privacy choice | — | U-only | P |
| Restricted settings state per sideloaded app | `cmd appops get <pkg> ACCESS_RESTRICTED_SETTINGS` | Shizuku (read) | Flag `allow` | — | — | V (op) / U (shell write) |

## Per-app permissions: the strongest lever, and the most likely to break things

AppOps have five modes: allow 0, ignore 1, errored/deny 2, default 3 and foreground 4 ([AppOpsManager](https://developer.android.com/reference/android/app/AppOpsManager)). Shell can set them by package or uid. The documented `RUN_ANY_IN_BACKGROUND ignore` command stops a restricted app from running jobs, alarms, network or foreground services in the background ([AOSP app power management](https://source.android.com/docs/core/power/app_mgmt)). For permission-backed ops (camera, mic, location, contacts), PermissionController re-syncs uid modes, so `pm revoke` is the sturdier control. The app should **snapshot `cmd appops get <pkg>` and `dumpsys package <pkg>` before every change** so that `cmd appops reset <pkg>` or a regrant can roll it back. Each of these is a per-app toggle that the UI exposes as a grid of apps by control. Allowlist the default dialer, SMS app, keyboard, launcher and password manager, plus system and Play Services packages.

| Item | Mechanism (Shizuku) | Tier | Hardened (non-allowlisted 3P app) | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Accessibility services | `S: enabled_accessibility_services`, `S: accessibility_enabled`; `android.settings.ACCESSIBILITY_SETTINGS` | WSS (remove only) | Audited list | High if a needed a11y tool is removed | R-snap | V |
| Notification listeners | `S: enabled_notification_listeners`; `cmd notification disallow_listener <comp>`; `android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` | WSS / Shizuku | Audited list | Wear and automation apps break | R-snap | V (key) / U (cmd) |
| Notification assistant | `S: enabled_notification_assistant` | WSS | Default or none | Smart replies lost | R-snap | V |
| Draw over apps | `A SYSTEM_ALERT_WINDOW deny`; `android.settings.action.MANAGE_OVERLAY_PERMISSION` | Shizuku | Deny | Chat heads and screen filters break | R-snap | V |
| Install unknown apps | `A REQUEST_INSTALL_PACKAGES deny`; `android.settings.MANAGE_UNKNOWN_APP_SOURCES` | Shizuku | Deny (except one chosen store) | Can't sideload | R-snap | V (intent) / P (op) |
| Usage access | `A GET_USAGE_STATS deny`; `android.settings.USAGE_ACCESS_SETTINGS` | Shizuku | Deny | Wellbeing and launcher stats | R-snap | V |
| All files access | `A MANAGE_EXTERNAL_STORAGE deny` | Shizuku | Deny (except file manager/backup) | File managers break | R-snap | P |
| Modify system settings | `A WRITE_SETTINGS deny` | Shizuku | Deny | — | R-snap | V |
| Manage media | `A MANAGE_MEDIA deny` | Shizuku | Deny | More delete prompts | R-snap | P |
| Full-screen intents | `A USE_FULL_SCREEN_INTENT deny` ([Android 14 changes](https://developer.android.com/about/versions/14/behavior-changes-14)) | Shizuku | Deny (except dialer/alarm/VoIP) | Missed calls/alarms if misapplied | R-snap | P |
| Exact alarms | `A SCHEDULE_EXACT_ALARM deny` | Shizuku | Deny (except clock/calendar) | Late reminders | R-snap | P |
| Clipboard read | `A READ_CLIPBOARD ignore` | Shizuku | Ignore (except IME, password manager, notes) | Paste silently fails | R-snap | U |
| VPN consent | `A ACTIVATE_VPN ignore` | Shizuku | Ignore (except chosen VPN) | VPN app needs re-consent | R-snap | U |
| Screen-capture consent | `A PROJECT_MEDIA ignore` | Shizuku | Ignore | Android 14 already asks every session | R-snap | U |
| Picture in picture | `A PICTURE_IN_PICTURE ignore` | Shizuku | Ignore (non-video apps) | — | R-snap | V |
| Wi-Fi control | `A CHANGE_WIFI_STATE ignore` | Shizuku | Ignore | — | R-snap | U |
| Background restriction | `A RUN_ANY_IN_BACKGROUND ignore` | Shizuku | Ignore (non-messaging junk apps) | Sync and pushes stop | R-snap | V |
| Auto-revoke if unused | `A AUTO_REVOKE_PERMISSIONS_IF_UNUSED allow` ([App hibernation](https://developer.android.com/topic/performance/app-hibernation)) | Shizuku | Allow (hibernation on) | Rarely used apps lose permissions | R-snap | V (feature) / U (op semantics) |
| Camera / mic | `pm revoke … CAMERA / RECORD_AUDIO` or op `foreground` | Shizuku | Revoke or foreground-only | Scanners and voice notes | R-snap | V |
| Fine / coarse / background location | `pm revoke … ACCESS_*_LOCATION`; op `foreground` | Shizuku | Foreground only; background revoked | Geofencing, fitness | R-snap | V |
| SMS, call log, phone state, contacts, calendar | `pm revoke` the permission group | Shizuku | Revoke outside default role apps | Some apps crash on READ_PHONE_STATE | R-snap | V |
| Nearby devices (BT scan/connect/advertise, Wi-Fi, UWB) | `pm revoke …BLUETOOTH_SCAN` etc. ([Manifest.permission](https://developer.android.com/reference/android/Manifest.permission)) | Shizuku | Revoke unless it is an accessory app | Wearable apps break | R-snap | V |
| Photos/media, media location | `pm revoke READ_MEDIA_* / ACCESS_MEDIA_LOCATION` | Shizuku | Selected-photos only; media location revoked | Galleries | R-snap | V/U |
| Body sensors, activity recognition | `pm revoke` | Shizuku | Revoke unless health app | — | R-snap | V/U |
| Notifications | `pm revoke … POST_NOTIFICATIONS` + `pm set-permission-flags … user-set` ([docs](https://developer.android.com/develop/ui/views/notifications/notification-permission)) | Shizuku | Revoke for spammy apps | Missed alerts | R | V |
| Battery-optimisation exemption | `dumpsys deviceidle whitelist -<pkg>` | Shizuku | Remove 3P apps that don't need push | Delayed messages | R-snap | U |
| Standby bucket | `am set-standby-bucket <pkg> restricted` ([App Standby Buckets](https://developer.android.com/topic/performance/appstandby)) | Shizuku | Restricted for rarely used apps | Not durable; system re-buckets | R | V |
| Background data per app | `cmd netpolicy add restrict-background-blacklist <uid>` | Shizuku | Blacklist trackers/junk | Sync stops on mobile data | R-snap | U (syntax) |
| Data Saver (global) | `cmd netpolicy set restrict-background true` ([Data Saver](https://developer.android.com/training/basics/network-ops/data-saver)) | Shizuku | Optional | Background sync on metered networks | R | V |
| Hibernate app | `cmd app_hibernation set-state <pkg> true` | Shizuku | For unused apps | Permissions reset; no pushes | U-only (permissions not regranted) | P |
| Suspend app (quarantine) | `pm suspend <pkg>` | Shizuku | Suspicious apps only | App unusable | R | U |
| Audit-only rows | `QUERY_ALL_PACKAGES`, `USE_EXACT_ALARM`, `SYSTEM_EXEMPT_FROM_*`, `READ_DEVICE_IDENTIFIERS` via `cmd appops query-op` | Shizuku (read) | Flag unexpected holders | — | — | U |

## Sensors, assistants and telemetry: AOSP keys plus Samsung UI

The global camera and microphone kill switches are real shell controls. `cmd sensor_privacy enable microphone` is in AOSP ([AOSP commit mirror](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/6a227526f15bb408ac9bb36bbd6497b41e744646)). With the toggle on, cameras return a blank feed and mics return silence, but the telephony mic still works during calls ([AOSP Sensors off](https://source.android.com/docs/core/interaction/sensors/sensors-off)). The assistant-capture keys stop the default assistant from reading screen text or taking screenshots. The DISA STIG requires assistants off and Galaxy AI "Process data only on device" on ([DISA STIG](https://cyber.trackr.live/stig/Samsung_Android_OS_15_with_Knox_3.x_COBO/1/3)). Turning on-device-only processing on degrades the cloud AI tools ([9to5Google](https://9to5google.com/2025/02/20/how-to-turn-on-galaxy-ai-on-device-processing/)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Camera kill switch | `cmd sensor_privacy enable camera` | Shizuku | On when not needed | All camera apps blank | R | V (behaviour) / P (cmd) |
| Microphone kill switch | `cmd sensor_privacy enable microphone` | Shizuku | On by default | Voice notes and video calls silent | R | V |
| Location master | `cmd location set-location-enabled false` ([LocationShellCommand](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/core/java/com/android/server/location/LocationShellCommand.java#56)); `android.settings.LOCATION_SOURCE_SETTINGS` | Shizuku | Off when not needed | Maps, Find My, Safe Places | R | V |
| Wi-Fi scanning (location) | `G: wifi_scan_always_enabled` or `cmd wifi set-scan-always-available disabled` | WSS / Shizuku | 0 | Lower location accuracy | R | V |
| Bluetooth scanning (location) | `G: ble_scan_always_enabled` | WSS | 0 | Weaker offline finding | R | V |
| Google Location Accuracy | Location > Location services | UI | Off unless needed | Slower fix | U-only | P |
| Emergency Location Service | Location > Location services | UI | **On** (safety) | — | U-only | P |
| Assistant reads screen | `S: assist_structure_enabled` | WSS | 0 | Circle to Search / screen context lost | R | V |
| Assistant screenshots | `S: assist_screenshot_enabled` | WSS | 0 | Same | R | V |
| Default assistant | `S: assistant`, `S: voice_interaction_service` | WSS (role manager may rewrite) | "" if unused | Side-key/voice assistant gone | R-snap | V |
| Content capture | `S: content_capture_enabled` | WSS | 0 | System intelligence suggestions | R | V |
| Clipboard access alert | `S: clipboard_show_access_notifications` (@hide) | WSS (read: Shizuku) | 1 | Toasts | R | V |
| Spell checker | `S: spell_checker_enabled` | WSS | 0 | No spell check | R | V |
| Process data only on device | Settings > Galaxy AI / Advanced intelligence | UI | On | Cloud AI features off | U-only | V |
| Send diagnostic data (Samsung) | Privacy > Send diagnostic data | UI | Off | — | U-only | P |
| Customisation Service | Privacy > Customisation Service ([Samsung](https://www.samsung.com/us/account/customization-service)) | UI | Off; delete collected data | Personalised suggestions lost | U-only | V |
| Samsung marketing information | Privacy / Samsung account | UI | Off | — | U-only | U |
| Google usage and diagnostics | Settings > Google | UI | Off | — | U-only | P |
| Advertising ID | Settings > Google > Ads | UI | Delete | — | Destructive (new ID if re-enabled) | P |
| Android System Intelligence | Privacy | UI | Off or limited | Smart suggestions lost | U-only | U |
| Default keyboard / enabled IMEs | `S: default_input_method`, `S: enabled_input_methods` | WSS (audit) | Trusted IME only | Wrong value leaves no keyboard | R-snap | V |
| Autofill / credential providers | `S: autofill_service`, `S: credential_service(_primary)`; `android.settings.CREDENTIAL_PROVIDER` | WSS (audit) | One trusted provider | Logins stop autofilling | R-snap | V (keys) / U (Samsung intent) |
| Default apps (browser, SMS, dialer) | `android.settings.MANAGE_DEFAULT_APPS_SETTINGS` | UI | Trusted apps | — | U-only | U |

## Radios and Wi-Fi: shell can toggle four radios, never the cellular layer

On Android 16, shell can toggle Wi-Fi, Bluetooth and NFC because their shell commands keep explicit non-privileged lists. Everything else in those shells needs root, including `start-softap` ([WifiShellCommand](https://android.googlesource.com/platform/packages/modules/Wifi/+/refs/heads/android16-release/service/java/com/android/server/wifi/WifiShellCommand.java#155); [NfcShellCommand](https://android.googlesource.com/platform/packages/modules/Nfc/+/refs/heads/android16-release/NfcNci/src/com/android/nfc/NfcShellCommand.java#55); [BluetoothShellCommand](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/android16-release/service/src/com/android/server/bluetooth/BluetoothShellCommand.java#120)). The **state-mirror keys** (`wifi_on`, `bluetooth_on`, `airplane_mode_on`) store a value that the service never acts on, so the app must use `cmd`. Cellular hardening is UI-only and depends on hardware. The 2G toggle on Samsung is carrier-controlled ([Samsung Community](https://r2.community.samsung.com/t5/Galaxy-S/One-ui-7-2G-connectivity/m-p/19650605/highlight/true)). Android 16's Mobile network security notifications are off by default and appear only if the modem supports IRadio 3.0 disclosure APIs ([AOSP](https://source.android.com/docs/security/features/cellular-security/mobile-network-security)), and the Exynos 2400e's support for them is unconfirmed. Non-persistent MAC randomization re-randomizes after 24 hours ([AOSP MAC randomization](https://source.android.com/docs/core/connect/wifi-mac-randomization-behavior)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Wi-Fi radio | `cmd wifi set-wifi-enabled disabled` | Shizuku | Off when idle | — | R | V (AOSP) / U (One UI) |
| Bluetooth radio | `cmd bluetooth_manager disable` | Shizuku | Off when idle | Watches and buds | R | V/U |
| NFC | `cmd nfc disable-nfc`; `android.settings.NFC_SETTINGS` | Shizuku | Off when not paying | Wallet | R | V/U |
| UWB | `G: uwb_enabled` (@hide); Connections > Ultra-Wideband | WSS (read: Shizuku) | 0 | Digital keys, SmartTag precision | R | V (key) / U (S24 FE has UWB) |
| Airplane-mode radios | `G: airplane_mode_radios`, `G: airplane_mode_toggleable_radios` | WSS | Include bt, wifi, nfc, uwb / remove bt, wifi | Can't use BT on flights | R-snap | V |
| Bluetooth discoverability | `Y: bluetooth_discoverability`, `…_timeout` | WSS | 0 / short | — | R | V |
| Disabled BT profiles | `G: bluetooth_disabled_profiles` (bitmask) | WSS | Unused profiles | Wrong bit breaks audio/car | R-snap | V (key) / U (bits) |
| Open-network notifications | `G: wifi_networks_available_notification_on` | WSS | 0 | — | R | V |
| Wi-Fi wakeup near saved networks | `G: wifi_wakeup_enabled` | WSS | 0 | — | R | V |
| Scorer auto-connect to open Wi-Fi | `G: network_recommendations_enabled` | WSS | 0 | — | R | V |
| Passpoint / Hotspot 2.0 | `cmd wifi set-passpoint-enabled disabled`; Intelligent Wi-Fi > Hotspot 2.0 | Shizuku | Off | Carrier Wi-Fi offload | R | V (cmd list) / U (path) |
| Turn on Wi-Fi automatically / auto-reconnect public | Intelligent Wi-Fi; per network | UI | Off | Manual reconnects | U-only | P |
| MAC address type | Wi-Fi > network > MAC address type; Developer options > non-persistent MAC | UI | Randomised; non-persistent | Captive-portal re-login | U-only | V |
| Mobile data always on | `G: mobile_data_always_on` | WSS | 0 | Slower Wi-Fi to cell handover | R | V |
| Adaptive connectivity | `S: adaptive_connectivity_enabled` (@hide) | WSS (read: Shizuku) | User choice | — | R | V |
| Device name broadcast | `G: device_name`, `G: wifi_p2p_device_name` | WSS | Generic name | — | R-snap | V |
| Nearby device scanning | More connection settings | UI | Off | No proximity pairing pop-ups | U-only | P |
| Quick Share visibility | Quick panel > Quick Share | UI | Contacts only or Off | — | U-only | P |
| Nearby share component | `S: nearby_sharing_component` | WSS (audit) | "" or trusted | — | R-snap | V |
| Mobile hotspot / Auto Hotspot | Connections > Mobile Hotspot and Tethering | UI (no shell stop) | Off; WPA3 if used | — | U-only | P |
| Wi-Fi Direct | Wi-Fi > Wi-Fi Direct | UI | Disconnected | — | U-only | P |
| Link to Windows, Samsung Flow, Call & text on other devices | Connected devices | UI (or disable the package below) | Off | Continuity features | U-only | P |
| 2G / 2G network protection | Connections > Mobile networks; Safety Center per-SIM ([AOSP toggle-2g](https://source.android.com/docs/security/features/cellular-security/toggle-2g)) | UI (no non-root key) | 2G off | No service in 2G-only areas | U-only | V (existence) / P (carrier) |
| Mobile network security notifications | Safety Center > Mobile network security | UI | On if shown | — | U-only | V (AOSP) / U (S24 FE) |
| Null-cipher / require encryption | Mobile network settings, if present ([Google blog](https://security.googleblog.com/2023/08/android-14-introduces-first-of-its-kind.html)) | UI | On if present | — | U-only | U (Samsung) |
| Data roaming | `G: data_roaming` | WSS | 0 | — | R | V |
| Preferred network mode | `G: preferred_network_mode` | WSS | **Audit only**, do not write | A wrong int drops service | — | V (key) / U (values) |
| Wi-Fi calling, RCS chat | Phone / Messages settings | UI | Off if unused | Calls indoors, chat features | U-only | U |

## DNS, VPN and the time and probe endpoints

The domain layer gets the best ratio of value to breakage when it uses a curated list instead of hand-picked hosts. Hagezi's **Samsung native tracker list** (about 160 domains) is designed not to break anything. It covers `dc.dqa.samsung.com`, `*.di.atlas.samsung.com`, `*.runestone.samsung.com`, `diagmon-*.samsungdm.com`, `smetrics.samsung.com`, `acr0.samsungcloudsolution.com` and the Digital Turbine silent-install hosts `*-samsung.dtignite.com` ([Hagezi native.samsung](https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/native.samsung.txt)). Pair it with one main tier, Pro, plus TIF for threats ([hagezi/dns-blocklists](https://github.com/hagezi/dns-blocklists)). For in-app SDK telemetry, Perflyst's list covers Firebase Analytics, Crashlytics, DoubleClick, AppsFlyer and Adjust. It deliberately leaves `graph.facebook.com` unblocked, and blocking `api.branch.io` breaks deep links ([Perflyst](https://raw.githubusercontent.com/Perflyst/PiHoleBlocklist/master/android-tracking.txt)). **Private DNS overrides a VPN's DNS**, so the app should lint for `private_dns_mode=hostname` set while an always-on VPN is active ([Privacy Guides forum](https://discuss.privacyguides.net/t/using-vpn-dns-on-android/32047)).

| Item | Mechanism | Tier | Hardened | Risk / breakage | Rev. | Conf. |
|---|---|---|---|---|---|---|
| Private DNS | `G: private_dns_mode=hostname`, `G: private_dns_specifier=<host>` | WSS | DoT to a filtering resolver (AdGuard DNS with Hagezi Pro + TIF + Samsung native) | A typo kills all DNS; captive portals | R-snap | V (keys) |
| Always-on VPN + lockdown | `S: always_on_vpn_app` (not readable), `S: always_on_vpn_lockdown`; `android.settings.VPN_SETTINGS` | UI recommended (WSS can write) | Trusted VPN, lockdown 1 | No connectivity when the VPN is down | U-only | V (keys) / P |
| Private DNS + VPN conflict lint | Read both keys | Shizuku (read) | Warn | — | — | V (behaviour cited) |
| Captive-portal probe | `G: captive_portal_https_url`, `…_http_url`, `…_use_https=1`; `captive_portal_mode` ([Mullvad](https://mullvad.net/en/help/configure-connectivity-checks-on-android)) | WSS | Redirect URL; keep mode 1 | Mode 0 breaks hotel/airport logins | R-snap | V |
| NTP server | `G: ntp_server` | WSS | Trusted host | Bad host means clock drift, then TLS errors | R-snap | V |
| Automatic date/time and zone | `G: auto_time`, `G: auto_time_zone` | WSS | 1 / 1 | — | R | V |
| Telemetry domain profile | Private DNS provider list or RethinkDNS VPN-mode firewall | UI (external app) | Samsung native + Pro + TIF | Pro++ and above can break features | R | V |
| **Allow-list (never block)** | `*.ospserver.net`, `fota-apis.samsungdm.com` (exact name), `samsungotn.net` ([Samsung Dev Forum](https://forum.developer.samsung.com/t/list-of-update-urls-and-protocols/28491)) | — | Allow | Blocking stops OTA updates | — | P |

## Package disabling: safe telemetry targets and a firm keep list

Use `pm disable-user --user 0` (Shizuku) and undo with `pm enable` or `cmd package install-existing` ([DroidWin](https://droidwin.com/debloat-remove-bloatware-from-samsung-devices-via-adb/)). Never use `pm uninstall` on anything rated caution or worse. UAD-NG's "Recommended" tier and a One UI 8 test on a Galaxy S24+ (Willie169) support the targets below ([UAD-NG](https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json); [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)). Disabled packages can come back after an OTA update, so the audit must re-check after each update. Package presence varies by CSC, so filter against `pm list packages -s` first.

| Group (each package one toggle) | Packages | Rating | Breakage | Conf. |
|---|---|---|---|---|
| Samsung profiling/telemetry | `com.samsung.android.rubin.app`, `…dbsc`, `…svcagent`, `…knox.analytics.uploader`, `…intelligenceservice2`, `…dsms`, `com.samsung.locationhistory`, `…ipsgeofence`, `…smartsuggestions` | Safe | Personalisation lost | V (UAD) |
| Push-install vectors | `com.samsung.android.app.omcagent`, `…mapsagent`, `…app.updatecenter`, `com.facebook.appmanager`, `com.facebook.services`, `com.facebook.system` | Safe | Partner app installs stop (intended) | V |
| Remote support | `com.rsupport.rs.activity.rsupport.aas2` (Smart Tutor) ([Samsung IN](https://www.samsung.com/in/support/mobile-devices/what-is-smart-tutor-in-samsung-smart-phones/)) | Safe | No remote support | P |
| Bixby and always-listening | `com.samsung.android.bixby.agent`, `…bixby.wakeup`, `…bixbyvision.framework`, `…visionintelligence`, `com.android.hotwordenrollment.okgoogle` | Safe | Voice assistant lost | V |
| Third-party data sharing | `com.hiya.star`, `…smartcallprovider`, `com.microsoft.appmanager`, `com.samsung.android.mdx`, `com.microsoft.skydrive` | Safe | Caller ID labels, Link to Windows | V |
| Ads/feedback (Google) | `com.google.android.adservices.api`, `com.google.android.feedback` | Safe | — | V |
| Proximity surface (if unused) | `com.samsung.android.easysetup`, `…beaconmanager`, `…oneconnect`, `…galaxycontinuity`, `…mdecservice`, `…mcfds` | Safe | Nearby scanning, SmartThings, continuity | V |
| Caution (opt-in only) | `…dqagent`, `…klmsagent` (Health/Secure Folder/Pay), `…scpm` (Sound Quality crash), `…aware.service`, `…mcfserver`, `com.google.android.apps.wellbeing` | Caution | Documented crashes or feature loss | V |

## The hard deny list

The app should hard-code these and refuse them even when the user asks, because the failure modes are lockout, bootloop, lost updates or a silent drop in security.

**Packages, never disable or uninstall.** `com.samsung.android.kgclient` locks the device behind a full-screen overlay until factory reset ([UAD-NG](https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json)). `com.sec.android.diagmonagent` causes a relaunch-and-crash loop, so use the Send diagnostic data toggle instead. Also on this list: `com.samsung.android.fmm` (crashes on One UI 8, [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)), `com.wssyncmldm` and `com.sec.android.soagent` (OTA), `com.samsung.ucs.agent.boot`, `com.samsung.knox.keychain`, `com.samsung.android.knox.*`, `com.samsung.knox.securefolder`, `com.samsung.android.rampart` (Auto Blocker), `com.samsung.android.sm.devicesecurity*`, `com.samsung.android.server.wifi.mobilewips`, `com.samsung.android.mtp`, `com.osp.app.signin`, `com.sec.android.app.SecSetupWizard`, `com.google.android.setupwizard`, `com.android.systemui`, `com.samsung.android.honeyboard`, `com.samsung.android.app.smartcapture`, `com.samsung.android.wifi.softap.resources`, `com.sec.location.nsflp2`, `com.google.android.gms`, `com.google.android.gsf`, `com.google.android.configupdater`, `com.google.android.apps.turbo`, `com.android.printspooler`, `com.android.bips`, and the IMS stack (`com.sec.ims.android`, `com.samsung.commonimsservice`, `com.samsung.ims.smk`). Leave `com.sec.android.app.samsungapps` (Galaxy Store) and `com.samsung.android.app.routines` alone by default, since updates and Samsung Pay depend on the Store.

**Settings keys, never write.** Never write `device_provisioned` or `user_setup_complete`, the only critical keys SettingsProvider force-syncs ([SettingsProvider L285-293](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#285)), because setting them to 0 re-exposes setup paths. Never write `secure_frp_mode`, `safe_boot_disallowed`, or `verifier_verify_adb_installs` to 0. Never write `preferred_network_mode`, `webview_provider`, `default_input_method`, `enabled_input_methods`, `autofill_service`, `credential_service` or `assistant` except to restore a snapshot. Never write the state mirrors (`wifi_on`, `bluetooth_on`, `airplane_mode_on`), and never write `device_config` flags: Android 16 is narrowing shell's `WRITE_DEVICE_CONFIG` behind `protect_device_config_flags`, Phenotype sync overwrites values, and the security-relevant flags were not verified ([Shell manifest L152-155](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/Shell/AndroidManifest.xml#152)).

**Actions, never perform.** Never *add* entries to `enabled_accessibility_services` or `enabled_notification_listeners`. Shell writes bypass the restricted-settings UI, so this is a malware technique, not a feature. Never turn Play Protect or Auto Blocker off. Never remove Find My Mobile's device admin. Never block FOTA domains. Never run `pm uninstall` without `--user 0`, `pm clear` on system packages, `start-softap`, or anything needing root. Never apply bulk AppOps or `pm revoke` to system, Play Services, launcher, keyboard, dialer or SMS packages without a hard allowlist. Never write anything without a read-back check and a stored snapshot.

## Conclusion

The catalogue changes the product's shape. A toggle app sounds like it should mostly write, but **only about a quarter of the controls are writable without root**, and the highest-impact ones (Auto Blocker Max, Advanced Protection, Theft protection with Identity check, 2G) are permanently UI-only. The right model is therefore a scored audit in which each control carries its tier. Writes are a convenience layered on top for the WSS and Shizuku rows. The other 110-odd items become verified deep links plus a recorded user confirmation that the app re-checks wherever a readable signal exists. Two further implications follow. **WSS alone covers most of the safe writes**, so Shizuku should be optional and reserved for per-app AppOps, radios and debloating. Second, a single device session that diffs `settings list` around each Samsung toggle would turn several UI-only rows into readable checks. That session also makes up for the main weakness here: nothing in this catalogue has yet been run on a One UI 8 S24 FE.
