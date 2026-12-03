# 0015. Feature catalogue for v1

Status: Accepted · Date: 2026-12-01

## Context
The research report [Android security toggle catalogue](../../reports/Android%20security%20toggle%20catalogue.md) lists about 150 controls. About 40 of them can be set without root; the rest are audit-only or Settings-only. This ADR fixes what ships in v1, grouped by category. The exact keys and commands come from the report, and each becomes one catalogue entry (ADR 0005).

Tier key: **N** = none, **W** = WRITE_SECURE_SETTINGS, **S** = Shizuku, **UI** = Settings screen the user confirms.

## Decision: v1 categories and controls

**1. Bundles (one-tap presets)**
- Recommended, Maximum, Privacy, Debloat (safe), Stop background scanning (was "Radios off when idle"). Each one shows the list of changes before it applies them.

**2. Samsung protections (UI)**
- Auto Blocker on, with Maximum restrictions.
- Theft protection: Theft detection lock, Offline device lock, Identity check with trusted places, and Remote lock.
- Secure lock settings: Lock network and security, and Auto factory reset after 15 failed unlocks.
- Maintenance mode guidance.
- Message Guard, as shown in the Auto Blocker list.
- Secure Folder present (audit only).

**3. Android protections (UI or N)**
- Advanced Protection on, if it is available on the device.
- Google Play Protect scanning on.
- Find My Mobile / Find Hub set up.
- Android 16 mobile network security alerts.
- Process data only on device (Galaxy AI).

**4. Lock screen (W, UI)**
- Lock screen notifications hide sensitive content.
- Show password characters off.
- Smart Lock / trust agents audit.
- Lock after screen timeout ≤ 30 s.
- Lockdown option on the power menu.
- Biometrics class audit, with face unlock flagged as weak.

**5. Debug and install surface (W, S, UI)**
- Developer options off: shown as the user's final step.
- USB debugging off: user's final step.
- Wireless debugging off.
- Verify apps over USB on.
- Install unknown apps: audit every app that holds it, and revoke (S).
- USB default mode: no data transfer.

**6. Per-app permissions (S)**
- Audit apps holding camera, mic, location, contacts, SMS, call log, body sensors, nearby devices, clipboard read, overlay (SYSTEM_ALERT_WINDOW), write settings, usage access, device admin, accessibility, notification listener, VPN, and install packages.
- Per-app toggles:
  - Revoke a permission and lock it (`pm revoke` with user-fixed flags).
  - Block background running (`RUN_ANY_IN_BACKGROUND ignore`).
  - Block background data (`netpolicy`).
  - Pause the app if unused (hibernation).
- Accessibility and notification-listener access can only be removed, never granted.

**7. Sensors and telemetry (W, S, UI)**
- Global mic and camera kill switches (`cmd sensor_privacy`).
- Clipboard access notifications on.
- Send diagnostic data off (UI).
- Customization Service off and its data deleted (UI).
- Improve Google services and usage diagnostics off (UI).
- Ads ID deleted (UI).

**8. Radios and Wi-Fi (S, W, UI)**
- 2G off (UI).
- Null-cipher (unencrypted) cellular connections blocked (UI, if present).
- Wi-Fi scanning off.
- Bluetooth scanning off.
- Wi-Fi off when idle (S).
- Bluetooth off when idle (S).
- NFC off (S).
- UWB off.
- Auto-connect to open Wi-Fi off.
- Hotspot 2.0 / Passpoint off.
- Per-network MAC randomization on.
- Quick Share set to contacts only or off (UI).
- Nearby device scanning off.
- Wi-Fi calling and RCS audit.

**9. DNS, VPN and time (W, UI)**
- Lint: Private DNS conflicts with a VPN's DNS (RethinkDNS). Recommend Private DNS off or automatic, plus always-on VPN with "Block connections without VPN".
- Always-on VPN audit.
- Captive portal check routed to a privacy-respecting endpoint, or off (W).
- NTP server audit.
- Export blocklists for RethinkDNS: Hagezi Pro, TIF, and the Samsung native list, keeping `*.ospserver.net` and `fota-apis.samsungdm.com` reachable.

**10. Debloat and telemetry packages (S)**
- About 20 packages rated Safe in the report, toggled with `pm disable-user` and reverted with `pm enable`:
  - Samsung telemetry and profiling: rubin, dbsc, svcagent, knox analytics uploader, intelligenceservice2, dsms.
  - Ad and promo agents: ipsgeofence, omcagent, mapsagent, Samsung Free.
  - Bixby, AR and game packages.
  - Meta preinstalls: appmanager, services, system.
  - Google adservices and feedback.
- Caution packages sit behind "Show advanced", with a warning about what they break.
- Packages that exist differ by region and carrier, so the list is filtered by `pm list packages -s`.

**11. Accounts (UI, audit)**
- Google: 2-Step Verification, passkeys, Gemini Apps Activity off or auto-delete, Web & App Activity auto-delete, Location History off, and the Find Hub network setting.
- Samsung: two-step verification, Enhanced Data Protection (understand recovery code risk), Customization Service off.

**12. Reference benchmarks (info)**
- Map controls to DISA STIG KNOX-15 rule IDs where they match, and show the matching rule IDs on the detail screen.

## Consequences
- v1 ships about 110 catalogue entries, of which about 40 are directly toggleable.
- Controls marked `unverified` in the report ship hidden until the device check (ADR 0014) verifies them.
- New controls go through the data flow in ADR 0005, with no further ADR needed.

## Update (platform coverage M7, 2026-12-03)
Added (16 controls, JSON only):
- §7: `privacy.clipboard-access-notice` (`clipboard_show_access_notifications` on).
- Developer integrity: `dev.gpu-debug-app-unset`, `dev.global-proxy-host-unset`, and `adb.disconnect-on-revoke` (unverified, Android 16+; its copy warns that revoking also stops Shizuku).
- Radios: `radio.captive-portal-https-default`, `radio.captive-portal-http-default`, `radio.captive-portal-https`; `radio.wifi-direct-name` and `radio.airplane-toggleable` are audit-only (`info`).
- Lock screen: `lock.otp-redaction-wifi` (unverified, Android 16+, namespace not confirmed).
- One UI 8.5 Theft protection: `samsung.theft.failed-auth-lock` and `samsung.theft.security-delay`, deep link plus self-report until their keys are found (ADR 0011).
- §10 Caution packages: `pkg.caution.dqagent`, `.aware`, `.mcfserver`, `.wellbeing`, with `risk: high`. A `package` control with `risk: high` is "advanced": it is listed only with the new **Show advanced controls** setting on (`show_advanced`, off by default, ADR 0018), and `Catalogue.validate` rejects a bundle that includes one. No schema change.

Left out on purpose:
- `com.samsung.android.scpm`: already on the deny list (crash loop when disabled).
- `com.samsung.klmsagent`: Knox licensing. Disabling it breaks Secure Folder, Samsung Pass and Health, which a hardening app shouldn't trade away.
- Changing `captive_portal_mode`: turning detection off breaks hotel and café Wi-Fi sign-in. Only a changed address is fixed.
- Limiting `airplane_mode_toggleable_radios` and renaming the Wi-Fi Direct device: shown, not written, because the safe value depends on the user.
- Wi-Fi and Bluetooth radio off through `cmd`, UWB, and the `pm list packages -s` filter: each needs a new shell verb (M8+). Whether the S24 FE has UWB is still unconfirmed.
- The "Proximity" debloat group: rated Safe but removes SmartThings and continuity, so it waits for a device check.
- `mandatory_biometrics`, `advanced_protection_mode`, `aapm_*` and the Private Space lock: they mirror state owned by a system service, so writing them changes nothing. Advanced Protection is already read through its API (Update M1b in ADR 0007).
- STIG KNOX IDs on the detail screen: moved to the backlog by ADR 0016.
