# Network-level hardening for a non-root Samsung Galaxy S24 FE (telemetry blocking and radio/connectivity controls)

Legend for the "Toggle" column: **SHELL** = can be set over `adb shell` / Shizuku without root (`settings put`, `cmd`, `svc`); **UI** = Settings UI only; **SHELL?** = command known from AOSP/community practice but not verified on One UI in this research; test before scripting.
"Verified" means fetched from the cited source in this session. Items tagged *(unverified, prior knowledge)* need checking before they go in the product.

## Q1. Which telemetry/ads domains should be blocked, what breaks, and how do blocklists and DNS providers apply them?

### Takeaway
Hagezi's **Samsung native tracker list** is the best maintained Samsung-specific source. It holds about 160 domains, among them `dc.dqa.samsung.com`, `*.di.atlas.samsung.com`, `acr0.samsungcloudsolution.com`, `diagmon-*.samsungdm.com` and `smetrics.samsung.com`. It leaves out FOTA/`ospserver.net`, Galaxy Store, GOS and Bixby hosts, which is consistent with its "doesn't break functionality" goal. Recommended stack: Hagezi Pro + TIF + Samsung native, delivered through RethinkDNS (on-device, per-app firewall) or AdGuard DNS/NextDNS as Private DNS. Never block `*.ospserver.net`, `fota-apis.samsungdm.com` or `samsungotn.net`, because OTA updates use them.

### Cited Findings

**Blocklist sources**
- Hagezi tiers: Pro (about 225k entries, "balanced", the author's default recommendation), Pro++ (about 241k, more aggressive, for experienced users), TIF (threat intel: malware, phishing, C2; about 850k full; Medium/Mini variants; "worth running alongside any tier"). Pick exactly one main tier and add TIF. — [hagezi/dns-blocklists](https://github.com/hagezi/dns-blocklists)
- Hagezi native tracker lists exist for Samsung, Apple, Amazon, Huawei, Microsoft/Windows, Xiaomi, OPPO/Realme, Vivo, TikTok, LG, Roku. The standard tiers already contain native trackers at graded strength (Light/Normal = only non-breaking; Pro++ "may restrict some features"; Ultimate blocks all and "can affect Facebook, Windows/Xbox features, and some location-based services"). — [hagezi/dns-blocklists](https://github.com/hagezi/dns-blocklists)
- Provider support per Hagezi README: AdGuard DNS (Normal/Pro/Pro++/Ultimate, TIF, **Samsung native**, Windows/Office native); ControlD (all tiers, TIF); RethinkDNS (all tiers, TIF; updates lists **only weekly**). NextDNS is not mentioned on that page. — [hagezi/dns-blocklists](https://github.com/hagezi/dns-blocklists)
- Perflyst `android-tracking.txt` covers in-app SDK telemetry rather than Samsung OS telemetry: `app-measurement.com`, `e.crashlytics.com`, `reports.crashlytics.com`, `settings.crashlytics.com`, `www.googleadservices.com`, `googleads.g.doubleclick.net`, `securepubads.g.doubleclick.net`, `ad.doubleclick.net`, `ssl.google-analytics.com`, `federatedml-pa.googleapis.com`, `a-graph.facebook.com`, `graph.instagram.com`, `crashlogs.whatsapp.net`, AppsFlyer, Adjust, Branch and others. It deliberately comments out `graph.facebook.com`, `b-graph.facebook.com`, `edge-mqtt.facebook.com` and `clients1.google.com` because they break apps. — [Perflyst android-tracking.txt](https://raw.githubusercontent.com/Perflyst/PiHoleBlocklist/master/android-tracking.txt)
- RethinkDNS public configurator offers grouped categories (Privacy Lite/Aggressive/Extreme, Security Full/Extra, Parental) and a DoH endpoint `https://sky.bravedns.com/`. The page itself does not name Hagezi/OISD/1Hosts (the Hagezi README says RethinkDNS carries them). — [rethinkdns.com/configure](https://www.rethinkdns.com/configure)

**Domain blocklist table** (all "Verified" rows come from [Hagezi native.samsung](https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/native.samsung.txt) or [Perflyst](https://raw.githubusercontent.com/Perflyst/PiHoleBlocklist/master/android-tracking.txt))

| # | Domain | Vendor / purpose | Source | Breakage if blocked |
|---|---|---|---|---|
| 1 | dc.dqa.samsung.com | Samsung device-quality/diagnostic collection | Hagezi Samsung | None reported (in non-breaking list) |
| 2 | dls-ddc.dqa.samsung.com | Samsung DQA log upload | Hagezi Samsung | None reported |
| 3 | dls-udc.dqa.samsung.com | Samsung DQA log upload | Hagezi Samsung | None reported |
| 4 | dc.di.atlas.samsung.com | Samsung data-intelligence collection | Hagezi Samsung | None reported |
| 5 | ddf.di.atlas.samsung.com | " | Hagezi Samsung | None reported |
| 6 | dls.di.atlas.samsung.com | " | Hagezi Samsung | None reported |
| 7 | dls-account.di.atlas.samsung.com | Samsung account analytics | Hagezi Samsung | None reported |
| 8 | dqa-auth.di.atlas.samsung.com | " | Hagezi Samsung | None reported |
| 9 | regi.di.atlas.samsung.com | Device registration for analytics | Hagezi Samsung | None reported |
| 10 | dc.di.runestone.samsung.com | Runestone (Samsung personalization/"Customization Service") | Hagezi Samsung | Personalised suggestions stop |
| 11 | dls.di.runestone.samsung.com | " | Hagezi Samsung | " |
| 12 | orsdls.di.runestone.samsung.com | " | Hagezi Samsung | " |
| 13 | orsfs.di.runestone.samsung.com | " | Hagezi Samsung | " |
| 14 | api.runestone.samsung.com | " | Hagezi Samsung | " |
| 15 | analytics.bigdata.samsung.com | Samsung analytics | Hagezi Samsung | None reported |
| 16 | bigdata.ssp.samsung.com | Samsung analytics | Hagezi Samsung | None reported |
| 17 | sia.internet.apps.samsung.com | Samsung Internet analytics | Hagezi Samsung | None reported |
| 18 | event-tracking.samsung.com | Web/app event tracking | Hagezi Samsung | None |
| 19 | smetrics.samsung.com | Adobe metrics (samsung.com) | Hagezi Samsung | None |
| 20 | nmetrics.samsung.com | " | Hagezi Samsung | None |
| 21 | nmetrics.samsungmobile.com | " | Hagezi Samsung | None |
| 22 | metric.account-samsung.com | Samsung account metrics | Hagezi Samsung | None reported |
| 23 | analytics.mpay.samsung.com | Samsung Pay/Wallet analytics | Hagezi Samsung | None reported (payments use other hosts) |
| 24 | ureca.samsungapps.com | Galaxy Store analytics | Hagezi Samsung | Store itself keeps working per list intent |
| 25 | acr0.samsungcloudsolution.com | ACR (content recognition) | Hagezi Samsung | None on phone |
| 26 | devicelog.samsungcloudsolution.net | Device log upload | Hagezi Samsung | None reported |
| 27 | prderrordumphsm.samsungcloudsolution.com | Error dump upload | Hagezi Samsung | Crash reports to Samsung stop |
| 28 | prderrordumpssm.samsungcloudsolution.net | " | Hagezi Samsung | " |
| 29 | report.gras.samsungdm.com | Device-management reporting | Hagezi Samsung | None reported |
| 30 | us-report.gras.samsungdm.com | " | Hagezi Samsung | None reported |
| 31 | diagmon-policy.samsungdm.com | Diagnostic-monitor policy | Hagezi Samsung | None reported |
| 32 | diagmon-serviceapi.samsungdm.com | Diagnostic-monitor upload | Hagezi Samsung | None reported |
| 33 | stats.samsungpass.com | Samsung Pass stats | Hagezi Samsung | None reported |
| 34 | gld.samsungosp.com | Samsung OSP logging | Hagezi Samsung | None reported |
| 35 | shealth-analytics-api.samsunghealth.com | Samsung Health analytics | Hagezi Samsung | Health sync unaffected (separate hosts) |
| 36 | analytics.samsungknox.com | Knox analytics | Hagezi Samsung | None reported |
| 37 | b2banalytics.samsungknox.com | Knox B2B analytics | Hagezi Samsung | None reported |
| 38 | samsungads.adsmeasurement.com | Samsung Ads measurement | Hagezi Samsung | None |
| 39 | samsung.demdex.net (+ ~30 regional `samsung*.demdex.net`) | Adobe Audience Manager | Hagezi Samsung | None |
| 40 | samsungus.tt.omtrdc.net (+ regional `*.tt.omtrdc.net`) | Adobe Target | Hagezi Samsung | None |
| 41 | samsung.telemetry.eyeo.com | Adblock-Plus-for-Samsung-Internet telemetry | Hagezi Samsung | None |
| 42 | api-samsung.swypeconnect.com | Swype/keyboard telemetry | Hagezi Samsung | None reported |
| 43 | samsung.appnext.com | Preinstall app-recommendation ads | Hagezi Samsung | App suggestions vanish |
| 44 | clientapi-samsung.dtignite.com | Digital Turbine "Ignite" silent-install service | Hagezi Samsung | Carrier/OEM push-installs stop (desired) |
| 45 | download-samsung.dtignite.com | " | Hagezi Samsung | " |
| 46 | app-measurement.com | Google Analytics for Firebase | Perflyst | Analytics only; apps work |
| 47 | e.crashlytics.com | Firebase Crashlytics | Perflyst | Crash reports to app devs stop |
| 48 | reports.crashlytics.com | " | Perflyst | " |
| 49 | settings.crashlytics.com | " | Perflyst | " |
| 50 | www.googleadservices.com | Google Ads conversion | Perflyst | Some ad-click links break |
| 51 | googleads.g.doubleclick.net | Google ads | Perflyst | Rewarded ads in apps fail |
| 52 | securepubads.g.doubleclick.net | Google Ad Manager | Perflyst | " |
| 53 | ad.doubleclick.net | DoubleClick | Perflyst | " |
| 54 | ssl.google-analytics.com | Google Analytics | Perflyst | None |
| 55 | federatedml-pa.googleapis.com | Federated learning upload | Perflyst | None reported |
| 56 | a-graph.facebook.com | Facebook SDK analytics | Perflyst | None (do NOT block `graph.facebook.com`: Perflyst leaves it commented out) |
| 57 | graph.instagram.com | Instagram SDK | Perflyst | May affect Instagram |
| 58 | crashlogs.whatsapp.net | WhatsApp crash logs | Perflyst | None |
| 59 | events.appsflyer.com / t.appsflyer.com / stats.appsflyer.com | Attribution SDK | Perflyst | None |
| 60 | app.adjust.com | Attribution SDK | Perflyst | Some referral links fail |
| 61 | api.branch.io | Deep-link/attribution | Perflyst | **Breaks deep links in many apps** |
| 62 | data.flurry.com | Analytics SDK | Perflyst | None |
| 63 | firebaselogging-pa.googleapis.com | Firebase/Play logging *(unverified, prior knowledge)* | not checked | Unknown; Pro++ territory |
| 64 | samsung-analytics / `*.samsungads.com`, `config.samsungads.com` *(unverified, prior knowledge)* | Samsung Ads SDK | not in fetched Hagezi slice | Check against Hagezi Pro |
| 65 | `*.gos.samsung*` / GOS (Game Optimizing Service) hosts *(unverified)* | Game booster telemetry | not found in any list | Gap |
| 66 | Bixby hosts (e.g. `*.bixby.samsung.com`) *(unverified)* | Voice assistant | not found in Hagezi Samsung | Blocking would break Bixby; disable the app instead |
| 67 | `vortex.data.microsoft.com`, `mobile.events.data.microsoft.com` *(unverified, prior knowledge)* | Microsoft telemetry (Link to Windows, OneDrive, Office preinstalls) | Hagezi has a Windows/Office native list | Covered by Hagezi native.winoffice |

**Allow-list (do NOT block)**
- `*.ospserver.net` (e.g. `fota-cloud-dn.ospserver.net`, `cfota1-3.ospserver.net`, `dms.ospserver.net`) is a Samsung Mobile domain on Akamai, and a Samsung developer forum post reports HTTPS/QUIC traffic to `*.ospserver.net` during updates. — [Netify](https://www.netify.ai/resources/hostnames/cfota1.ospserver.net); [Samsung Dev Forum](https://forum.developer.samsung.com/t/list-of-update-urls-and-protocols/28491)
- `fota-apis.samsungdm.com` is a Samsung FOTA host. Note that other `samsungdm.com` subdomains (diagmon, gras) ARE in the block list, so allow this one by exact name, not by wildcard. — [Netify](https://www.netify.ai/resources/hostnames/fota-apis.samsungdm.com)
- `samsungotn.net` is reported (anecdotally, mostly for TVs) as needed for software updates. — [gist comment](https://gist.github.com/eterps/9ddb13a118a21a7d9c12c6165e0bbff5)
- Practical advice from the same search: watch the resolver log during an update and allow only the specific blocked hostname. — [Samsung Dev Forum](https://forum.developer.samsung.com/t/list-of-update-urls-and-protocols/28491)

**How each tool applies the lists**
- RethinkDNS: a local VPN-mode app, so its per-app firewall plus on-device or DoH blocklists work non-root. It carries Hagezi tiers and TIF with a weekly update. — [hagezi README](https://github.com/hagezi/dns-blocklists); [rethinkdns.com](https://www.rethinkdns.com/configure)
- Private DNS (Settings > Connections > More connection settings > Private DNS, DoT hostname): AdGuard DNS supports Hagezi Pro + TIF + Samsung native. ControlD supports the tiers. NextDNS/Quad9/Mullvad coverage was not verified here. — [hagezi README](https://github.com/hagezi/dns-blocklists)

### Inferences
- Hagezi Samsung native is designed to be non-breaking, so it is a safe default. The breakage risk sits in Pro++/Ultimate and in hand-adding Bixby/Store/FOTA hosts.
- Private DNS and an RethinkDNS VPN cannot run together as the active resolver path. Choose RethinkDNS when per-app firewalling is wanted, and Private DNS when you want no VPN slot used and lower battery cost.
- Private DNS toggle is SHELL: `settings put global private_dns_mode hostname` and `settings put global private_dns_specifier <host>` *(standard AOSP keys, unverified on One UI in this session)*.
- Debloating via `pm disable-user` / `pm uninstall --user 0` (non-root) complements DNS blocking. Debloat guides warn it can break Galaxy Store and cause OneUI crash loops. — [khlam/debloat-samsung-android](https://github.com/khlam/debloat-samsung-android)

### Gaps
- The exact GOS, Bixby and `samsungads` telemetry hostnames were not confirmed in any fetched list.
- No authoritative Samsung list of OTA/Galaxy Store-required domains was found. The developer forum thread was unanswered in the snippet.
- OISD, 1Hosts and GoodbyeAds-Samsung contents were not fetched. NextDNS/Quad9/Mullvad list support was not verified.
- Meta preinstall packages (`com.facebook.appmanager`, `com.facebook.services`, `com.facebook.system`) are better handled by `pm disable-user` than by DNS. Their domains were not separately verified.

## Q2. Which connectivity/radio controls reduce attack surface, and which can be scripted without root?

### Takeaway
The strongest controls are **2G off** and **Mobile network security notifications** (Android 16 Safety Center), Samsung **Auto Blocker** (USB commands blocked), **non-persistent MAC randomization**, and turning off Nearby/Quick Share/NFC/UWB/BT discoverability when not in use. On Samsung the 2G toggle depends on carrier and One UI version. The null-cipher toggle and Android 16 notifications need specific modem HAL support, which the S24 FE (Exynos 2400e) was not confirmed to have.

### Cited Findings
- **2G toggle:** Android 12 added a modem-level "Allow 2G" disable (Radio HAL 1.6+). Android 14 added a modem-level **null-cipher disable** and let enterprise admins restrict 2G. Emergency calls still work over unciphered links. — [Google Security Blog, Aug 2023](https://security.googleblog.com/2023/08/android-14-introduces-first-of-its-kind.html)
- In 2024 the EFF reported that Samsung had not shipped the AOSP 2G toggle (it may have changed since). — [EFF](https://www.eff.org/node/108838)
- On One UI 7 Samsung community users report the 2G option appearing for some carriers and SIMs and missing for others, so it is carrier-controlled. — [Samsung Community EU](https://eu.community.samsung.com/t5/galaxy-s24-series/one-ui-7-network-connections/td-p/11403008); [Samsung Community r2](https://r2.community.samsung.com/t5/Galaxy-S/One-ui-7-2G-connectivity/m-p/19650605/highlight/true)
- **Android 16 Mobile network security** (Settings > Safety Center > Mobile network security) has a notification toggle (**off by default**) that alerts on unencrypted connections and on IMSI/IMEI disclosures, plus per-SIM 2G toggles that mirror SIM settings. It requires IRadio 3.0 with `setSecurityAlgorithmsUpdatedEnabled` / `cellularIdentifierDisclosed`, and the section only appears if both features are supported. — [AOSP mobile network security](https://source.android.com/docs/security/features/cellular-security/mobile-network-security)
- **MAC randomization:** Persistent per-network randomization is the default from Android 10 and survives forget/re-add until factory reset. Non-persistent randomization re-randomizes after 24 h, or after >4 h disconnect with an expired lease. It is enabled for all networks via **Developer options > Wi-Fi non-persistent MAC randomization** (Android 11+). The per-network UI only toggles on/off. — [AOSP MAC randomization](https://source.android.com/docs/core/connect/wifi-mac-randomization-behavior)
- **Captive portal / connectivity check:** `settings put global captive_portal_mode 0` disables detection (1 = default prompt, 2 = avoid). `captive_portal_http_url` / `captive_portal_https_url` / `captive_portal_fallback_url` / `captive_portal_other_fallback_urls` redirect checks away from Google. Only the http/https URLs reliably matter. — [Mullvad help](https://mullvad.net/en/help/configure-connectivity-checks-on-android); [gist](https://gist.github.com/tonyseek/bc5b72197ddb15418c61406061720186)
- **NTP:** `settings put global ntp_server <host>` sets the default NTP server. — [gist](https://gist.github.com/tonyseek/bc5b72197ddb15418c61406061720186)
- **USB:** Samsung **Auto Blocker** (One UI 6.0+) blocks commands from chargers/computers over USB, blocks USB software updates, and blocks sideloads. "Maximum restrictions" arrived in One UI 6.1.1. Samsung's sources disagree on whether it is on by default. — [Samsung US](https://www.samsung.com/us/support/answer/ANS10003636); [Knox docs](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/); [Samsung UK](https://www.samsung.com/uk/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/)

**Control catalogue**

| Control | Recommended | Path (One UI) | Toggle | Basis |
|---|---|---|---|---|
| Captive-portal ping to Google | Point at a self-hosted or privacy endpoint, or mode 0 (mode 0 loses hotel/airport login detection) | n/a | **SHELL** `settings put global captive_portal_mode 0` / `captive_portal_https_url ...` | Mullvad (verified) |
| NTP server | `time.cloudflare.com` or a pool you trust | n/a | **SHELL** `settings put global ntp_server <host>` | gist (verified key) |
| Private DNS | DoT to AdGuard/NextDNS/Quad9/Mullvad | Connections > More connection settings > Private DNS | **SHELL?** `private_dns_mode`, `private_dns_specifier` | AOSP keys (unverified here) |
| A-GPS/SUPL (`supl.google.com`) | Leave enabled (blocking slows the GPS fix) or accept slower fixes | none in UI | **None non-root** (gps.conf is in /vendor) | prior knowledge, unverified |
| 2G | Off | Connections > Mobile networks > (Allow 2G) — carrier-dependent | **UI** (Android 16: also Safety Center) | Google blog, AOSP, community |
| Null-cipher / "require encryption" | On if present | AOSP: Mobile network > Require encryption; likely absent on Samsung | **UI**, if exposed | Google blog; Samsung exposure not confirmed |
| Cellular security notifications (A16) | On | Settings > Safety Center > Mobile network security (One UI 8 if supported) | **UI** | AOSP (verified); S24 FE support unknown |
| Wi-Fi calling | Off unless needed (IMS over untrusted Wi-Fi) | Phone app > Settings > Wi-Fi calling | **UI** (carrier-provisioned) | prior knowledge |
| RCS chat | Off if unused | Messages > Settings > Chat settings | **UI** | prior knowledge |
| Carrier provisioning / OMA-DM | Cannot be disabled non-root safely | — | none | prior knowledge |
| Hotspot 2.0 / Passpoint | Off | Wi-Fi > ⋮ > Intelligent Wi-Fi > Hotspot 2.0 | **UI** | prior knowledge (path unverified) |
| Wi-Fi auto-connect to open/"Samsung"/carrier networks | Off | Wi-Fi > Intelligent Wi-Fi | **UI** | prior knowledge |
| Wi-Fi scanning (location) | Off | Location > Location services > Wi-Fi scanning | **SHELL?** `settings put global wifi_scan_always_enabled 0` | AOSP key, unverified |
| BT scanning (location) | Off | same | **SHELL?** `settings put global ble_scan_always_enabled 0` | AOSP key, unverified |
| MAC randomization per network | "Randomized MAC" (default) | Wi-Fi > network > View more > MAC address type | **UI** | AOSP (verified) |
| Non-persistent MAC | On | Developer options > Wi-Fi non-persistent MAC randomization | **UI** (dev opt); **SHELL?** `settings put global wifi_connected_mac_randomization_enabled`-style key not verified | AOSP (verified UI) |
| Bluetooth | Off when unused; discoverability is only on while the BT settings page is open | Quick panel | **SHELL?** `svc bluetooth disable` / `cmd bluetooth_manager disable` | unverified on One UI |
| NFC | Off when not paying | Connections > NFC and contactless payments | **SHELL?** `svc nfc disable` | unverified on One UI |
| UWB | Off | Connections > Ultra-Wideband | **UI** | prior knowledge (S24 FE UWB support unverified) |
| Quick Share visibility | "Contacts only" or "No one" | Quick panel > Quick Share | **UI** | prior knowledge |
| Google Nearby / Nearby device scanning | Off | Connections > More connection settings > Nearby device scanning | **UI** | prior knowledge |
| Link to Windows | Off / uninstall if unused (Microsoft telemetry) | Connected devices > Link to Windows | **SHELL** `pm disable-user --user 0 com.microsoft.appmanager` | package name: prior knowledge |
| Samsung Flow / Continuity ("Continue apps on other devices", Call & text on other devices) | Off | Connected devices | **UI** | prior knowledge |
| Auto Blocker (USB command block) | On; consider Maximum restrictions | Security and privacy > Auto Blocker | **UI** | Samsung (verified) |
| USB default / data when locked | "No data transfer" default; Android 16 adds "USB data off when locked"-style protection via Advanced Protection | Developer options > Default USB configuration | **UI** (Android 16 Advanced Protection on One UI 8 unverified) | partly prior knowledge |
| Mobile hotspot | Off; WPA3 if used | Connections > Mobile hotspot | **SHELL?** `cmd wifi stop-softap` | unverified |
| Wi-Fi off when idle | Optional | — | **SHELL** `svc wifi disable` / `cmd wifi set-wifi-enabled disabled` | AOSP commands; unverified on One UI |

### Inferences
- For a non-root management tool, the scriptable set is: captive portal, NTP, Private DNS, scanning toggles, radio on/off (`svc`/`cmd`), and `pm disable-user` for Meta/Microsoft/Samsung telemetry packages. The cellular-security features (2G, null cipher, A16 notifications), Auto Blocker and Quick Share visibility are UI-only, so the tool should guide the user to them rather than set them.
- Disabling the captive portal check entirely can stop the phone from noticing "no internet" Wi-Fi and from showing login pages. Redirecting the URL is the safer option.
- Exynos-based S24 FE support for IRadio 3.0 identifier-disclosure APIs is unknown. Check on One UI 8 by looking for the Safety Center section.

### Gaps
- No primary Samsung documentation confirms the S24 FE has the 2G or null-cipher toggle, or the Android 16 Mobile network security section, on One UI 7/8.
- None of these `settings`/`svc`/`cmd` commands were tested on a One UI device. Samsung may override some keys, for example its own MAC setting.
- No official source was found for SUPL/A-GPS server configuration without root.
- The exact UI paths for Hotspot 2.0, UWB, Samsung Flow and Continuity were not verified against One UI 7/8 documentation.
