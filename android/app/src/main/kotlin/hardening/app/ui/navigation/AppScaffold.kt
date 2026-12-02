package hardening.app.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import hardening.app.ui.components.AppTopBar
import hardening.app.ui.components.MenuAction

/** Pages reached from the overflow menu on every screen. */
private val MenuPages = listOf("Setup" to Route.Setup, "History" to Route.History, "About" to Route.About)

/** Shared page frame: top bar with back arrow (when there is somewhere to go back to) and menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    nav: Navigator,
    modifier: Modifier = Modifier,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            AppTopBar(
                title = title,
                onBack = if (nav.canGoBack) nav::back else null,
                menu = MenuPages.map { (label, route) -> MenuAction(label) { nav.open(route) } },
                scrollBehavior = scroll,
            )
        },
        content = content,
    )
}
