# Test plan: Background check and notifications (M3c)

Branch `feat/platform-coverage`. ADR 0018 (Update M3c), ADR 0010 (Update M3c background check).

## Automated

```
./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest
./gradlew :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest
./gradlew :android:app:lintDefaultDebug :android:executors:lintDebug
```

| Test | Covers |
|---|---|
| `BackgroundChecksTest.epochDayMatchesKnownDates` | patch date parsing; bad dates return null |
| `BackgroundChecksTest.driftIsReportedOnceAndNamesControlsNotValues` | "2 settings were changed back" names the controls; the same entries aren't reported twice |
| `BackgroundChecksTest.backlogIsSkippedWhenTheNotificationWasOff` | turning a notification on doesn't report older changes |
| `BackgroundChecksTest.shizukuStoppedOnlyAfterItWasReady` | reported only when Shizuku goes from ready to stopped, once |
| `BackgroundChecksTest.oldPatchReportedOncePerPatchLevel` | over 90 days: "Security update is N days old", once per patch level |
| `AppSettingsTest.backgroundCheckAndNotificationsAreOptIn` | all off by default; `check_every` defaults to 24 and rejects 1; `notification_permission` can't be hidden |
| `AppLockTest.aTripThatNeverLeftDoesNotExcuseALaterExit` | a trip grace expires if the app didn't leave within 10 s |
| `ScreenStateTest.backgroundRowsAppearOnlyWhileTheCheckIsOn` | interval, notification and battery rows only while on; banner only when a notification is on or was refused |

## Manual (Galaxy S24 FE, One UI 8.5)

1. **Defaults.** On a fresh install, Settings, "Background and notifications" shows only "Check in the background", which is off. No notification channel exists (Settings, Apps, this app, Notifications).
2. **Schedule.** Turn the check on. Run `adb shell dumpsys jobscheduler | grep -A3 <package>`: one job, with battery-not-low and no network constraint. Choose "Every week": still one job. Turn the check off: the job is gone.
3. **Permission on demand.** Turn on "Notify when a setting is changed back". Android's notification dialog appears now and not before. Deny it: the switch stays off and the "Notifications are off" banner appears. Its button opens the app's notification settings.
4. **Drift notification.** Allow notifications. Apply a control (e.g. USB debugging off), turn it back on in Settings, then run `adb shell cmd jobscheduler run -f <package> <jobId>`. You get "1 setting was changed back", naming the control without its value. Run it again: no second notification.
5. **Lock screen.** Lock the phone: the notification shows only "<appName>" and "Open the app to see what was found."
6. **Shizuku stopped.** With "Notify when Shizuku stops" on and Shizuku running, run the job (it records "ready"). Stop Shizuku and run it again: you get "Shizuku stopped".
7. **Old patch.** On a phone whose patch is over 90 days old, with that notification on: one notification, not repeated on the next run.
8. **Battery row.** With the app's battery set to Optimised, the row says Samsung may put the app to sleep. Tap it: the app's settings page opens. Set Unrestricted and return: "Not limited".
9. **Sleeping apps.** Leave the phone 3 days without opening the app, then check that `dumpsys jobscheduler` still runs the job. Samsung may stop it; record the result.
10. **No network.** Run `adb shell dumpsys package <package> | grep -i internet`: nothing.
