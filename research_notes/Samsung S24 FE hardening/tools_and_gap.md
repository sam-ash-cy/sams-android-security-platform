# Third-party Android hardening/audit tools and the Samsung-focused gap (as of Dec 2026)

Note: research budget was limited (6 searches, no page fetches). Claims marked "background knowledge" in Inferences are from the researcher's training data (cutoff mid-2026), not verified this session.

## What existing tools do, and their limits on non-rooted Samsung

### Takeaway
The tools split into network filtering (RethinkDNS, NetGuard, TrackerControl: all need the single VPN slot), on-device scanning (Hypatia: signature-based, ClamAV-style), forensic/telemetry checks (iVerify, MVT), and Shizuku/ADB app management (App Manager, Canta, Hail, UAD-NG). None audits Samsung-specific security settings.

### Cited Findings
- Hypatia is a FOSS real-time malware scanner using ClamAV-style signature databases, by Divested Computing Group, AGPL-3.0 — [Codeberg](https://codeberg.org/divested-mobile/hypatia); [IzzyOnDroid](https://apt.izzysoft.de/fdroid/index/apk/us.spotco.malwarescanner?repo=main)
- Latest Hypatia on F-Droid seen: v3.14, added 9 Dec 2024. No newer release found, which suggests slow or stalled development — [F-Droid](https://f-droid.org/en/packages/us.spotco.malwarescanner/)
- Hypatia connects to Divested's signature server for database updates — [GitHub](https://github.com/Divested-Mobile/Hypatia)
- iVerify Basic launched on Android in May 2024. iVerify says it sees "nearly 100x more security issues" on Android — [iVerify](https://iverify.io/post/iverify-basic-is-now-on-android)
- 2024 user criticism: iVerify Android shows little about what it detected unless you upload logs — [Privacy Guides forum](https://discuss.privacyguides.net/t/iverify-basic-is-now-available-on-android/18458) (user opinion, may be outdated)
- iVerify's 2026 focus is enterprise mobile EDR and Android vulnerability research — [iVerify blog](https://iverify.io/blog/iverify-openai-trusted-access-cyber-mobile-edr)
- MVT (Amnesty) collects forensic traces from Android/iOS to identify compromise. Latest PyPI release is 2026.11.2 (actively maintained) — [PyPI](https://pypi.org/project/mvt)
- UAD-NG marks packages that could cause instability as "Unsafe" in a separate category — [UAD-NG FAQ](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)

### Inferences
- (Background knowledge) NetGuard is a no-root firewall using the VPN slot. TrackerControl builds on NetGuard to block trackers per app. RethinkDNS combines a firewall, DNS (DoH/DoT/ODoH/DNSCrypt) and WireGuard. All three are mutually exclusive in one profile.
- (Background knowledge) MVT is run from a PC over ADB. It checks against public IOCs (Pegasus, Predator and similar), so it is a periodic check, not continuous protection.
- (Background knowledge) App Manager, Canta, Hail and UAD-NG disable or uninstall packages for user 0 via Shizuku/ADB without root. Hail freezes apps on demand. Changes can be reverted (`pm install-existing`) and a factory reset restores everything.
- (Background knowledge) Insular/Shelter isolate apps in a work profile. On Samsung, Secure Folder is the native equivalent.
- (Background knowledge) Good Lock is customisation (UI modules), not a security tool. Obtainium and F-Droid are update and supply-chain sources: Obtainium pulls from upstream GitHub releases, F-Droid builds from source.
- (Background knowledge) "Private Compute Services" is a Google sandboxed system component, not a user tool. It belongs in the debloat "keep" list, not the evaluation list.
- (Background knowledge) Malwarebytes and Bitdefender do signature/reputation scanning plus web protection. Their value overlaps heavily with Play Protect and Samsung's Auto Blocker app scanning.

### Gaps
- No primary source this session on Canta, Hail, App Manager or Obtainium's current status. Their features are from background knowledge.
- No independent 2025–26 detection-rate tests found for Hypatia, Malwarebytes or Bitdefender on Android.

## Is Auto Blocker (max) + RethinkDNS + Hypatia sensible? Overlaps and conflicts

### Takeaway
Broadly sensible and mostly complementary: Auto Blocker hardens the OS, RethinkDNS filters network traffic, and Hypatia adds a second-opinion scan. The main friction points are RethinkDNS taking the only VPN slot and Private DNS overriding it. Hypatia adds the least value of the three.

### Cited Findings
- Auto Blocker's Maximum restrictions is off by default and may affect app usability — [Samsung Knox docs](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)
- Maximum restrictions blocks:
  - device-admin apps and work profiles
  - automatic attachment downloads
  - 2G networks
  - automatic reconnection to non-secure Wi-Fi
  - shared albums
  - location data in shared photos (removed automatically)

  Sources: [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/); [Samsung US](https://www.samsung.com/us/support/answer/ANS10003636). Samsung's pages list slightly different items.
- RethinkDNS takes the VPN slot by running a local VPN. It can forward traffic over WireGuard to a VPN server — [Privacy Guides forum](https://discuss.privacyguides.net/t/rethinkdns-use-both-dns-and-vpn-a-bad-idea/14301.md)
- Android Private DNS overrides a VPN's DNS settings, so it would bypass RethinkDNS's DNS — [Privacy Guides forum](https://discuss.privacyguides.net/t/using-vpn-dns-on-android/32047); [PIA blog](https://www.privateinternetaccess.com/blog/private-dns-server-cannot-be-accessed/)
- RethinkDNS is reported broken on secondary profiles since Android 13 (GrapheneOS user report) — [GrapheneOS forum](https://discuss.grapheneos.org/d/27763-rethinkdns-not-working-on-secondary-profile)

### Inferences
- **Important conflict:** Maximum restrictions blocks work profiles. That rules out Shelter/Insular, and possibly the separate per-profile VPN slot workaround. Secure Folder (Knox) is the remaining isolation option and should be checked on the device.
- **Recommendation:** set Private DNS to Off/Automatic while RethinkDNS is active. Enable "Always-on VPN" plus "Block connections without VPN" for RethinkDNS so it cannot leak.
- Hypatia's signature scanning overlaps with Auto Blocker's app scanning and Play Protect. Its database also appears not to have changed since late 2024. It is low-risk to keep, but its marginal value is small. Instead, an occasional MVT check from a PC adds a different kind of coverage (IOC/forensic).

### Gaps
- Not confirmed whether RethinkDNS works on Samsung Secure Folder, or how it interacts with Maximum restrictions.

## Does any tool audit Samsung-specific settings and score posture? Feasibility of building one

### Takeaway
No consumer tool found that audits Auto Blocker, Knox features or Theft Protection and gives a posture score. iVerify and the AV apps score generic Android signals. This is a real but niche gap. A no-root auditor is feasible for public Android settings and partly feasible for Samsung ones via Shizuku/ADB reads. Using the Knox SDK as an individual is effectively out of reach.

### Cited Findings
- Knox SDK access requires the Knox Partner Program. Sign-up asks for a corporate email and a D-U-N-S number. Samsung restricts "more powerful APIs" to vetted enterprises, and restricted methods need a business case — [Knox Partner FAQ](https://docs.samsungknox.com/partner/knox-partner-program/faq/); [Knox SDK API restrictions FAQ](https://docs.samsungknox.com/dev/knox-sdk/faq/api-restrictions/); [About licenses](https://docs.samsungknox.com/dev/knox-sdk/introduction/about-licenses/)
- Standard and Premium KPE keys are free. Commercial licenses last two years — [Licensing FAQ](https://docs.samsungknox.com/dev/knox-sdk/faq/licensing/)

### Inferences (technical feasibility; background knowledge, needs verification on device)
- **Normal app, no special permissions** can read:
  - `Settings.Global`: `adb_enabled`, `development_settings_enabled`, `install_non_market_apps` (legacy)
  - `KeyguardManager.isDeviceSecure`
  - `DevicePolicyManager.getStorageEncryptionStatus` and the list of active admins
  - the security patch level (`Build.VERSION.SECURITY_PATCH`)
  - the "install unknown apps" permission per app (`canRequestPackageInstalls` only applies to the app itself; listing other apps needs `QUERY_ALL_PACKAGES`)
  - the enabled accessibility services and notification listeners (`Settings.Secure` `enabled_accessibility_services`, readable)
  - whether a VPN is active (`ConnectivityManager`)
  - Private DNS mode (`Settings.Global private_dns_mode`)
- **Since Android 12**, many `Settings.Secure` keys not marked readable are blocked for third-party apps. Samsung keys (for example Auto Blocker state, possibly a key like `auto_blocker`/`maximum_restrictions`) are undocumented. A Shizuku/ADB shell (`settings get`, `dumpsys`) can read most of them. The key names must be found by diffing `settings list secure/global/system` before and after toggling each feature.
- **Theft Protection** (Identity Check, Theft Detection Lock): the state is probably only readable via shell. This is unverified.
- **Play Store policy:**
  - `QUERY_ALL_PACKAGES` needs a declared core use. Security/antivirus apps are an accepted category.
  - Accessibility API use for non-accessibility purposes is restricted.
  - A Shizuku-dependent app is allowed, but is usually distributed via GitHub, F-Droid or IzzyOnDroid.
  - Any write actions should be limited to deep-linking the user into Settings pages, not changing them.
- **Product shape that fills the gap:** a read-only "Samsung posture score". It would check:
  - Auto Blocker, Maximum restrictions, Theft Protection, Secure Folder, Find My Mobile/SmartThings Find
  - the patch age compared with Samsung's monthly bulletin, and the bootloader/OEM-unlock state
  - USB debugging, unknown-sources apps, accessibility and device-admin holders
  - Private DNS/VPN consistency
  - risky permission holders, such as SMS, notification listeners and overlay

  For each failing check it would deep-link to the fix screen, optionally use Shizuku for the Samsung-only keys, and track drift over time.

### Gaps
- Samsung's actual `Settings` key names for Auto Blocker and Theft Protection on One UI 7/8 were not verified.
- Not verified whether Samsung exposes Auto Blocker state through any public intent or API.
- No market-size or demand data found (for example Reddit threads asking for such a tool).

## Debloating Samsung safely

### Takeaway
Disable (pm disable-user / uninstall --user 0) via Canta or UAD-NG, sticking to the "Recommended" list. Avoid "Unsafe" entries and anything Knox-, camera-, launcher-, setup- or security-related.

### Cited Findings
- Disabling `com.samsung.android.provider.filterprovider` or `com.samsung.android.app.smartcapture` crashes the stock camera — [khlam/debloat-samsung-android](https://github.com/khlam/debloat-samsung-android)
- The main risk is removing a package needed at boot, which causes a bootloop — [UAD fork README](https://github.com/cornelpv/universal-android-debloater)
- UAD-NG has an "Unsafe" category — [UAD-NG FAQ](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)

### Inferences
- (Background knowledge) Packages to keep:
  - anything `com.samsung.android.knox.*`, `com.sec.android.app.launcher` (unless replaced) and Samsung Setup Wizard
  - `com.samsung.android.kgclient` (Knox Guard): it can soft-brick financed or carrier devices
  - `com.samsung.android.fmm` (Find My Mobile): needed for theft recovery
  - Device Care / `com.samsung.android.lool`: hosts Auto Blocker and security scanning
  - Google Play Services / Play Store, Private Compute Services, `com.android.providers.*`, `com.android.systemui`, `com.android.phone`
- (Background knowledge) Usually safe to disable: Bixby components, Samsung Free/Global Goals, AR Zone, Facebook stubs (`com.facebook.appmanager`/`services`/`system`), Microsoft OneDrive stubs, Game Launcher/Optimizing Service (may affect games).

### Gaps
- No authoritative per-package list for One UI 7/8 on the S24 FE was found.

## GrapheneOS comparison (context)

### Takeaway
GrapheneOS only supports Pixels, so it is not an option on Samsung.

### Inferences
- (Background knowledge, not verified this session) GrapheneOS features:
  - network and sensors permission toggles per app
  - sandboxed Google Play
  - hardened memory allocator
  - auto-reboot
  - USB-C port control
  - duress PIN

  Samsung's partial equivalents are Auto Blocker (USB blocking, 2G block), Knox Vault, Secure Folder and Theft Protection. There is no per-app network permission toggle, which is the gap RethinkDNS or NetGuard fill.

### Gaps
- No primary GrapheneOS source fetched this session.
