# Test plan: Shizuku audit reads, Advanced Protection, OS-update confirmations (M1b, M2)

Branch `feat/platform-coverage`. ADR 0007 and ADR 0010 updates (2026-12-03).

## Automated

```
./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest
./gradlew :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest
```

| Test | Covers |
|---|---|
| `EvaluatorTest.packageScoredFromShizukuRead` | disabled or not installed passes, enabled fails, unreadable is unknown |
| `EvaluatorTest.shizukuDownIsNotCheckedNotScored` | "Not checked: Shizuku not running", status MANUAL |
| `EvaluatorTest.killSwitchIsReportedNotScored` | camera/mic kill switch is INFO with its state |
| `EvaluatorTest.perAppControlNeverAsksTheShell` | per-app controls keep "Set per app" |
| `ShellChangeManagerTest` "audit read reports package state without writing" | `state()` runs read verbs only |
| `ShellChangeManagerTest` "audit read leaves per-app controls unchecked…" | no app, or no Shizuku, means NotChecked |
| `ShellChangeManagerTest` "drift check covers Shizuku changes" | a package re-enabled outside the app is logged once |
| `ShellChangeManagerTest` "drift check skips Shizuku changes while Shizuku is down" | no false drift |
| `ConfirmationsTest` | confirmed, confirm again after fingerprint change, readable controls ignored, encode/decode |
| `ScreenStateTest.settingsOnlyControlOffersConfirmation` | detail screen confirm states |

## Manual (Galaxy S24 FE, One UI 8.5) — a person runs these

1. Shizuku stopped: open "Remove preinstalled apps". Each package reads "Not checked: Shizuku not running" and the Overview score doesn't count them.
2. Start Shizuku and return to the app. Packages read Hardened (disabled or not installed) or Not hardened (enabled). The kill switches read "Allowed now" or "Blocked now" and are not scored.
3. Disable one package from the app, then re-enable it in Settings > Apps. Return to the app: the app log has one "Changed back outside this app" entry for it.
4. Stop Shizuku, return to the app: no new drift entry.
5. Android 16: "Advanced Protection" shows Hardened when it's on in Settings > Security and privacy, Not hardened when off. Android 15: the control isn't listed (`minOs` 36).
6. Open "Advanced Protection" or any Settings-only control. Tap "I've changed it in Settings": the page says "You confirmed you changed this in Settings" and offers "Not changed after all". The status stays "check yourself".
7. OS update (or reinstall on a phone with a different build): first start logs "Android was updated" (info, no banner), and the confirmed control says "Confirm again: Android was updated since you confirmed this".
8. Audit time with Shizuku on: Overview should settle within a few seconds (about 40 shell reads for 21 packages).
