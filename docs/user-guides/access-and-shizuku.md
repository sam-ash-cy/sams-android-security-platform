# Access and Shizuku

The app can check your settings with no special access. To change them, it needs one of two kinds of access. Android doesn't offer these as a normal permission pop-up, so you set them up once on the **Setup** page (menu, **Setup**).

The app never asks for root. It never asks for internet, location, contacts, camera or other personal data.

## What each access level unlocks

| Access | How you get it | What the app can do |
|---|---|---|
| Read-only | Nothing to do | Check settings and open the right pages in Android's Settings. |
| Secure settings | Run one command from a computer, once. Or use a button in Setup while Shizuku is running. | Change system settings and undo them. |
| Shizuku | Install Shizuku, start it, and allow this app | Change app permissions, turn off preinstalled apps, limit background data, and switch the camera and microphone kill switches. It also lets the app read checks that otherwise show as Unknown. |

Some checks can only be changed by you in Android's Settings, whatever access the app has. Their page has a **Change in Settings** button.

Settings changes need secure settings access even when Shizuku is running. With Shizuku, the app can grant that access to itself (see below), so you don't need a computer.

## The Setup page

- **Current access**: Read-only, Secure settings, Shizuku, or Shizuku and secure settings.
- **Secure settings access**: the steps and the command to run, with a **Copy** button.
- **Shizuku status**: Not installed, Installed, not running, Too old, update Shizuku, Running, but this app isn't allowed yet, Running, but this app was denied, or Ready.
- **Check my phone only**: shown on first launch. It keeps the app read-only and stops Setup opening by itself. Until you make a choice on this page, Setup opens each time the app starts.

The page checks again each time you come back to it. In Settings you can also tap **Check again** under Access.

## Secure settings access from a computer

You need a Windows, Mac or Linux computer and a USB cable.

1. **Install adb.** Download Google's "SDK Platform-Tools" for your computer and unzip it. Open a terminal in the unzipped folder. If `adb` is not found, type `./adb` (Mac or Linux) or `.\adb` (Windows) instead.
2. **Turn on Developer options.** On a Samsung phone: Settings, About phone, Software information, then tap Build number 7 times.
3. **Turn on USB debugging** in Settings, Developer options.
4. **Connect the phone.** Accept the USB debugging prompt on the phone. Run `adb devices`. Your phone should show as `device`.
5. **Run the grant command.** Copy it from the Setup page, because it has your app's exact package name. For the standard app it is:

   ```
   adb shell pm grant org.hardening.app android.permission.WRITE_SECURE_SETTINGS
   ```

6. **Go back to the app.** Current access should now say Secure settings. The access stays until you uninstall the app.
7. **Turn USB debugging off again** when you are done.

## Shizuku

Shizuku is a separate free app. It runs with the same rights as a computer connected over adb.

1. Install Shizuku from Google Play or its GitHub releases.
2. In Developer options, turn on **Wireless debugging**.
3. Open Shizuku and choose **Start via Wireless debugging**. Pair it with the code Android shows.
4. Come back to Setup. Shizuku asks whether to allow this app. If you missed it, tap **Allow Shizuku access**.
5. Optional: tap **Grant secure settings access with Shizuku**. The app then has both kinds of access without a computer.
6. Turn Wireless debugging off when you are done. Shizuku stops and your changes stay. The app never turns debugging off for you.

Shizuku stops when you turn off Wireless debugging or restart the phone. Start it again in Shizuku the same way when you need it. While it is stopped, Shizuku checks show "Not checked: Shizuku not running" and are left out of the score.

## Samsung: Auto Blocker

Auto Blocker can block USB debugging, so Wireless debugging is the reliable way to start Shizuku. Auto Blocker also blocks apps from unofficial sources. If a USB command or an install is blocked, turn Auto Blocker off for that step and turn it back on afterwards.

## If something goes wrong

- **"Running, but this app was denied".** Android won't ask again. Open Shizuku, go to Authorized applications and allow this app.
- **"Shizuku couldn't grant secure settings access: ..."** The reason follows. The App log has the details. You can still use the computer command.
- **Current access didn't change.** Go to Settings and tap **Check again**.
