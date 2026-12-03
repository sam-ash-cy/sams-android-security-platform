package sams.security.app.ui.navigation

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sams.security.app.di.appContainer
import sams.security.app.ui.components.AppTopBar
import sams.security.app.ui.components.MenuAction
import sams.security.app.ui.components.ProblemBanner

/** Pages reached from the overflow menu on every screen. */
private val MenuPages = listOf(
    R.string.menu_setup to Route.Setup,
    R.string.menu_settings to Route.Settings,
    R.string.menu_audit_log to Route.History,
    R.string.menu_app_log to Route.Log,
    R.string.menu_about to Route.About,
)

/**
 * Shared page frame: top bar with back arrow (when there is somewhere to go back to) and menu.
 * While warnings or errors are waiting in the app log, a banner under the bar links to it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    nav: Navigator,
    modifier: Modifier = Modifier,
    /** False on the App log itself, where the problems are already listed. */
    showProblemBanner: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val problems by appContainer().log.unseenProblems.collectAsStateWithLifecycle()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            AppTopBar(
                title = title,
                onBack = if (nav.canGoBack) nav::back else null,
                menu = MenuPages.map { (label, route) -> MenuAction(stringResource(label)) { nav.open(route) } },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        if (problems > 0 && showProblemBanner) {
            Column(Modifier.padding(top = padding.calculateTopPadding())) {
                ProblemBanner(problems) { nav.open(Route.Log) }
                content(PaddingValues(bottom = padding.calculateBottomPadding()))
            }
        } else {
            content(padding)
        }
    }
}
