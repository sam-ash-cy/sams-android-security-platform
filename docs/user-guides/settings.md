# Settings

The Settings page holds the app's own settings. Open the menu (three dots, top right) and tap **Settings**. You can also reach it from **About**, **App settings**.

These settings change how the app behaves. They don't change your phone's security settings.

If your copy of the app was supplied by an organisation, some rows may be greyed out with "Set by <app name>", or missing. The supplier can make protections stronger, never weaker.

## App lock

| Setting | Default | What it does |
|---|---|---|
| Lock app | Off | Asks for your fingerprint or screen lock when you open the app. Recommended. |
| Lock immediately / after 1, 5 or 15 minutes | After 1 minute | How long the app can be away before it locks. Shown while the lock is on. |
| Ask again before changes | On | Asks again before a bundle, undo or restore, at most once a minute. Shown while the lock is on. |

See [App lock](app-lock.md).

## Security

| Setting | Default | What it does |
|---|---|---|
| Hide in Recents | On | Recent apps shows a blank card instead of this app's screen. |
| Block screenshots | Off | Stops screenshots and screen recording of this app. |
| Block other apps' overlays | On | Hides other apps' floating windows while this app is open, so they can't cover a button. Needs Android 12 or later. |

On Android 12 and older, Hide in Recents also blocks screenshots. With the app lock on, Recents always shows a blank card.

## Changes

| Setting | Default | What it does |
|---|---|---|
| Confirm before applying | On | Asks before a change or bundle is applied. |
| Show advanced controls | Off | Also lists preinstalled apps that are risky to turn off. Some features or apps may stop working. The app checks your phone again when you change this. |
| Show experimental controls | Off | Also lists checks not yet confirmed on real phones. They may not work on yours. The app checks your phone again when you change this. |
| Restore point before a bundle | On | Saves a restore point before a bundle changes anything. |

## Background check

| Setting | Default | What it does |
|---|---|---|
| Check in the background | Off | Checks the settings this app changed while the battery isn't low. Nothing leaves the phone. |
| **How often**: Every 12 hours / Every day / Every week | Every day | How often it checks. Pick one. |
| **Notify me**: When a setting is changed back | Off | Names the settings, never their values. |
| **Notify me**: When Shizuku stops | Off | Changes made with Shizuku aren't checked while it's stopped. |
| **Notify me**: When the security update is old | Off | Over 90 days old. |

The **How often**, **Notify me** and **Battery** rows appear only while the background check is on. See [Background check](background-check.md).

## Access

- **Current access**: Read-only, Secure settings or Shizuku.
- **Check again**: use it after starting Shizuku or running the adb command.
- **Open Setup**: see [Access and Shizuku](access-and-shizuku.md).

## Appearance

Choose **Same as the phone**, **Light** or **Dark**. It changes straight away.

## Data

Files are saved and opened with Android's file picker, so you choose where they go. The app needs no storage permission and sends nothing anywhere.

- **Export profile** saves a `.json` file listing the phone settings this phone has hardened (that the app can change) and some of the app's own settings. Use it to set up another phone the same way.
- **Import profile** opens a saved profile. The app checks the file first and tells you how many phone settings will be previewed, how many app settings change now, and how many entries were left out (the App log lists them). The dialog lists each app setting the profile changes, with its new value. After **Import**, the phone settings open as an "Imported profile" preview, like a bundle. Nothing on the phone changes until you tap **Apply** there.
- **Keep logs for** 30 days, 90 days or a year, and **Clear app log** / **Clear audit log**: see [Audit log and undo](audit-log-and-undo.md#pages-retention-and-clearing).
- **Save audit report** saves a Markdown (`.md`) file with the date, phone model, Android version, security update, access, and each check with its status. It never includes the values the app read.

A profile can only make things safer. It can't turn off one of the app's protections, can't change a setting your organisation set or hid, and can't apply a value that isn't one of a check's own choices. The app lock, lock time, turning the background check on, and notifications aren't in profiles: turn them on here. A profile can carry how often the check runs. Your organisation's version of the app may hide Export and Import.

## About

- **About this app** opens the About page, with the version, privacy (no internet, no telemetry) and licences. The same page is in the menu on every screen.
- **Reset app settings** puts this app's own settings back to their defaults.

### Reset app settings

1. Tap **Reset app settings**.
2. Read the dialog and tap **Reset**.
3. If the app lock is on, confirm it's you.

Reset doesn't undo changes made to your phone. To undo those, use the [Audit log](audit-log-and-undo.md).

## When the app asks you to confirm it's you

While the app lock is on, some actions always ask for your fingerprint or screen lock, even with "Ask again before changes" off: turning off Lock app, Ask again before changes, Hide in Recents, Block screenshots, Block other apps' overlays, Confirm before applying or Restore point before a bundle; changing the lock time; and Reset app settings. If you cancel, nothing changes.
