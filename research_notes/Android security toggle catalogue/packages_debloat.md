# Samsung One UI 6-8 / Google packages safe to disable on Galaxy S24 (non-root, `pm disable-user --user 0`)

Sources used throughout (abbreviations in table):
- **UAD** = UAD-NG `uad_lists.json`, fetched 2026-12-01 — [UAD-NG uad_lists.json](https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json). UAD tiers: Recommended (safe) > Advanced > Expert > Unsafe. UAD tier mapped here as Recommended=Safe, Advanced=Caution, Expert/Unsafe=Unsafe unless other evidence.
- **W169** = Willie169 Samsung-Android-Debloat-List, tested on Galaxy S24+ (SM-S9260), Android 16, One UI 8 — [Willie169](https://github.com/Willie169/Samsung-Android-Debloat-List)
- "UNVERIFIED" = package not found in UAD or W169; name/role from task brief or general knowledge only.

## What is safe to disable, by category (package table)

### Takeaway
UAD-NG gives "Recommended" for most Samsung telemetry/ads packages (rubin Customization Service, dbsc, svcagent, knox analytics uploader, intelligenceservice2, mapsagent/omcagent, Facebook stubs, OneDrive, Bixby). Real breakage hot-spots are diagmonagent (crash/relaunch loop), scpm (Sound Quality crash), kgclient (device lockout), fmm, Smart Capture, keyboard, softAP resources, Device Health Services and print/bips. Disable, never `pm uninstall`, for anything Caution/Unsafe.

### Cited Findings

#### A. Samsung analytics / diagnostics / profiling
| Package | What it is | Telemetry / attack-surface relevance | Rating | Breakage observed | Source |
|---|---|---|---|---|---|
| com.samsung.android.rubin.app | Customization Service | Collects usage of "basically everything you do", used for customised ads | Safe | none reported | [UAD](https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json) |
| com.samsung.android.dqagent | Device Quality Agent | Logging agent for diagnostic device info | Caution (UAD Advanced) | none listed | UAD |
| com.samsung.android.dbsc | Galaxy Service Setup (Device-Based Service Consent) | Pushes new service-consent prompts with com.sec.spp.push | Safe | none listed | UAD |
| com.samsung.android.svcagent | Agent w/ DiagMon library | Telemetry, full internet, long-running MainService | Safe | none listed | UAD |
| com.samsung.android.knox.analytics.uploader | Knox Analytics Uploader | Sends analytics to Samsung | Safe | none listed | UAD |
| com.samsung.android.peripheral.framework | Peripheral Framework ("Knox analytics" per UAD) | Analytics | Safe | none listed | UAD |
| com.samsung.android.intelligenceservice2 | Intelligence service | Opaque, UAD flags as spyware-like | Safe | none listed | UAD |
| com.samsung.android.intelligenceservice | Older variant | same | Safe | none listed | UAD |
| com.samsung.android.dsms | DSMS, hidden DiagMon log component | Diagnostics logs | Safe | none listed | UAD |
| com.sec.android.diagmonagent | Diagnostic Monitoring Agent | Sends diagnostic data | **Unsafe to disable** — use the Settings toggle instead | UAD: disabling causes services to relaunch it every second, crash spam; W169 (One UI 8): "may cause crashes" | UAD; [W169](https://github.com/Willie169/Samsung-Android-Debloat-List) |
| com.sec.android.diagnosticinfo / com.sec.android.app.diagnosticinfo | Brief names these | — | UNVERIFIED (not in UAD or W169; may not exist on S24) | — | none |
| com.samsung.locationhistory | Samsung location history | Location profiling | Safe | none listed | UAD |
| com.samsung.android.ipsgeofence | Samsung Visit In (indoor positioning geofence) | Location/beacon tracking | Safe | none listed | UAD |
| com.samsung.android.beaconmanager | Beacon manager | BLE scanning surface | Safe | breaks Nearby device scanning | UAD; W169 |
| com.samsung.android.smartsuggestions | Smart suggestions | Usage profiling | Safe | none listed | UAD |
| com.samsung.android.service.peoplestripe | People edge stripe | — | Safe | none listed | UAD |
| com.samsung.storyservice | Gallery stories | On-device analysis | Caution | Gallery stories lost | UAD |
| com.samsung.android.service.tagservice | Gallery tags | On-device analysis | Caution | Gallery tags lost | UAD |
| com.samsung.android.voc | Samsung Members | Support/diagnostic upload; launches Smart Tutor | Safe | lose Members support | UAD |
| com.samsung.klmsagent | Knox License Manager agent | Licence check | Caution | UAD: needed for Samsung Health and probably Secure Folder/Pay | UAD |
| com.samsung.android.game.gos | Game Optimizing Service | Throttling controversy | Safe (disable if uninstall fails) | game performance profiles lost | UAD |
| com.samsung.android.game.gametools / gamehome | Game Booster / Game Launcher | — | Safe | none listed | UAD |

#### B. Bixby / Samsung Free / AR / stickers
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.samsung.android.bixby.agent | Bixby | Voice capture, cloud | Safe | side key Bixby lost | UAD; W169 (disabled on One UI 8) |
| com.samsung.android.bixby.wakeup | Bixby wake word | Always-listening mic | Safe | — | UAD; W169 |
| com.samsung.android.bixby.service / voiceinput / es.globalaction / plmsync / agent.dummy | Bixby components | — | Safe | — | UAD |
| com.samsung.android.bixbyvision.framework | Bixby Vision framework | Camera+cloud | Safe | Bixby Vision in camera gone | UAD; W169 |
| com.samsung.android.visionintelligence | Bixby Vision | same | Safe | — | UAD; W169 |
| com.samsung.android.app.settings.bixby | Bixby settings | — | Safe | — | UAD |
| com.samsung.systemui.bixby2 / com.samsung.systemui.bixby | Bixby SystemUI hooks | — | Safe | — | UAD |
| com.samsung.android.bixbyhelper / bixbytouch | Bixby helpers | — | Safe | — | UAD |
| com.samsung.android.svoiceime | Bixby voice input IME | Mic | Safe | — | UAD |
| com.samsung.android.app.spage | Samsung Free (ex Bixby Home) | Content/ad feed | Safe | — | UAD |
| com.samsung.sree | Global Goals | Ad wallpapers | UNVERIFIED (not in UAD) | — | none |
| com.samsung.android.arzone | AR Zone | Camera | Safe | — | UAD |
| com.samsung.android.ardrawing | AR Doodle | Camera | Safe | — | UAD |
| com.samsung.android.aremoji / aremojieditor | AR Emoji | Camera | Safe | — | UAD |
| com.samsung.android.livestickers / stickercenter | Stickers | — | Safe | — | UAD |
| com.samsung.android.app.tips | Tips | Promo | Safe | — | UAD |
| com.samsung.android.app.reminder | Reminder | Cloud sync | Safe | — | UAD |
| com.samsung.android.app.routines | Modes & Routines | — | Unsafe (UAD Expert) | Samsung community user: routines stopped working after a debloat | UAD; [Samsung Community](https://r2.community.samsung.com/t5/Others/OneUI-Debloat/td-p/14547759) |

#### C. Preinstalled third-party (Meta, Microsoft, Hiya)
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.facebook.appmanager | Meta App Manager | Silent update channel for FB apps | Safe | none; FB/Messenger unaffected | UAD; W169 |
| com.facebook.services | Meta Services | Background services | Safe | none | UAD; W169 |
| com.facebook.system | Meta App Installer | Installer stub | Safe | none | UAD; W169 |
| com.facebook.katana | Facebook app (if preloaded) | — | Safe | — | UAD |
| com.microsoft.skydrive | OneDrive | Cloud upload | Safe | — | UAD; W169 |
| com.microsoft.appmanager | Link to Windows | PC link | Safe | — | UAD; W169 |
| com.samsung.android.mdx | Link to Windows Service | PC link | Safe | — | UAD; W169 |
| com.hiya.star | Hiya caller ID | Sends call data to 3rd party | Safe | caller-ID spam labels lost | UAD |
| com.samsung.android.smartcallprovider | Smart Call (Hiya-backed) | Caller data | Safe | — | UAD |

#### D. Remote support / OMC / app push vectors
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.rsupport.rs.activity.rsupport.aas2 | Smart Tutor (RSupport) | Remote control of the phone by Samsung technicians; launched from Members > Remote support | Safe (no system dependency known) — not in UAD | lose remote support | [Softpedia](https://mobile.softpedia.com/apk/smart-tutor/); [Samsung IN](https://www.samsung.com/in/support/mobile-devices/what-is-smart-tutor-in-samsung-smart-phones/); [Samsung MY](https://www.samsung.com/my/members/whats-new/Stay-connected-Stay-supported-10) |
| com.rsupport.rs.activity.samsung | Name given in brief | — | UNVERIFIED — sources show aas2 as the Smart Tutor package | — | none |
| com.samsung.android.app.omcagent | OMC "Recommended apps" agent | Installs more promo apps after setup | Safe | — | UAD |
| com.samsung.android.mapsagent | Recommendation agent | Auto-installs partner apps after reset | Safe | — | UAD |
| com.samsung.android.app.updatecenter | App update | Installs app updates (push vector) | Safe | stub-app updates stop | UAD |
| com.sec.android.app.samsungapps | Galaxy Store | App install/auto-update vector | Unsafe (UAD Expert) / disabled by W169 on One UI 8 | Samsung app updates stop; required by Samsung Pay | UAD; W169 |
| com.sec.android.app.billing | Samsung checkout | Payment bridge | Safe | Store purchases | UAD |
| com.sec.spp.push | Samsung Push Service | Push channel for Samsung services | Safe | Samsung app notifications | UAD |
| com.samsung.android.scs | Samsung Core Services | Feature delivery via app updates | Caution | — | UAD |
| com.samsung.android.tadownloader | Trusted-app downloader | Downloads TA updates | Caution (UAD Advanced) | — | UAD |
| com.samsung.android.kidsinstaller / com.sec.android.app.kidshome | Samsung Kids | — | Safe | — | UAD |

#### E. Samsung Cloud / Account / Pass / Pay / Wallet
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.samsung.android.scloud | Samsung Cloud | Cloud sync | Safe | — | UAD; W169 |
| com.samsung.android.scloud.* (sync, auth, backup, quota, proxy.*) | Cloud helpers | — | Safe | — | UAD |
| com.samsung.android.scpm | Cloud Platform Manager | — | Caution | Sound Quality & Effects crashes repeatedly | UAD; W169 |
| com.samsung.android.samsungpass / samsungpassautofill | Samsung Pass | Credential store | Safe (if not used) | lose Pass autofill | UAD; W169 |
| com.samsung.android.spay / spayfw / spaymini | Samsung Pay/Wallet | NFC payment surface | Safe if unused | Wallet stops | UAD; W169 |
| com.samsung.knox.mpos | Knox mPOS (Pay) | — | Caution (UAD Advanced) | — | UAD; W169 |
| com.samsung.android.coldwalletservice | Blockchain Keystore | — | Safe | — | UAD |
| com.samsung.android.dkey | Wallet Digital Key | — | Caution | W169: more background resource use when disabled | W169 |
| com.osp.app.signin | Samsung Account | — | **Keep** | crashes | W169 |
| com.samsung.android.mobileservice | Samsung Experience Service | — | Caution | Samsung account features | UAD |

#### F. SmartThings / Nearby / Quick Share / continuity
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.samsung.android.oneconnect | SmartThings | IoT, BLE/Wi-Fi scanning | Safe | — | UAD |
| com.samsung.android.service.stplatform | SmartThings framework | — | Safe | — | UAD; W169 |
| com.samsung.android.ststub | SmartThings stub | — | Safe | — | UAD |
| com.samsung.android.easysetup | Nearby device scanning | BLE scanning popups | Safe | — | UAD; W169 |
| com.samsung.android.mdx.kit | Quick Share connectivity / MDE framework | Many dangerous perms | Safe | Quick Share, multi-device features | UAD; W169 |
| com.samsung.android.app.sharelive | Quick Share | Inbound file share surface | Safe (or restrict visibility instead) | — | UAD; W169 |
| com.samsung.android.aware.service | Quick Share agent (Wi-Fi Direct) | — | Caution | — | UAD; W169 |
| com.samsung.android.mydevice | Devices on Quick Panel | — | Caution | — | UAD; W169 |
| com.samsung.android.allshare.service.mediashare / com.sec.android.allshare.service.* | AllShare / Smart View | Casting | Safe | — | UAD |
| com.samsung.android.smartmirroring | Smart View | Casting | Caution | — | UAD |
| com.samsung.android.mcfds | Continuity Service | — | Safe | — | UAD |
| com.samsung.android.mcfserver | Multi Connectivity | — | Caution | — | UAD |
| com.samsung.android.galaxycontinuity | Samsung Flow | — | Safe | — | UAD |
| com.samsung.android.privateshare | Private Share | — | Safe | — | UAD |
| com.samsung.android.mdecservice | Call & text on other devices | — | Safe | — | UAD |
| com.samsung.android.app.watchmanagerstub / watchmanager | Galaxy Wearable | — | Safe | watch pairing | UAD |

#### G. Misc Samsung bloat
| Package | What it is | Rating | Breakage | Source |
|---|---|---|---|---|
| com.sec.android.app.sbrowser | Samsung Internet | Safe | — | UAD |
| com.sec.android.app.chromecustomizations | Chrome homepage customisation | Safe | — | UAD |
| com.sec.android.daemonapp | Weather/finance daemon | Safe | weather widget | UAD |
| com.samsung.android.app.notes | Notes | Safe | — | UAD |
| com.samsung.android.calendar | Calendar | Caution | — | UAD |
| com.sec.android.app.ocr | Optical Read | Safe | — | UAD |
| com.sec.android.app.vepreload | Video editor | Caution | — | UAD |
| com.samsung.android.app.ledcoverdream | LED cover | Safe | — | UAD |
| com.samsung.android.hmt.vrsvc, com.samsung.android.app.vrsetupwizardstub | Gear VR | Safe | — | UAD |
| com.samsung.android.themestore / themecenter | Themes | Caution | theming breaks | UAD |
| com.samsung.android.dynamiclock | Dynamic lock screen | Caution | — | UAD |
| com.samsung.android.forest | Digital Wellbeing (Samsung) | Caution | — | UAD |
| com.samsung.android.da.daagent | Dual Messenger | Safe | — | UAD |
| com.samsung.android.sdm.config | Deskphone manager config | Safe | — | UAD |
| com.samsung.android.shortcutbackupservice | Shortcut backup | Safe | — | UAD |
| com.samsung.android.smartswitchassistant, com.sec.android.easyMover(.Agent) | Smart Switch | Safe | transfers | UAD |
| com.samsung.android.networkdiagnostic, com.samsung.android.wifinetworkdiagnostics | Network diagnostics | Safe | — | UAD |
| com.sec.android.app.hwmoduletest | *#0*# test menu | Safe | — | UAD |
| com.samsung.android.vtcamerasettings | Video call effects | Safe | — | UAD |
| com.samsung.android.authfw | Auth framework | Safe (UAD) | — | UAD |
| com.samsung.android.app.galaxyfinder | Finder search | Caution | — | UAD |
| com.samsung.android.service.health | Health Platform | Caution | Samsung Health | UAD |
| com.samsung.android.fast | Secure Wi-Fi (McAfee VPN) | Safe | — | UAD |
| com.samsung.android.wifi.ai | Wi-Fi AI | Caution | — | UAD |

#### H. Google telemetry / ads
| Package | What it is | Relevance | Rating | Breakage | Source |
|---|---|---|---|---|---|
| com.google.android.adservices.api | Privacy Sandbox ad services | Ad topics/attribution | Safe | — | UAD |
| com.google.android.feedback | Crash feedback sender | Telemetry | Safe | crash dialog still shows | UAD |
| com.google.android.gms.location.history | Location History stub | Empty stub | Safe | — | UAD |
| com.google.android.partnersetup | Partner setup | — | Caution | — | UAD |
| com.google.android.apps.restore | Restore wizard | Runs on boot | Safe | only needed at restore | UAD |
| com.android.hotwordenrollment.okgoogle | "OK Google" | Always-listening | Safe | — | UAD |
| com.google.android.apps.tachyon | Duo/Meet | — | Safe | — | UAD |
| com.google.android.apps.wellbeing | Digital Wellbeing | Usage tracking | Caution | — | UAD |
| com.google.android.apps.turbo | Device Health Services | — | **Unsafe** | breaks battery settings | UAD |
| com.google.android.configupdater | Cert pins / config updates | — | **Unsafe** | security data updates stop | UAD |
| com.google.android.gms / gsf | Play Services / GSF | — | **Never** | — | UAD (Expert) |
| com.android.printspooler / com.android.bips | Print | — | Unsafe | Settings crash / connection prefs submenu breaks | UAD |
| com.android.egg | Easter egg | Safe | — | UAD |

#### I. Carrier
| Package | Rating | Source |
|---|---|---|
| com.sec.sprint.wfcstub, com.samsung.sprint.chameleon | Safe (Sprint/T-Mo only) | UAD |
| com.sec.ims.android, com.samsung.commonimsservice, com.samsung.ims.smk | **Unsafe for carriers** — VoLTE/IMS (UAD Advanced) | UAD |

#### J. Keep — Device Care & security
| Package | Why keep | Source |
|---|---|---|
| com.samsung.android.lool | Device Care (UAD Advanced; old telemetry suspicion revisited) | UAD |
| com.samsung.android.sm.devicesecurity | McAfee AV in Device Care — UAD Advanced; keep for security posture | UAD |
| com.samsung.android.server.wifi.mobilewips | Wi-Fi intrusion detection | UAD |
| com.samsung.android.privacydashboard | Privacy dashboard | UAD |

## Hard deny list (never disable)

### Takeaway
Do not disable Knox core, Auto Blocker, kgclient, FMM, OTA, setup wizards, SystemUI, Play Services; several cause lockout or crashes.

### Cited Findings
- com.samsung.android.kgclient — removal locks you out with a persistent full-screen overlay until factory reset — [UAD](https://raw.githubusercontent.com/Universal-Debloater-Alliance/universal-android-debloater-next-generation/main/resources/assets/uad_lists.json)
- com.samsung.ucs.agent.boot — UAD Unsafe (Knox boot verification) — UAD
- com.samsung.knox.keychain — UAD Unsafe — UAD
- com.samsung.android.mtp — UAD Unsafe — UAD
- com.samsung.android.rampart — Auto Blocker; UAD says safe to remove but it is a security control (blocks sideloads/USB commands) — keep for hardening — UAD
- com.samsung.android.knox.* (attestation, containercore, kpecore, zt.framework), com.samsung.knox.securefolder — keep (UAD rates several Recommended, but they underpin Knox/Secure Folder) — UAD; W169
- com.samsung.android.sm.devicesecurity(.tcm) — keep — UAD
- com.samsung.android.fmm — "may cause crashes" on One UI 8 — [W169](https://github.com/Willie169/Samsung-Android-Debloat-List)
- com.wssyncmldm + com.sec.android.soagent — OTA; UAD Expert, "Required on Samsung Smartphones for OTA" — UAD
- com.sec.android.app.SecSetupWizard, com.google.android.setupwizard — UAD Advanced — UAD
- com.android.systemui, com.samsung.android.app.smartcapture (One UI Home crashes w/ scrcpy), com.samsung.android.honeyboard, com.samsung.android.wifi.softap.resources (mobile data/hotspot fail), com.sec.location.nsflp2 (GPS), com.osp.app.signin, com.sec.android.diagmonagent — [W169](https://github.com/Willie169/Samsung-Android-Debloat-List); UAD
- com.google.android.gms, com.google.android.gsf, com.google.android.configupdater, com.google.android.apps.turbo — UAD

### Inferences
- For diagnostics, the Settings toggle ("Send diagnostic data") is the safer control than disabling diagmonagent — per [DISA STIG via Tenable](https://tenable.com/audits/items/DISA_STIG_Samsung_Android_7_with_Knox_2.x_v1r1-AirWatch.audit:3773c423342cefc82edf13ee94f3a46a).
- Disabled packages may re-enable after OTA updates; W169 advises re-applying after reboots/updates.
- Recovery: `pm enable <pkg>` or `cmd package install-existing --user 0 <pkg>` — per [DroidWin](https://droidwin.com/debloat-remove-bloatware-from-samsung-devices-via-adb/).

### Gaps
- com.sec.android.diagnosticinfo, com.sec.android.app.diagnosticinfo, com.rsupport.rs.activity.samsung, com.samsung.sree (Global Goals), com.samsung.android.tvplus: not found in UAD/W169 — UNVERIFIED.
- No primary-source One UI 8-specific breakage reports for rubin, dqagent, dbsc, klmsagent beyond UAD notes; XDA and r/galaxys24 threads and Canta presets were not fetched (tool budget).
- Package presence varies by region/carrier/CSC; validate with `pm list packages -s` on the target device before applying.
