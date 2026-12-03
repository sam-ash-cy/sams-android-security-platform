# Module: catalogue (`:shared:catalogue`)

Parses and validates the catalogue JSON and filters it to the controls a given phone and brand should see.

## What it owns
- Parsing control files, bundles and domain lists into `:shared:core` types.
- Validation rules the JSON schema can't express, plus the deny list.
- Filtering by platform, Android version, OEM, brand and the experimental flag.
- `RepoCatalogueTest`, which loads the real `catalogue/` directory and is the CI gate for catalogue and brand changes.

## What it does not own
- The data itself. That is the top-level `catalogue/` directory (see [catalogue-data](catalogue-data.md)).
- Reading files. Callers pass file contents as strings, so the module stays platform-free. The app reads them from APK assets.
- The model types and the deny list. Those are in `:shared:core`.

## Depends on / used by
- Depends on: `:shared:core` (as `api`), `kotlinx-serialization-json`.
- Used by: `:android:app`.
- Kotlin Multiplatform, `jvm()` target only.

## Key types and entry points
Package `sams.security.catalogue`, class `Catalogue`.
- `Catalogue.parse(controlFiles, bundleFiles, listFiles)`: decodes and validates. It throws on any error, so the app never runs with a broken catalogue.
- `Catalogue.json`: the shared decoder. `ignoreUnknownKeys = false`, so an unknown or misspelt field fails to parse.
- `validate()`: returns a list of errors. It checks:
  - ids are unique and match `^[a-z0-9]+([.-][a-z0-9]+)*$`;
  - each control's `category` matches its file;
  - title and summary are not blank;
  - no control breaks the deny list (`DenyList.violation`);
  - `info.source` is a known setting or fact (`Evaluator.isKnownInfoSource`);
  - bundles are unique, non-empty, have no duplicates or unknown ids, and contain no `unverified` controls;
  - domain lists pass `DomainRules.validate`, and every `domain-list` control names a shipped list.
- `visible(platform, sdk, oem, brand, showExperimental)`: the controls to show. `unverified` controls are dropped unless `showExperimental` is true.
- `get(id)`, `bundle(id)`, `list(id)`, `controlsOf(bundle)`, `controls`, `files`.

## How to test
```sh
./gradlew :shared:catalogue:jvmTest
```
The `jvmTest` task sets the `catalogueDir` system property to the repo's `catalogue/` folder. `RepoCatalogueTest` then checks, among other things:
- the catalogue is valid and has 10 category files;
- every brand is valid (`everyBrandIsValid`), including its `settings` block;
- every control has `details`, `pros` and `cons`;
- every `option` satisfies `hardened`;
- tier `shizuku` is never used with an `intent` or `info` mechanism;
- Recommended changes nothing high-risk, and Maximum contains Recommended.

## Related ADRs
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0005 Control catalogue as data](../decisions/0005-control-catalogue-as-data.md)
- [0008 White-labelling](../decisions/0008-white-labelling.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)
- [0018 App settings and onboarding](../decisions/0018-app-settings-and-onboarding.md)
