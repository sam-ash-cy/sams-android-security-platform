# 0003. Tech stack: Kotlin Multiplatform core, native UI shells

Status: Accepted · Date: 2026-12-01

## Context
Android comes first, with iOS possible later. On iOS an app cannot change system settings: there is no shell and no WRITE_SECURE_SETTINGS. It can only audit what public APIs expose, link to Settings and offer configuration profiles. So the parts worth sharing are the **catalogue, models, rules engine, store and reporting**. The executors can't be shared.

Options considered:
- **Flutter or React Native:** gives a cross-platform UI, but the Android executors (Shizuku binder, `Settings.Global`, `PackageManager`) would still be native plugins. It also adds an extra runtime, a bigger APK and more attack surface.
- **Native Android only:** the simplest option today, but iOS would need a full rewrite.
- **Kotlin Multiplatform (KMP):** shared Kotlin for the catalogue, models, engine and store, with platform code only for executors and UI.

## Decision
- **Language:** Kotlin 2.x.
- **Shared core:** KMP `commonMain`, targeting `androidTarget` now. Add `iosArm64` and `iosSimulatorArm64` when iOS work starts.
- **Android UI:** Jetpack Compose with Material 3, using the monochrome theme (ADR 0009).
- **iOS UI:** a SwiftUI shell calling the shared framework is the default plan. Compose Multiplatform is the alternative, to be evaluated then (ADR 0012).
- **Build:** Gradle Kotlin DSL, a version catalog at `gradle/libs.versions.toml`, and JDK 17.
- **Android SDK levels:** minSdk 30 (Android 11, the first with wireless ADB pairing), and targetSdk and compileSdk 36 (Android 16).
- **Libraries (kept minimal):**
  - kotlinx-serialization for the catalogue JSON.
  - kotlinx-coroutines.
  - Shizuku-API (MIT), in `:android:privilege` only.
  - No DI framework (use constructor injection), no networking library and no analytics SDK.
- **Dependency approval:** each new dependency needs the owner's approval and a line in this ADR.

## Consequences
- The catalogue and engine are written once and unit-tested on the JVM.
- Platform code stays thin: executors plus UI.
- Building for iOS needs macOS and Xcode, but that isn't required until ADR 0012 starts.

## Update (M0)
- The shared modules (`shared/core`, `shared/catalogue`, `shared/store`) declare only a `jvm()` target for now, and the Android modules consume it. Add `androidTarget` or iOS targets when a module needs platform APIs (ADR 0012).
- Packages are `sams.security.*`; the application id is `app.id` in `gradle.properties` (`com.sams.androidsecurity`). Personal or brand names go only in brand files (ADR 0013).
- Build, test and emulator commands: `tools/manage-android-app.ps1 help`.
