# Test plan: Setup wizard and fixes (M4)

Branch `feat/platform-coverage`. ADR 0017, 0009 and 0018 (Update M4).

## Automated

```
./gradlew :android:app:testDefaultDebugUnitTest
./gradlew :android:app:lintDefaultDebug
```

| Test | Covers |
|---|---|
| `SetupFlowTest.firstRunStartsAtWelcomeWhateverTheState` | Welcome shows until a choice is made, even with full access |
| `SetupFlowTest.stepsFollowShizukuState` | NOT_INSTALLED/UNSUPPORTED → Get Shizuku; NOT_RUNNING → Wireless debugging, or Start Shizuku once it's on or the user says so; PERMISSION_* → Allow; full access → Done |
| `SetupFlowTest.hiddenSettingsAloneFinishOnlyWhenShizukuIsNotNeeded` | `needsShizuku = true` keeps the wizard open until Shizuku is READY |
| `SetupFlowTest.overviewNagsAboutShizukuOnlyOnceItIsInstalled` | read-only note ("Set up access"); "Finish setup" when Shizuku runs without hidden settings; "Shizuku isn't running" only when installed and not ready |
| `ScreenStateTest` (overview) | `OverviewUiState.access` is the read-only note with `needsShizuku == false` |

## Manual (Galaxy S24 FE, One UI 8.5)

Use a fresh install (`adb uninstall <package>`) with Shizuku uninstalled unless a step says otherwise.

1. **First run.** Launch: "Welcome" opens over Overview with "Check my phone" and "I also want to fix settings". Press back without choosing, relaunch: Welcome opens again. Tap "Check my phone": Overview, and relaunching doesn't show Welcome.
2. **Get Shizuku.** Menu, Setup, "Set up access": "Step 1 of 4", "Get Shizuku". Tap "Get Shizuku": Play opens on Shizuku. With Play disabled, the GitHub releases page opens in a browser. "No Shizuku? Use a computer instead" expands the adb steps with this package's grant command.
3. **Auto-advance.** Install Shizuku and return: the page is now "Step 2 of 4", "Turn on Wireless debugging", and TalkBack reads the new title.
4. **Wireless debugging.** "Open Settings" opens Developer options (About phone when they're hidden). Turn Wireless debugging on and return: "Step 3 of 4". On a phone where the app can't read it, "Wireless debugging is on" moves on instead.
5. **Start Shizuku.** "Open Shizuku" opens it. Pair, start, return: "Step 4 of 4", "Allow access", and Shizuku's permission dialog appears once by itself. Deny it: "This app was denied…" with "Open Shizuku". Allow it in Shizuku's Authorized applications and return.
6. **Finish.** Tap "Finish setup": "Hidden settings access granted." and "You're set" with "Hidden settings: On, even after a restart" and "Apps and permissions: Only while Shizuku is running". Tap twice quickly: one grant only.
7. **Grant failure.** Force a failure (stop Shizuku just before tapping "Finish setup"): "Shizuku couldn't grant access: …", "Try again" and "See app log", which opens the App log.
8. **Restart.** Reboot. Overview shows "Shizuku isn't running…" with "Start Shizuku", which opens the wizard at Step 2 or 3. Menu, Setup shows "Start Shizuku again".
9. **Never wanted Shizuku.** Fresh install, grant via adb only: Overview shows no access banner, and Setup shows no Shizuku button.
10. **Set up access buttons.** Read-only: a settings control's page and a bundle preview show "Set up access" and open the wizard at Step 1. With hidden settings only, a Shizuku control's page opens the wizard (it doesn't jump to "You're set").
11. **App lock.** With the lock on, open Shizuku from the wizard and return within 10 s: no unlock prompt.
12. **Fixes.** Audit log: with a long history it shows a loading state, then the list, and scrolls without stutter. Settings, notification and battery rows open the app's pages; on a build where one is missing, the App log gets a warning instead of a crash. A blocklist page's title is the list's own title.
