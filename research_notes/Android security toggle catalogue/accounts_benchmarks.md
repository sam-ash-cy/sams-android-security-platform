# Account-level controls (Google / Samsung) and Android hardening benchmarks — Samsung Galaxy S24 FE

Research date: 2026-12-01. 17 lookups (searches plus fetches). URLs marked **[unverified URL]** are well-known Google or Samsung endpoints that I did not open in this session. Confirm them before publishing.

## Q1. Google Account security and privacy controls (with links)

### Takeaway
Most Google account privacy controls live under myaccount.google.com. Gemini history has its own My Activity page. Advanced Protection now has two layers: an account-level program and, since Android 16, a device switch that bundles about 20 hardening settings. Find Hub (formerly Find My Device) offers three network participation levels, and Google can auto-enroll a device into the default level.

### Cited Findings
- **Advanced Protection for Android (device mode, Android 16+)**: the path is Settings > Security and privacy > Other settings > Advanced Protection, and a screen lock is required first — [Google Help](https://support.google.com/android/answer/16339980?hl=en). Turning it on enables:
  - Play Protect always on
  - Unknown-source installs blocked, including updates to apps installed that way
  - Memory Tagging Extension (MTE) in supported apps
  - Accessibility services limited to verified tools
  - Theft Detection Lock, Offline Device Lock, and Inactivity Reboot after 72 hours locked
  - USB Protection: USB blocked while locked
  - Failed Authentication Lock
  - Watch Unlock restricted
  - Google Messages scam and spam protection, plus warnings on links from unknown senders
  - 2G blocked on supported devices
  - Phone by Google caller ID, spam ID, and automatic Call Screen
  - Chrome: Safe Browsing, HTTPS enforcement, JavaScript optimizer off, WebGPU off
  - Optional "expert" features: Wi-Fi auto-connect off for open, WEP and OWE networks; Intrusion Logging (encrypted logs stored in the cloud); account protection, which enrolls the Google Account in the Advanced Protection Program
  - Individual settings cannot be changed while the mode is on

  Source for all of the above: [Google Help](https://support.google.com/android/answer/16339980?hl=en). The page does not mention Samsung or One UI support.
- Advanced Protection is reported as available on Android 16 devices — [Android Authority](https://www.androidauthority.com/android-16-advanced-protection-mode-security-features-apk-teardown-3545203/), [EFF](https://www.eff.org/deeplinks/2025/06/googles-advanced-protection-arrives-android-should-you-use-it).
- **Find Hub network** has three options:
  - "Without network": the device does not participate, but you can still locate offline devices from encrypted recent locations stored while they were online.
  - "With network in high-traffic areas only": the default, renamed in 2025 to "Findable in busy places only".
  - "With network in all areas": renamed "Findable everywhere".

  Google can auto-enroll a device into the high-traffic default after a roughly 2-day window — [Google Help: How Find Hub protects your data](https://support.google.com/android/answer/14796936), [Android Authority](https://www.androidauthority.com/google-find-hub-setup-screen-3570944/), [Android Authority (auto-enroll)](https://www.androidauthority.com/google-find-hub-automatic-enrollment-opt-out-apk-teardown-3587297/).
- Setup guide for finding a lost device — [Google Help](https://support.google.com/accounts/answer/3265955).
- **Gemini Apps Activity**:
  - Managed at [myactivity.google.com/product/gemini](https://myactivity.google.com/product/gemini).
  - On by default for users aged 18 and over, with auto-delete at 18 months by default (the period is adjustable).
  - Even with the setting off, conversations are kept up to 72 hours.
  - It is independent of Web & App Activity and Timeline.

  Source: [Gemini Help](https://support.google.com/gemini/answer/13278892?hl=en), [Gemini privacy hub](https://support.google.com/gemini/answer/13594961).
- What My Activity is — [Google Help](https://support.google.com/accounts/answer/7028918).

### Link catalogue (Google) — [unverified URL] unless cited above
| Control | URL / deep link | Recommended hardening value |
|---|---|---|
| Security Checkup | https://myaccount.google.com/security-checkup | Run and clear all issues |
| 2-Step Verification | https://myaccount.google.com/signinoptions/two-step-verification | On; prefer passkey or security key; remove SMS |
| Passkeys | https://myaccount.google.com/signinoptions/passkeys | Add passkey(s); enable "skip password when possible" |
| Advanced Protection Program (account) | https://landing.google.com/advancedprotection/ | Enroll (high-risk users); this is the "Account protection" option in the device mode |
| Activity controls hub | https://myaccount.google.com/activitycontrols | — |
| Web & App Activity | https://myactivity.google.com/activitycontrols/webandapp | Off, or auto-delete at 3 months |
| Timeline / Location History | https://myaccount.google.com/activitycontrols/location | Off. Timeline is now stored on the device; manage it in Maps |
| YouTube History | https://myactivity.google.com/activitycontrols/youtube | Off, or auto-delete |
| Gemini Apps Activity | https://myactivity.google.com/product/gemini (cited) | Off; auto-delete at 3 months |
| My Ad Center / personalised ads | https://myadcenter.google.com/ (legacy https://adssettings.google.com) | Personalised ads off |
| Third-party apps and connections | https://myaccount.google.com/connections (legacy /permissions) | Revoke unused apps |
| Your devices | https://myaccount.google.com/device-activity | Sign out unknown devices |
| Find Hub (web) | https://www.google.com/android/find | Network setting on the device: Settings > Google > All services > Find Hub > Find your offline devices |
| Google One / device backup | https://one.google.com/backup ; on the device: Settings > Google > Backup | Backups are E2E-encrypted with the screen lock (see Gaps) |
| Inactive Account Manager | https://myaccount.google.com/inactive | Configure |
| Recovery phone and email | https://myaccount.google.com/security | Verify |
| Delete data / account | https://myaccount.google.com/delete-services-or-account ; Takeout https://takeout.google.com | — |

### Inferences
- On an S24 FE running One UI 8 (Android 16), the Advanced Protection device switch should be present, because it is an AOSP/Play Services feature. Samsung's own Auto Blocker overlaps with it (sideload blocking, USB blocking). Verify on the device.
- For the toggle catalogue, "Without network" in Find Hub is the privacy-maximal choice. "Findable everywhere" is the anti-theft-maximal choice.

### Gaps
- I did not fetch Google's help page on the backup E2E claim (screen-lock-encrypted backups) this session.
- I did not verify the current myaccount deep-link paths. Google sometimes renames them (for example, /permissions became /connections).

## Q2. Samsung Account controls (with links)

### Takeaway
Samsung exposes 2-step verification, Customization Service, marketing and ad opt-outs, Enhanced Data Protection for Samsung Cloud (end-to-end encryption), and offline finding. They are controlled from Settings > Samsung account on the phone and from account.samsung.com.

### Cited Findings
- **Enhanced Data Protection (EDP)**:
  - Adds end-to-end encryption to Samsung Cloud backup and sync. Samsung says it cannot access the data.
  - Generates a 28-character recovery code.
  - Backups made before EDP was turned on can't be restored.
  - Turning it off deletes the E2E-encrypted backups.
  - Requires One UI 5.1.1 or later, and some carriers and regions are excluded.
  - Large items such as message attachments may not be covered.

  Sources: [Samsung US](https://www.samsung.com/us/support/answer/ANS10003637), [Samsung UAE](https://www.samsung.com/ae/support/mobile-devices/what-is-the-enhanced-data-protection-function-and-when-can-i-use-it/).
- **Customization Service**:
  - You can delete specific data categories through the account's Privacy Settings without deleting the account.
  - Deleting the account deletes the Customization Service data.
  - The ads opt-out is "Advertisement Using Customization Service", under My profile > Manage Samsung Account Settings.
  - The device toggle is at Settings > Privacy > (More privacy settings) > Customization Service.

  Sources: [Samsung US Customization Service](https://www.samsung.com/us/account/customization-service), [Privacy notice](https://terms.account.samsung.com/contents/legal/us/en/customizedservicecontent.html), [ctrl.blog (community)](https://www.ctrl.blog/entry/samsung-oneui-customization-service/).
- **Delete the Samsung account**: sign in, then Profile > Manage Samsung account > Delete account. This removes data from all linked services — [Samsung support](https://www.samsung.com/latin_en/support/apps-services/how-can-i-delete-my-samsung-account/).
- **Offline finding**:
  - Path: Settings > Samsung account > Lost device protection (Find My Mobile) > Offline finding.
  - It requires "Allow this phone to be found" to be on.
  - The setting also applies to paired Galaxy Watch and Buds.
  - The device can't be found if it is powered off or has no Bluetooth signal.
  - An option exists to encrypt the offline location.

  Sources: [Samsung Find (MY)](https://www.samsung.com/my/apps/samsung-find/), [Samsung US SmartThings Find](https://www.samsung.com/us/support/answer/ANS10004549/).
- **Privacy portal for CCPA requests** — [privacypost.sea.samsung.com](https://privacypost.sea.samsung.com/).

### Link catalogue (Samsung) — [unverified URL] unless cited
| Control | Location | Hardening value |
|---|---|---|
| Account security / 2-step verification | https://account.samsung.com → Security ; on the device: Settings > Samsung account > Security and privacy > Two-step verification | On, using an authenticator app or passkey rather than SMS |
| Passkey sign-in | Same Security page | Enable |
| Privacy settings / Customization Service | https://account.samsung.com → Privacy ; https://www.samsung.com/us/account/customization-service (cited) | Off; delete collected data |
| Marketing opt-out | account.samsung.com → Profile/Privacy → Marketing information ; on the device: Settings > Samsung account > Privacy | Off |
| Enhanced Data Protection | Settings > Samsung account > Samsung Cloud > Settings > Enhanced data protection (cited support page) | On; store the recovery code offline |
| Samsung Find / offline finding | Settings > Samsung account > Lost device protection (cited) | Allow this phone to be found: on. Offline finding: on, with location encryption on |
| Remote unlock | Same screen | Off (reduces the attack surface if the account is compromised) |
| Device sign-out / trusted devices | account.samsung.com → Security → Devices | Remove unknown devices |
| Delete account / data | account.samsung.com → Profile → Manage Samsung account → Delete account (cited) | — |

### Gaps
- I did not fetch a Samsung page that confirms the 2SV menu labels or the passkey availability for Samsung accounts this session.
- I did not verify the exact current account.samsung.com menu wording.

## Q3. Hardening benchmarks mapped to concrete toggles

### Takeaway
DISA's Samsung Android OS 15 with Knox 3.x STIGs (COBO, COPE and BYOAD variants; COBO is at V1R3) are the only source here with granular, ID-numbered rules. CIS Google Android is at v1.6.0, but the recommendations are behind a download wall. The NSA's best-practice sheet dates from 2021. The NCSC's current Android guide has no Samsung-specific values. The ASD Samsung guide covers S10/S20/Note 20 (October 2021), and both fetches of it timed out.

### Cited Findings — DISA STIG, Samsung Android OS 15 with Knox 3.x COBO (V1R3)
Source for every row: [cyber.trackr.live COBO V1R3](https://cyber.trackr.live/stig/Samsung_Android_OS_15_with_Knox_3.x_COBO/1/3). The rule-ID format is confirmed at [stigviewer](https://www.stigviewer.com/stigs/samsung_android_os_15_with_knox_3x_cobo/export/json). The authoritative package is on DISA cyber.mil via [NIST NCP](https://ncp.nist.gov/checklist/1258). Abbreviations: KPE = Knox Platform for Enterprise; AO = Authorizing Official; MTD = Mobile Threat Detection.

| V-ID | Rule version | Sev | Setting (consumer-equivalent toggle) |
|---|---|---|---|
| V-268882 | KNOX-15-000700 | Low | Common Criteria mode (cert validity) |
| V-268924 | KNOX-15-004900 | Med | Minimum password length 6 |
| V-268925 | KNOX-15-005000 | Med | No more than 4 repeating/sequential characters; password quality numeric-complex or better |
| V-268926 | KNOX-15-005100 | Med | Screen timeout / auto-lock ≤ 15 min |
| V-268927 | KNOX-15-005200 | Med | Trust agents (Smart Lock / Extend Unlock) disabled |
| V-268928 | KNOX-15-005300 | Med | Wipe after ≤ 10 failed unlocks (Samsung "Auto factory reset") |
| V-268929 | KNOX-15-005400 | Med | Unknown sources disallowed (Auto Blocker) |
| V-268930 / V-268931 | KNOX-15-005500/5600 | Med | App allowlist via managed Play |
| V-268932 | KNOX-15-005700 | Med | No cloud-processing AI. Galaxy AI "Process data only on device" = on; Gemini not allowed |
| V-268933 | KNOX-15-005800 | Med | Hide notification content on the lock screen |
| V-268935 | KNOX-15-006000 | High | Removable media disallowed or encrypted (S24 FE has no microSD slot: N/A) |
| V-268936 | KNOX-15-006100 | Med | Face unlock disabled (non-CC biometric) |
| V-268939 | KNOX-15-006400 | Med | Developer options / USB debugging off |
| V-268942 | KNOX-15-006700 | Low | Lock-screen banner message |
| V-268947 | KNOX-15-007200 | Med | USB file transfer disallowed |
| V-268948 | KNOX-15-007300 | Med | No local backup (follows from USB) |
| V-268949 | KNOX-15-007400 | Med | Sync framework / modify accounts disallowed |
| V-268950 | KNOX-15-007500 | Med | Remote backup service disabled |
| V-268952 | KNOX-15-007700 | Med | Hotspot uses WPA2/WPA3-Personal |
| V-268957 | KNOX-15-008300 | Low | Only approved Bluetooth profiles |
| V-268958 | KNOX-15-008400 | Med | Wi-Fi Direct disallowed |
| V-268960 | KNOX-15-008600 | Med | User cannot install credentials/certificates |
| V-268961 | KNOX-15-008700 | Med | Enrolled fully managed (enterprise only) |
| V-268962 | KNOX-15-008900 | Med | Automatic date/time on, locked |
| V-268963 | KNOX-15-009000 | Med | DoD PKI roots installed (enterprise only) |
| V-268964 | KNOX-15-009100 | Med | Security logging enabled |
| V-268965 | KNOX-15-009200 | Med | Adding accounts disallowed |
| V-268966 | KNOX-15-009300 | Low | Common Criteria mode enabled |
| V-268967 | KNOX-15-009400 | Med | User training (procedural) |
| V-268968 | KNOX-15-009500 | High | Latest OS / security patch installed |
| V-268969 | KNOX-15-009600 | Med | Certificate revocation (CRL) checking for all apps |
| V-268970 | KNOX-15-009700 | Med | Wi-Fi sharing disallowed |
| V-268971 | KNOX-15-009800 | Med | System app disable list |
| V-268972 | KNOX-15-010200 | Low | Only approved keyboard (no third-party IME) |
| V-268973 | KNOX-15-010300 | Med | USB data signaling restricted. The fetched check text conflicts with V-268947; verify against the DISA ZIP |
| V-268974 | KNOX-15-010400 | Low | Phone Hub / nearby notification and app streaming disabled |
| V-277011 | KNOX-15-011000 | Med | Factory reset disallowed; FRP enabled |
| V-277012 | KNOX-15-011100 | Low | Assistants disabled (assist content; Gemini not allowed) |
| V-277013 | KNOX-15-011200 | Low | Printing disallowed |
| V-277014 | KNOX-15-011300 | Low | Screen capture disabled |

- The COPE V1R2 STIG (published 2025-08-22, released 2025-10-01) added V-277011 (user wipe disabled) and V-277015 (an MTD app required) — [cyber.trackr.live COPE](https://cyber.trackr.live/stig/Samsung_Android_OS_15_with_Knox_3.x_COPE/1/3).
- BYOAD examples: SV-272498 / KNOX-15-800200, and SV-272525 / KNOX-15-700800 (DoD VPN profile in the personal profile) — [cyber.trackr.live BYOAD](https://cyber.trackr.live/stig/Samsung_Android_15_MDFPP_3.3_BYOAD/1/3).

### Cited Findings — other benchmarks
- **CIS Google Android Benchmark**: latest is v1.6.0, announced in the October 2025 update and harmonised with the CIS iOS benchmark. The previous version was v1.5.0 — [CIS](https://www.cisecurity.org/benchmark/google_android), [CIS Oct 2025 update](https://www.cisecurity.org/insights/blog/cis-benchmarks-monthly-update-october-2025), [NIST NCP](https://ncp.nist.gov/checklist/813). The recommendation list and rule numbers are behind a registration wall and were not retrieved.
- **NSA Mobile Device Best Practices**: info sheet dated September 2021 — [NSA guidance page](https://www.nsa.gov/Press-Room/Telework-and-Mobile-Security-Guidance/), [PDF](https://media.defense.gov/2021/Sep/16/2002855921/-1/-1/0/MOBILE_DEVICE_BEST_PRACTICES_FINAL_V3%20-%20COPY.PDF). The PDF fetch returned 403. Search snippets confirm it advises turning off location services when they are not needed. There is also a separate OCONUS travel sheet — [PDF](https://media.defense.gov/2019/Jul/16/2002158045/-1/-1/0/Mobile%20Device%20Best%20Practices%20When%20Traveling%20OCONUS%20-%20Copy.pdf).
- **NCSC (UK)**:
  - The Android platform guide gives no Samsung or Knox values and says NCSC has not assessed manufacturer-specific features.
  - It recommends managed devices through MDM/EMM with OEMConfig, USB accessories disabled when locked, biometrics, automatic updates, managed approved apps, no third-party antivirus, and caution with third-party keyboards.
  - Configuration packs are on NCSC GitHub.

  Source: [NCSC Android guide](https://www.ncsc.gov.uk/collection/mobile-device-guidance/platform-guides/android-10). The legacy "Samsung devices with Knox 2.x" guidance is archived — [NCSC](https://www.ncsc.gov.uk/guidance/end-user-devices-security-guidance-samsung-devices-knox-2x), [GOV.UK](https://www.gov.uk/government/publications/end-user-devices-security-guidance-samsung-devices-with-knox-2x/end-user-devices-security-guidance-samsung-devices-with-knox-2x).
- **ASD/ACSC**: "Security configuration guide – Samsung Galaxy S10, S20 and Note 20 devices" (October 2021). It targets OFFICIAL: Sensitive and PROTECTED deployments and has Knox Workspace and non-Workspace "Recommended device settings" tables — [ASD](https://www.cyber.gov.au/publication/security-configuration-guide-samsung-galaxy-s10-s20-and-note-20-devices). Both PDF fetches timed out, so no settings were extracted.
- **Samsung Knox "hardening guide"**: I found no standalone current guide. The closest are Samsung's "Mobile Security in Government" configuration guide — [PDF](https://docs.samsungknox.com/admin/knox-platform-for-enterprise/assets/government-mobile-security.pdf) — and the Knox Service Plugin policy reference — [Knox docs](https://docs.samsungknox.com/admin/knox-platform-for-enterprise/knox-service-plugin/policies/). KSP needs a KPE or Knox Suite licence and agent version 19.12 or later.

### Inferences
- Most COBO STIG rules map to consumer toggles on the S24 FE:
  - Auto Blocker (unknown sources, USB commands)
  - Auto factory reset after failed unlocks
  - Hide lock-screen notification content
  - Developer options off
  - Extend Unlock off
  - Face unlock off
  - Galaxy AI "Process data only on device"
  - Wi-Fi Direct and Quick Share restrictions
  - Automatic date/time
  - Screen timeout
- Enterprise-only rules (Common Criteria mode, CRL checking, allowlists, factory-reset block) need Knox/MDM and are not user toggles.
- The STIG disables Google and Samsung remote backup. That conflicts with consumer guidance that favours E2E backup (Samsung EDP or Google's encrypted backup). Flag this as a profile choice.

### Gaps
- No CIS v1.6.0 rule numbers: the content is gated.
- No NSA PDF text (403).
- No ASD settings table (fetches timed out).
- The COBO V1R3 rules after V-277014 (including V-282951 and the MTD rule) were cut off in the fetched text.
- No Samsung-authored current hardening guide located.
- I did not confirm whether a DISA Samsung Android 16 STIG exists as of December 2026.
