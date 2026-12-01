# Prior art and architecture for a Shizuku-based Samsung security audit-and-toggle app

## Shizuku, Dhizuku and how existing apps use them; licences

### Takeaway
Shizuku-API is MIT-licensed. Its newest changelog entry is 13.1.5. It offers two modes: ShizukuBinderWrapper for simple system-service calls, and UserService for running your own AIDL service as shell (uid 2000) or root. Dhizuku (GPL-3) shares Device Owner rights through its own API. Most prior-art apps are GPL or MIT, so copy only from MIT/Apache code unless the new app is GPL.

### Cited Findings
- Newest changelog entry is 13.1.5, which fixes a ShizukuProvider crash on Android 14. Licence MIT. — [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- UserService: started with `bindUserService(UserServiceArgs, ServiceConnection)`. It runs in a separate process as uid 0 or 2000. The service class extends an AIDL Stub, and from v13 a constructor taking a Context is tried first. `tag` identifies the service, and changing `version` replaces the old instance. The process is not killed on unbind, so implement a destroy method that calls System.exit (transaction code 16777115). — [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- ShizukuBinderWrapper forwards Binder calls to system services with ADB or root privileges. It is simpler than UserService but limited to Binder calls. Hidden APIs may need AndroidHiddenApiBypass. — [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- Permission flow: reject pre-v11 (`isPreV11`), then `checkSelfPermission`. If `shouldShowRequestPermissionRationale` is true, the user denied permanently. Otherwise call `requestPermission(code)` and handle the result in a listener. — [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- Sui is a Magisk module, so it needs root and an unlocked bootloader. Since v12.1.0, ShizukuProvider initialises Sui automatically. — [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- Dhizuku shares Device Owner permission with other apps through Dhizuku-API. It is GPL-3. The current README lists Android 8 to 17; an older copy said 5 to 14. — [Dhizuku](https://github.com/iamr0s/Dhizuku); [F-Droid](https://f-droid.org/packages/com.rosan.dhizuku/)
- App Manager is GPLv3+ and reproducible. It has three tiers: no privilege, root/ADB (app ops, permissions, freeze, net policy) and root-only. It uses separate `server`, `libserver` and `hiddenapi` modules. — [AppManager](https://github.com/MuntashirAkon/AppManager)
- InstallWithOptions is MIT. It uses Shizuku for shell-level installs, including bypassing the Android 14 target-SDK limit and downgrades. Hail (app freezing) is listed as GPL-3.0, and Canta (uninstall without root via Shizuku) as LGPL-3.0. — [awesome-shizuku list](https://awesome.ecosyste.ms/lists/timschneeb%2Fawesome-shizuku); [Canta](https://github.com/samolego/Canta)
- System UI Tuner's licence conflicts between sources (MIT vs GPL-3.0). — [awesome-shizuku](https://awesome.ecosyste.ms/lists/timschneeb%2Fawesome-shizuku)
- The Shizuku API is reported as MIT, but there is a dispute over whether redistributing the Shizuku binaries is restricted. — [Neo-Store issue](https://www.github.com/NeoApplications/Neo-Store/issues/102)

### Inferences
- Use ShizukuBinderWrapper for `settings`/IPackageManager/AppOps calls. Move to UserService only when a check needs a shell command or a batch of calls.
- Reuse patterns, not code: App Manager's privilege tiers and Hail's multi-backend design (Shizuku, Dhizuku, root, owner) both fit a `PrivilegeProvider` abstraction.
- Dhizuku is optional and only useful for DevicePolicyManager-type checks. Leave it out of v1.

### Gaps
- I did not verify "Let Me Downgrade" (no results), or the internals and licence files of Hail and System UI Tuner.
- I did not confirm whether a Shizuku-API release newer than 13.1.5 exists as of December 2026.

## Fallback: WRITE_SECURE_SETTINGS and read-only mode

### Takeaway
If Shizuku is not running, the user can run `adb shell pm grant <pkg> android.permission.WRITE_SECURE_SETTINGS` once. That lets the app write Settings.Secure and Settings.Global itself. Otherwise the app runs read-only.

### Cited Findings
- None fetched in this session. The adb-grant pattern is well known (System UI Tuner uses it), but I did not cite a source for it.

### Inferences
- Use three tiers: Shizuku/Sui → WRITE_SECURE_SETTINGS grant → read-only. Each check declares which tier its `apply()` needs. The UI greys out fixes and shows the adb command when the tier is missing.

### Gaps
- No source fetched for the WRITE_SECURE_SETTINGS grant pattern. On recent Android versions, a few secure keys may be restricted even with the grant. Verify on device.

## Recommended stack, Check plugin pattern, testing

### Takeaway
A recommendation rather than sourced findings: Kotlin with Compose and Material 3, and a small set of modules. Each Check is a single class registered in one list.

### Cited Findings
- App Manager's split of the privileged server, hidden API and core into separate modules is a precedent for separating the privilege layer from the UI. — [AppManager](https://github.com/MuntashirAkon/AppManager)

### Inferences (recommendation)
- Modules: `:app` (Compose UI), `:core` (pure Kotlin: Check model, registry, risk), `:privilege` (Shizuku, adb-grant and read-only backends behind a `Shell`/`SettingsAccess` interface), `:checks` (check implementations). Use a Gradle version catalog (`libs.versions.toml`).
- Use minSdk 30 or higher, since Samsung One UI target devices are Android 11 and up, and targetSdk set to the latest stable API. Use a monochrome M3 colour scheme with dynamic colour turned off.
- Interface sketch:
  ```kotlin
  interface Check {
    val id: String; val title: String; val category: Category; val risk: Risk
    val requiredTier: Tier
    suspend fun read(ctx: CheckContext): CheckResult   // Pass/Fail/Unknown + current value
    fun canFix(ctx: CheckContext): Boolean
    suspend fun apply(ctx: CheckContext): Result<Snapshot>
    suspend fun revert(ctx: CheckContext, snapshot: Snapshot): Result<Unit>
  }
  ```
  Registry: a `listOf(...)` or Hilt multibinding `@IntoSet`. Add a declarative `SettingCheck(namespace, key, expected)` helper so most new checks are one line. Persist a snapshot before each apply so it can be reverted.
- Testing: unit-test checks against a fake `SettingsAccess` (JVM, no device), Compose UI tests for the screens, and a small instrumented test on a Samsung device or emulator for the Shizuku path.

### Gaps
- No sourced guidance was gathered on current AGP, Kotlin or Compose versions for late 2026.

## Play Store / F-Droid policy and release CI

### Takeaway
F-Droid requires a fully FOSS build with no Play Services or Firebase, rebuildable from source. Shizuku-API (MIT) fits. Play policy was not researched.

### Cited Findings
- F-Droid requires a FOSS licence and an all-FLOSS toolchain, bans proprietary tracking or ads libraries, requires the app to rebuild from source, and allows no executable downloads without opt-in. Anti-features must be disclosed. — [F-Droid Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/)

### Inferences
- Keep the app free of telemetry so it qualifies for F-Droid or IzzyOnDroid. A GitHub Actions workflow on tag push could run `assembleRelease`, sign with keystore secrets and attach the APK to a Release. Reproducible builds help F-Droid.

### Gaps
- I did not research Play policy on privileged or "hidden API" use and the Shizuku dependency, or the GitHub Actions specifics. Both need follow-up.
