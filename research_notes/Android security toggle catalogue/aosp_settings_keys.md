# AOSP Settings.Global / Secure / System keys relevant to security, privacy and attack surface (Android 14-16)

Method: raw source pulled from android.googlesource.com (`?format=TEXT`) for branches `android14-release`, `android15-release`, `android16-release` and grepped locally. Line numbers below are from **android16-release** unless stated. Short link aliases used in citations:

- S16 = https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/java/android/provider/Settings.java
- SP = https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java
- GV / SV / YV = .../packages/SettingsProvider/src/android/provider/settings/validators/{Global,Secure,System}SettingsValidators.java (android16-release)
- URU = https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/core/java/com/android/server/pm/UserRestrictionsUtils.java
- SHM = https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/Shell/AndroidManifest.xml
- CRM = https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/res/AndroidManifest.xml

## Who can write which namespace (shell uid 2000 / Shizuku vs. WRITE_SECURE_SETTINGS app)

### Takeaway
Global and Secure writes require only WRITE_SECURE_SETTINGS (no per-key allowlist); shell holds it, and a third-party app can hold it only via `pm grant` (development protection flag). So shell and a WSS-granted app have **identical** write power over Global/Secure, except where a UserManager restriction blocks the "unsafe" value. Reads of @hide keys are blocked for non-system apps unless the key is `@Readable`.

### Cited Findings
- `mutateGlobalSetting` calls `enforceHasAtLeastOnePermission(Manifest.permission.WRITE_SECURE_SETTINGS)` then `isSettingRestrictedForUser(...)`; no other per-key gate — [SP L1553-1566](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#1557)
- Secure writes use the same WSS check (L1842) and restriction check (L1849) — [SP L1842](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#1842)
- System writes: if caller lacks WSS, falls back to WRITE_SETTINGS app-op check (`checkAndNoteWriteSettingsOperation`); WSS holders bypass it — [SP L1993-2006](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#1996). Non-WSS System writers are also blocked from `Settings.System.PRIVATE_SETTINGS` by targetSdk (L2251, L2643-2656).
- CRITICAL_GLOBAL_SETTINGS = {DEVICE_PROVISIONED}; CRITICAL_SECURE_SETTINGS = {USER_SETUP_COMPLETE} (forced-sync persistence, not an access gate) — [SP L285-293](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#285)
- Shell (com.android.shell) declares WRITE_SETTINGS (L149), WRITE_SECURE_SETTINGS (L150), READ_DEVICE_CONFIG (L152), WRITE_DEVICE_CONFIG **guarded by `android:featureFlag="!android.security.protect_device_config_flags"`** (L153-154), WRITE_ALLOWLISTED_DEVICE_CONFIG (L155), MANAGE_USB, INSTALL_PACKAGES, NETWORK_SETTINGS (L290) — [SHM](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/Shell/AndroidManifest.xml#150)
- WRITE_SECURE_SETTINGS protectionLevel = `signature|privileged|development|role|installer` (so `adb shell pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS` works for any app requesting it) — [CRM L5163-5164](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/res/AndroidManifest.xml#5163)
- Read gate: `enforceSettingReadable` skips system/platform-signed apps; others run `checkReadableAnnotation`, which throws "Settings key ... is not readable. From S+, settings keys annotated with @hide are restricted to system_server and system apps only, unless they are annotated with @Readable", and enforces `@Readable(maxTargetSdk=...)` — [SP L2296-2390](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#2340). Uids < FIRST_APPLICATION_UID (shell 2000) skip the check entirely (L2297).
- MULTI_SIM_DATA_CALL_SUBSCRIPTION read additionally needs READ_PRIVILEGED_PHONE_STATE (compat-gated) — [SP ~L2315](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#2296)
- Shell's own `cmd wifi/nfc/bluetooth_manager` commands outside a NON_PRIVILEGED list require ROOT_UID (see cmd section).

### UserManager restrictions that veto writes (even for shell/WSS), from `UserRestrictionsUtils.isSettingRestrictedForUser` — [URU L780-905](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/core/java/com/android/server/pm/UserRestrictionsUtils.java#780)
| Key(s) | Restriction | Value always allowed |
|---|---|---|
| secure location_mode | DISALLOW_CONFIG_LOCATION (non-system), DISALLOW_SHARE_LOCATION | "0" (off) |
| secure install_non_market_apps | DISALLOW_INSTALL_UNKNOWN_SOURCES | "0" |
| global adb_enabled, adb_wifi_enabled | DISALLOW_DEBUGGING_FEATURES | "0" |
| global verifier_verify_adb_installs | ENSURE_VERIFY_APPS | "1" |
| global preferred_network_mode | DISALLOW_CONFIG_MOBILE_NETWORKS | - |
| secure always_on_vpn_app / _lockdown / _lockdown_whitelist | DISALLOW_CONFIG_VPN (system/root exempt) | - |
| global safe_boot_disallowed | DISALLOW_SAFE_BOOT | - |
| global airplane_mode_on | DISALLOW_AIRPLANE_MODE | - |
| secure doze_* | DISALLOW_AMBIENT_DISPLAY | - |
| system screen_brightness(_mode) | DISALLOW_CONFIG_BRIGHTNESS | - |
| global auto_time, auto_time_zone | DISALLOW_CONFIG_DATE_TIME | - |
| system screen_off_timeout | DISALLOW_CONFIG_SCREEN_TIMEOUT | - |
| global private_dns_mode, private_dns_specifier | DISALLOW_CONFIG_PRIVATE_DNS | - |
| global data_roaming* | DISALLOW_DATA_ROAMING | "0" |
(Hardening direction values pass; only loosening is vetoed — an Android Enterprise policy can lock these against shell.)

### Inferences
- A "hardening" app that has been `pm grant`ed WSS can do everything in the table below that shell can do; no key here differs between the two. The column "shell / WSS app" is therefore one column with the restriction caveat.
- Reading @hide keys that lack @Readable (e.g. `clipboard_show_access_notifications`, `credential_service`, `adaptive_connectivity_enabled`, `always_on_vpn_app`, `uwb_enabled`) fails for a normal third-party app; it must read them via shell/Shizuku (uid 2000 is exempt) or `dumpsys`.

### Gaps
- Did not verify per-version differences in the restriction table for 14/15 (only 16 fetched). Did not verify whether `protect_device_config_flags` is enabled on shipping Android 16 builds.

## Key table (66 keys)

### Takeaway
All keys below exist on android14/15/16-release (verified by grep on each branch) unless marked. "Rd" = @Readable for third-party apps; "W(shell/WSS)" = Yes for all Global/Secure keys (subject to the restriction table); System keys are writable by shell and WSS apps, and by WRITE_SETTINGS apps only if public and not in PRIVATE_SETTINGS.

### Cited Findings
Line numbers point into S16 (`https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/java/android/provider/Settings.java#<line>`). Validator column is from GV/SV/YV ("none" = no entry in the validators file for that namespace).

| # | Key (string) | NS | S16 line / annotations | Type / values (validator) | Hardened value | Effect | W shell | W WSS app |
|---|---|---|---|---|---|---|---|---|
| 1 | adb_enabled | Global | 13786 @hide @Readable | 0/1 (none) | 0 | USB debugging off | Yes (blocked to 1 by DISALLOW_DEBUGGING_FEATURES) | Yes |
| 2 | adb_wifi_enabled | Global | 13793 @hide @Readable | 0/1 (none) | 0 | Wireless debugging off | Yes (same) | Yes |
| 3 | adb_allowed_connection_time | Global | 16831 @hide @Readable | ms long (none) | small e.g. 86400000 (1d) or default 7d | Auto-revoke of adb authorizations | Yes | Yes |
| 4 | development_settings_enabled | Global | 14071 @hide @Readable | 0/1 (BOOLEAN) | 0 | Hides Developer options; Settings also turns adb off | Yes | Yes |
| 5 | private_dns_mode | Global | 16028 @Readable | off / opportunistic / hostname (ANY_STRING) | hostname | DoT enforcement | Yes (DISALLOW_CONFIG_PRIVATE_DNS) | Yes |
| 6 | private_dns_specifier | Global | 16034 @Readable | hostname (ANY_STRING) | e.g. dns.quad9.net | DoT resolver | Yes | Yes |
| 7 | private_dns_default_mode | Global | 16046 @Readable | as above (none) | hostname/opportunistic | Default when unset | Yes | Yes |
| 8 | wifi_scan_always_enabled (WIFI_SCAN_ALWAYS_AVAILABLE) | Global | 15055 @Readable @Deprecated | 0/1 | 0 | Stops Wi-Fi scanning while Wi-Fi off (location side-channel) | Yes | Yes |
| 9 | ble_scan_always_enabled | Global | 15218 @SystemApi @Readable | 0/1 | 0 | Stops BLE scanning when BT off | Yes | Yes |
| 10 | wifi_networks_available_notification_on | Global | 14986 @Readable @Deprecated | 0/1 (BOOLEAN) | 0 | No open-network prompts | Yes | Yes |
| 11 | wifi_wakeup_enabled | Global | 15094 @SystemApi @Readable @Deprecated | 0/1 (BOOLEAN) | 0 | No auto Wi-Fi re-enable near saved networks | Yes | Yes |
| 12 | wifi_on | Global | 15045 @Readable | 0/1/2.. | n/a (state mirror; use cmd wifi) | Persisted state, writing does not toggle radio | Yes (ineffective) | Yes (ineffective) |
| 13 | captive_portal_mode | Global | 15805 @Readable | 0 ignore,1 prompt,2 avoid (L15779-15795) | 1 (default) or 0 for no probes | Captive portal probing behaviour | Yes | Yes |
| 14 | captive_portal_http_url | Global | 15845 @Readable | URL | self-hosted / unset | Probe target (privacy: leaks IP to Google) | Yes | Yes |
| 15 | captive_portal_https_url | Global | 15836 @Readable | URL | self-hosted / unset | HTTPS probe target | Yes | Yes |
| 16 | captive_portal_use_https | Global | 15884 @Readable | 0/1 | 1 | Use HTTPS probe | Yes | Yes |
| 17 | captive_portal_server | Global | 15827 @Readable | host | self-hosted | Legacy probe host | Yes | Yes |
| 18 | network_recommendations_enabled | Global | 15153 @Readable | -1/0/1 (DiscreteValue) | 0 | Disables scorer-driven auto-connect to open networks | Yes | Yes |
| 19 | network_avoid_bad_wifi | Global | 14896 @Readable | discrete (validator) | default | Switch away from bad Wi-Fi | Yes | Yes |
| 20 | mobile_data_always_on | Global | 14258 @Readable | 0/1 | 0 | Cell data kept up while on Wi-Fi (attack surface/battery) | Yes | Yes |
| 21 | tether_dun_required | Global | 14762 @Readable | 0/1/2 | carrier default | Forces DUN APN for tethering | Yes | Yes |
| 22 | tether_offload_disabled | Global | 14785 @SystemApi @Readable | 0/1 | default 0 | HW tether offload | Yes | Yes |
| 23 | airplane_mode_on | Global | 13404 @Readable | 0/1 | n/a | Writing alone does not broadcast; use `cmd connectivity airplane-mode` | Yes (DISALLOW_AIRPLANE_MODE) | Yes |
| 24 | airplane_mode_radios | Global | 13480 @Readable | csv cell,bluetooth,wifi,nfc,wimax,uwb | include bluetooth,wifi,nfc,uwb | Radios killed by airplane mode | Yes | Yes |
| 25 | airplane_mode_toggleable_radios | Global | 13492 @SystemApi @Readable | csv | remove bluetooth,wifi | Radios user may re-enable in airplane mode | Yes | Yes |
| 26 | bluetooth_on | Global | 13830 @Readable | 0/1 (BOOLEAN) | state mirror | use cmd bluetooth_manager | Yes (ineffective) | Yes |
| 27 | bluetooth_disabled_profiles | Global | 13512 @SystemApi @Readable | bitmask long | set bits for unused profiles | Disables BT profiles | Yes | Yes |
| 28 | bluetooth_discoverability | System | 5096 @Readable | 0..2 (InclusiveIntegerRange 0,2) | 0 | Discoverable mode | Yes | Yes |
| 29 | bluetooth_discoverability_timeout | System | 5105 @Readable | int>=0 | short | Discoverable timeout | Yes | Yes |
| 30 | uwb_enabled | Global | 15110 @hide (no @Readable) | 0/1 | 0 | UWB radio | Yes | Yes (not readable by apps) |
| 31 | usb_mass_storage_enabled | Global | 14827 @Readable | 0/1 (BOOLEAN) | 0 | Legacy UMS | Yes | Yes |
| 32 | stay_on_while_plugged_in | Global | 13748 @Readable (public) | bitmask 0-15 (custom validator) | 0 | Screen never sleeps on power | Yes | Yes |
| 33 | screen_off_timeout | System | 5250 @Readable (public) | ms (NON_NEGATIVE_INTEGER) | 30000-60000 | Display timeout | Yes (DISALLOW_CONFIG_SCREEN_TIMEOUT) | Yes |
| 34 | lock_screen_lock_after_timeout | Secure | 8574 @Readable | ms | 0-5000 | Delay before keyguard locks after screen off | Yes | Yes |
| 35 | lock_screen_show_notifications | Secure | 11068 @SystemApi @Readable | 0/1 (BOOLEAN) | 0 | Notifications on lock screen | Yes | Yes |
| 36 | lock_screen_allow_private_notifications | Secure | 8633 @SystemApi @Readable | 0/1 (BOOLEAN) | 0 | Redact sensitive content | Yes | Yes |
| 37 | lock_screen_allow_remote_input | Secure | 8642 @Readable | 0/1 | 0 | Inline reply from lock screen | Yes | Yes |
| 38 | lock_screen_show_silent_notifications | Secure | 11079 @Readable | 0/1 (BOOLEAN) | 0 | Silent notifs on keyguard | Yes | Yes |
| 39 | power_menu_locked_show_content | Secure | 12006 @Readable | 0/1 (BOOLEAN) | 0 | Device controls/wallet in locked power menu | Yes | Yes |
| 40 | lockscreen_show_controls | Secure | 12014 @hide | 0/1 (BOOLEAN) | 0 | Device controls on lock screen | Yes | Yes |
| 41 | lockscreen_allow_trivial_controls | Secure | 12021 @hide | 0/1 (BOOLEAN) | 0 | Use controls without unlock | Yes | Yes |
| 42 | lock_to_app_exit_locked | Secure | 8529 @Readable | 0/1 | 1 | Require credential to exit pinning | Yes | Yes |
| 43 | location_mode | Secure | 8423 @Readable @Deprecated (public) | 0 off .. 3 (L8453-8488) | 0 | Location master | Yes (DISALLOW_CONFIG_LOCATION/SHARE_LOCATION; "0" always OK) | Yes |
| 44 | mock_location (ALLOW_MOCK_LOCATION) | Secure | 7694 @Readable @Deprecated | 0/1 (BOOLEAN) | 0 | Legacy; replaced by app-op | Yes | Yes |
| 45 | assist_structure_enabled | Secure | 10871 @Readable | 0/1 | 0 | Assistant reads screen text | Yes | Yes |
| 46 | assist_screenshot_enabled | Secure | 10880 @Readable | 0/1 | 0 | Assistant screenshots | Yes | Yes |
| 47 | assistant / voice_interaction_service | Secure | 11239 / 7988 @Readable | component | "" | Default assistant binding | Yes (role mgr may rewrite) | Yes |
| 48 | content_capture_enabled | Secure | 8114 @Readable | 0/1 | 0 | Content capture to system intelligence | Yes | Yes |
| 49 | clipboard_show_access_notifications | Secure | 12895 @hide (no @Readable) | 0/1 (BOOLEAN) | 1 | Toast when app reads clipboard | Yes | Yes (not readable by apps) |
| 50 | send_action_app_error | Global | 15579 @Readable | 0/1 | 0 | ACTION_APP_ERROR crash reports to installer | Yes | Yes |
| 51 | verifier_verify_adb_installs (PACKAGE_VERIFIER_INCLUDE_ADB) | Global | 14596 @Readable | 0/1 | 1 | Verify sideloads via adb | Yes ("1" always OK; "0" blocked by ENSURE_VERIFY_APPS) | Yes |
| 52 | install_non_market_apps | Secure | 8385 @Readable @Deprecated | 0/1 | 0 | Legacy unknown sources (pre-O; now per-app op) | Yes | Yes |
| 53 | unknown_sources_default_reversed | Secure | 8397 @Readable | 0/1 | 0 | Default for unknown-sources | Yes | Yes |
| 54 | auto_time | Global | 13576 @Readable (public) | 0/1 (BOOLEAN) | 1 | Network time | Yes (DISALLOW_CONFIG_DATE_TIME) | Yes |
| 55 | auto_time_zone | Global | 13589 @Readable (public) | 0/1 (BOOLEAN) | 1 | Network TZ | Yes | Yes |
| 56 | ntp_server | Global | 14474 @Readable | host | trusted NTS-capable host | NTP source | Yes | Yes |
| 57 | data_roaming | Global | 13900 @Readable(maxTargetSdk=S_V2) | 0/1 | 0 | Roaming data (readable only by apps targeting <=32) | Yes ("0" always OK) | Yes |
| 58 | preferred_network_mode | Global | 16963 @Readable | int | LTE/NR-only (no 2G) | RAT preference (2G downgrade) | Yes (DISALLOW_CONFIG_MOBILE_NETWORKS) | Yes |
| 59 | nfc_payment_default_component | Secure | 10820 @hide | component (COMPONENT_NAME) | trusted wallet | Default tap-to-pay | Yes | Yes |
| 60 | nfc_payment_foreground | Secure | 10827 @Readable | 0/1 | 0 | Foreground app overrides default wallet | Yes | Yes |
| 61 | autofill_service | Secure | 8011 @Readable | component (AUTOFILL_SERVICE_VALIDATOR) | trusted or "" | Autofill provider sees credentials | Yes | Yes |
| 62 | credential_service / credential_service_primary | Secure | 7996 / 8003 @hide | components (CREDENTIAL_SERVICE / NULLABLE_COMPONENT) | trusted | Credential Manager providers | Yes | Yes (not readable) |
| 63 | default_input_method | Secure | 7906 @Readable (public) | component id | trusted IME | Active keyboard (keylogger risk) | Yes | Yes |
| 64 | enabled_input_methods | Secure | 8264 @Readable(maxTargetSdk=TIRAMISU) | colon list | trusted only | Enabled IMEs (readable only targetSdk<=33) | Yes | Yes |
| 65 | selected_spell_checker / spell_checker_enabled | Secure | 10129 / 10151 @Readable | component / 0/1 | 0 | Spell checker sees typed text | Yes | Yes |
| 66 | accessibility_enabled | Secure | 8772 @Readable (public) | 0/1 (BOOLEAN) | 0 if no a11y needed | Master switch | Yes | Yes |
| 67 | enabled_accessibility_services | Secure | 8903 @Readable (public) | colon component list (COLON_SEPARATED_COMPONENT_LIST) | audited list | A11y services (top malware vector); shell can also ADD a service, bypassing restricted-settings UI | Yes | Yes |
| 68 | accessibility_shortcut_target_service / _on_lock_screen | Secure | 8819 / 8786 @Readable | list / 0/1 | "" / 0 | Shortcut-launched a11y, incl. from keyguard | Yes | Yes |
| 69 | enabled_notification_listeners | Secure | 10958 @Readable @Deprecated | colon list | audited | Notification read (OTP theft vector) | Yes | Yes |
| 70 | enabled_notification_assistant | Secure | 10944 @Readable | component | default/none | NAS sees all notifications | Yes | Yes |
| 71 | device_provisioned | Global | 14080 @Readable (public) | 0/1 | 1 | In CRITICAL_GLOBAL_SETTINGS; 0 re-exposes setup paths | Yes (do not touch) | Yes |
| 72 | user_setup_complete | Secure | 8157 @SystemApi @Readable | 0/1 (BOOLEAN) | 1 | CRITICAL_SECURE_SETTINGS | Yes (do not touch) | Yes |
| 73 | secure_frp_mode | Global (Secure deprecated) | 14092 / 8146 @Readable | 0/1 | system-managed | FRP active flag | Yes (do not touch) | Yes |
| 74 | always_on_vpn_app / always_on_vpn_lockdown | Secure | 8351 (@hide, not readable) / 8360 @Readable | pkg / 0/1 | trusted VPN / 1 | Always-on VPN + kill switch | Yes (DISALLOW_CONFIG_VPN) | Yes |
| 75 | http_proxy / global_http_proxy_host | Global | 15961 / 15969 @Readable | host:port | "" / ":0" to clear | MITM vector; audit | Yes | Yes |
| 76 | bugreport_in_power_menu | Secure (Global dep.) | 7662 @Readable | 0/1 (BOOLEAN) | 0 | Bugreport capture from power menu | Yes | Yes |
| 77 | debug_app / wait_for_debugger | Global | 16970 / 16977 @Readable | pkg / 0/1 | "" / 0 | Debug attach target | Yes | Yes |
| 78 | enable_gpu_debug_layers / gpu_debug_app | Global | 16986 / 16993 @Readable | 0/1 / pkg | 0 / "" | Loads GPU layers into target app | Yes | Yes |
| 79 | hidden_api_policy | Global | 18337 @Readable | int | unset (default) | Non-SDK API enforcement relax | Yes | Yes |
| 80 | webview_provider | Global | 14858 @Readable | pkg | trusted WebView | WebView impl for all apps | Yes | Yes |
| 81 | safe_boot_disallowed | Global | 18120 @Readable | 0/1 | 0 for users (lets you boot safe mode to remove malware) | Safe mode | Yes (DISALLOW_SAFE_BOOT) | Yes |
| 82 | nearby_sharing_component / nearby_sharing_slice_uri / nearby_fast_pair_settings_devices_component | Secure | 12446 @Readable / 12453 / 12461 @hide | component / URI | "" / trusted | Share-sheet Nearby target; Fast Pair | Yes | Yes |
| 83 | adaptive_connectivity_enabled | Secure | 12830 @hide | 0/1 (BOOLEAN) | user choice | Auto 5G/Wi-Fi switching | Yes | Yes (not readable) |
| 84 | device_name / wifi_p2p_device_name | Global | 17883 / 15424 @Readable | string | generic name | Broadcast in BT/Wi-Fi Direct/mDNS (fingerprinting) | Yes | Yes |
| 85 | wifi_watchdog_on, wifi_sleep_policy, network_preference | Global | 15323 / 13538 / 14396 | legacy | n/a | Mostly inert on 14-16 | Yes | Yes |

Not found in AOSP Settings.java on any of the 3 branches (grep returned nothing): `package_verifier_user_consent`, `upload_apk_enable`, `mobile_data_preferred_apps`, `nfc_on`, `show_password` (System.TEXT_SHOW_PASSWORD is the real key), `auto_revoke_permissions_if_unused`, `location_global_kill_switch`. `package_verifier_user_consent`/`upload_apk_enable` are Google Play Protect keys written into Global by GMS, not AOSP constants — [S16 grep, no match](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/core/java/android/provider/Settings.java).

### Inferences
- Writing a "state mirror" key (wifi_on, bluetooth_on, airplane_mode_on) changes only the stored value; the service doesn't act on it. Use the `cmd` services below.
- Many Global keys lack a validator in GlobalSettingsValidators; those are not type-checked on write, so typos are stored silently. Validators exist mainly for backed-up keys.
- `@Readable` is per-constant; when a third-party hardening app reads a non-readable key (e.g. uwb_enabled, clipboard_show_access_notifications, credential_service) it must go through Shizuku/shell.

### Gaps
- The extractor's @Deprecated flag looks at the 4 lines above each constant, so a few "dep" markers may come from neighbours (spot-checked: wifi_scan_always_enabled, wifi_wakeup_enabled, enabled_notification_listeners show @Deprecated on 16; not individually confirmed).
- Exact hardened defaults for adb_allowed_connection_time and captive portal URLs are recommendations, not values from source.
- Line numbers differ on 14/15; only existence was verified there.

## cmd services that toggle radios (shell uid 2000)

### Takeaway
On Android 16, shell can toggle Wi-Fi, scan-always, Bluetooth and NFC through `cmd`, because these commands are in explicit non-privileged lists; everything else in those shells needs root.

### Cited Findings
- `cmd wifi`: any command not in NON_PRIVILEGED_COMMANDS throws SecurityException unless ROOT_UID; the list includes set-wifi-enabled, set-scan-always-available, set-passpoint-enabled, forget-network, connect-network, add-network, list-networks, set-verbose-logging, start-scan, status — [WifiShellCommand L155-200, L506-513](https://android.googlesource.com/platform/packages/modules/Wifi/+/refs/heads/android16-release/service/java/com/android/server/wifi/WifiShellCommand.java#155). `start-softap` and `set-wifi-watchdog` are not on the list, so they need root.
- `cmd nfc`: NON_PRIVILEGED_COMMANDS = help, disable-nfc, enable-nfc, status; others require root — [NfcShellCommand L55-98](https://android.googlesource.com/platform/packages/modules/Nfc/+/refs/heads/android16-release/NfcNci/src/com/android/nfc/NfcShellCommand.java#55)
- `cmd bluetooth_manager`: commands are flagged privileged or not; `enable`/`disable` are constructed with `super(false, ...)` (non-privileged); privileged ones need ROOT_UID — [BluetoothShellCommand L45-60, L120-145, L222-232](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/android16-release/service/src/com/android/server/bluetooth/BluetoothShellCommand.java#120)
- `cmd location`: subcommands include is-location-enabled, set-location-enabled, set-adas-gnss-location-enabled, providers, add-test-provider, set-test-provider-location — [LocationShellCommand L56-107](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/services/core/java/com/android/server/location/LocationShellCommand.java#56)

### Inferences
- Preferred approach for a Shizuku hardening tool: `cmd wifi set-wifi-enabled disabled`, `cmd wifi set-scan-always-available disabled`, `cmd bluetooth_manager disable`, `cmd nfc disable-nfc`, `cmd location set-location-enabled false`, rather than writing the mirror settings keys.
- `cmd connectivity airplane-mode enable|disable` and `cmd phone` were not fetched; not verified here.

### Gaps
- Did not check `cmd phone`, `cmd connectivity`, `cmd uwb`, or the 14/15 versions of the non-privileged lists.

## device_config flags

### Takeaway
Shell has READ_DEVICE_CONFIG and WRITE_ALLOWLISTED_DEVICE_CONFIG. On Android 16 its full WRITE_DEVICE_CONFIG is only granted when the `android.security.protect_device_config_flags` feature flag is **off**. That means shell's ability to flip arbitrary device_config security flags is being narrowed.

### Cited Findings
- Shell manifest: `WRITE_DEVICE_CONFIG android:featureFlag="!android.security.protect_device_config_flags"` and `WRITE_ALLOWLISTED_DEVICE_CONFIG` — [SHM L152-155](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/Shell/AndroidManifest.xml#152)
- Sync-disabled mode (`device_config set_sync_disabled_for_tests`) requires WRITE_DEVICE_CONFIG or READ_WRITE_SYNC_DISABLED_MODE_CONFIG — [SP L1229-1243](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-release/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java#1229)

### Gaps
- DeviceConfig.java fetch failed (base64 decode error), so there is no verified list of security-relevant namespaces/flags (e.g. `privacy`, `permissions`, `clipboard`, `connectivity`). The allowlist for WRITE_ALLOWLISTED_DEVICE_CONFIG was not located. Treat device_config hardening as unverified.
