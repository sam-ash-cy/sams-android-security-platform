package sams.security.app.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import sams.security.app.ui.screens.about.AboutScreen
import sams.security.app.ui.screens.settings.SettingsRoute
import sams.security.app.ui.screens.domainlist.DomainListRoute
import sams.security.app.ui.screens.bundle.BundlePreviewRoute
import sams.security.app.ui.screens.category.CategoryListRoute
import sams.security.app.ui.screens.control.ControlDetailRoute
import sams.security.app.ui.screens.auditlog.AuditLogRoute
import sams.security.app.ui.screens.applog.AppLogRoute
import sams.security.app.ui.screens.overview.OverviewRoute
import sams.security.app.ui.screens.review.ReviewRoute
import sams.security.app.ui.screens.setup.SetupRoute
import sams.security.app.ui.screens.setup.SetupWizardRoute

/**
 * The app's only back stack, rooted at Overview. The top-bar arrow and the back gesture both
 * call [Navigator.back]; NavDisplay owns predictive back, and the root never consumes it.
 */
@Composable
fun AppNavDisplay(initialStack: List<Route>) {
    val backStack = rememberNavBackStack(*initialStack.ifEmpty { listOf(Route.Overview) }.toTypedArray())
    val nav = remember(backStack) { BackStackNavigator(backStack) }
    NavDisplay(
        backStack = backStack,
        onBack = nav::back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        // A plain side-to-side push: the default long cross-fade showed both pages at once.
        transitionSpec = { push(forward = true) },
        popTransitionSpec = { push(forward = false) },
        predictivePopTransitionSpec = { push(forward = false) },
        entryProvider = entryProvider {
            entry<Route.Overview> { OverviewRoute(nav) }
            entry<Route.CategoryList> { CategoryListRoute(it.categoryId, nav) }
            entry<Route.ControlDetail> { ControlDetailRoute(it.controlId, nav) }
            entry<Route.BundlePreview> { BundlePreviewRoute(it.bundleId, nav) }
            entry<Route.DomainList> { DomainListRoute(it.listId, nav) }
            entry<Route.Setup> { SetupRoute(nav) }
            entry<Route.SetupWizard> { SetupWizardRoute(it.needsShizuku, it.welcome, nav) }
            entry<Route.History> { AuditLogRoute(nav) }
            entry<Route.Log> { AppLogRoute(nav) }
            entry<Route.About> { AboutScreen(nav) }
            entry<Route.Settings> { SettingsRoute(nav) }
            entry<Route.Review> { ReviewRoute(nav) }
        },
    )
}

private const val PUSH_MS = 280

/** The new page slides in whole while the old one slides out whole, so the two never overlap. */
private fun push(forward: Boolean): ContentTransform {
    val spec = tween<IntOffset>(PUSH_MS, easing = FastOutSlowInEasing)
    val sign = if (forward) 1 else -1
    return slideInHorizontally(spec) { sign * it } togetherWith slideOutHorizontally(spec) { -sign * it }
}

internal class BackStackNavigator(private val stack: NavBackStack<NavKey>) : Navigator {
    override val canGoBack: Boolean get() = stack.size > 1

    override fun open(route: Route) {
        // A page already on the stack is returned to, not stacked again (e.g. Setup ↔ Audit log from
        // the menu), so back never has to walk through repeats.
        val existing = stack.lastIndexOf(route)
        if (existing >= 0) {
            while (stack.lastIndex > existing) stack.removeAt(stack.lastIndex)
        } else {
            stack.add(route)
        }
    }

    override fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }
}
