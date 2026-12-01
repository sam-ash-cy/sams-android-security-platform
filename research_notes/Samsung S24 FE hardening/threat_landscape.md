# 2025-2026 Mobile Threat Landscape for Android/Samsung Users (AI-assisted attacks, hype vs reality)

## AI-driven phishing/smishing, deepfake voice/video scams, AI-generated malware: documented cases and scale

### Takeaway
AI's real-world impact on ordinary users is mostly in social engineering (voice cloning, AI-written scripts, deepfakes): the FBI counted $893M in AI-tagged losses in 2025, a floor. AI-generated *malware* on Android exists but is early and niche (PromptSpy, Feb 2026); it is delivered by the same old sideloading route.

### Cited Findings
- FBI 2025 Internet Crime Report (published April 2026) is the first to break out AI-enabled fraud: 22,364 complaints, $893M losses. Outlets note it only counts complaints with an AI descriptor, so the true figure is higher — [Malwarebytes](https://www.malwarebytes.com/blog/news/2026/06/americans-lost-nearly-900-million-to-ai-powered-scams-fbi-says); [SecureWorld](https://www.secureworld.io/industry-news/ai-enabled-fraud-topped-893m-fbi); [KTVU](https://www.ktvu.com/news/fbi-report-adds-ai-enabled-scams-first-time-893-million-reported-stolen)
- Context: total IC3 losses in 2025 were about $20.9B across 1,008,597 complaints (up from 859,532 in 2024). So AI-tagged fraud was roughly 4% of reported losses — [Bitdefender](https://www.bitdefender.com/en-us/blog/hotforsecurity/fbi-cybercrime-losses-21-billion-2025-ai); [9to5Mac](https://9to5mac.com/2026/04/08/fbi-says-cyber-fraud-cost-americans-21b-last-year-heres-what-you-need-to-know/)
- The FBI names voice cloning (family-member "crisis" calls), deepfake images and video, and AI-generated scripts as the main AI drivers. About $13M came from voice spoofing and video deepfakes in fake job interviews — [KnowBe4](https://blog.knowbe4.com/ai-powered-scams-fbi-report-losses); [Malwarebytes](https://www.malwarebytes.com/blog/news/2026/06/americans-lost-nearly-900-million-to-ai-powered-scams-fbi-says)
- ESET's PromptSpy (Feb 2026) is described as the first Android malware to use generative AI (Google Gemini) in its execution flow, to guide UI manipulation for persistence. It was never on Google Play, and Play Protect blocks known versions. It targets Latin America (Argentina) — [ESET](https://www.eset.com/us/about/newsroom/research/eset-research-discovers-promptspy-first-android-threat-using-genai/); [WeLiveSecurity](https://welivesecurity.com/en/eset-research/promptspy-ushers-in-era-android-threats-using-genai); [Help Net Security](https://www.helpnetsecurity.com/2026/02/19/promptspy-android-malware-generative-ai/)
- PromptLock (ESET, Aug 2025, "first AI ransomware") turned out to be an NYU research proof of concept, not a criminal campaign — [Computer Weekly](https://www.computerweekly.com/news/366639201/PromptSpy-Android-malware-may-exploit-Gemini-AI)
- Google says its AI Scam Detection in Phone by Google and Google Messages flags more than 5M suspected scam calls and texts a month. Messages Scam Detection runs on-device, is on by default for non-contacts, and now covers delivery, job, toll, crypto, impersonation, gift-card and tech-support scams in more than 20 countries — [Google blog](https://blog.google/security/new-android-scam-protections/); [Google Security Blog](https://security.googleblog.com/2025/05/whats-new-in-android-security-privacy-2025.html)
- Call Scam Detection in Phone by Google is off by default. Its expansion beyond Pixel starts with the Galaxy S26 in the US (Feb 2026 post), so it is not confirmed for an S24 FE — [Google blog](https://blog.google/security/staying-one-step-ahead-strengthening-androids-lead-in-scam-protection/?hl=tr)

### Inferences
- For an ordinary user, the AI threat is mainly better-written lures and cloned voices. The fixes are behavioural: a family code word, hanging up and calling back on a known number, and never acting under urgency. Settings help only partly (Messages scam detection, spam filtering).
- "AI malware" adds little new risk to a user who doesn't sideload. Play Protect plus no unknown-source installs covers it.

### Gaps
- I found no reliable figures on how much smishing volume is AI-generated.
- I did not verify Google GTIG's November 2025 AI-threats report (PromptFlux and others) directly.
- No Samsung-specific data on deepfake scams.

## Zero-click exploits and commercial spyware targeting Samsung/Android (LANDFALL/Quram, Pegasus, Predator, Graphite)

### Takeaway
These attacks are real and recent on Samsung: LANDFALL used a Samsung Quram image-library zero-day against Galaxy S22, S23 and S24 phones. They are, however, targeted at journalists, activists and officials, and expensive (Predator sold for about €8M). For an ordinary user, the defence is prompt updates. Message Guard and Auto Blocker Maximum restrictions add hardening, and Android 16 Advanced Protection suits higher-risk users.

### Cited Findings
- LANDFALL (Unit 42, Nov 2025) is commercial-grade Android spyware delivered via malformed DNG images. It exploited CVE-2025-21042 in Samsung's libimagecodec.quram.so and was active from mid-2024. Samsung patched it in April 2025. It targeted the Galaxy S22, S23, S24, Z Fold4 and Z Flip4. Zero-click delivery via messaging apps (WhatsApp images) is suspected but not confirmed. The activity cluster is CL-UNK-1054, with infrastructure overlaps to Stealth Falcon but no firm attribution. Targets appear to be in the Middle East — [Unit 42](https://unit42.paloaltonetworks.com/landfall-is-new-commercial-grade-android-spyware/); [The Register](https://www.theregister.com/2025/11/07/landfall_spyware_samsung_0days/); [TechCrunch](https://techcrunch.com/2025/11/07/landfall-spyware-abused-zero-day-to-hack-samsung-galaxy-phones/)
- A sibling flaw in the same library, CVE-2025-21043, was reported by WhatsApp researchers, exploited in the wild, and fixed by Samsung (September 2025 SMR) — [BleepingComputer](https://www.bleepingcomputer.com/news/security/new-landfall-spyware-exploited-samsung-zero-day-via-whatsapp-messages/amp/); [The Hacker News](https://thehackernews.com/2025/11/samsung-zero-click-flaw-exploited-to.html)
- Predator (Intellexa Leaks, Amnesty Security Lab, Dec 2025): on Android, a malicious link loads a Chrome exploit, then the payload. The exploits cited include CVE-2025-48543 (Android Runtime) and CVE-2025-6554 (Chrome V8). A leaked offer priced remote Android/iOS extraction at €8M, including one-click exploits. It was used via WhatsApp against a human-rights lawyer in Pakistan in 2025 and against an Angolan journalist in 2024 — [Amnesty Security Lab](https://securitylab.amnesty.org/latest/2025/12/intellexa-leaks-predator-spyware-operations-exposed/); [The Hacker News](https://thehackernews.com/2025/12/intellexa-leaks-reveal-zero-days-and.html); [Dark Reading](https://www.darkreading.com/endpoint-security/operation-behind-predator-mobile-spyware-industrial-scale); [Amnesty Angola](https://www.amnesty.org/en/latest/news/2026/02/angola-spyware/)
- Paragon Graphite: WhatsApp mitigated a zero-click exploit and notified more than 90 targets (journalists and civil society, including in Italy). Citizen Lab found indications of spyware loaded into WhatsApp on Android targets' phones. The confirmed zero-click CVE (CVE-2025-43200) is iOS-only, and no Android Graphite CVE has been confirmed — [Citizen Lab Mar 2025](https://citizenlab.ca/2025/03/a-first-look-at-paragons-proliferating-spyware-operations/); [Citizen Lab Jun 2025](https://citizenlab.ca/2025/06/first-forensic-confirmation-of-paragons-ios-mercenary-spyware-finds-journalists-targeted/)
- Samsung Message Guard sandboxes and isolates incoming image files to stop zero-click image exploits. It is on by default and always on for Samsung Messages and Google Messages. Auto Blocker "Maximum restrictions" (One UI 6.1.1+, off by default) also blocks automatic attachment download and hides link previews and shared albums, at some usability cost — [Samsung Knox docs: Message Guard](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/application-security/samsung-message-guard/); [Knox: Auto Blocker](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/); [Samsung US](https://www.samsung.com/us/support/answer/ANS10003636)
- Google's Advanced Protection mode is available on Android 16 devices — [Google Security Blog](https://security.googleblog.com/2025/05/whats-new-in-android-security-privacy-2025.html)

### Inferences
- Message Guard covers Samsung and Google Messages. LANDFALL likely came via WhatsApp, which Message Guard may not cover (unverified), so applying monthly security updates is the decisive control.
- Pegasus: this round found no new 2025 Android-specific Pegasus case. Treat it as the same targeted class of threat.
- Optional extras for high-risk users: Auto Blocker Maximum restrictions, Advanced Protection, turning off WhatsApp media auto-download, and rebooting regularly (many spyware implants don't survive a reboot; this was not sourced this round).

### Gaps
- Whether Message Guard covers third-party apps like WhatsApp or Telegram is unconfirmed.
- No count of ordinary (non-targeted) Samsung users hit by LANDFALL; it appears to be zero.
- I did not check the current status of Samsung's Advanced Protection integration on One UI 8.

## Malicious Play/sideloaded apps and banking trojans, SIM swap, account takeover, malicious QR codes, juice jacking

### Takeaway
Banking trojans and malicious apps are the most common technical threat (Kaspersky: banker attacks up 56% in 2025; 77 Play apps with 19M installs carried Anatsa). SIM swap and account takeover are mostly an account-security problem. Juice jacking is largely hype (no confirmed real-world victims). Quishing is real, but I did not find solid statistics.

### Cited Findings
- Zscaler found 77 malicious Play apps with more than 19M installs while tracking the Anatsa banking trojan, which targets 831 financial apps. Google removed them (Aug 2025) — [Malwarebytes](https://www.malwarebytes.com/blog/news/2025/08/77-malicious-apps-removed); [Security Affairs](https://securityaffairs.com/181528/malware/malicious-apps-with-19m-installs-removed-from-google-play-because-spreading-anatsa-banking-trojan-and-other-malware.html)
- Zscaler (June 2024 to May 2025) found 239 malicious Play apps with more than 40M downloads — [Tom's Guide](https://www.tomsguide.com/computing/online-security/hundreds-of-malicious-apps-have-been-downloaded-42-million-times-from-the-google-play-store-how-to-stay-safe)
- Kaspersky: Android banking-trojan attacks rose 56% in 2025, commonly spread via messaging apps and malicious webpages (i.e. sideloading) — [Dawn](https://www.dawn.com/news/1978843)
- The PlayPraetor RAT infected more than 11,000 devices (Portugal, Spain, France and others). Other trojans pose as news or ID apps and overlay fake banking login screens — [The Hacker News](https://thehackernews.com/2025/08/playpraetor-android-trojan-infects.html); [Malwarebytes](https://www.malwarebytes.com/fr/blog/news/2025/11/sneaky-new-android-malware-takes-over-your-phone-hiding-in-fake-news-and-id-apps)
- Google added on Android 16: protections when sideloading apps and turning on Accessibility permissions, banking-app warnings while screen sharing with an unknown caller (UK pilot), and Play Protect live threat detection (rolling out to non-Pixel devices) — [Google Security Blog](https://security.googleblog.com/2025/05/whats-new-in-android-security-privacy-2025.html)
- Samsung Auto Blocker blocks installs from unauthorised sources — [Samsung Knox](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/system-security/samsung-auto-blocker/)
- CISA's Mobile Communications Best Practices (Dec 2024): use FIDO phishing-resistant MFA (security keys, or passkeys as an acceptable alternative), don't use SMS for MFA, set a carrier account PIN or passcode against SIM swap and number port-out, use end-to-end encrypted messaging (Signal), use a password manager, and keep devices updated — [CISA PDF](https://cisa.gov/sites/default/files/2024-12/guidance-mobile-communications-best-practices.pdf); [CISA phishing-resistant MFA fact sheet](https://cisa.gov/sites/default/files/publications/fact-sheet-implementing-phishing-resistant-mfa-508c.pdf)
- Juice jacking: the FBI Denver warning (2023) was not prompted by any specific incident, and there are no confirmed victims or documented campaigns. ChoiceJacking (TU Graz, 2025) showed that malicious chargers could spoof input on 11 Android and iOS devices, but it mostly needs an unlocked device. Vendors have since patched it — [CBS News](https://www.cbsnews.com/news/fbi-warns-against-juice-jacking-what-is-it); [Malwarebytes](https://www.malwarebytes.com/blog/news/2025/06/juice-jacking-warnings-are-back-with-a-new-twist); [ESET](https://eset.com/blog/en/home-topics/privacy-and-identity-protection/juice-jacking-real-or-myth/)

### Inferences
- Ranking for an ordinary Samsung user: scam calls and texts (AI-assisted) > account takeover via phishing or SIM swap > sideloaded banking trojans > malicious Play apps > malicious QR codes > juice jacking and zero-click spyware (both low, unless the user is high-risk).
- Samsung's Auto Blocker USB-command blocking also addresses the residual juice-jacking risk (not verified this round).

### Gaps
- No quishing (QR phishing) statistics found.
- No SIM-swap volume figures for 2025 found (the FBI IC3 SIM-swap line item was not retrieved).

## Which threats are mitigated by settings vs need behaviour/account security

### Takeaway
Settings handle the technical layer: updates, Auto Blocker, Message Guard, Play Protect, scam detection and Advanced Protection. The highest-loss threats — AI-voice and impersonation scams, phishing, SIM swap and account takeover — need behaviour and account controls: passkeys or FIDO MFA instead of SMS, a carrier PIN or port-out lock, call-back verification and a family code word.

### Cited Findings
- Settings-level controls: Message Guard (on by default) and Auto Blocker Maximum restrictions for zero-click images and attachments — [Samsung Knox](https://docs.samsungknox.com/admin/fundamentals/whitepaper/samsung-knox-mobile-security/application-security/samsung-message-guard/); Messages Scam Detection, Play Protect, Android 16 sideload and Accessibility protections, and Advanced Protection — [Google Security Blog](https://security.googleblog.com/2025/05/whats-new-in-android-security-privacy-2025.html)
- Account-level controls: FIDO MFA and passkeys, no SMS 2FA, a carrier PIN, and a password manager — [CISA](https://cisa.gov/sites/default/files/2024-12/guidance-mobile-communications-best-practices.pdf)
- Patching is the fix for LANDFALL, CVE-2025-21043 and the Predator Chrome and ART zero-days — [Unit 42](https://unit42.paloaltonetworks.com/landfall-is-new-commercial-grade-android-spyware/); [Amnesty Security Lab](https://securitylab.amnesty.org/latest/2025/12/intellexa-leaks-predator-spyware-operations-exposed/)

### Inferences
- Countermeasure matrix:
  - Zero-click spyware: settings (updates, Message Guard, optional Maximum restrictions or Advanced Protection).
  - Banking trojans: settings (Auto Blocker, Play Protect) plus behaviour (no APKs from links, deny Accessibility requests).
  - Smishing and phishing: settings (scam detection) plus behaviour, and passkeys limit the damage.
  - AI voice and deepfake scams: behaviour only (call-back verification, code word).
  - SIM swap: account controls (carrier PIN or port lock, no SMS MFA).
  - QR codes: behaviour (check the URL preview).
  - Juice jacking: settings (charge-only or USB blocking, updates), with low residual risk.

### Gaps
- S24 FE-specific settings paths, One UI version and update cadence were not researched here; they are another researcher's scope.
