# Test plan: Catalogue additions and Show advanced (M7)

Branch `feat/platform-coverage`. ADR 0015 and 0018 (Update M7).

## Automated

```
./gradlew :shared:catalogue:jvmTest :shared:core:jvmTest :android:app:testDefaultDebugUnitTest
```

| Test | Covers |
|---|---|
| `RepoCatalogueTest.cautionPackagesNeedShowAdvanced` | only `pkg.caution.*` are advanced; hidden by default, listed with `showAdvanced = true`; a bundle with one fails with "includes advanced" |
| `RepoCatalogueTest.platformCoverageKeysExist` | the 12 new settings and Theft protection controls exist; `lock.otp-redaction-wifi` and `adb.disconnect-on-revoke` are unverified and `minOs` 36 |
| `RepoCatalogueTest.catalogueIsValid` (existing) | deny list, ids, mechanisms; it rejected `com.samsung.android.scpm`, which is why it isn't added |

## Manual (Galaxy S24 FE, One UI 8.5)

1. **Show advanced.** Debloat lists no "Samsung device quality agent". Settings, Changes, turn on "Show advanced controls": Overview re-checks and Debloat lists the 4 Caution packages. Turn it off: they're gone.
2. **Caution package.** With Shizuku ready, open "Digital Wellbeing", apply, then check Screen time stops; Undo re-enables it.
3. **Clipboard alerts.** "Clipboard access alerts" passes on a stock phone. `adb shell settings put secure clipboard_show_access_notifications 0`, re-check: not hardened; apply: back to 1.
4. **Captive portal.** `adb shell settings put global captive_portal_https_url https://example.com/generate_204`: "Default sign-in check address" fails. Apply: the key is empty and Wi-Fi still connects with no sign-in prompt on a home network.
5. **Proxy and GPU.** Set `global_http_proxy_host` and `gpu_debug_app` with adb: both fail, apply clears them, Undo restores the earlier values.
6. **Audit-only.** "Wi-Fi Direct name" and "Radios allowed in airplane mode" show the current value and have no apply button. If a value shows as Unknown, record it: the key may not be readable on One UI 8.5.
7. **Theft protection.** "Failed authentication lock" and "Security delay" open Theft protection (or Security). Record whether the deep link lands on the right page, and run a `settings list` diff while toggling each (ADR 0011).
8. **Experimental keys.** With "Show experimental controls" on, check whether `redact_otp_on_wifi` and `adb_disconnect_sessions_on_revoke` read as anything but Unknown with Shizuku running. Record the namespace that works.
