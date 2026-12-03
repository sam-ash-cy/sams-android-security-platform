# Checks and bundles

The app reads your phone's security settings and shows which ones are hardened. You can fix them one at a time or apply a bundle of changes at once. Every change the app makes is read back and can be undone.

## The Overview page

This is the first page you see.

- **Score.** For example "14 of 20 settings hardened". Only settings the app could read count towards the score.
- **Review all N.** Shown when something needs your attention. It opens the Review page, which lists everything across all categories under "Not hardened yet" and "Check these yourself". If nothing is left, it says "Nothing to review".
- **Set up access.** Shown while the app is read-only ("Read-only. The app can check settings but not change them."). It opens Setup. See [Access and Shizuku](access-and-shizuku.md).
- **Apply a bundle.** The bundles, with how many controls each holds.
- **Categories.** For example Lock screen, App permissions, Debloat, Radios and Wi-Fi, Samsung protections. Tap one to see its checks, with the ones that need attention first.

The app checks again each time you return to it, so a change you made in Android's Settings shows up straight away.

## What the status labels mean

| Label | Meaning |
|---|---|
| Hardened | The setting is already at the secure value. |
| Not hardened | The setting is not at the secure value. |
| Do it yourself | The app can't read or change this one. You change it in Android's Settings. |
| For your information | Shown for information only. It doesn't count towards the score. |
| Unknown | The app couldn't read it, usually because it needs more access (for example "Not checked: Shizuku not running"). |

The catalogue has 180 checks. Only those that apply to your Android version and phone maker are shown. 9 checks are not yet confirmed on real phones. They stay hidden unless you turn on **Show experimental controls** in [Settings](settings.md). 4 preinstalled apps are risky to turn off (features or apps may stop working). They stay hidden unless you turn on **Show advanced controls**, and no bundle includes them.

## A check's page

Tap any check to open it. You see its status, a short summary, and these cards: **Current state** ("On this phone now" and "Recommended for security"), **What it does**, **Advantages** and **Disadvantages**, **Risks** ("Risk of something breaking" and "May break"), and **About this check** ("Who can change it", "How sure we are", "Sources").

What you can do depends on the check:

1. **The app can change it.** A switch shows "Hardened" or "Not hardened". Turn it on to harden the setting. Turn it off to undo the app's change. Some checks also show **Choose a value**; pick one and tap **Set to ...**.
2. **It applies to one app at a time.** Type the app's package name in **App package name**, then tap **Apply hardened value**. **Undo** appears after a change.
3. **Only you can change it.** Tap **Change in Settings**. The app opens the right page in Android's Settings. If that page doesn't exist on your phone, the main Settings page opens instead. When you are done, tap **I've changed it in Settings**. Tap **Not changed after all** to take that back. After an Android update the check asks you to **Confirm again**, because updates can reset settings. Your confirmation does not change the score.
4. **Report only.** The page says "Report only, nothing to change".
5. **A blocklist.** Tap **Open the list** to see the domains, **Share list** to send them to your DNS or firewall app, and **Open network settings** for Private DNS. The app never sets Private DNS for you.

If the switch is greyed out, the line under it says why, for example "Grant secure settings access in Setup first." or "Start Shizuku and allow this app in Setup first."

### What you see after a change

- "Done. It's now ..." The change was read back and is in place.
- "Android itself reset this to ..., so nothing changed." Android refused the value. Try changing it in Settings.
- "Not changed: ..." followed by the reason. The problem is also listed in the App log.

## Bundles

| Bundle | Checks | What it does |
|---|---|---|
| Recommended | 22 | Low-risk changes for most people. |
| Maximum | 56 | Everything in Recommended plus stricter radio, sensor and debloat changes. Some features stop working. |
| Privacy | 17 | Cuts telemetry, diagnostics and screen-content sharing. |
| Debloat (safe) | 21 | Disables telemetry, ad and preinstalled packages rated safe. Each one can be re-enabled. |
| Stop background scanning | 12 | Turns off background Wi-Fi and Bluetooth scanning, auto-connect, NFC, 2G and unused sharing radios. |

### Apply a bundle

1. On Overview, tap a bundle under **Apply a bundle**.
2. Read the preview. It says how many are "to change", "already hardened" and "left for you". The lists are **Will change**, **Left for you** and **Already hardened**. Items that may break something say "May break: ...". Tap any item to open its page.
3. Tap **Apply N changes**. If it says **Nothing to change**, there is nothing the app can do with your current access.
4. Confirm **Apply N changes?**. A restore point is saved first unless you turned that off in Settings. If the app lock is on, you may be asked to confirm it's you.
5. Read the result, for example "14 of 15 applied and verified, 1 rejected by the system, 7 skipped."

Items are left for you with a reason, such as "Needs Shizuku", "Change it in Settings", "Not on this device" or "Applies per app. Choose the app on its page". If a banner says **Set up access** or **Set up Shizuku**, tap it to open Setup and get more of the bundle applied.

To undo, tap **Undo N** on the same bundle page. It undoes only the changes this bundle made. A setting you changed yourself on its own page, or with another bundle, stays as it is; undo it from its page or the Audit log. An imported profile's page shows the value it picked, for example "Set to 30 seconds". See [Audit log and undo](audit-log-and-undo.md) for other ways.

## If something goes wrong

- "Something went wrong" with **Try again**: the app couldn't read your settings. Tap **Try again**.
- A red banner "N problems logged" appears on every page when something failed. Tap **View** to open the App log.
