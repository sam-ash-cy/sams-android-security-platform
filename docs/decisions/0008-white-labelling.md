# 0008. White-labelling

Status: Accepted · Date: 2026-12-01

## Context
The app must ship under other brands (for example a security consultancy or an MSP) without forking the code. Each brand may also want its own default bundle or a narrower catalogue.

## Decision
A brand is configuration only: `catalogue/brands/<brand>.json` plus an asset folder.

```json
{
  "id": "default",
  "appName": "Hardening",
  "applicationId": "io.github.samashcy.hardening",
  "theme": { "mode": "system", "accent": null, "fontFamily": "system" },
  "icon": "brands/default/icon.svg",
  "defaultBundle": "recommended",
  "enabledCategories": ["all"],
  "hiddenControls": [],
  "extraControls": "brands/default/controls/",
  "supportUrl": null,
  "about": "brands/default/about.md"
}
```

- **Android:** one Gradle product flavor per brand, generated from the brand JSON, which sets `applicationId`, `app_name`, the launcher icon and the bundled brand file. Build one brand with `./gradlew :android:app:assemble<Brand>Release`.
- **iOS (later):** one Xcode target or xcconfig per brand, reading the same JSON.
- **Theme:** the default stays strictly monochrome (ADR 0009). A brand may set a single accent colour, used only for state, never for gradients.
- **Controls:** a brand may hide controls or add extra ones, but can never override the deny list (ADR 0010).
- **Strings:** all user-facing text lives in resources and the catalogue, never hard-coded, which keeps localisation and rebranding a data change.

## Consequences
- Adding a brand takes a JSON file and an icon, with no code changes.
- CI builds every brand in `catalogue/brands/` to catch broken configs.
- Each brand must be signed with its own key (ADR 0013).

## Update (M6, 2026-12-02)
As built, the brand file is smaller than the sketch above: `id`, `appName`, `applicationIdSuffix` (appended to `app.id` in `gradle.properties`), `hiddenCategories`, `hiddenControls`, `defaultBundle` and an optional `accent` with a light and a dark `#RRGGBB` value. The accent replaces only the Material `primary` colour. Launcher icons, `extraControls`, `supportUrl` and `about` are deferred until a brand needs them. Bundles are narrowed to the controls a brand shows, and a bundle left empty is hidden. The flavor name is the brand id, so `assembleSampleRelease` builds the `sample` brand.

## Update (platform coverage M3a, 2026-12-03)
- Brands may add an optional `settings` block (`defaults`, `locked`, `hidden`) for the app's own Settings page. A brand may raise security defaults but never lower them, and the version, no-telemetry, Reset and access rows can't be hidden. The rules and the CI check are in ADR 0018.

## Update (platform coverage M5, 2026-12-03)
- The app's own copy moves to `android/app/src/main/res/values/strings.xml`, named `<screen or component>_<what>` (`action_*` for shared buttons). `app_name` stays a per-brand `resValue`.
- Composables use `stringResource`. ViewModels and mappers return `UiText` (`ui/UiText.kt`): a string or plural resource with arguments, resolved in the UI, so unit tests check the resource chosen rather than English wording. `UiText.Raw` is only for text that isn't the app's copy: catalogue titles and details, values read from the phone, and Android's own error messages.
- Still English-only in Kotlin: catalogue JSON text, reasons built in `:shared:*` (evaluator, bundle planner, change results), and App log entries, which are stored as written. Each needs its own change to localise.
- Done in batches of 20 files or fewer; the foundation (`UiText`, page states, access labels) comes first.
- Result (2026-12-03): about 380 strings and plurals in `strings.xml` across four commits. Also left in English: `AuditLoad.Failed` messages from `AuditRepository` (shown on error pages) and the restore-point label already saved in history. Test plan: `docs/test-plans/m5-strings.md`.

## Update (release 1.0.0, 2026-12-03)

The `sample` brand (Device Guard) was removed before 1.0.0. The release ships only the `default` brand, so CI needs only the `DEFAULT_*` signing secrets. The brand format is unchanged; `docs/development.md` keeps an example of a second brand.
