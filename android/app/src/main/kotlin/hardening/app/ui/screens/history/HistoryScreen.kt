package hardening.app.ui.screens.history

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hardening.app.ui.components.EmptyState
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator

/** Empty until the change log lands (M2); it then gets a ViewModel over the snapshot store. */
@Composable
fun HistoryScreen(nav: Navigator) {
    AppScaffold(title = "History", nav = nav) { padding ->
        EmptyState(
            title = "No changes yet",
            body = "Every setting this app changes will be listed here with the time and an undo.",
            modifier = Modifier.padding(padding),
        )
    }
}
