package sams.security.app.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Every page in the app. Adding a page = one case here + one `entry<>` line in [AppNavDisplay].
 * Keys are serializable so the back stack survives rotation and process death.
 */
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Overview : Route
    @Serializable data class CategoryList(val categoryId: String) : Route
    @Serializable data class ControlDetail(val controlId: String) : Route
    @Serializable data class BundlePreview(val bundleId: String) : Route
    @Serializable data class DomainList(val listId: String) : Route
    /** Access status: one row per access level, with the next action (ADR 0017 Update M4). */
    @Serializable data object Setup : Route
    /**
     * The step-by-step access wizard. [welcome] adds the first-run choice between checking only and fixing;
     * [needsShizuku] is set when a Shizuku-tier control opened it, so hidden settings access alone doesn't finish it.
     */
    @Serializable data class SetupWizard(val needsShizuku: Boolean = false, val welcome: Boolean = false) : Route
    /** The Audit log. Named History because the name is saved in back-stack state and matches the `hardening://history` link. */
    @Serializable data object History : Route
    /** What the app did and what went wrong, with warnings and errors. */
    @Serializable data object Log : Route
    /** Everything that needs fixing or checking, from every category, on one page. */
    @Serializable data object Review : Route
    @Serializable data object About : Route
    /** The app's own settings (ADR 0018). */
    @Serializable data object Settings : Route
}

/** What screens may do to navigation. Screens never see the back stack itself. */
interface Navigator {
    val canGoBack: Boolean
    fun open(route: Route)
    fun back()
}
