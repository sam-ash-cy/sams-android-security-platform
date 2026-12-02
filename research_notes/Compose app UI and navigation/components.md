# Compose component and state architecture for a data-driven M3 settings/security app

Sources fetched (Dec 2026): Compose state hoisting guide, androidx compose-component-api-guidelines.md, nowinandroid ArchitectureLearningJourney.md and ModularizationLearningJourney.md.

## Reusable stateless components (status row, toggle row, section header, score header, banner, empty/error)

### Takeaway
Build each row as a small stateless composable: required data first, then `modifier: Modifier = Modifier`, then optional params, with slot lambdas (`leading`, `trailing`, `supportingContent`) instead of String/icon params where styling varies. Value + `onXChange` callbacks; no `MutableState`/`State` params; defaults in a public `XDefaults` object.

### Cited Findings
- Every UI-emitting component takes one `modifier: Modifier = Modifier`, the first optional parameter, applied once at the root, with no non-empty default (e.g., no default padding) — [Compose component API guidelines](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Parameter order: required, `modifier`, optional (grouped), trailing `@Composable` content lambda — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Prefer slots over `String`/`ImageBitmap` content params to keep styling open and avoid overload explosion; avoid DSL-style slots except for lazy containers — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Prefer stateless (`value` + `onValueChange`); avoid `MutableState<T>` and `State<T>` params (use `T` or `() -> T`) — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Public `ComponentDefaults` object for defaults; don't use `null` to mean "use default"; `CompositionLocal` only for app-wide theming — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- One component solves one problem; split multipurpose components; avoid company/module prefixes unless names clash; avoid `XStyle` classes — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Evolution: never remove params; new params need defaults; add via new overload and hide the old one with `DeprecationLevel.HIDDEN` — [same](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- Trivial internal UI element state (e.g., expanded) may stay inside a composable via `rememberSaveable`; hoisting is not always required — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- Optional hoisted state with a default (`lazyListState: LazyListState = rememberLazyListState()`) makes composables reusable in previews/tests — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)

### Inferences
- Suggested set in `ui/components`: `SectionHeader(title, modifier)`, `StatusRow(title, status: CheckStatus, modifier, supporting: (@Composable () -> Unit)? , onClick: (() -> Unit)? )`, `ToggleRow(title, checked, onCheckedChange, modifier, enabled, supporting)`, `ScoreHeader(score, total, modifier)`, `InfoBanner(text, modifier, tone, action slot)`, `EmptyState` / `ErrorState(message, onRetry)`. Most rows can wrap M3 `ListItem` (headline/supporting/leading/trailing slots) rather than custom layout.
- Use a domain enum (`Pass/Warn/Fail/Unknown`) mapped to colour+icon in one place (`StatusDefaults`), never raw colours at call sites; always pair colour with icon/text for accessibility.
- Each component file carries `@Preview` functions (light/dark) using fake data; stateless design is what makes previews free.

### Gaps
- Did not fetch the M3 `ListItem` API page this session; confirm slot names against Compose BOM 2025.10 docs.

## State hoisting, UDF, ViewModel scope, without Hilt

### Takeaway
One ViewModel per screen (screen-level state holder), exposing a single immutable `StateFlow<XUiState>` built with `stateIn(viewModelScope, WhileSubscribed(5_000), initial)`, collected with `collectAsStateWithLifecycle()` in a thin route composable that passes plain values and lambdas to a stateless screen. Never pass the ViewModel down.

### Cited Findings
- Hoist UI state to the lowest common ancestor of readers/writers; expose immutable state plus events — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- ViewModel is the screen-level state holder for business logic and screen UI state; inject it in screen-level composables; "You shouldn't pass ViewModel instances down to other composables" — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- Official pattern: VM exposes `stateIn(scope = viewModelScope, started = SharingStarted.WhileSubscribed(5_000), initialValue = ...)`; stateful `ConversationScreen(vm = viewModel())` collects via `collectAsStateWithLifecycle()` and delegates to a stateless overload taking values + `onX` lambdas — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- `viewModel()` requires only `androidx.lifecycle:lifecycle-viewmodel-compose` — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- Prefer property drilling (individual lambda params) over wrapper classes bundling state and events, for visibility of responsibilities — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- A ViewModel is "an implementation detail of a state holder"; plain state holder classes can be used in platform-agnostic modules — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- Complex UI logic belongs in a plain remembered state holder class; a screen can have both a VM and a plain state holder — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- Use `SavedStateHandle` for state that must survive process death — [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting)
- nowinandroid: UI state is a sealed hierarchy of immutable data classes (e.g., `Loading`/`Success`), produced only by transforming data streams, combined into one flow and made hot with `stateIn`; user actions are VM method calls passed as lambdas — [nowinandroid architecture](https://github.com/android/nowinandroid/blob/main/docs/ArchitectureLearningJourney.md)

### Inferences
- Without Hilt: a manual `AppContainer` (created in `Application`) holding the catalogue repository and checkers; each VM gets a `companion object { val Factory = viewModelFactory { initializer { XViewModel(app.container.repo) } } }` (from lifecycle-viewmodel). This keeps dependencies to lifecycle-viewmodel-compose only.
- Per-screen VMs over one shared VM: shared VM grows into a god object and recomposes every screen on any change. Share data via a repository exposing `StateFlow`, not a shared VM.
- Sealed `UiState { Loading; Error(msg); Content(sections) }` maps directly onto the EmptyState/ErrorState components.

### Gaps
- `viewModelFactory`/`initializer` DSL and `CreationExtras` were not re-verified in this session (known from training, lifecycle 2.5+).

## Data-driven screens from a bundled JSON catalogue

### Takeaway
Model the catalogue as `@Serializable` data (sections -> items with a `mechanism` discriminator), map to a UI model in the VM, and render with one `LazyColumn` plus a `when (item.mechanism)` dispatch to one renderer composable per mechanism type. New setting of an existing mechanism = JSON only; new mechanism = one renderer + one checker; new screen kind = new route/screen code.

### Cited Findings
- No official Google source found prescribing JSON-driven settings rendering. Supporting principles: UI state produced by transforming data streams so data is the source of truth — [nowinandroid architecture](https://github.com/android/nowinandroid/blob/main/docs/ArchitectureLearningJourney.md); DSL-style slots are acceptable for lazy containers — [API guidelines](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)

### Inferences
- Use a sealed `ItemUi` hierarchy with exhaustive `when`, so adding a mechanism fails compilation until a renderer exists (safer than a string-keyed registry map). Keep an `Unknown` fallback for unrecognised JSON mechanism values (render a disabled StatusRow) so a bad catalogue entry never crashes.
- Use stable `key = item.id` in `items(...)`.
- Validate the catalogue in a unit test (parse every bundled JSON, every id unique, every mechanism known).
- Screens that are just "list of sections from catalogue category X" can be one generic `CatalogueScreen(categoryId)` route; only bespoke layouts (dashboard/score, onboarding, detail with explanation) need new code.

### Gaps
- No primary source on catalogue-driven Compose UIs; recommendation is engineering inference.

## Design tokens and package layout

### Takeaway
Keep `ui/theme` with `Theme.kt` (AppTheme wrapping `MaterialTheme` with colorScheme, typography, shapes), plus a small spacing token object exposed via `CompositionLocal` (theming is the sanctioned CompositionLocal use). Layout: `ui/theme`, `ui/components`, `ui/screens/<feature>` (Screen + ViewModel + UiState), `ui/navigation`.

### Cited Findings
- `CompositionLocal` is appropriate for app-wide theming, read in default expressions so callers can override — [API guidelines](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/compose/docs/compose-component-api-guidelines.md)
- nowinandroid `core:designsystem` holds theme, icons and customized M3 components (`NiaTheme`, `NiaButton`, `NiaIcons`) and doesn't depend on data; `core:ui` holds composite components that render data models; `feature:*:impl` holds `TopicScreen` + `TopicViewModel`; `feature:*:api` holds nav keys — [nowinandroid modularization](https://github.com/android/nowinandroid/blob/main/docs/ModularizationLearningJourney.md)
- nowinandroid authors explicitly avoid overmodularizing small apps; structure is "one example, not a fixed rule"; code used by one feature stays in it — [nowinandroid modularization](https://github.com/android/nowinandroid/blob/main/docs/ModularizationLearningJourney.md)

### Inferences
- For a small app, mirror nowinandroid's layering as packages, not Gradle modules: `ui/theme` ≈ designsystem (no domain imports), `ui/components` ≈ core:ui, `ui/screens/*` ≈ feature impl, `ui/navigation` ≈ feature api keys. In a KMP project these can live in the shared/compose module.
- M3 has no spacing token; define `data class Spacing(val xs, s, m, l, xl)` + `LocalSpacing`.

### Gaps
- Compose BOM 2025.10 / Navigation 3 specifics not researched here (covered by sibling navigation research).

## What nowinandroid and the official guide recommend (summary)

### Takeaway
Both converge on: stateless composables, screen-level ViewModel, single sealed UiState via `stateIn`, `collectAsStateWithLifecycle`, lambdas for events, design system separated from data-aware UI.

### Cited Findings
- See citations above: [State hoisting](https://developer.android.com/develop/ui/compose/state-hoisting), [nowinandroid architecture](https://github.com/android/nowinandroid/blob/main/docs/ArchitectureLearningJourney.md), [nowinandroid modularization](https://github.com/android/nowinandroid/blob/main/docs/ModularizationLearningJourney.md)

### Inferences
- nowinandroid uses Hilt; the no-DI substitute is the manual container + `viewModelFactory` above.

### Gaps
- nowinandroid's architecture doc page did not itself mention `WhileSubscribed` or `collectAsStateWithLifecycle`; those come from the developer.android.com guide.
