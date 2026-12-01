# Build the auditor read-first, fix second

A non-root Samsung audit app can go well beyond the Settings UI, but most of its value comes from **reading** state that Settings scatters or hides, not from writing it. With Shizuku (shell uid 2000), it can read and write AOSP `global`/`secure` keys, run `cmd appops`, `pm disable-user`, `cmd netpolicy` and `dumpsys`, and audit special-access grants, installer sources, device admins and user CA certificates. With a one-time `adb shell pm grant … WRITE_SECURE_SETTINGS`, it can keep toggling settings keys after Shizuku stops, but it cannot run `pm`, `appops` or radio commands. With no privilege, it can still read patch level, lock-screen security, developer options, ADB state, Private DNS mode and enabled accessibility services. The hard limit is Samsung itself. **No public source names the settings keys behind Auto Blocker, Maximum restrictions, Theft protection, Message Guard or Maintenance mode**, and the Knox SDK is closed to individual developers. Treat those as deep-link-only until someone dumps the keys on a real S24 FE. The dangerous zone is narrow and well defined: anything that can bootloop the phone, stop OTA updates, weaken Play Protect or Knox, or remove Find My Mobile's device admin. The right v1 is a Kotlin/Compose app built from small `Check` plugins, each declaring the privilege tier it needs. It ships about 20 read-only checks, a few reversible writes (captive portal, scan toggles, lock-screen notification privacy, Private DNS/VPN conflict, appops `ignore` for clipboard/overlay/install) and deep links for everything Samsung-specific. Debloating and network policy go to the backlog.

## Three privilege tiers decide what the app can touch

Android splits capability sharply by uid, so the architecture should follow the same lines. Writing `Settings.Secure` or `Settings.Global` requires WRITE_SECURE_SETTINGS. Without it, writes fail with a "Permission denial" error ([Settings.Secure](https://developer.android.com/reference/android/provider/Settings.Secure); [Katalon forum](https://forum.katalon.com/t/how-to-resolve-permission-denial-write-secure-settings-error-when-starting-a-mobile-test-on-android-with-katalon/159132)). The shell uid already holds that permission, and so does an app that receives a one-time adb grant, the pattern SetEdit uses ([SetEdit](https://play.google.com/store/apps/details?id=by4a.setedit22)). There are two caveats. On Android 14, some Secure keys are readable only by apps targeting SDK 33 or lower ([KDE bug 493990](https://bugs.kde.org/show_bug.cgi?id=493990)). On One UI, apps targeting API 23+ got an IllegalArgumentException on some secure writes that ADB could still perform ([Samsung dev forum](https://forum.samsung.com/t/unable-to-execute-putint/29264)). So the grant tier is real but leaky, and every write must be read back to confirm it took effect.

Shizuku is the top non-root tier. Its MIT-licensed API offers `ShizukuBinderWrapper` for direct Binder calls to system services and `UserService` for running your own AIDL service as uid 2000 or 0. A UserService is not killed on unbind, so it needs an explicit destroy method ([Shizuku-API](https://github.com/RikkaApps/Shizuku-API)). App Manager's three tiers (no privilege, ADB/root, root-only) and its separate `server`/`libserver`/`hiddenapi` modules are the precedent for keeping the privilege layer apart from the UI ([AppManager](https://github.com/MuntashirAkon/AppManager)). One Samsung-specific catch affects onboarding: Auto Blocker blocks "commands sent over USB cables" ([Samsung Knox whitepaper](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)), so Shizuku generally has to start over wireless debugging. The app then has to report honestly that its own requirement (debugging on) is itself a finding.

| Capability | Tier 0: no privilege | Tier 1: WRITE_SECURE_SETTINGS grant | Tier 2: Shizuku (shell) |
|---|---|---|---|
| Patch level, verified boot (`getprop`), `KeyguardManager.isDeviceSecure` | Read | Read | Read |
| `adb_enabled`, `development_settings_enabled`, `private_dns_mode` | Read | Read + write | Read + write |
| Captive portal, Wi-Fi/BLE scan, lock-screen notification keys | Read (most) | Read + write | Read + write |
| Enabled accessibility services / notification listeners | Read (accessibility via public API) | Read | Read |
| Device admins, installer source, appops grants | Partial (needs QUERY_ALL_PACKAGES) | Partial | Read + write (`dumpsys device_policy`, `pm list packages -i`, `cmd appops`) |
| `pm disable-user`, `cmd netpolicy`, `svc nfc` | No | No | Write |
| User CA certs | Deep link | Deep link | Possibly read `/data/misc/user/0/cacerts-added` (SELinux unverified) |
| Samsung Auto Blocker, Theft protection, Message Guard, Secure Folder | Deep link | Deep link | Unknown keys; deep link |
| Disable 2G | Deep link | Deep link | Probably no: needs MODIFY_PRIVILEGED_PHONE_STATE ([AOSP](https://source.android.com/docs/security/features/cellular-security/disable-2g)) |

The tier-0 and tier-1 read paths for individual keys are AOSP knowledge that the notes did not re-verify on One UI 8. Treat them as hypotheses that the app's first device test run must confirm with `settings list global|secure|system`.

## Detection beats toggling: the read-only checks carry the value

The highest-value features carry no risk because they only read. User-installed CA certificates live in `/data/misc/user/<userId>/cacerts-added`, and since Android 14 the system CAs ship in an APEX `cacerts` directory ([HTTP Toolkit](https://httptoolkit.com/blog/android-14-install-system-ca-certificate/)). An unexpected user CA is a classic interception tell, although only some apps trust user CAs. Whether the shell uid can read that directory under SELinux is unverified, so the check needs a deep-link fallback. Device-policy CA APIs also report certificates installed by other routes ([AOSP/e commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/05dc9f764c9d399add8b7495e680f66d098c55eb)).

The rest of the detection set is standard shell auditing, drawn from general Android knowledge rather than cited sources. Check installer source with `pm list packages -i -3` and flag anything not from Play or Galaxy Store. Flag non-Samsung/Google admins in `dumpsys device_policy`. Query special-access appops (`SYSTEM_ALERT_WINDOW`, `REQUEST_INSTALL_PACKAGES`, `GET_USAGE_STATS`, `ACTIVATE_VPN`) and list accessibility services and notification listeners, the permissions banking trojans abuse. Compare patch age against today and flag anything over 90 days. Check `ro.boot.verifiedbootstate`, `ro.boot.flash.locked` and the Knox warranty bit. The earlier hardening research found one finding worth building first: **Android's Private DNS overrides a VPN's DNS** ([Privacy Guides forum](https://discuss.privacyguides.net/t/using-vpn-dns-on-android/32047)). A check that sees `private_dns_mode=hostname` while `always_on_vpn_app` is set catches a real misconfiguration that no existing app warns about. That makes "configuration linting" the product's distinctive feature.

Samsung's own features stay opaque. Auto Blocker has been on by default since One UI 6.1.1 and also disables dialer codes ([Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/)). Maximum restrictions adds app scanning and blocks device-admin apps, work profiles, attachment auto-download and link previews ([Knox whitepaper](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)). But their keys are undocumented. The practical method is to diff `settings list` before and after toggling each feature in the UI on the target phone. Ship any key found that way as read-only until a test write proves it changes behaviour.

## Writes that are safe, writes that are risky, and writes to refuse

Only a handful of writes are both reversible and clearly beneficial. `captive_portal_mode` is documented: 0 ignores portals, 1 prompts (the default), 2 avoids them ([Mullvad](https://mullvad.net/en/help/configure-connectivity-checks-on-android)). Mode 0 breaks hotel and airport logins, so the safer privacy fix is pointing `captive_portal_https_url` at a neutral endpoint. Setting `wifi_scan_always_enabled` and `ble_scan_always_enabled` to 0 and hiding sensitive lock-screen notifications are low-risk AOSP keys. One trap: `bluetooth_on`/`wifi_on`/`nfc_on` are state mirrors, so writing them does nothing. Radios need `svc`/`cmd`. Private DNS can be written (`private_dns_mode`, `private_dns_specifier`), but a typo kills DNS, and community authors flag these commands as untested ([privacy.sexy #359](https://www.github.com/undergroundwires/privacy.sexy/discussions/359)).

AppOps are the most powerful Shizuku lever and the least predictable. Setting an op to `ignore` usually feeds the app blank data rather than an error, and which ops can be changed varies by OS version and OEM ([Rikka App Ops guide](https://appops.rikka.app/guide)). `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore`, followed by `write-settings`, persists the change ([samolego gist](https://gist.github.com/samolego/df2aa9fcf9224fcb000972758aaec4dd)). Android 10+ can still reset ops ([px-app](https://github.com/ikas-mc/px-app)), and users report `ignore` silently not sticking ([Automate group](https://groups.google.com/g/automate-user/c/--BpiZ31ntg)). The app must re-verify after each write and on each launch. One exemption is mandatory: never restrict the active VPN app. Restricting RethinkDNS breaks the firewall.

Debloating is where people brick phones. Aggressive lists have caused bootloops on Android 11+ ([UAD issue 43](https://gitlab.com/W1nst0n/universal-android-debloater/-/issues/43)). An S24+/One UI 8 list shows how fragile the dependencies are: disabling Filter Provider crashes Camera, disabling Gallery breaks camera previews, and removing My Files, Samsung Location SDK or `wifi.softap.resources` breaks Settings, GPS or hotspot ([Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)). Even the best catalogue, sysapps.bayton.org, says it does not yet classify packages as safe ([bayton](https://sysapps.bayton.org/packages/com.samsung.android.rampart)). If debloating ships at all, it should use `pm disable-user --user 0` (reversible with `pm enable`), consume UAD-NG's maintained lists rather than invent its own ([UAD-NG](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation)), and enforce a hard-coded deny list.

The exclusion list follows from all of this. The app must never offer:

- removing or disabling Knox, `rampart` or `sm.devicesecurity` (doing so would silently drop Auto Blocker and Message Guard);
- touching Samsung Account, Play Store/Services, `modulemetadata`, SystemUI, Settings, telephony or the OTA packages;
- any `pm uninstall` without `--user 0`;
- `package_verifier_*` writes that weaken Play Protect, or `hidden_api_policy` changes;
- removing Find My Mobile's device admin;
- mass `cmd appops reset` across system apps;
- blind changes to accessibility or device-admin state;
- turning off `adb_enabled` mid-session, which kills Shizuku itself.

2G deserves its own warning. The supported API needs MODIFY_PRIVILEGED_PHONE_STATE since Android 14 ([AOSP Disable 2G](https://source.android.com/docs/security/features/cellular-security/disable-2g)), and the `preferred_network_mode` fallback uses codes that change between versions. That makes it a deep link to Samsung's own toggle.

## A plugin architecture where each Check declares its tier

The architecture should make adding a check a one-line job and make unsafe fixes structurally impossible. Use four Gradle modules. `:core` is pure Kotlin: the Check model, registry, risk levels and snapshot store. `:privilege` holds the Shizuku, WRITE_SECURE_SETTINGS and read-only backends behind one `Shell`/`SettingsAccess` interface. `:checks` holds the check implementations. `:app` is a monochrome Material 3 Compose UI with dynamic colour off, plain switches, and one row per check. Each `Check` exposes `id`, `category`, `risk`, `requiredTier`, `read()`, `canFix()`, `apply(): Result<Snapshot>` and `revert(snapshot)`. A declarative `SettingCheck(namespace, key, expected)` covers most key-based checks in a single line. The UI greys out a fix when the tier is missing and shows the exact adb command that unlocks it. Before every write, the app persists a snapshot of the setting value, appop mode or package state so the user can undo it in one tap. After every write it reads back and reports "didn't stick" rather than "done".

Licensing constrains reuse more than technology does. Shizuku-API is MIT ([Shizuku-API](https://github.com/RikkaApps/Shizuku-API)), but App Manager and Hail are GPL-3 and Canta is LGPL-3 ([awesome-shizuku](https://awesome.ecosyste.ms/lists/timschneeb%2Fawesome-shizuku); [Canta](https://github.com/samolego/Canta)). Borrow their patterns, not their code, unless the app itself is GPL. Dhizuku (GPL-3, Device Owner sharing) is unnecessary for v1 ([Dhizuku](https://github.com/iamr0s/Dhizuku)). No telemetry keeps F-Droid/IzzyOnDroid open, since F-Droid requires a fully FOSS, rebuildable build with no tracking libraries ([F-Droid Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/)). Play policy on Shizuku-dependent apps was not researched. Test checks on the JVM against a fake `SettingsAccess`, and keep one instrumented test run on the real S24 FE for the Shizuku path.

## v1 scope and backlog

v1 ships read-only checks across all tiers, a small set of reversible writes, and deep links for everything Samsung-specific or dangerous.

| Check | Tier | v1 action |
|---|---|---|
| Security patch age (> 90 days) | 0 | Read; link to Software update |
| Screen lock set (`isDeviceSecure`) | 0 | Read; link |
| Verified boot / bootloader locked / Knox bit | 0 | Read only |
| Developer options on | 0 | Read; Tier 1+ toggle off |
| USB / wireless debugging on | 0 | Read; warn (needed by Shizuku), no auto-off |
| Private DNS vs always-on VPN conflict | 0–1 | Read; Tier 1+ set Private DNS off/automatic |
| Always-on VPN + lockdown | 1 | Read; link to VPN settings |
| Enabled accessibility services (non-system) | 0 | Read; link |
| Notification listeners | 1 | Read; link |
| Device admins (non-Samsung/Google) | 2 | Read; link |
| Installer source not Play/Galaxy Store | 2 | Read; link to app info |
| Overlay / install-unknown / usage-stats grants | 2 | Read; Tier 2 set `ignore`/`deny` with snapshot |
| Clipboard read by background apps | 2 | Tier 2 set READ_CLIPBOARD `ignore` (opt-in per app) |
| User CA certificates present | 2 / 0 | Read if permitted; else link to User certificates |
| Captive portal probe | 1 | Toggle to custom HTTPS URL (not mode 0) |
| Wi-Fi / BLE always-scanning | 1 | Toggle off |
| Lock-screen sensitive notifications | 1 | Toggle off |
| Auto-revoke unused permissions | 2 | Read per app; link |
| Auto Blocker / Maximum restrictions | — | Link only |
| Theft protection / Identity Check | — | Link only |
| Advanced Protection | — | Link only |
| Allow 2G | — | Link only |
| Secure Folder, Samsung Find, Message Guard | — | Link only |

The backlog, in priority order:

1. Map Samsung keys by diffing `settings list` before and after each toggle on the S24 FE, then promote Auto Blocker and Theft protection to read checks.
2. Add drift alerts: rescan after OTA and notify on regressions.
3. Add a posture score.
4. Add an opt-in debloat module using UAD-NG's "Recommended" list, `pm disable-user` only, and the hard deny list.
5. Add per-app background-data restriction via `cmd netpolicy`, exempting the VPN app.
6. Add NFC-off and Wi-Fi open-network auto-connect controls.
7. Test `cmd phone` allowed-network-types for 2G.
8. Export an audit report.
9. Add optional Dhizuku for DevicePolicyManager checks.
10. Add release CI with reproducible builds for IzzyOnDroid/F-Droid.

## Conclusion

The research changes the product framing. A "hardening toggler" mostly duplicates switches Samsung already exposes and hides the keys for the ones that matter. A configuration linter that reads across tiers, catches conflicts such as Private DNS overriding a VPN, flags quiet grants and certificates, and proves its own fixes stuck has no direct competitor. The pivotal risk is not code but evidence: the Samsung keys, SELinux access to the CA directory, and whether appops writes persist on One UI 8 are all unverified. The first sprint should be a device-mapping session on the actual S24 FE, not UI work. Every write the app offers should be gated on that evidence, reversible by snapshot, and verified by read-back.
