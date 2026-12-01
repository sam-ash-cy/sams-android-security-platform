# Close the gaps your settings can't

Your phone's technical defences are already near the ceiling for a non-rooted Samsung. **Auto Blocker on Maximum restrictions plus RethinkDNS covers most of what settings can cover.** The two biggest gains left are **Android 16 Advanced Protection**, which the S24 FE has had since its One UI 8 update in late September 2025, and **One UI 7 Theft protection**, mainly Identity Check. Past that, the threats that cost ordinary users the most are AI-assisted social engineering and account takeover, and settings can't fix those. The FBI counted **$893M in AI-tagged fraud losses in 2025**, mostly from voice cloning and deepfakes. The defences there are passkeys, a carrier port-out PIN and call-back habits. AI-written malware exists, but it still arrives by sideloading, which you already block. Your current stack has two problems: Private DNS silently overrides RethinkDNS's DNS, and Hypatia adds little. On the tool question, **no consumer app audits Samsung-specific security settings and gives a posture score.** That gap is real but niche. A read-only, Shizuku-assisted auditor is feasible without the Knox SDK, though the Samsung setting keys still have to be found on a real device.

## AI makes scams more convincing; malware still arrives the old way

The FBI's 2025 Internet Crime Report was the first to count AI-enabled fraud separately: **22,364 complaints and $893M in losses**. That is a floor, because it only counts complaints that mention AI, and it is about 4% of the **$20.9B** total ([Malwarebytes](https://www.malwarebytes.com/blog/news/2026/06/americans-lost-nearly-900-million-to-ai-powered-scams-fbi-says); [Bitdefender](https://www.bitdefender.com/en-us/blog/hotforsecurity/fbi-cybercrime-losses-21-billion-2025-ai)). The main methods are cloned family voices in fake "crisis" calls, deepfake video and AI-written scripts ([KnowBe4](https://blog.knowbe4.com/ai-powered-scams-fbi-report-losses)). Malware that uses AI is real but early. ESET's **PromptSpy** (Feb 2026) uses Gemini to drive UI manipulation, but it was never on Google Play and Play Protect blocks known versions ([ESET](https://www.eset.com/us/about/newsroom/research/eset-research-discovers-promptspy-first-android-threat-using-genai/)). The much-cited "AI ransomware" PromptLock turned out to be an NYU proof of concept ([Computer Weekly](https://www.computerweekly.com/news/366639201/PromptSpy-Android-malware-may-exploit-Gemini-AI)).

Banking trojans are the most common technical threat. Kaspersky reported a **56% rise** in Android banker attacks in 2025, mostly spread through links in messaging apps that lead to sideloads ([Dawn](https://www.dawn.com/news/1978843)). Some still reach Google Play: in 2025, 77 apps with 19M installs carried Anatsa ([Malwarebytes](https://www.malwarebytes.com/blog/news/2025/08/77-malicious-apps-removed)). Zero-click spyware does hit Samsung phones. **LANDFALL** exploited a Samsung Quram image-library zero-day (CVE-2025-21042) against Galaxy S22, S23 and S24 phones from mid-2024 until it was patched in April 2025 ([Unit 42](https://unit42.paloaltonetworks.com/landfall-is-new-commercial-grade-android-spyware/)). That campaign was targeted, and Predator-class exploit chains cost buyers around €8M ([Amnesty Security Lab](https://securitylab.amnesty.org/latest/2025/12/intellexa-leaks-predator-spyware-operations-exposed/)). For a non-targeted user, the decisive control against this class is installing monthly patches promptly. Juice jacking is largely hype, with no confirmed victims ([CBS News](https://www.cbsnews.com/news/fbi-warns-against-juice-jacking-what-is-it)).

| Threat (rough order of risk to you) | Handled by settings? | What actually stops it |
|---|---|---|
| AI voice/deepfake and impersonation scams | No | Call-back on a known number, family code word |
| Phishing → account takeover, SIM swap | Partly | Passkeys/FIDO keys, no SMS 2FA, carrier PIN ([CISA](https://cisa.gov/sites/default/files/2024-12/guidance-mobile-communications-best-practices.pdf)) |
| Smishing | Partly | Google Messages scam detection + behaviour |
| Banking trojans | Yes | Auto Blocker/Advanced Protection sideload block, deny Accessibility requests |
| Zero-click spyware | Yes (mostly) | Patches, Message Guard, Maximum restrictions |
| Juice jacking | Yes | Auto Blocker USB block, USB protection while locked |

## Your stack is sound, but two settings undermine it

Maximum restrictions is Samsung's strongest single toggle. It scans apps, disables device-admin apps and work profiles, stops attachment auto-download, makes message links non-tappable, strips photo location, blocks 2G, and blocks uncertified system software ([Samsung Knox docs](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/); [Samsung Canada](https://www.samsung.com/ca/support/mobile-devices/protect-your-samsung-galaxy-with-auto-blocker/)). It does not filter web phishing or scam calls, and it does nothing against a thief who knows your PIN. Because it blocks work profiles, Shelter and Insular won't work, which leaves Secure Folder as your isolation option.

**First issue: Android Private DNS overrides a VPN's DNS**, so a Private DNS setting bypasses RethinkDNS's filtering ([Privacy Guides forum](https://discuss.privacyguides.net/t/using-vpn-dns-on-android/32047)). Set Private DNS to Off or Automatic, then turn on Always-on VPN and Block connections without VPN for RethinkDNS. The second step is standard Android practice; the notes didn't cite it separately. **Second issue: Hypatia contributes little.** It does ClamAV-style signature scanning ([Codeberg](https://codeberg.org/divested-mobile/hypatia)), and the latest F-Droid release found is v3.14 from December 2024 ([F-Droid](https://f-droid.org/en/packages/us.spotco.malwarescanner/)), so it looks stalled. Its coverage overlaps with Play Protect and Auto Blocker's scanner. It is harmless to keep. A periodic check with Amnesty's **MVT** over ADB gives a different kind of coverage, matching against known spyware indicators of compromise, and MVT is actively maintained (release 2026.11.2, [PyPI](https://pypi.org/project/mvt)).

## Advanced Protection and Theft protection are the big remaining toggles

Advanced Protection on One UI 8 lives at **Settings > Google > All services > Advanced Protection**. It controls only its own features, not Samsung's, so it complements Auto Blocker rather than replacing it ([SamMobile](https://www.sammobile.com/news/android-16-one-ui-8-protect-galaxy-phone/)). Turning it on does the following ([Google Help](https://support.google.com/android/answer/16339980?hl=en)):

- Locks Play Protect on.
- Adds USB protection while the phone is locked, a 72-hour inactivity reboot and a failed-authentication lock.
- Restricts Accessibility services.
- Forces scam detection in Google Messages.
- Hardens Chrome: HTTPS-only, Safe Browsing live protection, and JavaScript optimizer and WebGPU turned off.
- Offers optional expert features: blocking auto-connect to open Wi-Fi, and Intrusion Logging.

There are two caveats. First, MTE (memory tagging) may do nothing on the Exynos 2400e, and nobody has confirmed whether USB protection is active on this model. Second, the scam protections in Messages and Phone apply only if **Google Messages and Phone by Google are your default apps**, while Galaxy phones ship with Samsung's. Call Scam Detection outside Pixel phones began with the Galaxy S26, so don't count on it for an S24 FE ([Google blog](https://blog.google/security/staying-one-step-ahead-strengthening-androids-lead-in-scam-protection/?hl=tr)).

Theft protection arrived with One UI 7 and covers the case Auto Blocker misses: a thief who knows your PIN. **Identity Check** requires biometrics to change sensitive settings when you're away from your trusted places, and adds a one-hour delay before resetting biometrics or turning protections off ([Samsung UAE](https://www.samsung.com/ae/support/mobile-devices/what-is-theft-protection-in-one-ui-7/)). It also strengthens protection for your Google and Samsung accounts ([Google blog](https://blog.google/security/android-theft-protection-identity-check-expanded-features/)). Theft Detection Lock, Offline Device Lock and Remote Lock complete the set, and Samsung Find adds Lost Mode and remote erase ([Samsung US Newsroom](https://news.samsung.com/us/samsung-encouraging-users-activate-latest-anti-theft-features-help-tackle-phone-theft/)). The cost: if your biometrics fail while you're away from a trusted place, you can't change those settings.

## Prioritized action checklist

| # | Action | Why | Cost |
|---|---|---|---|
| 1 | Install every monthly security update promptly. Support runs to about 2031 ([Android Authority](https://androidauthority.com/samsung-galaxy-s24-fe-sofware-updates-3485132)) | The only fix for LANDFALL- and Predator-class exploits | None |
| 2 | Replace SMS 2FA with passkeys or FIDO keys on email, bank and Google/Samsung accounts | Account takeover is the highest-loss technical threat | Setup time |
| 3 | Set a carrier account PIN or port-out lock | Stops SIM swap ([CISA](https://cisa.gov/sites/default/files/2024-12/guidance-mobile-communications-best-practices.pdf)) | A call to your carrier |
| 4 | Agree a family code word; hang up and call back on known numbers | The only defence against voice clones | Habit |
| 5 | Set Private DNS to Off/Automatic; turn on Always-on VPN and Block connections without VPN for RethinkDNS | Closes the DNS bypass | None |
| 6 | Turn on Theft protection: Identity Check (few or no trusted places), Theft Detection Lock, Offline Device Lock, Remote Lock | Protects you if someone sees your PIN and steals the phone | Possible lockout if biometrics fail |
| 7 | Turn on Advanced Protection | Inactivity reboot, USB lock, Chrome hardening, forced scam detection | No sideloading; pausing it lasts only 3 hours |
| 8 | Make Google Messages and Phone by Google your defaults | Gives you the on-device scam detection | Lose some Samsung app features |
| 9 | Set up Samsung Find: offline finding, send last location | Recovery and remote erase | None |
| 10 | Turn off media auto-download in WhatsApp and other messengers | Nobody has confirmed that Message Guard covers third-party apps | Manual downloads |
| 11 | Use Secure Folder for banking and sensitive apps; use Maintenance mode before any repair | Isolation now that work profiles are blocked | Minor friction |
| 12 | Run MVT from a PC occasionally; keep or drop Hypatia | Spyware-indicator check instead of duplicate signature scanning | PC + ADB session |
| 13 | Debloat only from Canta/UAD-NG "Recommended" lists; never remove Knox, Find My Mobile or Device Care packages ([UAD-NG FAQ](https://github.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/wiki/FAQ)) | Smaller attack surface without bootloops or broken security features | Shizuku setup |

Some common advice wasn't covered by the research notes, so check it yourself. That includes using a 6+ digit or alphanumeric PIN, using the power-menu lockdown option, and keeping Device care's Auto restart on.

## A Samsung posture auditor is an open but narrow niche

Existing tools fall into four groups, and none of them reads Samsung's own security state:

- **Network filters:** RethinkDNS, NetGuard and TrackerControl. They all compete for the single VPN slot.
- **Signature scanners:** Hypatia, Malwarebytes and Bitdefender.
- **Forensic checks:** iVerify and MVT. iVerify is now focused on enterprise mobile EDR ([iVerify blog](https://iverify.io/blog/iverify-openai-trusted-access-cyber-mobile-edr)).
- **Shizuku/ADB package managers:** App Manager, Canta and UAD-NG.

No consumer tool checks Auto Blocker, Maximum restrictions, Theft protection, Secure Folder or Samsung Find and gives a score. The official route is effectively closed to an individual developer. The Knox SDK requires the Knox Partner Program, which asks for a corporate email and a D-U-N-S number, and the more powerful APIs are limited to vetted enterprises ([Knox Partner FAQ](https://docs.samsungknox.com/partner/knox-partner-program/faq/); [Knox SDK API restrictions](https://docs.samsungknox.com/dev/knox-sdk/faq/api-restrictions/)).

The workable design is a **read-only auditor with two tiers**. The first tier uses public Android APIs a normal app can read: security patch level, `KeyguardManager.isDeviceSecure`, the `adb_enabled` and developer-options flags, enabled Accessibility services, active device admins, VPN state and Private DNS mode. That alone would have caught the DNS conflict above. The second tier uses Shizuku (`settings get`, `dumpsys`) to read Samsung's undocumented keys for Auto Blocker and Theft protection. Those key names have to be found by diffing `settings list` output before and after toggling each feature on a real S24 FE. The notes found nothing verified about these keys, and that is the project's main technical risk.

For each failing check the app would deep-link to the right settings screen rather than change anything. Add a check for patch age against Samsung's monthly bulletin and drift alerts over time. Distribution is easiest through GitHub or IzzyOnDroid, since Play policy restricts `QUERY_ALL_PACKAGES` and Accessibility use. Security apps are an accepted use case for `QUERY_ALL_PACKAGES`, but a Shizuku dependency points toward FOSS channels anyway.

The market evidence is the weakest part. The notes found **no demand data**: no surveys or counted forum requests. The clearest sign of value is your own setup: a careful user ran into a DNS override conflict and duplicated tooling that no app warned about.

## Conclusion

Your phone's settings are no longer the weak point. The remaining risk comes from accounts, carriers and people, so the most valuable work now is passkeys, a port-out PIN and verification habits, not another security app. Advanced Protection and Identity Check are the last two Samsung toggles worth the friction.

The tool opportunity is better framed as **"configuration linting" than as security scanning**: catching conflicts like Private DNS versus VPN, settings that drift after updates, and Samsung features left off. Nobody fills that gap because Samsung locks it behind enterprise licensing and undocumented keys. A small FOSS Shizuku app could own the niche, but before writing code, map the Auto Blocker and Theft protection setting keys on your own device and check whether privacy forums actually ask for such a tool.
