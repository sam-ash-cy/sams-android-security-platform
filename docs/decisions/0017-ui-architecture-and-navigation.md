# 0017. UI architecture and navigation

Status: Accepted · Date: 2026-12-02

## Context
M1 shipped the Overview, Category and Detail screens in one file, with navigation held in state variables inside `MainActivity`. There was no top-bar back arrow, no shared components, and adding a screen meant editing the activity. The owner wants a dashboard home, simple back navigation, a clean look, reusable components, and an easy way to add pages and settings.

Research: [Compose app UI and navigation](../../reports/Compose%20app%20UI%20and%20navigation.md).

## Decision
**Navigation**
- Navigation 3 (`androidx.navigation3` 1.2.x) with one back stack rooted at Overview. There is no bottom bar: the app is a drill-down (Overview → Category → Control), and Setup, History and About are rarely visited.
- Every screen is a `@Serializable` `Route : NavKey` in `ui/navigation/Routes.kt`. The stack is `rememberNavBackStack(Route.Overview)`, so it survives rotation and process death.
- One `onBack` pops the stack. `NavDisplay` and the top-bar arrow both call it. The arrow shows only when the stack has more than one entry, and the root never consumes back, so predictive back and the system back-to-home animation work unchanged. `BackHandler` is reserved for real UI logic such as a confirm dialog.
- Setup, History and About live in the top-bar overflow menu.
- Deep links (`hardening://control/<id>`, `hardening://category/<id>`) are an input boundary. The id is checked against the loaded catalogue; an unknown id opens Overview. A valid link builds the stack `[Overview, Category, Control]` so back behaves as if the user had tapped there.

**Layers** (packages in `android/app`, not Gradle modules)
- `ui/theme`: colour, type, shapes and `LocalSpacing`. Imports nothing from the domain.
- `ui/components`: stateless, slot-based rows (`SectionHeader`, `StatusRow`, `ToggleRow`, `NavRow`, `ScoreHeader`, `InfoBanner`, `EmptyState`, `ErrorState`, `LoadingState`, `AppTopBar`). `StatusDefaults` is the only place that maps a status to its glyph and label.
- `ui/catalogue`: a sealed `ItemUi` per mechanism plus `Unknown`, a mapper from `Finding`, and one `ItemRenderer` with an exhaustive `when`.
- `ui/screens/<feature>`: `Route` composable (collects state) + stateless `Screen` + `ViewModel` + `UiState` (`Loading`, `Error`, `Content`).
- `di/AppContainer`: built once in `Application`; ViewModels get it through `viewModelFactory`. No Hilt.

**Cost of change**
- A new setting of an existing mechanism: JSON only.
- A new category: JSON only (one generic Category screen).
- A new mechanism: one `ItemUi` case and one renderer; the compiler refuses to build until it exists.
- A new page: one `Route` and one `entry<Route.X> { }` line.

**Dependencies** (AndroidX, covered by ADR 0003): `navigation3-runtime`, `navigation3-ui`, `lifecycle-viewmodel-navigation3`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`, `material-icons-core`. Navigation 3 1.2.2 needs Compose 1.11, so the Compose BOM moved from 2025.10.01 to 2026.06.01 (Compose 1.11.4, Material 3 1.4.0); this also lifts `activity-compose` to 1.12.0 transitively. Lifecycle is pinned at 2.10.0, because 2.11.x needs Android Gradle plugin 9.1 and compileSdk 37, which is a separate upgrade.

## Consequences
- `MainActivity` only sets content; screens can be previewed and tested without it.
- Navigation is a list, so it can be unit-tested without a device.
- The sealed renderer makes the catalogue the growth path, so the catalogue schema and its CI test matter more than navigation code.
- Deep-link handling must stay validated; it is reviewed with the rest of the input boundaries (ADR 0010).

## Update (platform coverage M3a, 2026-12-03)
- `Route.Settings` is added. The overflow menu is now Setup, Settings, Audit log, App log, About, and About has an "App settings" row. There is still no bottom bar (ADR 0018).
