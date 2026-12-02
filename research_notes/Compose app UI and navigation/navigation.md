# Navigation architecture for a small Compose M3 app (6 screens)

## Navigation Compose (type-safe) vs Navigation 3: which to pick?

### Takeaway
Pick Navigation 3 (`androidx.navigation3` 1.2.x stable). It went stable 1.0.0 on 19 Nov 2025, reached 1.2.0 on 23 Sep 2026 with deep links and predictive-back helpers, and is 1.2.2 stable as of 18 Nov 2026. It is the Compose-first library Google now features. Navigation Compose 2.x (type-safe routes) is still a valid, mature fallback.

### Cited Findings
- Navigation 3 release table: latest stable 1.2.2, alpha 1.3.0-alpha05, last updated 18 Nov 2026. 1.0.0 was released 19 Nov 2025, 1.1.0 on 8 Apr 2026 and 1.2.0 on 23 Sep 2026. Artifacts: `androidx.navigation3:navigation3-runtime` and `navigation3-ui`. — [Navigation3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)
- 1.2.0 added a KMP deep-link API (`DeepLinkRequest`, `DeepLinkUri`, `DeepLinkMatcher`, `UriDeepLinkMatcher`, `BackStackMatcher` for synthetic back stacks). It also added `NavigationBackHandler` and `rememberNavigationEventState` for predictive back, and better predictive-back transitions. — [Navigation3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)
- Nav3 design: "you own the back stack". The stack is a snapshot-state `List` of keys, and `NavDisplay` renders it through an `entryProvider`. Its claimed improvements over Navigation 2 are simpler Compose integration, full back-stack control and adaptive multi-pane scenes. — [Navigation 3 overview](https://developer.android.com/guide/navigation/navigation-3); [Basics](https://developer.android.com/guide/navigation/navigation-3/basics)
- Navigation Compose: type-safe `@Serializable` routes since 2.8.0 (4 Sep 2024). 2.9.0 (7 May 2025) added `KClass` overloads and value-class args. 2.10.0 added `predictivePopEnter/ExitTransition` on `NavHost`. The summary reports the latest stable as 2.10.2 (23 Sep 2026). — [Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation)
- UNVERIFIED: the page summarizer said Navigation 2 is "in maintenance mode", with only critical fixes planned. I did not confirm the exact wording, so treat it as unconfirmed. — [Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation)

### Inferences
- For a new single-activity app with 6 screens, Nav3's list-based back stack is simpler: navigation is `backStack.add(X)` or `removeLastOrNull()`. There is no `NavController`, there are no graph builders, and it is easy to unit test.
- Nav3 1.2.x is newer than Compose BOM 2025.10. Its Compose and Lifecycle minimums may need a newer BOM, so check its POM before pinning. If the BOM must stay at 2025.10, Nav3 1.0.x is the version contemporary with that BOM.
- Choose Navigation Compose 2.9/2.10 only if the team already knows `NavController` or needs `navDeepLink` intent handling with zero custom code.

### Gaps
- I did not check Nav3 1.2.2's exact minimum Compose and Lifecycle versions against BOM 2025.10.
- I did not inspect nowinandroid's current navigation library (it was migrating to Nav3 in 2025). I did not fetch it.

## Top app bar back arrow, system back and predictive back

### Takeaway
Predictive back is on by default for apps targeting Android 15+, so no manifest flag is needed. Let `NavDisplay` (or `NavHost`) own back. The TopAppBar arrow calls the same pop function. Use `BackHandler` or `PredictiveBackHandler` only for real UI logic, such as an unsaved-changes dialog.

### Cited Findings
- "Predictive back is enabled by default." Opt out with `android:enableOnBackInvokedCallback="false"` at app or activity level. From Android 15 the back-to-home, cross-task and cross-activity animations are no longer behind a developer option. — [Predictive back guide](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- Compose: `PredictiveBackHandler(enabled) { progress: Flow<BackEventCompat> -> ... }` (activity-compose 1.8.0+) handles gestures with progress. A `CancellationException` means the gesture was cancelled. Use `BackHandler` when progress isn't needed. — [Predictive back guide](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- An enabled custom callback at default priority suppresses the predictive animation. Don't use callbacks for business logic or logging. Log in `ViewModel.onCleared()` instead, or on Android 16+ with `PRIORITY_SYSTEM_NAVIGATION_OBSERVER`. Callbacks resolve from the innermost to the outermost composable, then the NavHost/NavDisplay, then the system. — [Predictive back guide](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)
- `NavDisplay` takes an `onBack` lambda that is called on back events. — [Nav3 basics](https://developer.android.com/guide/navigation/navigation-3/basics)

### Inferences
- Pattern: `TopAppBar(navigationIcon = { if (backStack.size > 1) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate up") } })`. Pass the same `onBack` (`backStack.removeLastOrNull()`) to `NavDisplay(onBack = ...)`. At the root, don't consume back, so the system's back-to-home animation plays.
- Use `Icons.AutoMirrored` for RTL.

### Gaps
- I didn't confirm whether the Android 16 (API 36) target removes the opt-out flag. The guide still documents the opt-out.

## Bottom bar vs single stack vs rail for 4-6 screens

### Takeaway
A nav bar is for 3-5 equal-importance top-level destinations. This app has a hierarchy (Overview, then Category, then Control detail) plus utility screens (Setup, History, About). A single back stack with Overview as root fits it best, the way Android Settings drills down. If tabs are wanted, use at most 3-4: Overview, Categories, History, with Setup and About in an overflow menu.

### Cited Findings
- Use navigation bars for "three to five destinations of equal importance", compact windows and destinations that are consistent across screens. M3 Expressive adds `ShortNavigationBar`. — [Compose navigation bar](https://developer.android.com/develop/ui/compose/components/navigation-bar)

### Inferences
- Detail screens (Control detail) should not be tabs. About and Setup are low-frequency, so put them in the overflow or a settings-style row on Overview.
- A rail only matters for medium or expanded windows. `NavigationSuiteScaffold` (material3-adaptive-navigation-suite) switches between bar and rail automatically if tabs are adopted.

### Gaps
- The m3.material.io page returned no body text (JS-rendered). I didn't verify the Android Settings or Samsung One UI patterns from a primary source. The claim that they use a hierarchical single-stack list drill-down comes from general knowledge.

## Deep links, id args, process death

### Takeaway
Model each screen as a `@Serializable` `NavKey`, with ids as constructor params (`data class ControlDetail(val controlId: String)`). `rememberNavBackStack` saves the stack across configuration change and process death. Map incoming intents with Nav3's `UriDeepLinkMatcher` / `BackStackMatcher` to build a synthetic stack, for example [Overview, Category(c), ControlDetail(id)].

### Cited Findings
- `rememberNavBackStack` persists across configuration changes and process death. Keys must implement `NavKey` and be `@Serializable`. Use a sealed `MyAppNavKey : NavKey` with `rememberSerializable(serializer = serializer()) { NavBackStack(*elements) }` for typed stacks. — [Nav3 save state](https://developer.android.com/guide/navigation/navigation-3/save-state)
- Per-entry ViewModels need `androidx.lifecycle:lifecycle-viewmodel-navigation3`, with `entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator())`. — [Nav3 save state](https://developer.android.com/guide/navigation/navigation-3/save-state)
- Deep links: `DeepLinkRequest` can be built from an Android `Intent`. `BackStackMatcher` / `DeepLinkMatcher.withBackStack` builds a synthetic back stack. `UriDeepLinkMatcher` returns null instead of throwing when required args are missing. https-scheme matchers match only https requests. — [Navigation3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)

### Inferences
- Security-app note: validate the deep-linked `controlId` against the known catalogue before pushing it. Unknown ids should go to Overview. Keep the deep-link activity `exported` only for the intended scheme, or prefer in-app `PendingIntent`s from notifications.

### Gaps
- I didn't fetch the Nav3 deep-links guide page, so the exact intent-handling sample is not captured.

## Registering a new screen with minimal code

### Takeaway
Use a sealed `NavKey` hierarchy plus the `entryProvider { entry<T> { ... } }` DSL. Adding a screen takes one `@Serializable` key and one `entry<Key>` line. The DSL throws on unknown keys by default.

### Cited Findings
- The `entryProvider` DSL: `entry<ProductList> { ... }` and `entry<ProductDetail>(metadata = ...) { key -> ... }`. It includes a default fallback that throws when a key isn't found. — [Nav3 basics](https://developer.android.com/guide/navigation/navigation-3/basics)

### Inferences
Sketch:
```kotlin
@Serializable sealed interface Route : NavKey
@Serializable data object Overview : Route
@Serializable data class CategoryList(val categoryId: String) : Route
@Serializable data class ControlDetail(val controlId: String) : Route
@Serializable data object Setup : Route
@Serializable data object History : Route
@Serializable data object About : Route

val backStack = rememberNavBackStack(Overview)
NavDisplay(
  backStack = backStack,
  onBack = { backStack.removeLastOrNull() },
  entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
  entryProvider = entryProvider {
    entry<Overview> { OverviewScreen(onOpen = { backStack.add(CategoryList(it)) }) }
    entry<ControlDetail> { k -> ControlDetailScreen(k.controlId) }
    // ...one line per screen
  },
)
```
- For a multi-module setup, each feature module can expose an `EntryProviderScope<NavKey>.featureEntries(backStack)` extension, which the app module composes (the nav3-recipes "modular" pattern). I did not verify this against the recipes repo.

### Gaps
- I didn't review github.com/android/nav3-recipes directly.
