# Test plan: P1 fixes (M1a)

Branch `feat/platform-coverage`. Source: `reports/Platform coverage and missed features.md` (P1).

## Automated
Run `./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest`.

| Case | Test |
|---|---|
| `perm.hibernation` writes `allow`, Undo restores `ignore` | `ShellChangeManagerTest` "hibernation keeps auto-revoke allowed, never ignore" |
| Catalogue sets `hardened: "allow"` on `perm.hibernation` | `RepoCatalogueTest.hibernationHardensToAllow` |
| No `shizuku` tier on `intent`/`info` controls | `RepoCatalogueTest.shizukuTierMatchesMechanism` |
| ADR 0015 named controls exist | `RepoCatalogueTest.adr0015NamedControlsExist` |
| `dumpsys account` refused, `dumpsys sensor_privacy` allowed | `DenyListTest.shellRejectsUnknownVerbsAndInjection` |

## Manual (Galaxy S24 FE, One UI 8.5) — human only
1. **Hibernation.** With Shizuku ready, open "Pause app activity if unused", enter an installed app, Apply. Run `adb shell cmd appops get <pkg> AUTO_REVOKE_PERMISSIONS_IF_UNUSED`: expect `allow`. Undo: expect the previous mode.
2. **First-run Setup.** Clear app data. Launch: Setup opens over Overview with a "Check my phone only" button. Press Back. Relaunch: Setup opens again. Tap "Check my phone only": Overview shows. Relaunch: Setup does not open.
3. **Grant failure reason.** With Shizuku running but this app denied in Shizuku, use the grant button where shown (or force a failure by revoking Shizuku mid-flow). The message reads "Shizuku couldn't grant secure settings access: <reason>. The app log has the details." and the log has the same reason.
4. **Current access label.** At each tier, Setup shows Read-only, Secure settings, Shizuku, or Shizuku and secure settings. "System Settings only" never appears.
5. **NFC.** Toggle NFC in Settings; return. "NFC off when not paying" shows pass when off and fail when on; its action opens NFC settings. Badge says Settings, not Shizuku.
6. **Device admins.** "Device admin apps" is visible and lists package names (expect Find My Mobile / Google). Compare with Settings > Security > Device admin apps.
7. **Location and lock-screen notifications.** Both show as report-only; neither offers a Shizuku or secure-settings action.

## Not covered
TalkBack and 200% font on the new Setup button; device-side `cmd nfc` syntax (no radio is written yet).
