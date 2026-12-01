# Samsung audit app: advanced (Shizuku/ADB, non-root) controls for Galaxy S24 FE (One UI 8 / Android 16)

Scope note: research used about 9 tool calls. Many command-level details come from community sources or general Android knowledge and are marked as such. I found no source specific to the S24 FE; the closest is an S24+ on One UI 8.

## Safe Samsung debloat for attack-surface reduction

### Takeaway
Use `pm disable-user --user 0 <pkg>` (reversible with `pm enable`) rather than `pm uninstall --user 0`, apply it in small batches, and keep a curated "never touch" list. No authoritative per-package safety list exists for One UI 8. UAD-NG and one S24+/One UI 8 community list are the best available references.

### Cited Findings
- UAD-NG is a Rust GUI that removes system apps over ADB on non-rooted devices. It disclaims all responsibility ("use at your own risk"), and the package list and categories live in its wiki/JSON, not the README — [UAD-NG GitHub](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation)
- The original UAD project tracked a "Bootloop with Google debloat list on Android 11 (and higher)" issue, which shows that aggressive lists can break boot — [UAD GitLab issue 43](https://gitlab.com/W1nst0n/universal-android-debloater/-/issues/43)
- An S24+ (SM-S9260), Android 16 / One UI 8 list disabled Bixby, Samsung Cloud, DeX, Smart Switch, SmartThings, Galaxy Store, Samsung Pass, PaymentFramework, `com.samsung.android.knox.mpos`, Secure Folder, Dynamic System Updates, Meta/Microsoft apps and more, and re-enabled them with `pm enable` — [Willie169 Samsung-Android-Debloat-List](https://github.com/Willie169/Samsung-Android-Debloat-List)
- Breakage noted in that list: disabling Filter Provider can crash Camera; disabling Gallery or Photo Editor breaks Camera previews; disabling Samsung Cloud Assistant can crash Sound quality and effects — [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)
- Keep list from the same source: Google Play Store (Play Integrity and installs in other profiles), One UI Home, Samsung Keyboard, Samsung capture, Samsung Account, gesture navigation packages, TalkBack, NFC Service, Samsung Location SDK (GPS), My Files (Settings crash), Find My Mobile, DiagMonAgent, Smart View, Work Setup, CameraExtensionsProxy, and `com.samsung.android.wifi.softap.resources` (mobile data and hotspot). Print Spooler appears in both its disabled and keep sections — [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)
- A community gist marks `com.google.android.modulemetadata` and `com.samsung.android.wifi.resources` as "NEVER REMOVE". The source is unverified — [gist MrCarb0n](https://gist.github.com/MrCarb0n/ba03e7697f3a32908c64ce7be8ee35fb)
- Auto Blocker is a Knox system-security feature, not a separately named app, and has been on by default since One UI 6. It blocks sideloads from unauthorized sources, commands sent over USB cables, and USB system-software installs, and it enables Message Guard. Its optional "Maximum restrictions" adds app scanning and blocks device admin apps, work profiles, automatic attachment downloads, link previews and shared albums, and strips location from shared photos — [Samsung Knox whitepaper](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)
- `com.samsung.android.sm.devicesecurity` and `com.samsung.android.rampart` (the Auto Blocker/Device Protection area) appear in the sysapps.bayton.org catalogue. That site warns that it does not yet classify packages as safe to change — [bayton sysapps devicesecurity](https://sysapps.bayton.org/packages/com.samsung.android.sm.devicesecurity), [rampart](https://sysapps.bayton.org/packages/com.samsung.android.rampart)

### Inferences
- Recommended app design: offer a "Recommended / attack-surface" tier, mainly Samsung/third-party preloads with network or messaging exposure (Meta, Microsoft, Bixby, Samsung Free, ad/marketing services). Put a hard block on Knox/rampart/devicesecurity, Samsung Account, Play Store/Services, modulemetadata, wifi/softap resources, telephony, SystemUI/launcher, Find My Mobile and Software update (`com.wssyncmldm`, `com.sec.android.soagent` — my knowledge, unverified for One UI 8).
- Disabling Galaxy Store or Samsung Account may stop Samsung app updates. Disabling Software update removes OTA security patches, which defeats the purpose of hardening.
- Disable-user is reversible and survives reboot. `pm uninstall --user 0` is also restorable (`cmd package install-existing`) but harder for users. Factory reset restores everything.
- Disabling Device Protection/Auto Blocker packages could silently remove Message Guard (a zero-click mitigation), so never offer it.

### Gaps
- No UAD-NG per-package category data was fetched (Recommended/Advanced/Expert/Unsafe for Samsung). The app should consume UAD-NG's `uad_lists.json` directly.
- No S24 FE-specific (Exynos 2400e) breakage reports were found.
- It is unknown whether disabling `knox.mpos` or Secure Folder affects Knox attestation. The Willie169 list notes no breakage.

## Permission / appops auditing

### Takeaway
Shizuku gives shell-level access to `cmd appops`, `pm`, `dumpsys` and `settings`. That is enough to enumerate special-access grants and to set ops to `ignore`. Persistence can vary, so the app should re-verify state.

### Cited Findings
- AppOps covers both permission-backed ops (such as camera) and non-permission functions such as `OP_READ_CLIPBOARD`. Setting "ignore" usually feeds the app blank data instead of an error. Modifiable ops vary by OS version and OEM — [Rikka App Ops guide](https://appops.rikka.app/guide)
- `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore`, then `cmd appops write-settings` to persist — [gist samolego](https://gist.github.com/samolego/df2aa9fcf9224fcb000972758aaec4dd)
- Since Android 12 the system blocks clipboard reads from background apps. Community scripts remove READ_CLIPBOARD via adb — [block-clipboard-android](https://github.com/jogerj/block-clipboard-android/blob/main/README.md)
- Android 10+ may modify, sync or reset AppOps, so changes may not persist — [px-app](https://github.com/ikas-mc/px-app)
- A user report says `appops set ... ignore` did not take effect when checked — [Automate group](https://groups.google.com/g/automate-user/c/--BpiZ31ntg)
- `appops set --uid <pkg> MANAGE_EXTERNAL_STORAGE allow` is documented syntax — [Android dev docs](https://developer.android.com/training/data-storage/manage-all-files?hl=th)

### Inferences (my own Android knowledge, not sourced in this session; verify on device)
- Audit sources: `settings get secure enabled_accessibility_services`; `settings get secure enabled_notification_listeners`; `dumpsys device_policy` (active admins); `cmd appops query-op SYSTEM_ALERT_WINDOW allow`, and similarly for REQUEST_INSTALL_PACKAGES, GET_USAGE_STATS and ACTIVATE_VPN; `dumpsys connectivity` / `settings get secure always_on_vpn_app`.
- Mitigations: set READ_CLIPBOARD and RUN_ANY_IN_BACKGROUND to `ignore`, REQUEST_INSTALL_PACKAGES to `deny`, and SYSTEM_ALERT_WINDOW to `ignore` for apps that are not in use. Auto-revoke of unused permissions can be checked with `cmd appops get <pkg> AUTO_REVOKE_PERMISSIONS_IF_UNUSED` (allow means auto-revoke is on). Risk: low to medium (notifications or sync break). Reversible with `cmd appops reset <pkg>` or by setting `default`.
- Do not toggle accessibility or device-admin state blindly: removing Samsung's or Find My Mobile's admin breaks remote lock and wipe. The app should only report these, then deep-link to the Settings UI.

### Gaps
- No primary AOSP doc fetched for the full `cmd appops` mode list (allow/ignore/deny/default/foreground).
- Samsung-specific behaviour of RUN_ANY_IN_BACKGROUND versus Samsung's own "sleeping apps" battery manager was not verified.

## Network hardening

### Takeaway
Captive-portal control via `settings put global captive_portal_mode` is well documented. Scan toggles and per-app background data restriction are standard but were not verified for One UI 8 in this session.

### Cited Findings
- `captive_portal_mode`: 0 disables connectivity checks, 1 (default) prompts for sign-in, 2 avoids networks with portals. Set it with `adb shell settings put global captive_portal_mode <n>` — [Mullvad](https://mullvad.net/en/help/configure-connectivity-checks-on-android)

### Inferences
- Disabling captive-portal checks can show Wi-Fi as having "no internet" and break hotel or airport sign-in. It is better to point `captive_portal_https_url` at a privacy-friendly endpoint than to disable it. Fully reversible.
- `settings put global wifi_scan_always_enabled 0` and `ble_scan_always_enabled 0` reduce passive location exposure (unverified key names on One UI 8; Samsung also exposes these under Location > Location services). Low risk, reversible.
- Per-app background data: `cmd netpolicy add restrict-background-blacklist <uid>` (AOSP shell command; verify). Low risk.
- NFC off: `svc nfc disable`. Wi-Fi auto-connect to open networks: `settings put global wifi_networks_available_notification_on 0` or Samsung's "Auto connect to Wi-Fi". Unverified.
- RethinkDNS runs as a VPN. Restricting background data or setting RUN_ANY_IN_BACKGROUND to ignore for RethinkDNS will break the firewall. Exempt the active VPN app (`settings get secure always_on_vpn_app`) and recommend "Block connections without VPN" (lockdown). Captive-portal pings bypass some VPNs, which is a reason to change the URL.

### Gaps
- No source found confirming that the One UI 8 keys match AOSP or that Samsung's "Wi-Fi Intelligent" features don't re-enable scanning.

## Detection features

### Takeaway
All of these are read-only and zero-risk. These are the highest-value features for an audit app.

### Cited Findings
- User-installed CA certs live in `/data/misc/user/<userId>/cacerts-added`. Since Android 14, system CAs live in an APEX `cacerts` directory. Only a subset of apps trust user CAs — [HTTP Toolkit](https://httptoolkit.com/blog/android-14-install-system-ca-certificate/), [Go issue 71258](https://golang.org/issue/71258)
- Device-policy CA APIs include certs that a user installed by other means — [AOSP/e commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/05dc9f764c9d399add8b7495e680f66d098c55eb)

### Inferences (verify)
- Installer source: `pm list packages -i -3` (or `-U --show-versioncode`). Flag any installer that is not `com.android.vending` or `com.sec.android.app.samsungapps`, or is null.
- Developer options and USB debugging: `settings get global development_settings_enabled`, `adb_enabled`, `adb_wifi_enabled`. Note that the app itself needs Shizuku, which needs wireless debugging; report this honestly and advise turning it off after use.
- Patch freshness: `getprop ro.build.version.security_patch` compared with the current date (flag if older than 90 days). Also `ro.boot.verifiedbootstate` (green), `ro.boot.flash.locked`, and `ro.boot.warranty_bit` (Knox fuse).
- Unknown device admins: `dumpsys device_policy`. Flag any admin that is not Samsung/Google.
- Auto Blocker state: no confirmed settings key was found (a gap).

### Gaps
- Reading `/data/misc/user/0/cacerts-added` from the shell UID may be denied by SELinux; this is unverified. The fallback is the Settings > Security > User certificates deep link.
- The settings key for Auto Blocker is unknown.

## Dangerous / exclude

### Takeaway
Exclude anything that can bootloop, disable updates, or weaken Knox.

### Cited Findings
- Bootloops from aggressive debloat lists on Android 11+ — [UAD issue 43](https://gitlab.com/W1nst0n/universal-android-debloater/-/issues/43)
- Crash-prone removals: My Files, Samsung Account, Location SDK, wifi softap resources, NFC Service — [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)

### Inferences
- Exclude: removing modulemetadata, SystemUI, Settings, telephony, Knox, rampart or devicesecurity, Play Services/Play Store, or the OTA packages; `pm uninstall` without `--user 0`; `settings put global` keys such as `package_verifier_enable 0` (weakens Play Protect); changing `hidden_api_policy`; force-disabling the app's own Shizuku; turning off Find My Mobile's device admin; and mass `cmd appops reset` across system apps.
- Always snapshot state (package enabled list, appops per package, settings values) before changes so the user can undo with one tap.

### Gaps
- No documented hard-brick cases from non-root disable-user on Samsung. Bootloops are recoverable via factory reset, which loses data.
