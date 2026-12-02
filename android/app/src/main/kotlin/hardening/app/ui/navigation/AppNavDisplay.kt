package hardening.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import hardening.app.ui.screens.about.AboutScreen
import hardening.app.ui.screens.blocklist.DomainListRoute
import hardening.app.ui.screens.bundle.BundlePreviewRoute
import hardening.app.ui.screens.category.CategoryListRoute
import hardening.app.ui.screens.control.ControlDetailRoute
import hardening.app.ui.screens.history.HistoryScreen
import hardening.app.ui.screens.overview.OverviewRoute
import hardening.app.ui.screens.setup.SetupRoute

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
        entryProvider = entryProvider {
            entry<Route.Overview> { OverviewRoute(nav) }
            entry<Route.CategoryList> { CategoryListRoute(it.categoryId, nav) }
            entry<Route.ControlDetail> { ControlDetailRoute(it.controlId, nav) }
            entry<Route.BundlePreview> { BundlePreviewRoute(it.bundleId, nav) }
            entry<Route.DomainList> { DomainListRoute(it.listId, nav) }
            entry<Route.Setup> { SetupRoute(nav) }
            entry<Route.History> { HistoryScreen(nav) }
            entry<Route.About> { AboutScreen(nav) }
        },
    )
}

internal class BackStackNavigator(private val stack: NavBackStack<NavKey>) : Navigator {
    override val canGoBack: Boolean get() = stack.size > 1

    override fun open(route: Route) {
        // A page already on the stack is returned to, not stacked again (e.g. Setup ↔ History from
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
