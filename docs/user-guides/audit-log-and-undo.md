# Audit log and undo

Before the app changes a setting, it saves the old value. After the change, it reads the setting back to check the change held. So every change can be undone, and the app never shows a change it hasn't checked.

There are two logs, both in the menu (three dots):

- **Audit log**: every change the app made, with undo and restore points.
- **App log**: only problems.

## Ways to undo

| What to undo | Where |
|---|---|
| One setting | Its page: turn the switch off, or tap **Undo**. Or **Undo this change** in the Audit log. |
| One bundle | The bundle's page: tap **Undo N**. Only the changes that bundle made are undone, not ones you made on a setting's own page. |
| Everything | Audit log: tap **Undo all**. |
| Back to a moment in time | Audit log: **Restore to this point** on a restore point. |

If the app lock is on, undo and restore may ask you to confirm it's you. See [App lock](app-lock.md).

## The Audit log

Open the menu and tap **Audit log**.

### Restore points

A restore point remembers how things are now. Restoring puts back every setting this app changed after it.

- One is saved automatically before each bundle, named "Before <bundle name>". You can turn this off in [Settings](settings.md).
- To save one yourself, tap **Save a restore point now**. It is named "Saved by you".

To restore:

1. Find the restore point and tap **Restore to this point**.
2. Read **Restore to this point?** and tap **Restore**.
3. The result shows, for example "Restored 3 settings".

You can undo a restore afterwards, like any other change.

### Changes

Each change shows:

- **What happened**: "Hardened by this app", "Undone, put back as it was", "Android refused the change, nothing was changed" or "Put back to a restore point".
- **Was** and **Now**: the value before and after. "Not set (Android default)" means the setting had no value of its own.
- **When**.
- **Undo this change**, while the change is still in place.

At the top, "N changes can be undone" with **Undo all**. Undo all undoes every change, newest first. If there are no changes yet, the page says "No changes yet".

## Pages, retention and clearing

Both logs show 50 entries per page, newest first. Use **Newer** and **Older** to move between pages ("Page 2 of 5").

Logs don't grow without limit. In Settings, Data, **Keep logs for** sets how long entries stay: 30 days, 90 days (the default) or a year. Older entries are removed when the app starts and when you change this. The App log also keeps at most 500 entries, and the Audit log at most 2,000. A change you can still undo is never removed, however old, so **Undo** and **Undo all** keep working.

Settings, Data also has:
- **Clear app log**: deletes every App log entry.
- **Clear audit log**: deletes past changes and restore points. Changes you can still undo stay. With the app lock on, it always asks for your fingerprint or screen lock first.

Both ask for confirmation and can't be undone. Your organisation's version of the app may hide them.

## The App log

Open the menu and tap **App log**. It lists warnings and errors, newest first. Each shows the setting, the details and the time. Successful changes are not listed here. If there are no problems, it says "No problems".

When something new goes wrong, a banner "N problems logged" shows on every page. Tap **View** to open the App log. Opening it clears the banner.

Common entries:

- **Changed back outside this app**: a setting no longer has the value the app set, for example after an update or because it was changed in Settings. Open the setting and apply it again.
- **Android reset the change**: Android didn't keep the new value, so nothing changed.
- **Change failed**, **Undo failed**, **Undo didn't stick**, **Couldn't put back**: the change or undo didn't work. The details say why.
- **Restore point only partly restored**: some settings went back, some didn't.

## If something goes wrong

- **"Couldn't undo it: ..."** or **"Undid 2 of 3 changes. See the App log for the rest."** Open the App log to see which ones and why.
- **"Nothing changed since that restore point".** There was nothing to put back.
- **"Couldn't save the restore point. See the App log".** Try again. The App log has the reason.
- **Undo is greyed out or missing.** Either the change was already undone, or the setting was hardened before the app touched it ("There's no earlier value to go back to").
- **Undo of a Shizuku change failed.** Start Shizuku and allow this app, then try again. Changes made with Shizuku can only be undone while it runs.
