# Catalogue data (`catalogue/`)

The controls, bundles, domain lists and brands, as JSON. Code implements only the mechanism types; everything else is data.

## What it owns / does not own
- Owns: what each control reads and writes, its tier, risk, confidence and explanation; the bundle presets; the domain list; the brand files.
- Does not own: parsing and validation (`:shared:catalogue`), the deny list and shell verbs (`:shared:core`). A control can only name an allowlisted verb, never a command.
- The whole folder is packed into the APK's assets by `:android:app`, so it is signed with the app and never loaded from external storage (ADR 0010).

## Layout
| Folder | Contents |
|---|---|
| `controls/` | One file per category: `{ "category", "title", "controls": [...] }`. 10 files. |
| `bundles/` | One preset per file: `{ "id", "title", "summary", "controls": [ids] }`. |
| `lists/` | Domain lists for DNS or firewall apps: `id`, `title`, `summary`, `block`, `allow`, `providerLists`, `privateDns`, `sources`. |
| `brands/` | One white-label config per file. Each becomes a Gradle product flavor. |
| `schema/` | `control.schema.json`, the JSON Schema for a control file. |

## Control fields
Required: `id`, `title`, `summary`, `category`, `mechanism`, `tier`, `risk`, `confidence`. `RepoCatalogueTest` also requires `details`, `pros` and `cons` on every control.

| Field | Meaning |
|---|---|
| `id` | Lowercase, dot or dash separated, e.g. `dev.options.audit`. Must be unique. |
| `category` | Must equal the file's `category`. |
| `mechanism` | `{ "type": ... }`: `setting` (`namespace`, `key`), `shell` (`verb`, `args`), `appop` (`op`, `pkg?`), `permission` (`permission`, `pkg?`), `package` (`pkg`), `netpolicy` (`pkg?`), `intent` (`action` or `component`), `info` (`source?`), `domain-list` (`list`). |
| `hardened` | Target value. Alternatives split by `\|`; each is `<=N`, `>=N` or an exact string. |
| `default` | Value Android uses when the key is unset, so it can still be scored. |
| `tier` | `none`, `write_secure_settings`, `shizuku`, `settings_ui`. |
| `risk` | `low`, `medium`, `high`. |
| `confidence` | `verified`, `partial`, `unverified`. |
| `fallback` | A mechanism (usually `intent`) used when the tier is missing. |
| `details`, `pros`, `cons`, `breaks` | Plain-language explanation shown to the user. |
| `labels`, `unit` (`ms`), `options` | How values are shown, and values the user may pick (each must satisfy `hardened`). |
| `requires` | Hardware feature, e.g. `android.hardware.nfc`. |
| `platforms`, `oem`, `minOs`, `maxOs` | Filters. Defaults: `android`, `any`, 30, none. |
| `sources`, `revert` | Where the facts came from; revert strategy (default `snapshot`). |

## Counts (checked with a script on 2026-12-03)
- 180 controls in 10 categories: accounts 8, android-protections 8, app-permissions 30, debloat 25, debug-install 20, dns-vpn-time 9, lock-screen 18, radios-wifi 23, samsung-protections 19, sensors-telemetry 20.
- By tier: `settings_ui` 66, `shizuku` 56, `write_secure_settings` 42, `none` 16.
- By confidence: `verified` 94, `partial` 77, `unverified` 9. Unverified controls are hidden unless the user turns on "Show experimental controls" in Settings.
- 4 "advanced" controls: a `package` control with `risk: high` (the Caution debloat packages). They are hidden unless the user turns on "Show advanced controls", and no bundle may include one.
- 5 bundles: `recommended` 22, `maximum` 56, `privacy` 17, `debloat-safe` 21, `radios-off` 12.
- 1 domain list: `samsung-native-pro-tif`.
- 1 brand: `default`. Add a file here to add a brand.

## How to add a control (JSON only, no Kotlin)
1. Add an object to `controls/<category>.json`. Use an existing mechanism type.
2. Fill the required fields plus `details`, `pros`, `cons` and `sources`.
3. Pick the honest tier. `shizuku` can't be used with `intent` or `info`.
4. Use `unverified` until someone has checked it on a real phone. Bundles reject `unverified` controls.
5. For `info.source`, use `setting:<global|secure|system>:<key>` or a fact in `Evaluator.knownFacts`.
6. Run `./gradlew :shared:catalogue:jvmTest`. It fails on deny-list hits, unknown fields, bad ids and the other rules in [catalogue](catalogue.md).

A new mechanism type, verb or fact does need Kotlin in `:shared:core` and the app.

For Samsung keys and Settings screens, follow [tools/on-device-runbook.md](../../tools/on-device-runbook.md). New finds go in as `confidence: partial`.

## Brands
`brands/<id>.json` fields: `id` (must match the file name), `appName`, `applicationIdSuffix` (appended to `com.sams.androidsecurity`), `hiddenCategories`, `hiddenControls`, `defaultBundle`, `accent` (`light` and `dark` `#RRGGBB`), `settings` (`defaults`, `locked`, `hidden`). The app's Gradle file turns each into a flavor, so adding a brand needs no code. `RepoCatalogueTest.everyBrandIsValid` checks every brand.

## Related ADRs
- [0005 Control catalogue as data](../decisions/0005-control-catalogue-as-data.md)
- [0008 White-labelling](../decisions/0008-white-labelling.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)
- [0011 Samsung key discovery](../decisions/0011-samsung-key-discovery.md)
- [0018 App settings and onboarding](../decisions/0018-app-settings-and-onboarding.md)

Note: no code or CI step reads `schema/control.schema.json`. The real check is strict parsing plus `Catalogue.validate()` and `RepoCatalogueTest`.
