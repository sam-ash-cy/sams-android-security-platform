# App lock

The app lock asks for your fingerprint or your phone's screen lock before anyone can see or use the app. It is off by default and recommended.

The lock only hides the app. It doesn't encrypt anything, so a failed unlock can't lose data.

## Before you start

Your phone needs a screen lock (PIN, pattern or password). Without one, the **Lock app** switch is greyed out and says "Set a screen lock in the phone's Settings first."

## Turn on the lock

1. Open the menu (three dots) and tap **Settings**.
2. Under **App lock**, turn on **Lock app**.
3. A "Turn on app lock" prompt appears. Unlock it with your fingerprint or screen lock. This checks the lock works on your phone.
4. The switch turns on. If you cancel the prompt, it stays off.

The prompt says "your fingerprint or screen lock" if a fingerprint is set up. Otherwise it says "your screen lock PIN, pattern or password".

## Choose when it locks

While the lock is on, pick one:

- **Lock immediately**: as soon as you leave the app.
- **Lock after 1 minute** (default), **after 5 minutes** or **after 15 minutes**: when you have been away that long.

The app also locks every time it starts fresh, for example after a restart of the phone.

Some things don't count as leaving:

- Rotating the phone.
- Using your PIN instead of your fingerprint in the unlock prompt.
- A Settings page or Shizuku screen the app opened for you. You get 60 seconds to come back without unlocking, even with "Lock immediately".

## Unlock the app

1. Open the app. The screen says "<app name> is locked" and the prompt opens by itself.
2. Use your fingerprint or screen lock.
3. You return to the screen you were on.

If you cancel the prompt, tap **Unlock** to open it again.

## Ask again before changes

This is on by default while the lock is on. Before these actions, the app asks "Confirm it's you":

- applying a bundle, or undoing a bundle;
- undoing a single change, **Undo all**, or restoring a restore point;
- setting a value that is weaker than the recommended one.

One unlock covers the next 60 seconds, so a bundle and its undo don't ask twice. Hardening a single setting never asks again. It shows only the "Apply this change?" dialog, if **Confirm before applying** is on.

Some actions always ask while the lock is on, even with this setting off: turning off a protection on the Settings page, changing the lock time, and **Reset app settings**. See [Settings](settings.md).

If you cancel the prompt, nothing changes.

## While the lock is on

- Recents shows a blank card for the app, even with **Hide in Recents** off.
- Nothing from the app's screens shows behind the lock screen.

## If something goes wrong

- **You removed your screen lock.** The lock turns itself off so you can't be locked out. The switch says "Off until the phone has a screen lock again." Set a screen lock and it works again.
- **The lock didn't turn on.** Check the App log for "Couldn't turn on app lock" and the reason, for example too many failed fingerprint attempts. Wait and try again.
- **An action asked "Confirm it's you" and failed.** Nothing was changed. The App log shows "Couldn't confirm it's you".
- **An error under "Unlock".** The lock screen shows the reason. Tap **Unlock** to try again.
- **The switch says "Set by <app name>".** Your app's supplier turned the lock on for you. You can't turn it off.
