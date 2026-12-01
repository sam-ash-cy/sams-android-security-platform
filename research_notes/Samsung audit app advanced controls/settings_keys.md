# Hidden Android/Samsung settings keys and shell controls for hardening (S24 FE, One UI 8 / Android 16, non-root)

Research note: short pass (5 tool calls). Search found little primary material on Samsung-specific keys. Items under "Inferences" come from general AOSP knowledge and were NOT re-verified against Android 16 source or a One UI 8 device in this pass. Before shipping, the app should check each key on the device with `settings list global|secure|system`.

## AOSP settings keys (namespace, values, writability)

### Takeaway
Most hardening-relevant AOSP keys live in `global` or `secure`. Writing them needs WRITE_SECURE_SETTINGS, which the shell uid (ADB/Shizuku) has. A normal app can get it with a one-time `pm grant`. For several of these keys, the system service owns the real state, so changing the key alone may not change behaviour.

### Cited Findings
- Normal apps cannot modify the secure settings database. Writes need WRITE_SECURE_SETTINGS — [Settings.Secure reference](https://developer.android.com/reference/android/provider/Settings.Secure)
- Writing without that permission fails with "Permission denial, must have one of: [android.permission.WRITE_SECURE_SETTINGS]" (reported on Android 14). Granting the permission fixes it — [Katalon forum](https://forum.katalon.com/t/how-to-resolve-permission-denial-write-secure-settings-error-when-starting-a-mobile-test-on-android-with-katalon/159132)
- On Android 14, some Secure keys can only be read by apps with targetSdk ≤ 33. Example: `enabled_input_methods` — [KDE bug 493990](https://bugs.kde.org/show_bug.cgi?id=493990)
- On One UI 6.0, an app targeting API ≥ 23 got "You cannot keep your settings in the secure settings" (IllegalArgumentException). The same thread says ADB could still change the setting — [Samsung dev forum](https://forum.samsung.com/t/unable-to-execute-putint/29264) (original URL: https://forum.developer.samsung.com/t/unable-to-execute-putint/29264)
- Commands community-proposed and marked untested by their authors: `settings put global private_dns_mode hostname` and `settings put global private_dns_specifier <host>`. The source also proposes `settings put global preferred_network_mode 9` to exclude 2G, but warns that mode codes differ between Android versions — [privacy.sexy discussion #359](https://www.github.com/undergroundwires/privacy.sexy/discussions/359)

### Inferences (AOSP knowledge, unverified on One UI 8)
| Key | NS | Values | Purpose | Shell write | Risk |
|---|---|---|---|---|---|
| adb_enabled | global | 0/1 | USB debugging | yes (turning it off from an ADB session drops that session; Shizuku started over wireless debugging may stop) | high for the tool itself |
| adb_wifi_enabled | global | 0/1 | Wireless debugging | yes | same |
| development_settings_enabled | global | 0/1 | Developer options visible | yes | low |
| private_dns_mode | global | off / opportunistic / hostname | Private DNS mode | yes | wrong host = no DNS |
| private_dns_specifier | global | hostname | Private DNS host | yes | same |
| install_non_market_apps | secure/global | legacy | Replaced since Android 8 by the per-app REQUEST_INSTALL_PACKAGES appop | ineffective | audit only |
| wifi_scan_always_enabled | global | 0/1 | Wi-Fi scanning while Wi-Fi is off | yes | low |
| ble_scan_always_enabled | global | 0/1 | Bluetooth scanning while BT is off | yes | low |
| bluetooth_on / wifi_on / nfc_on | global | 0/1 | State mirrors only | changing the value does not toggle the radio; use `cmd bluetooth_manager disable`, `svc wifi disable`, `svc nfc disable` | low |
| lock_screen_show_notifications | secure | 0/1 | Notifications on the lock screen | yes | low |
| lock_screen_allow_private_notifications | secure | 0/1 | Show sensitive content on the lock screen | yes | low |
| captive_portal_mode | global | 0 ignore / 1 prompt / 2 avoid | Captive portal handling | yes | 0 can break hotspot logins |
| captive_portal_https_url / captive_portal_http_url | global | URL | Probe endpoint (privacy) | yes | bad URL = "no internet" flags |
| package_verifier_user_consent / verifier_verify_adb_installs | global | -1/1, 0/1 | Play Protect scanning of ADB installs | yes (needs verification) | turning these off weakens security; audit only |
| auto_time / auto_time_zone | global | 0/1 | Network time (cert/TOTP sanity) | yes | low |
| usb_mass_storage / USB data | — | — | Android 16 (Pixel) offers a USB data lock in Advanced Protection; no settings key confirmed | — | gap |
| stay_on_while_plugged_in | global | 0–7 | Screen stays awake while charging | yes | low |
| lock_screen_lock_after_timeout | secure | ms | Delay before auto-lock | yes | low |

Shell commands (AOSP, believed available to the shell uid):
- `cmd appops set <pkg> <OP> deny|ignore|allow` (for example RUN_ANY_IN_BACKGROUND, REQUEST_INSTALL_PACKAGES, SYSTEM_ALERT_WINDOW, READ_CLIPBOARD) and `cmd appops get <pkg>` for auditing.
- `pm revoke <pkg> <perm>` (runtime permissions only), `pm disable-user --user 0 <pkg>`, `pm uninstall -k --user 0 <pkg>` (reverse with `cmd package install-existing`) — [privacy.sexy #359](https://www.github.com/undergroundwires/privacy.sexy/discussions/359)
- `cmd netpolicy add restrict-background-blacklist <uid>` and `cmd netpolicy set restrict-background true` (Data Saver).
- `cmd connectivity airplane-mode enable|disable`.
- `device_config get|put <namespace> <key>`: shell can write, but server sync can overwrite the value; low value for hardening.
- `dumpsys device_policy`, `dumpsys package <pkg>`, `cmd role get-role-holders android.app.role.SMS`: read-only audit sources.

### Gaps
- No authoritative list of keys the shell is blocked from writing on Android 14–16 was found.
- Whether Samsung adds extra key protection on One UI 8: not verified.

## 2G toggle / preferred network

### Takeaway
The supported way to disable 2G is `TelephonyManager.setAllowedNetworkTypesForReason(ALLOWED_NETWORK_TYPES_REASON_ENABLE_2G, …)`. Since Android 14 this needs MODIFY_PRIVILEGED_PHONE_STATE, which shell/Shizuku probably lacks. `preferred_network_mode` is a fallback, but its codes vary between versions and the value is untested.

### Cited Findings
- Since Android 14, MODIFY_PRIVILEGED_PHONE_STATE is required for the ENABLE_2G reason. Carrier privileges are not enough. Emergency calls can still use 2G. Users in regions or roaming situations that depend on 2G may lose service — [AOSP Disable 2G](https://source.android.com/docs/security/features/cellular-security/disable-2g)
- The `preferred_network_mode=9` approach is untested by its author, and mode codes differ between versions — [privacy.sexy #359](https://www.github.com/undergroundwires/privacy.sexy/discussions/359)

### Inferences
- `cmd phone` has allowed-network-type subcommands in recent AOSP. Whether the shell uid may call them on One UI 8 is unverified; test on the device. The safer path is to deep-link the user to Samsung's "Allow 2G" toggle (Connections > Mobile networks).

### Gaps
- Exact `cmd phone` syntax for Android 16 not confirmed.

## Samsung keys (Auto Blocker, Maximum restrictions, Theft protection, Message Guard, Maintenance mode)

### Takeaway
No public source naming the settings keys behind Auto Blocker, theft protection, Message Guard or Maintenance mode was found. Treat them as UI-only. Write no Samsung keys until someone dumps them on a One UI 8 device.

### Cited Findings
- Auto Blocker: Settings > Security and privacy > Auto Blocker. It is on by default on devices that launched with One UI 6.1.1. It blocks unauthorised-source installs and USB commands, and it disables dialer codes such as *#0*# — [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/), [Samsung community](https://r2.community.samsung.com:443/t5/Tips-How-to/Protect-your-Galaxy-device-with-the-new-Auto-Blocker-feature/ba-p/15016553)
- Maximum restrictions: Auto Blocker > Maximum restrictions. It gives stronger protection but limits some features — [Samsung SG](https://www.samsung.com/sg/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature)

### Inferences
- Auto Blocker blocks "USB commands". With it on, wired ADB may be blocked, and Shizuku pairing may need Auto Blocker off or wireless debugging. Verify on the device; this directly affects the app's onboarding.
- Practical method: run `settings list global/secure/system` before and after toggling each feature in the UI, then diff the output to find candidate keys. Treat any key found this way as read-only/audit until a test write proves it takes effect.

### Gaps
- Key names for Auto Blocker, theft protection, Message Guard and Maintenance mode were not found on XDA, GitHub or Reddit in this pass.

## What an app can do with WRITE_SECURE_SETTINGS (granted once via `pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS`)

### Takeaway
After a one-time grant, the app can call Settings.Global/Secure put* directly without Shizuku running. Some Secure keys are still blocked for apps targeting newer SDKs, and the grant does not give access to `cmd`, `appops`, `pm` or radio services.

### Cited Findings
- The permission is required for secure writes, and adding it fixes the denial — [Settings.Secure](https://developer.android.com/reference/android/provider/Settings.Secure), [Katalon forum](https://forum.katalon.com/t/how-to-resolve-permission-denial-write-secure-settings-error-when-starting-a-mobile-test-on-android-with-katalon/159132)
- Apps targeting API ≥ 23 hit an IllegalArgumentException on some keys on One UI, while ADB can still write them — [Samsung dev forum](https://forum.developer.samsung.com/t/unable-to-execute-putint/29264)
- SetEdit on Play Store is an existing example of this one-grant pattern — [SetEdit](https://play.google.com/store/apps/details?id=by4a.setedit22)

### Inferences
- A factory reset or app reinstall removes the grant, so the app should re-check it at startup.
- Use Shizuku for appops, pm, netpolicy and cmd work. Use the WRITE_SECURE_SETTINGS grant for persistent key toggles.

### Gaps
- No complete list of keys blocked for apps on Android 16 was found.
