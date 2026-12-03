# Building, brands and releases

For developers. If you only want to use the app, see the [README](../README.md).

## Requirements

Versions live in the Gradle files (`gradle/libs.versions.toml` and the module build files). Check there if this table looks out of date.

| Tool | Version |
|------|---------|
| JDK | 17 |
| Android Gradle Plugin | 8.13.0 |
| Kotlin | 2.2.21 |
| Min SDK | 30 (Android 11) |
| Target and compile SDK | 36 |

You also need the Android SDK, found through `ANDROID_HOME` or `local.properties`.

## Modules

Shared logic is Kotlin Multiplatform. Only the `jvm()` target is built for now, because iOS has not started ([ADR 0012](decisions/0012-ios-strategy.md)).

| Module | What it does | Doc |
|--------|--------------|-----|
| `:shared:core` | Data model, deny list, shell allowlist | [core](modules/core.md) |
| `:shared:catalogue` | Loads and checks the catalogue | [catalogue](modules/catalogue.md) |
| `:shared:store` | Applies, verifies and reverts changes; snapshots and restore points | [store](modules/store.md) |
| `:android:app` | The Compose app | [app](modules/app.md) |
| `:android:executors` | Reads and writes Android state for each mechanism | [executors](modules/executors.md) |
| `:android:privilege` | Shizuku and access-level detection | [privilege](modules/privilege.md) |
| `catalogue/` (data) | Controls, bundles, lists, brands | [catalogue data](modules/catalogue-data.md) |

Why this split: [ADR 0004](decisions/0004-module-structure.md).

## Build

```bash
./gradlew build
```

This builds every brand and runs lint and all unit tests, including the catalogue and deny-list checks. It is what CI runs.

One brand, debug:

```bash
./gradlew :android:app:assembleDefaultDebug
```

## Test

Unit tests only. There are no instrumented tests yet.

```bash
./gradlew :shared:core:jvmTest :shared:store:jvmTest :shared:catalogue:jvmTest
```

```bash
./gradlew :android:app:testDefaultDebugUnitTest :android:executors:testDebugUnitTest
```

The app task needs a brand in its name (`Default`), because each brand is a product flavor.

Lint:

```bash
./gradlew :android:app:lintDefaultDebug :android:executors:lintDebug
```

On-device checks are in the [test plans](test-plans/) and the [on-device runbook](../tools/on-device-runbook.md).

## Brands (white-label)

Each file in `catalogue/brands/` becomes a Gradle product flavor. The repo ships only `default`; the file below is an example of a second brand. Adding one needs no code change ([ADR 0008](decisions/0008-white-labelling.md)).

```json
{
  "id": "sample",
  "appName": "Device Guard",
  "applicationIdSuffix": ".sample",
  "hiddenCategories": ["debloat", "samsung-protections"],
  "hiddenControls": [],
  "defaultBundle": "privacy",
  "accent": { "light": "#0B5CAD", "dark": "#8EC1F5" }
}
```

| Field | Meaning |
|-------|---------|
| `id` | Flavor name and the release secret prefix |
| `appName` | Name inside the app: titles, lock screen, notifications, reports |
| `launcherName` | Optional shorter name under the home-screen icon; defaults to `appName` |
| `applicationIdSuffix` | Added to `com.sams.androidsecurity`. Must be unique across brands. Empty for the default brand. |
| `hiddenCategories`, `hiddenControls` | Parts of the catalogue this brand doesn't show |
| `defaultBundle` | Bundle suggested first |
| `accent` | Light and dark accent colours |
| `settings` | Optional defaults for the in-app Settings page ([ADR 0018](decisions/0018-app-settings-and-onboarding.md)) |

The build fails if a suffix is malformed or two brands share one.

### Renaming the app

| To change | Edit | Notes |
|-----------|------|-------|
| App name, home-screen label | `catalogue/brands/default.json` (`appName`, `launcherName`) | Nothing else |
| Package ID | `app.id` in `gradle.properties` | A new ID installs as a separate app; existing installs keep their data under the old one |
| Link scheme (`<scheme>://`) | `app.linkScheme` in `gradle.properties` | Read by the manifest and `DeepLinks` |

The Kotlin code packages (`sams.security.*`) are internal and never need to change with the name.

## Releases

Releases are built by CI, never by hand ([ADR 0013](decisions/0013-distribution-and-updates.md)).

1. Move the `Unreleased` notes in [CHANGELOG.md](../CHANGELOG.md) under the new version and date, and merge that to `main`.
2. Push a SemVer tag, for example `v1.0.0` or `v1.0.0-rc1`.
3. CI builds a signed APK for every brand, runs the tests, and checks the v2 and v3 signatures.
4. CI creates a **draft** GitHub release. The owner reviews it and publishes it.

Assets per brand:

- `app-<brand>-release-<tag>.apk`
- `app-<brand>-release-<tag>.apk.sha256`
- `app-<brand>-release-<tag>.cert.txt` (the `apksigner` certificate output)
- `SHA256SUMS.txt` for all APKs

Each brand's signing secrets live in a GitHub Environment named after the brand `id` (for example `default`), so a release job only receives its own brand's secrets:

- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

CI deletes the keystore at the end of the job.

### Version code

The tag sets `versionName`. `versionCode` is worked out from it, so it always rises:

```
major × 10,000,000 + minor × 100,000 + patch × 100 + stage
```

`stage` is the trailing number of a pre-release (`rc2` → 2, capped at 98) and 99 for a final release. So `v1.0.0` always installs over `v1.0.0-rc2`. Local builds use the latest `vX.Y.Z` tag, or `1.0.0` if there is none.

## Tools

| Tool | What it does |
|------|--------------|
| `tools/manage-android-app.ps1` | PowerShell helper. Tasks: `build-app`, `run-tests`, `start-emulator`, `build-and-open`, `test-build-and-open`, `stop-emulator`, `show-logs`, `clean-build`, `list-flavors`, `help`. |
| `tools/settings-diff/` | Finds the settings key behind a toggle: snapshot, flip it, snapshot, diff. ADB only, read-only. |
| `tools/settings-activities/` | Lists Settings activities and their intent actions. ADB only, read-only. |
| [`tools/on-device-runbook.md`](../tools/on-device-runbook.md) | How to check controls on a real phone ([ADR 0011](decisions/0011-samsung-key-discovery.md)). |

Each tool under `settings-diff` and `settings-activities` has a `.sh` and a `.ps1` version.

## CI

`.github/workflows/ci.yml` runs on every push. It fails if any source manifest declares `INTERNET`, then runs `./gradlew build`.
