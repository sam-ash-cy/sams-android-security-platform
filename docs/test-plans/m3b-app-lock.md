# Test plan: App lock, ask again and confirm before applying (M3b)

Branch `feat/platform-coverage`. ADR 0018 (Update M3b), ADR 0010 (Update M3b app lock).

## Automated

```
./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest
./gradlew :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest
./gradlew :android:app:lintDefaultDebug :android:executors:lintDebug
```

Last run: 135 tests (core 57, store 44, catalogue 14, app 16, executors 4), 0 failures; lint exit 0.

| Test | Covers |
|---|---|
| `AppLockTest.startsLockedOnlyWhenActive` | a new process is locked only when the lock is active |
| `AppLockTest.locksAgainAfterBeingAwayLongEnough` | 59 s away stays unlocked with "After 1 minute"; 60 s locks |
| `AppLockTest.immediatelyLocksOnAnyReturnButNotWithoutLeaving` | "Immediately" locks after leaving, not on a first start |
| `AppLockTest.reauthHonoursGraceAndSettings` | ask again after 60 s; never when the lock is inactive or the action doesn't ask |
| `AppLockTest.screenLockFallbackActivityDoesNotRelock` | the PIN screen covering the app doesn't re-lock it |
| `AppLockTest.cancelledPromptStillCountsTimeAway` | a cancelled prompt still counts the time away |
| `AppLockTest.leavingDuringAPromptStillLocksOnReturn` | Home during a prompt still locks on return |
| `AppLockTest.aPromptThatNeverEndsStopsHoldingOffTheLock` | a prompt with no result stops blocking the lock after 2 minutes |
| `AppLockTest.immediatelyLocksAsTheAppLeaves` | "Immediately" locks in `onStop`, before the next frame |
| `AppLockTest.aTripTheAppStartedGetsAGracePeriod` | Shizuku or Settings trip: 60 s once, then normal rules |
| `AppSettingsTest.brandMayForceTheLockOnButNeverOff` | `lock_app` can be locked on, not off; `ask_before_changes: false` and `lock_after: 60` rejected |
| `ScreenStateTest.appLockRowsFollowTheLockAndScreenLock` | switch disabled without a screen lock; "Ask again" and "Lock after" rows only while on; a lock that is on can still be turned off |
| `ScreenStateTest.loweringAProtectionIsDetected` | turning a security setting off is detected; turning one on isn't |

## Manual (Galaxy S24 FE, One UI 8.5)

1. **No screen lock.** Remove the phone's screen lock. Settings, App lock: "Set a screen lock in the phone's Settings first.", and the switch is disabled.
2. **Turn on.** Set a fingerprint. Turn on Lock app. A "Turn on app lock" prompt appears. Cancel it: the switch stays off. Authenticate: the switch is on, and the "Lock after" rows and "Ask again before changes" appear.
3. **Face unlock.** With only face unlock enrolled, check whether the prompt offers face or goes straight to the PIN. Record the result in ADR 0018.
4. **Cold start.** Force-stop the app and open it. "<appName> is locked" appears and the prompt opens by itself. Cancel it: the Unlock button opens it again.
5. **Lock after.** Set "After 1 minute". Leave the app for 30 s and return: no lock. Leave it for 70 s: locked, and after unlocking you are back on the same screen.
6. **Immediately.** Set "Lock immediately". Press Home and return: the lock screen is the first thing you see, with no flash of the previous screen. Recents shows a blank card even with Hide in Recents off.
7. **Rotation.** On any screen, rotate the phone: no lock. While locked, rotate: only one prompt is open.
8. **PIN fallback.** With "Lock immediately", unlock with the PIN instead of the fingerprint: the app opens and doesn't lock again.
9. **Trips.** With "Lock immediately", Setup, Allow Shizuku access: return within 60 s without a lock. Open a control's Settings page and come back within 60 s: no lock.
10. **Ask again.** Wait over 60 s after unlocking. Apply a bundle: "Apply N changes?" first, then "Confirm it's you". Cancel the prompt: nothing changes. Repeat for Undo, Undo all, Restore, and the undo switch on a control.
11. **Grace.** Within 60 s of a prompt, a second bundle action doesn't ask again.
12. **Lowering protections.** With the lock on, turn off Hide in Recents, Lock app, or Ask again before changes, change Lock after, or Reset app settings: each asks again, even with "Ask again before changes" off.
13. **Confirm before applying.** Turn it off (this asks again): Apply on a control and on a bundle runs without the dialog. Undo never shows it.
14. **Brand lock.** On a brand build with `"settings": {"defaults": {"lock_app": "true"}, "locked": ["lock_app"]}`, the row shows "Set by <appName>". Remove the screen lock: the app opens without a lock, and the row says "Off until the phone has a screen lock again."
15. **Failure log.** After too many failed fingerprint attempts, turn on Lock app: the App log shows "Couldn't turn on app lock".
16. **Rotation.** With "Ask again before changes" on, tap Undo on a bundle, then rotate while the fingerprint prompt shows. Pass it: the undo runs and its message shows. Repeat with "Confirm before applying": rotate with the dialog open; it stays, and Apply works. On the lock screen, rotate during the prompt and pass it: the app opens.

## Security review (before merge)

- **Fixed during review:**
  - a picked non-hardened value could weaken a setting without asking again;
  - rotation could open a second lock prompt;
  - a lost prompt result could leave the app unlocked (now a 2-minute timeout);
  - the old screen showed for a frame before the lock screen;
  - turning the lock on could fail silently;
  - biometric checks ran on every redraw;
  - "Immediately" re-locked after Shizuku and Settings trips.
- **Accepted:**
  - The "Confirm before applying" dialog is lost on rotation. Nothing is applied without it.
  - Removing the screen lock turns the app lock off. Doing that already needs the screen lock.
