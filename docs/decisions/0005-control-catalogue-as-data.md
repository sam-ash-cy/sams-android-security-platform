# 0005. Control catalogue as data

Status: Accepted · Date: 2026-12-01

## Context
The research catalogue holds about 150 controls spread across settings keys, shell commands, appops, permissions, packages, Settings deep links and domains. Hard-coding each one as a class would slow expansion, complicate white-labelling and block reuse on iOS.

## Decision
Controls are declarative JSON files in `catalogue/controls/<category>.json`, validated in CI against `catalogue/schema/control.schema.json`. Code implements only the **mechanism types**.

```json
{
  "id": "adb.wireless.off",
  "title": "Wireless debugging off",
  "summary": "Closes the network ADB port.",
  "category": "debug-install",
  "platforms": ["android"],
  "oem": ["any"],
  "minOs": 30,
  "mechanism": { "type": "setting", "namespace": "global", "key": "adb_wifi_enabled" },
  "hardened": "0",
  "tier": "write_secure_settings",
  "risk": "low",
  "breaks": "Wireless ADB and Shizuku over wireless until re-enabled.",
  "revert": "snapshot",
  "confidence": "verified",
  "fallback": { "type": "intent", "action": "android.settings.APPLICATION_DEVELOPMENT_SETTINGS" },
  "sources": ["AOSP Settings.java android16-release"]
}
```

Mechanism types for v1:

| type | What it does |
|------|--------------|
| `setting` | Reads or writes a global, secure or system key |
| `shell` | Runs an allowlisted read command and an allowlisted write command, then parses the output |
| `appop` | Sets an app-op mode for a package (`cmd appops`) |
| `permission` | `pm revoke` with user-fixed flags |
| `package` | `pm disable-user --user 0` / `pm enable` |
| `netpolicy` | Restricts background data for a uid |
| `intent` | Opens a Settings screen; the user confirms the change (Settings-only controls) |
| `info` | Audit only, with no toggle |
| `domain-list` | Exports a list for RethinkDNS or another DNS/firewall app |

Enums:
- `tier`: `none`, `write_secure_settings`, `shizuku`, `settings_ui`.
- `risk`: `low`, `medium`, `high`.
- `confidence`: `verified`, `partial`, `unverified`.

Controls marked `unverified` are hidden unless the user turns on "Show experimental".

**Bundles** in `catalogue/bundles/` are named lists of control ids, for example `recommended`, `maximum`, `privacy`, `debloat-safe` and `radios-off`.

## Consequences
- A new control is a data-only PR that can be reviewed without reading Kotlin.
- iOS reuses the same files, filtered by `platforms`.
- Shell mechanisms reference verbs from a fixed allowlist (ADR 0010), so catalogue data can never inject arbitrary commands.

## Amendment (M1)
- Controls may carry `default`: the value the platform uses when the key is unset, so an unset key can still be scored.
- `info.source` is restricted to `setting:<global|secure|system>:<key>` (read-only, used for keys on the deny list such as `adb_enabled`) or a fact named in `Evaluator.knownFacts` (`keyguard:secure`, `build:security_patch_age_days`). `Catalogue.validate()` rejects anything else.
- Controls may carry `labels`: readable names for raw values (`{"0": "Off", "2": "Strict"}`), shown instead of the raw value. Without it, a control whose `hardened` is `0` or `1` shows On/Off.
- `hardened` grammar: alternatives split by `|`, each `<=N`, `>=N` or an exact string (empty allowed).
- Read-only audit statuses: PASS, FAIL, UNKNOWN (unset or needs more privilege), MANUAL (Settings-only, user checks), INFO (audit only, no hardened value). The score is pass / (pass + fail).
- M1 ships the full v1 catalogue (169 entries, ten category files) rather than the 30 the roadmap named; entries needing Shizuku show UNKNOWN until M3.

## Update (M5)
- Bundles live in `catalogue/bundles/`: `recommended`, `maximum`, `privacy`, `debloat-safe` and `radios-off`. `Catalogue.validate()` rejects unknown, duplicate or `unverified` controls in a bundle; Recommended changes nothing high-risk, and Maximum contains Recommended.
- Domain lists live in `catalogue/lists/<id>.json` (`DomainListFile`: block, allow, provider list names, Private DNS hostnames). Every domain must match a strict hostname pattern, and no block entry may cover an allow entry (for example `*.samsungdm.com` would break `fota-apis.samsungdm.com`). A `domain-list` control must name a shipped list.