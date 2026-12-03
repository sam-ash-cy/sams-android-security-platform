package hardening.app.ui.navigation

import hardening.app.ui.components.LinkButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hardening.app.di.appContainer
import hardening.app.ui.theme.LocalSpacing
import hardening.app.ui.components.AppTopBar
import hardening.app.ui.components.MenuAction

/** Pages reached from the overflow menu on every screen. */
private val MenuPages = listOf(
    "Setup" to Route.Setup,
    "Settings" to Route.Settings,
    "Audit log" to Route.History,
    "App log" to Route.Log,
    "About" to Route.About,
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
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    val problems by appContainer().unseenProblems.collectAsStateWithLifecycle()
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
    ) { padding ->
        if (problems > 0 && title != "App log") {
            Column(Modifier.padding(top = padding.calculateTopPadding())) {
                ProblemBanner(problems) { nav.open(Route.Log) }
                content(PaddingValues(bottom = padding.calculateBottomPadding()))
            }
        } else {
            content(padding)
        }
    }
}

@Composable
private fun ProblemBanner(count: Int, onOpen: () -> Unit) {
    val spacing = LocalSpacing.current
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = spacing.gutter, end = spacing.s, top = spacing.xs, bottom = spacing.xs),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(
                if (count == 1) "1 problem logged" else "$count problems logged",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(start = spacing.s),
            )
            LinkButton("View", onOpen)
        }
    }
}
