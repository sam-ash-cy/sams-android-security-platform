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
As built, the brand file is smaller than the sketch above: `id`, `appName`, `applicationIdSuffix` (appended to `org.hardening.app`), `hiddenCategories`, `hiddenControls`, `defaultBundle` and an optional `accent` with a light and a dark `#RRGGBB` value. The accent replaces only the Material `primary` colour. Launcher icons, `extraControls`, `supportUrl` and `about` are deferred until a brand needs them. Bundles are narrowed to the controls a brand shows, and a bundle left empty is hidden. The flavor name is the brand id, so `assembleSampleRelease` builds the `sample` brand.

## Update (platform coverage M3a, 2026-12-03)
- Brands may add an optional `settings` block (`defaults`, `locked`, `hidden`) for the app's own Settings page. A brand may raise security defaults but never lower them, and the version, no-telemetry, Reset and access rows can't be hidden. The rules and the CI check are in ADR 0018.
