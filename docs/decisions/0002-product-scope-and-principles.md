# 0002. Product scope and principles

Status: Accepted · Date: 2026-12-01

## Context
A hardened phone (Auto Blocker on Maximum, RethinkDNS, Hypatia) still has no single place that shows which security, privacy and attack-surface controls are on, and many of those controls live outside Settings. Existing tools are either debloaters (UAD-NG, Canta) or generic scanners. None audits and toggles the full set.

## Decision
Build a **simple audit-and-toggle app**:
1. **Audit:** read every control in the catalogue and compare its state with the hardened value.
2. **Toggle:** one switch per control.
   - If the app can set the control, it sets it and then checks the result.
   - If the control is Settings-only, the switch opens the exact Settings screen and records the user's confirmation.
3. **Simple setup:** an optional one-time ADB grant or Shizuku unlocks more toggles. Without either, the app still works in read-only mode.

Principles:
- **Offline and private:** no INTERNET permission, no telemetry, no accounts and no analytics.
- **Reversible by default:** every write is snapshotted and can be undone (ADR 0007).
- **Never harm the device:** the hard deny list (ADR 0010) overrides any user request.
- **Honest state:** show Verified, Not verified or Unknown, and never assume a write worked.
- **No root.** Root features are out of scope.
- **Platform-neutral core:** the catalogue and engine must be reusable on iOS (ADR 0003, 0012).
- **White-label ready:** brand is configuration, not code (ADR 0008).

Out of scope for v1:
- Root features.
- MDM or Knox enrollment.
- Malware scanning (Hypatia covers this).
- VPN or firewall (RethinkDNS covers this; the app only exports domain lists for it).

## Consequences
- The app orchestrates existing OS controls rather than replacing them.
- Settings-only controls are shown as first-class items, not hidden.
