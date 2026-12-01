# Android 14-16 AppOps, permissions and special-access controls a Shizuku (shell uid 2000) app can audit and toggle

Scope: non-root, shell identity (Shizuku in ADB mode). Commands are the shell forms; a Shizuku app calls the same binder APIs (IAppOpsService.setMode/setUidMode, IPackageManager grant/revoke, INetworkPolicyManager, IUsageStatsManager, ISensorPrivacyManager) with shell's permissions.

Confidence legend used in the catalogue table:
- **[C]** = cited directly from a source listed in the row/findings.
- **[K]** = from my AOSP knowledge (AppOpsManager/AppOpsService/PackageManagerShellCommand), not re-verified in this session because the AOSP source fetches came back base64/truncated. Treat [K] rows as "verify on device with `cmd appops get <pkg>` / `cmd appops help`" before shipping.

## Q1. What are the control primitives (modes, commands, persistence) available to shell?

### Takeaway
AppOps have five modes (allow=0, ignore=1, deny/errored=2, default=3, foreground=4); shell can set ops per-package or per-uid with `cmd appops set`, runtime permissions with `pm grant/revoke` plus permission flags, and adjacent controls via `cmd netpolicy`, `am set-standby-bucket`, `cmd app_hibernation`, `device_config`, and `cmd sensor_privacy`.

### Cited Findings
- Mode constants: MODE_ALLOWED=0 (allowed), MODE_IGNORED=1 (silently fails), MODE_ERRORED=2 (SecurityException), MODE_DEFAULT=3 (fall back to the normal permission check; meaningful mainly for app-op permissions), MODE_FOREGROUND=4 (API 29, allowed only while in foreground; only visible via raw checks) — [AppOpsManager reference](https://developer.android.com/reference/android/app/AppOpsManager)
- Public OPSTR strings use the form `android:<name>` e.g. `android:camera`, `android:record_audio`, `android:coarse_location`, `android:fine_location`, `android:get_usage_stats`, `android:mock_location`, `android:monitor_location`, `android:monitor_location_high_power`, `android:picture_in_picture`, `android:system_alert_window`, `android:write_settings`, `android:read_sms`, `android:read_contacts`, `android:read_call_log`, `android:read_phone_state`, `android:read_external_storage`, `android:body_sensors`, etc. — [AppOpsManager reference](https://developer.android.com/reference/android/app/AppOpsManager)
- `OPSTR_MANAGE_CONTACTS` (`android:manage_contacts`) appears as a newer constant (listed as "37.2", i.e. post-Android-16 SDK extension) — [AppOpsManager reference](https://developer.android.com/reference/android/app/AppOpsManager)
- Official restriction command: `appops set <pkg> RUN_ANY_IN_BACKGROUND ignore` (restore with `allow`); restricted apps "can't run jobs/alarms or use the network in the background" and can't run foreground services — [AOSP App power management](https://source.android.com/docs/core/power/app_mgmt)
- Community usage pairs `cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore` with `cmd appops write-settings` to flush to disk — [gist](https://gist.github.com/tzhvh/90b51d0bdf9a2fb6381ba20a96779f1f); one user reported the ignore not reflected in `appops get` — [Automate forum](https://groups.google.com/g/automate-user/c/--BpiZ31ntg) (anecdotal)
- AppOpsService persists via AtomicFile (`appops_legacy` storage, `appops_accesses` history in current main) — [AppOpsService.java (AOSP main)](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/services/core/java/com/android/server/appop/AppOpsService.java)
- Runtime permission manipulation from shell: `pm grant|revoke <pkg> <perm>`, `pm set-permission-flags|clear-permission-flags <pkg> <perm> user-set|user-fixed` — [Notification permission docs](https://developer.android.com/develop/ui/views/notifications/notification-permission)
- Data Saver: `cmd netpolicy set restrict-background true|false`; `cmd netpolicy add|remove restrict-background-whitelist <UID>`; `dumpsys netpolicy`; `cmd netpolicy set metered-network <SSID> true` — [Data Saver docs](https://developer.android.com/training/basics/network-ops/data-saver)
- Standby buckets: active, working_set, frequent, rare, restricted (API 31), plus "never"; `adb shell am get-standby-bucket <pkg>`; restricted bucket = jobs once/day in 10-min batched window, 1 alarm/day, fewer expedited jobs, applies even when charging; auto-entry after 8 days unused on Android 13+ (45 on 12); exemptions include VPN apps, dialer role, device/profile owner, companion apps, widgets, USE_EXACT_ALARM or ACCESS_BACKGROUND_LOCATION holders — [App Standby Buckets](https://developer.android.com/topic/performance/appstandby)
- Hibernation (target 31+ on 12+): runtime permissions reset, no background jobs/alarms, no FCM pushes, cache cleared; on leaving, permissions are NOT re-granted; test commands `device_config put app_hibernation app_hibernation_enabled true`, `device_config put permissions auto_revoke_unused_threshold_millis2 <ms>`, `cmd jobscheduler run -u 0 -f com.google.android.permissioncontroller 2`, `cmd app_hibernation get-state <pkg>`; UI label on 13+ is "Pause app activity if unused" — [App hibernation](https://developer.android.com/topic/performance/app-hibernation)
- Sensor privacy shell: `cmd sensor_privacy enable microphone` added to AOSP (camera is a sibling sensor constant) — [AOSP commit mirror on /e/OS](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/6a227526f15bb408ac9bb36bbd6497b41e744646)
- When camera toggle off: blank camera feed; mic off: silent audio — [Explaining access](https://developer.android.com/training/permissions/explaining-access); "Sensors off" dev tile disables camera, mic and all SensorManager sensors; telephony mic still works during calls; camera gets ERROR_CAMERA_DISABLED, mic returns zeros — [AOSP Sensors off](https://source.android.com/docs/core/interaction/sensors/sensors-off)

### Inferences
- Shell (uid 2000) holds `MANAGE_APP_OPS_MODES`, `GRANT/REVOKE_RUNTIME_PERMISSIONS`, `MANAGE_NETWORK_POLICY`, `CHANGE_APP_IDLE_STATE`, `MANAGE_SENSOR_PRIVACY`(-ish, via shell command) in AOSP's Shell manifest [K]; this is why App Manager / Shizuku tools can do all of the above without root. OEM builds can strip these.
- Persistence [K]: appops modes survive reboot (written to `/data/system/appops*.xml` / appops_legacy, `cmd appops write-settings` forces flush); pm grant/revoke persists in runtime-permissions.xml; netpolicy persists in netpolicy.xml; standby bucket set by shell is a "forced" reason but the system re-buckets on use (not durable — reapply periodically); sensor_privacy toggles persist across reboot; device_config values may be overwritten by Gservices/Phenotype sync.
- `cmd appops set` syntax [K]: `cmd appops set [--user U] [--uid] <PKG|UID> <OP> <allow|ignore|deny|default|foreground>`; `cmd appops get <pkg> [op]`; `cmd appops query-op [--user U] <OP> [mode]`; `cmd appops reset [--user U] [pkg]`; `cmd appops write-settings` / `read-settings`. `--uid` sets the uid mode (beats package mode for most runtime-permission-backed ops, which the permission controller syncs at uid level).
- Gotcha [K]: for ops backed by runtime permissions (camera, location, mic, contacts…) PermissionController re-syncs uid modes from permission state; setting `ignore` on the package op holds, but revoking the permission via `pm revoke` is the more robust control. Setting the op to `ignore` while the permission is granted is how App Manager "fakes" a denial without the app seeing a revoked permission.

### Gaps
- Could not retrieve the verbatim `cmd appops help` text or the `sAppOpInfos` default-mode table: AOSP gitiles returned base64 and the fetch was truncated at 100 KB. Defaults listed below are [K].
- No primary source found for a shell-settable ACCESS_RESTRICTED_SETTINGS command (see Q3).

## Q2. Catalogue: what to audit/toggle (70 entries)

### Takeaway
Most hardening value comes from: revoking/ignoring sensor & personal-data ops for apps that don't need them, setting SYSTEM_ALERT_WINDOW / REQUEST_INSTALL_PACKAGES / WRITE_SETTINGS / GET_USAGE_STATS / MANAGE_EXTERNAL_STORAGE to `deny`/`default` for non-essential apps, `READ_CLIPBOARD ignore`, `RUN_ANY_IN_BACKGROUND ignore` + restricted bucket for junk apps, and global sensor_privacy toggles. Never touch these on system/Play Services/launcher/keyboard/dialer without a whitelist.

### Cited Findings
- Dangerous runtime perms incl. POST_NOTIFICATIONS (33), ACCESS_BACKGROUND_LOCATION (hard restricted, 29), BLUETOOTH_SCAN/CONNECT/ADVERTISE (31), NEARBY_WIFI_DEVICES (33), UWB_RANGING (31), READ_MEDIA_IMAGES/VIDEO/AUDIO (33), READ_MEDIA_VISUAL_USER_SELECTED (34), BODY_SENSORS_BACKGROUND (33) — [Manifest.permission](https://developer.android.com/reference/android/Manifest.permission)
- Special access: SYSTEM_ALERT_WINDOW, REQUEST_INSTALL_PACKAGES (26), PACKAGE_USAGE_STATS (user-granted in Settings), MANAGE_EXTERNAL_STORAGE (30), SCHEDULE_EXACT_ALARM (31, user grant), USE_EXACT_ALARM (33, no user grant), MANAGE_MEDIA (31), USE_FULL_SCREEN_INTENT — [Manifest.permission](https://developer.android.com/reference/android/Manifest.permission)
- Android 14: full-screen intents limited to calling/alarm apps for target 34+, user can toggle, `NotificationManager.canUseFullScreenIntent()`, `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`; Selected Photos Access; MediaProjection needs consent per session; stricter background activity launch — [Android 14 behavior changes](https://developer.android.com/about/versions/14/behavior-changes-14)
- POST_NOTIFICATIONS off by default for new installs on 13+; revoke via `pm revoke <pkg> android.permission.POST_NOTIFICATIONS`; media-session and CallStyle notifications exempt; FGS notices still in Task Manager — [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)

### Catalogue table

Legend: Cmd column uses `A=cmd appops set <pkg>`, `P-=pm revoke <pkg>`, `P+=pm grant <pkg>`. Shell? = can shell set it on stock AOSP. Persist = survives reboot. Risk = breakage risk if hardened (L/M/H).

| # | Op / permission | Guards | Command (harden) | Modes | Shell? | Persist | Hardened rec. | Risk | Conf |
|---|---|---|---|---|---|---|---|---|---|
| 1 | CAMERA / android.permission.CAMERA | camera | `P- android.permission.CAMERA` or `A CAMERA ignore` | allow/ignore/deny/foreground/default | yes | yes | revoke unless camera app/scanner; `foreground` for others | M | C(op)/K |
| 2 | RECORD_AUDIO | microphone | `P- …RECORD_AUDIO` / `A RECORD_AUDIO ignore` | all 5 | yes | yes | revoke; foreground for voice apps | M | C/K |
| 3 | FINE_LOCATION (ACCESS_FINE_LOCATION) | precise GPS | `P- …ACCESS_FINE_LOCATION` / `A FINE_LOCATION foreground` | all | yes | yes | foreground only; revoke for non-maps | M | C/K |
| 4 | COARSE_LOCATION | approximate location | `A COARSE_LOCATION foreground` | all | yes | yes | foreground or ignore | M | C/K |
| 5 | ACCESS_BACKGROUND_LOCATION | location while backgrounded (hard-restricted) | `P- …ACCESS_BACKGROUND_LOCATION` | grant/revoke | yes (restricted perm; grant may fail if not whitelisted) | yes | revoke except family-safety/fitness | M | C |
| 6 | MONITOR_LOCATION / MONITOR_HIGH_POWER_LOCATION | audit-only ops recording location use | read with `cmd appops get` | — | read | — | audit only | L | C |
| 7 | MOCK_LOCATION | act as mock location provider | `A android:mock_location deny` | allow/deny/default | yes | yes | deny for all except chosen dev tool | L | C/K |
| 8 | READ_CONTACTS / WRITE_CONTACTS | contacts | `P- …READ_CONTACTS` | all | yes | yes | revoke unless messaging/dialer | M | C |
| 9 | GET_ACCOUNTS | account list | `P- …GET_ACCOUNTS` | grant/revoke | yes | yes | revoke | L | K |
| 10 | READ_CALENDAR / WRITE_CALENDAR | calendar | `P-` | all | yes | yes | revoke unless calendar app | L | C |
| 11 | READ_CALL_LOG / WRITE_CALL_LOG | call log (hard-restricted) | `P-` | all | yes | yes | revoke except dialer | L | C |
| 12 | PROCESS_OUTGOING_CALLS | intercept outgoing calls | `P-` | | yes | yes | revoke | L | C |
| 13 | READ_PHONE_STATE | phone state, some identifiers | `P- …READ_PHONE_STATE` | all | yes | yes | revoke for non-telephony | M (some apps crash) | C |
| 14 | READ_PHONE_NUMBERS | own phone number | `P-` | | yes | yes | revoke | L | C |
| 15 | CALL_PHONE | place calls | `P-` | | yes | yes | revoke | L | C |
| 16 | ANSWER_PHONE_CALLS | answer calls | `P-` | | yes | yes | revoke | L | C |
| 17 | ADD_VOICEMAIL / USE_SIP | voicemail / SIP | `P-` | | yes | yes | revoke | L | C |
| 18 | READ_SMS / RECEIVE_SMS / SEND_SMS / RECEIVE_MMS / RECEIVE_WAP_PUSH | SMS (hard-restricted; OTP theft) | `P- …READ_SMS` etc. / `A READ_SMS ignore` | all | yes | yes | revoke everywhere except default SMS app | L | C |
| 19 | READ_CELL_BROADCASTS | emergency broadcasts | `A android:read_cell_broadcasts ignore` | | yes | yes | ignore | L | C |
| 20 | BODY_SENSORS / BODY_SENSORS_BACKGROUND | heart rate etc. (16 moves to health perms) | `P-` | | yes | yes | revoke unless health app | L | C |
| 21 | ACTIVITY_RECOGNITION | step/activity | `P- …ACTIVITY_RECOGNITION` | | yes | yes | revoke | L | K |
| 22 | READ_MEDIA_IMAGES / READ_MEDIA_VIDEO | full photo/video library | `P-` | | yes | yes | prefer Selected Photos (READ_MEDIA_VISUAL_USER_SELECTED) | M | C |
| 23 | READ_MEDIA_AUDIO | audio files | `P-` | | yes | yes | revoke unless player | L | C |
| 24 | READ_MEDIA_VISUAL_USER_SELECTED | partial photo access (34+) | grant only | | yes | yes | preferred alternative | L | C |
| 25 | ACCESS_MEDIA_LOCATION | EXIF location in media | `P- …ACCESS_MEDIA_LOCATION` | | yes | yes | revoke | L | K |
| 26 | READ/WRITE_EXTERNAL_STORAGE (legacy) | legacy storage | `P-` / `A android:read_external_storage ignore` | | yes | yes | revoke | L-M | C |
| 27 | POST_NOTIFICATIONS | notifications (33+) | `P- …POST_NOTIFICATIONS` + `pm set-permission-flags … user-set` | grant/revoke | yes | yes | revoke for spammy apps | M (missed alerts) | C |
| 28 | BLUETOOTH_SCAN | BT discovery (can derive location) | `P- …BLUETOOTH_SCAN` / op `BLUETOOTH_SCAN ignore` | | yes | yes | revoke unless BT accessory app | M | C/K |
| 29 | BLUETOOTH_CONNECT | paired-device connect & info | `P-` | | yes | yes | revoke unless needed | M | C |
| 30 | BLUETOOTH_ADVERTISE | BLE advertise | `P-` | | yes | yes | revoke | L | C |
| 31 | NEARBY_WIFI_DEVICES | Wi-Fi Direct/Aware | `P-` | | yes | yes | revoke | L | C |
| 32 | UWB_RANGING | UWB | `P-` | | yes | yes | revoke | L | C |
| 33 | SYSTEM_ALERT_WINDOW (op `android:system_alert_window`) | draw over apps (overlay phishing / tapjacking) | `A SYSTEM_ALERT_WINDOW deny` | allow/deny/default | yes | yes | deny except chat heads/screen filters | M | C |
| 34 | REQUEST_INSTALL_PACKAGES (op REQUEST_INSTALL_PACKAGES) | "Install unknown apps" | `A REQUEST_INSTALL_PACKAGES deny` | allow/deny/default | yes | yes | deny for all except chosen store/file manager | L | C/K |
| 35 | PACKAGE_USAGE_STATS (op `android:get_usage_stats`) | app usage history | `A GET_USAGE_STATS deny` | allow/deny/default | yes | yes | deny except launcher/digital-wellbeing/security tools | L | C |
| 36 | MANAGE_EXTERNAL_STORAGE (op MANAGE_EXTERNAL_STORAGE) | all-files access | `A MANAGE_EXTERNAL_STORAGE deny` | allow/deny/default | yes | yes | deny except file managers/backup | M | C/K |
| 37 | SCHEDULE_EXACT_ALARM (op SCHEDULE_EXACT_ALARM) | exact alarms (denied by default for new installs targeting 33+ on 14) | `A SCHEDULE_EXACT_ALARM deny` | allow/deny/default | yes | yes | deny except alarm/calendar/reminders | M | C/K |
| 38 | USE_EXACT_ALARM | exact alarm without user grant (normal perm) | cannot revoke (install-time) | — | no | — | audit; Play restricts it to alarm/calendar apps | — | C |
| 39 | MANAGE_MEDIA (op MANAGE_MEDIA) | modify/delete media without confirmation | `A MANAGE_MEDIA deny` | allow/deny/default | yes | yes | deny | L | C/K |
| 40 | USE_FULL_SCREEN_INTENT (op USE_FULL_SCREEN_INTENT, 14+) | lock-screen full-screen notifications | `A USE_FULL_SCREEN_INTENT deny` | allow/deny/default | yes | yes | deny except dialer/alarm/VoIP | M (missed calls) | C/K |
| 41 | WRITE_SETTINGS (op `android:write_settings`) | modify system settings | `A WRITE_SETTINGS deny` | allow/deny/default | yes | yes | deny | L | C |
| 42 | PICTURE_IN_PICTURE (op `android:picture_in_picture`) | PiP windows | `A PICTURE_IN_PICTURE ignore` | allow/ignore | yes | yes | ignore for non-video apps | L | C |
| 43 | CHANGE_WIFI_STATE (op CHANGE_WIFI_STATE) | toggle/configure Wi-Fi ("Wi-Fi control") | `A CHANGE_WIFI_STATE ignore` | allow/ignore/default | yes | yes | ignore for non-networking apps | L-M | K |
| 44 | BIND_ACCESSIBILITY_SERVICE | full UI read/control | `settings put secure enabled_accessibility_services <list>`; audit with `settings get secure enabled_accessibility_services` | — | yes (secure settings) | yes | allowlist only; biggest malware vector | H if removing needed a11y | K |
| 45 | BIND_NOTIFICATION_LISTENER_SERVICE | read all notifications (OTP) | `cmd notification disallow_listener <component>`; audit `enabled_notification_listeners` | — | yes | yes | allowlist only | M | K |
| 46 | BIND_DEVICE_ADMIN | device admin (wipe, lock, prevents uninstall) | `dpm remove-active-admin <component>` (works only for test-only admins on user builds) | — | partial | yes | audit `dumpsys device_policy`; user removes in Settings | M | K |
| 47 | Device/profile owner | full device control | `dpm` audit only | — | audit | — | flag unexpected DO/PO | — | K |
| 48 | BIND_VPN_SERVICE / op ACTIVATE_VPN, ESTABLISH_VPN_SERVICE, ACTIVATE_PLATFORM_VPN | VPN consent | `A ACTIVATE_VPN ignore` revokes "VPN consent" | allow/ignore | yes | yes | ignore except chosen VPN | M | C(opstr)/K |
| 49 | PROJECT_MEDIA | screen capture consent persistence | `A PROJECT_MEDIA ignore` | allow/ignore/default | yes | yes | ignore; 14 also requires per-session consent | L | K/C(14 change) |
| 50 | READ_CLIPBOARD | background/foreground clipboard reads | `A READ_CLIPBOARD ignore` (WRITE_CLIPBOARD also exists) | allow/ignore | yes | yes | ignore for all but keyboard/password manager/notes | L-M (paste breaks) | K |
| 51 | RUN_IN_BACKGROUND | legacy background service start (pre-O apps) | `A RUN_IN_BACKGROUND ignore` | allow/ignore | yes | yes | ignore for junk apps | L | C(commonsware)/K |
| 52 | RUN_ANY_IN_BACKGROUND | "Background restriction" (no jobs/alarms/network in bg, no FGS) | `A RUN_ANY_IN_BACKGROUND ignore` | allow/ignore | yes | yes | ignore for non-messaging apps | M (sync, notifs) | C |
| 53 | WAKE_LOCK | holding CPU wakelocks | `A WAKE_LOCK ignore` | allow/ignore | yes | yes | ignore for battery hogs | M | K |
| 54 | TOAST_WINDOW | toast overlays | `A TOAST_WINDOW ignore` | allow/ignore | yes | yes | ignore for adware | L | K |
| 55 | READ_DEVICE_IDENTIFIERS | IMEI/serial for priv apps (not 3P) | `A READ_DEVICE_IDENTIFIERS deny` | | yes | yes | audit; 3P apps already blocked since Q | L | K |
| 56 | AUTO_REVOKE_PERMISSIONS_IF_UNUSED | "Pause app activity if unused" opt-out | `A AUTO_REVOKE_PERMISSIONS_IF_UNUSED allow` (allow = auto-revoke ON; ignore = exempt) | allow/ignore | yes | yes | set `allow` for all 3P apps to keep hibernation on | L | C(feature)/K(op semantics) |
| 57 | AUTO_REVOKE_MANAGED_BY_INSTALLER | installer-managed flag | audit | | | | audit | L | K |
| 58 | ACCESS_RESTRICTED_SETTINGS | Restricted settings gate for sideloaded apps (13+, ECM in 15) | `A ACCESS_RESTRICTED_SETTINGS ignore` (re-restrict); `allow` unlocks | allow/ignore/default | likely (op is system API) | yes | keep restricted (ignore/default) for sideloads | L | C(op exists)/K(cmd) |
| 59 | SYSTEM_EXEMPT_FROM_* (HIBERNATION, POWER_RESTRICTIONS, SUSPENSION, ACTIVITY_BG_START_RESTRICTION, DISMISSIBLE_NOTIFICATIONS) | system exemptions (14+) | audit via `cmd appops query-op` | | likely | yes | audit; flag unexpected allow | L | C(names)/K |
| 60 | RUN_USER_INITIATED_JOBS | UIDT jobs (14+) | `A RUN_USER_INITIATED_JOBS ignore` | | yes | yes | leave default | M | K |
| 61 | START_FOREGROUND / FGS types | foreground services | `A START_FOREGROUND ignore` | | yes | yes | only for abusive apps | H | K |
| 62 | GET_ACCOUNTS / READ_PROFILE ops etc. (USE_BIOMETRIC, USE_FINGERPRINT) | biometrics | audit; normal perms | | read | | audit | — | C |
| 63 | QUERY_ALL_PACKAGES | full package visibility (normal perm) | not revocable; `pm` cannot revoke install-time | — | no | — | audit only; flag non-launchers | — | K |
| 64 | BATTERY_OPTIMIZATION exemption (REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) | Doze/standby exemption | `dumpsys deviceidle whitelist -<pkg>` / `+<pkg>`; audit `dumpsys deviceidle whitelist` | — | yes | yes (user whitelist) | remove 3P apps not needing push | M | K |
| 65 | Standby bucket | jobs/alarms/network quotas | `am set-standby-bucket <pkg> restricted` / `am get-standby-bucket <pkg>` | active/working_set/frequent/rare/restricted | yes | no (system re-buckets on use) | restricted for rarely-used apps; reapply | M | C |
| 66 | Background data (Data Saver per-app) | metered bg data | `cmd netpolicy add restrict-background-blacklist <UID>` (deny); `…-whitelist` (allow under Data Saver) | blacklist/whitelist | yes | yes | blacklist trackers/junk | M | C(whitelist)/K(blacklist) |
| 67 | Data Saver global | metered bg data for all | `cmd netpolicy set restrict-background true` | true/false | yes | yes | optional | M | C |
| 68 | App hibernation | permissions reset, cache cleared, no jobs/push | `cmd app_hibernation set-state <pkg> true` (get-state cited) | true/false | yes (needs MANAGE_APP_HIBERNATION; shell has it in AOSP) | yes | hibernate unused apps | M | C(get-state)/K(set-state) |
| 69 | Sensor privacy (camera/mic global) | camera and mic kill switches (12+) | `cmd sensor_privacy enable camera` / `enable microphone` / `disable …` | enable/disable | yes | yes | enable mic by default; camera on-demand | M (calls via telephony still use mic) | C |
| 70 | Sensors Off (all sensors) | camera+mic+all SensorManager sensors | dev QS tile; `cmd sensor_privacy` global variant [K] | | partial | | panic toggle | H | C(behaviour)/K(cmd) |
| 71 | App suspension | prevent launch | `pm suspend <pkg>` / `pm unsuspend` | | yes | yes | for quarantined apps | H (app unusable) | K |
| 72 | Disable package | remove from user | `pm disable-user --user 0 <pkg>` | | yes | yes | for bloat | H | K |

### Inferences
- Ops whose strings are not in the public `OPSTR_*` list (READ_CLIPBOARD, RUN_ANY_IN_BACKGROUND, WAKE_LOCK, TOAST_WINDOW, ACTIVATE_VPN, PROJECT_MEDIA, etc.) are still accepted by `cmd appops` by their short name (e.g. `READ_CLIPBOARD`) [K]; a tool should use `AppOpsManager.strOpToOp`/the op name table at runtime and skip ops absent on a given SDK.
- Shell can write `settings put secure enabled_accessibility_services` and `enabled_notification_listeners` [K], so revoking a11y/listener is possible; re-granting a sideloaded one may still be blocked by restricted settings/ECM in UI, but the secure-setting write bypasses UI (flag this as a security-relevant capability, not a recommendation).
- Recommended default "hardened profile" for a typical third-party non-system app: READ_CLIPBOARD ignore; SYSTEM_ALERT_WINDOW, REQUEST_INSTALL_PACKAGES, WRITE_SETTINGS, GET_USAGE_STATS, MANAGE_EXTERNAL_STORAGE, MANAGE_MEDIA, USE_FULL_SCREEN_INTENT, SCHEDULE_EXACT_ALARM → deny unless allowlisted; location/camera/mic → foreground; AUTO_REVOKE_PERMISSIONS_IF_UNUSED → allow. Always snapshot `cmd appops get <pkg>` and `dumpsys package <pkg>` permission state before changing so it can be rolled back with `cmd appops reset <pkg>`.

### Gaps
- Exact default modes for each op on 14/15/16 (sAppOpInfos) not verified this session.
- Android 16 specifics (e.g. health permissions replacing BODY_SENSORS, new ops like `android:manage_contacts`) only partially covered; verify against API 36 AppOpsManager.
- `restrict-background-blacklist` and `app_hibernation set-state` syntax not confirmed from a primary source (only whitelist and get-state were).

## Q3. Restricted settings, ECM and auto-revoke

### Takeaway
Restricted settings (13+) block sideloaded apps from Accessibility, notification listener and similar special access until the user taps "Allow restricted settings"; Android 15 mandates it by default (CDD) and adds Enhanced Confirmation Mode, backed by the ACCESS_RESTRICTED_SETTINGS app op.

### Cited Findings
- Sideloaded apps blocked from Accessibility and notification-listener on 13+ until override in App info > ⋮ > Allow restricted settings — [Kaspersky](https://www.kaspersky.com/blog/android-restricted-settings/49991/); [CleanBrowsing](https://cleanbrowsing.org/support/mobile/disable-restricted-settings-android); [F-Droid issue](https://gitlab.com/fdroid/fdroidclient/-/issues/2680)
- Malware (SecuriDropper) bypasses it via session-based installers — [TechRepublic](https://www.techrepublic.com/fr/article/securidropper-malware-bypasses-android-13-restrictions/); Kaspersky says it mainly stops older malware — [Kaspersky](https://www.kaspersky.com/blog/android-restricted-settings/49991/)
- Android 15 CDD requires restricted settings enabled by default; ECM is a tighter variant — [Android Authority](https://androidauthority.com/android-15-restricted-settings-sideloading-3481098); [Android Authority ECM](https://www.androidauthority.com/android-15-enhanced-confirmation-mode-3436697)
- OPSTR_ACCESS_RESTRICTED_SETTINGS made SystemApi for the Permission module in V; used by ECM as persistent state — [AOSP commit](https://android.googlesource.com/platform/frameworks/base/+/f8c229dbcdfd); [AOSP commit](https://android.googlesource.com/platform/frameworks/base/+/21d764807b3dcd402d63e2b4c9fbae1c9965400a)
- Hibernation/auto-revoke behaviour and commands — [App hibernation](https://developer.android.com/topic/performance/app-hibernation)

### Inferences
- A Shizuku tool can audit `cmd appops get <pkg> ACCESS_RESTRICTED_SETTINGS` and flag sideloaded apps where it is `allow` (user unlocked) — these deserve review.

### Gaps
- No primary source confirmed that shell may set ACCESS_RESTRICTED_SETTINGS, nor which ops ECM covers on 15/16.
