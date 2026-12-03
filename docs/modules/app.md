# Module: app (`:android:app`)

The Android app: Compose UI, navigation, wiring, the app's own settings, app lock, background check, and one product flavor per brand.

## What it owns
- All screens and navigation (Navigation 3, one back stack rooted at Overview).
- Wiring every module together in `AppContainer`. There is no DI framework.
- Loading the catalogue and the brand file from APK assets.
- The app's own settings, the biometric app lock, and the opt-in background check with notifications.
- The manifest: no `INTERNET` permission, `allowBackup="false"`, `WRITE_SECURE_SETTINGS` (granted once over adb, never at install), `HIDE_OVERLAY_WINDOWS`, `POST_NOTIFICATIONS`.
- Brand flavors and release signing (signing comes only from environment variables).

## What it does not own
- Rules and models (`:shared:core`), catalogue parsing (`:shared:catalogue`), apply/undo and history (`:shared:store`).
- Reading or writing settings and running commands (`:android:executors`).
- Talking to Shizuku (`:android:privilege`).

## Depends on / used by
- Depends on: `:shared:catalogue`, `:shared:store`, `:android:privilege`, `:android:executors`; AndroidX core, activity-compose, biometric, WorkManager, Compose (BOM), Navigation 3, lifecycle, `kotlinx-serialization-json`. Tests use JUnit.
- Used by: nothing. It is the application module.
- `minSdk` 30, `compileSdk`/`targetSdk` 36. Application id `com.sams.androidsecurity` plus the brand's suffix.

## Key types and entry points
Package `sams.security.app`.
- `SecurityApplication` builds the `AppContainer` once. `MainActivity` is a `FragmentActivity` (needed by `BiometricPrompt`) and only sets content.
- `di/AppContainer`: catalogue, brand, brand-narrowed bundles, settings, lock state, tier, `ChangeManager`, audit.
- `data/AuditRepository` runs the audit and exposes it as a `StateFlow`. `data/SettingsRepository` stores app settings in the `settings` SharedPreferences file and applies brand locks.
- `ui/navigation`: `Route` (one `@Serializable` case per screen), `Navigator`, `DeepLinks` (`hardening://control/<id>`, `hardening://category/<id>`; unknown ids open Overview).
- `ui/screens/<feature>`: overview, category, control, bundle, domainlist, review, auditlog (Audit log), applog (App log), setup, settings, lock, about. Each has a ViewModel and a `UiState`.
- `ui/screens/setup`: `SetupFlow` (pure: which wizard step to show from live access state, Overview's access banner, Shizuku status text), `SetupWizardScreen` (`Route.SetupWizard(needsShizuku, welcome)`, first run and every "Set up access" button) and `SetupScreen` (`Route.Setup`, the access status page). Both share `SetupViewModel` and `SetupLinks`, which opens Shizuku, Play or Settings after giving the lock its grace.
- `ui/catalogue`: `ItemUi` (sealed, one case per mechanism), `CatalogueMapper` and `CatalogueItemRow`. A new mechanism won't compile until the row handles it.
- `ui/components`: shared rows and `StatusDefaults`; `ChangeGate` asks again before changes when the lock is on.
- `data/AuditReport`: the Markdown report (statuses, no values). `ui/screens/settings/DataActions`: export, import and report through the system file picker; an import is held in `AppContainer.importedProfile` and previewed as `Route.BundlePreview("imported-profile")`.
- `security/Biometrics`, `work/BackgroundCheckWorker` (unique periodic job, reads only), `work/Notifier`.

## Brand flavors
At configuration time the Gradle file reads every `catalogue/brands/*.json` and creates a flavor named after its `id` (dimension `brand`). It checks the id, `appName` and `applicationIdSuffix`, and fails if two brands share a suffix. Build one brand with, for example, `:android:app:assembleDefaultRelease`.

## How to test
```sh
./gradlew :android:app:testDefaultDebugUnitTest
```
A flavor is needed because every build variant has one. Unit tests cover deep links, screen state mapping (overview, category, control detail, settings, bundle preview) and the setup steps (`SetupFlowTest`).

## Related ADRs
- [0004 Module structure](../decisions/0004-module-structure.md)
- [0008 White-labelling](../decisions/0008-white-labelling.md)
- [0010 App self-security and deny list](../decisions/0010-app-self-security-and-deny-list.md)
- [0017 UI architecture and navigation](../decisions/0017-ui-architecture-and-navigation.md)
- [0018 App settings and onboarding](../decisions/0018-app-settings-and-onboarding.md)
