# Access and Shizuku

The app can check your settings with no special access. To change them, it needs one of two kinds of access. Android doesn't offer these as a normal permission pop-up, so the app walks you through a one-time setup. It opens on first launch, from any **Set up access** button, and from the menu, **Setup**.

The app never asks for root. It never asks for internet, location, contacts, camera or other personal data.

## What each access level unlocks

| Access | How you get it | What the app can do |
|---|---|---|
| Read-only | Nothing to do | Check settings and open the right pages in Android's Settings. |
| Hidden settings | Finish setup with Shizuku, or run one command from a computer, once. | Change system settings and undo them. |
| Shizuku | Install Shizuku, start it, and allow this app | Change app permissions, turn off preinstalled apps, limit background data, and switch the camera and microphone kill switches. It also lets the app read checks that otherwise show as Unknown. |

Some checks can only be changed by you in Android's Settings, whatever access the app has. Their page has a **Change in Settings** button.

Settings changes need hidden settings access even when Shizuku is running. The last setup step uses Shizuku to grant it, so you don't need a computer.

## First launch

The app opens on a Welcome page with two choices:

- **Check my phone**: the app stays read-only. Welcome doesn't open again.
- **I also want to fix settings**: the setup steps below start.

If you leave without choosing, Welcome opens again next time.

## Setting up with Shizuku

Shizuku is a free, open-source app. It lets this app change settings Android keeps hidden, without a computer. The setup shows one step per page, "Step 1 of 4" to "Step 4 of 4". Each page moves on by itself when you come back from Shizuku or Settings. Back leaves setup at any step.

1. **Get Shizuku.** Tap **Get Shizuku**. Google Play opens, or Shizuku's GitHub releases page if Play isn't installed. If your Shizuku is too old, the button says **Update Shizuku**.
2. **Turn on Wireless debugging.** The phone needs to be on Wi-Fi. Tap **Open Settings**. If you don't see Developer options: About phone, Software information, then tap Build number 7 times. Turn on **Wireless debugging** in Developer options. If the app can't tell that it's on, tap **Wireless debugging is on**.
3. **Start Shizuku.** Tap **Open Shizuku**. Under Start via Wireless debugging, tap Pairing and follow its steps (only once), then tap Start and come back.
4. **Allow access.** Shizuku asks whether this app may use it. Choose Allow. If you missed it, tap **Ask again**. Then tap **Finish setup**: Shizuku gives the app hidden settings access, which stays even after a restart.

The last page, **You're set**, shows what you have:

- **Hidden settings**: On, even after a restart.
- **Apps and permissions**: Only while Shizuku is running.

You can now turn Wireless debugging off. Shizuku stops and your changes stay. The app never turns debugging off for you.

## The Setup page

Menu, **Setup** shows your access and one next step:

- **Hidden settings**: On, even after a restart, or Not set up.
- **Apps and permissions (Shizuku)**: Not installed, Installed, not running, Too old, update Shizuku, Running, but this app isn't allowed yet, Running, but this app was denied, or Running.
- The button below depends on that: **Start Shizuku again** (after a restart), **Allow Shizuku access**, **Open Shizuku** (if this app was denied), or **Set up access**.

The page checks again each time you come back to it. In Settings you can also tap **Check again** under Access.

## After a restart

Shizuku stops when the phone restarts or Wireless debugging is turned off. Hidden settings access stays. Overview then shows "Shizuku isn't running…" with a **Start Shizuku** button: open Shizuku, tap Start, and come back. While it is stopped, Shizuku checks show "Not checked: Shizuku not running" and are left out of the score. Overview only shows this once Shizuku is installed.

## Without Shizuku: use a computer

On the first setup page and on the Setup page, tap **No Shizuku? Use a computer instead** for the short version of these steps.

You need a Windows, Mac or Linux computer and a USB cable.

1. **Install adb.** Download Google's "SDK Platform-Tools" for your computer and unzip it. Open a terminal in the unzipped folder. If `adb` is not found, type `./adb` (Mac or Linux) or `.\adb` (Windows) instead.
2. **Turn on Developer options.** On a Samsung phone: Settings, About phone, Software information, then tap Build number 7 times.
3. **Turn on USB debugging** in Settings, Developer options.
4. **Connect the phone.** Accept the USB debugging prompt on the phone. Run `adb devices`. Your phone should show as `device`.
5. **Run the grant command.** Copy it from the Setup page, because it has your app's exact package name. For the standard app it is:

   ```
   adb shell pm grant com.sams.androidsecurity android.permission.WRITE_SECURE_SETTINGS
   ```

6. **Go back to the app.** Setup should now say Hidden settings: On, even after a restart. The access stays until you uninstall the app.
7. **Turn USB debugging off again** when you are done.

## Samsung: Auto Blocker

Auto Blocker can block USB debugging and grey out settings, so Wireless debugging is the reliable way to start Shizuku. You can turn it off in Settings, Security and privacy, Auto Blocker. Auto Blocker also blocks apps from unofficial sources. If a USB command or an install is blocked, turn Auto Blocker off for that step and turn it back on afterwards.

## If something goes wrong

- **"Running, but this app was denied".** Android won't ask again. Open Shizuku, go to Authorized applications and allow this app.
- **"Shizuku couldn't grant access: ..."** The reason follows. Tap **Try again**, or **See app log** for the details. You can still use the computer command.
- **A button doesn't open anything.** The App log says what couldn't be opened, for example "Couldn't open Shizuku".
- **Access didn't change.** Go to Settings and tap **Check again**.
