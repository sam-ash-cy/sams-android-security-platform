# Test plan: Settings page and brand settings (M3a)

Branch `feat/platform-coverage`. ADR 0018.

## Automated

```
./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest
./gradlew :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest
./gradlew :android:app:lintDefaultDebug :android:executors:lintDebug
```

| Test | Covers |
|---|---|
| `AppSettingsTest.brandMayRaiseButNotLowerSecurity` | `block_screenshots: true` allowed; `hide_in_recents: false` rejected |
| `AppSettingsTest.securitySettingCantBeLockedOrHiddenOff` | locking or hiding `block_screenshots` while off is rejected |
| `AppSettingsTest.protectedRowsAndUnknownNamesRejected` | `version`, `no_telemetry`, `reset`, `access` can't be hidden; unknown keys and values rejected |
| `AppSettingsTest.effectiveValueOrder` | locked brand value > user value > brand default > app default |
| `RepoCatalogueTest.everyBrandIsValid` | every `catalogue/brands/*.json` settings block has no violations |
| `ScreenStateTest.settingsPageHonoursBrandLocksAndHiddenRows` | "Set by <appName>", hidden rows left out, overlays switch disabled on Android 11 |

## Manual (Galaxy S24 FE, One UI 8.5) — a person runs these

1. Overflow menu shows Setup, Settings, Audit log, App log, About. About has "App settings".
2. Hide in Recents on (default): open Recents; the app's card is blank. Turn it off: the card shows the screen. Check Samsung honours `setRecentsScreenshotEnabled(false)`.
3. Block screenshots on: a screenshot is refused ("Can't take screenshot due to security policy" or similar). Off: screenshots work.
4. Block other apps' overlays on: start an app with a floating window (e.g. a chat bubble or screen-dimmer); it disappears while this app is in front.
5. Show experimental controls on: Overview lists more controls (the 8 unverified ones); off again removes them.
6. Restore point before a bundle off: apply a bundle; Audit log shows no new "Before …" restore point. On: it does.
7. Theme Light/Dark/Same as the phone switch immediately, without restarting.
8. Reset app settings: confirm dialog; after Reset every switch is back to default; no device setting changed (Audit log unchanged).
9. Sample brand (`sampleDebug`): no settings block, so the page matches the default brand apart from the app name.
