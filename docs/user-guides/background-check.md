# Background check

Android, a system update or another person can change a setting back after the app hardened it. The app calls this "changed back". The background check looks for it while you aren't using the app, and can notify you.

Everything here is off until you turn it on. The check only reads settings. It never changes anything, and nothing leaves the phone.

Even with the background check off, the app looks for settings that were changed back each time you open it or return to it. Any it finds are listed in the App log as "Changed back outside this app".

## Turn it on

1. Open the menu (three dots) and tap **Settings**.
2. Under **Background and notifications**, turn on **Check in the background**.
3. Choose how often: **Every 12 hours**, **Every day** (default) or **Every week**.
4. Turn on the notifications you want (see below).
5. Check the **Battery** row (see below).

The check runs only while the battery isn't low. Android decides the exact time.

## What it checks

- **Settings changed back.** Each setting this app changed is read again. If it no longer has the value the app set, it is added to the App log.
- **Shizuku stopped.** Changes made with Shizuku can only be checked while Shizuku runs.
- **Old security update.** Whether Android's security patch is more than 90 days old.

## Notifications

| Switch | Notification you get |
|---|---|
| Notify when a setting is changed back | "1 setting was changed back" or "N settings were changed back", naming up to three settings. "Open the app to apply them again." |
| Notify when Shizuku stops | "Shizuku stopped". "Changes made with Shizuku aren't being checked. Start Shizuku to check them again." |
| Notify when the security update is old | "Security update is N days old". "Android's security patch is from <date>. Check for a system update." |

- Notifications name settings, never their values.
- On the lock screen they show only the app's name and "Open the app to see what was found."
- Tap a notification to open the app.
- Each finding is reported once. "Shizuku stopped" comes only if Shizuku was running at an earlier check. An old security update is reported once per update.
- Turning a notification on later doesn't report things found before.

In Android's notification settings, the app's notifications are in the "Settings checks" category.

### Allowing notifications

On Android 13 and later, Android asks for permission when you first turn on a notification switch, not before.

- Tap **Allow**: the switch turns on.
- Tap **Don't allow**: the switch stays off, and a banner says "Notifications are off for this app, so nothing will be shown." Tap **Open notification settings** to allow them.

## Battery

While the check is on, the **Battery** row shows one of:

- "Not limited. Checks run on schedule." Nothing to do.
- "Samsung may put this app to sleep and stop the checks. In the app's Battery page, choose Unrestricted."

To fix the second:

1. Tap the **Battery** row. The app's page in Android's Settings opens.
2. Tap **Battery** and choose **Unrestricted**.
3. Go back to the app. The row should say "Not limited".

## Turn it off

Turn off **Check in the background**. The checks stop, and the notification switches are hidden.

## If something goes wrong

- **No notifications.** Check the banner on the Settings page and the **Battery** row. Make sure the notification switch is on.
- **A setting was changed back.** Open the setting's page from Overview and apply it again. The App log shows what the app set and what the value is now.
