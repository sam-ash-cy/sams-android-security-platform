package hardening.app.ui.screens.applog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import hardening.app.di.appContainer
import hardening.app.ui.components.DetailCard
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.LabeledValue
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.theme.AppTheme
import hardening.store.LogEntry
import hardening.store.LogLevel
import java.text.DateFormat
import java.util.Date

/** App log: what the app did and what went wrong, newest first. Opening it clears the problem banner. */
@Composable
fun AppLogRoute(nav: Navigator) {
    val container = appContainer()
    val entries = remember { container.log.events.entries() }
    LaunchedEffect(Unit) { container.log.markLogSeen() }
    AppScaffold(title = "App log", nav = nav, showProblemBanner = false) { padding ->
        AppLogScreen(entries, padding, titleOf = { id -> container.catalogue[id.substringBefore('@')]?.title })
    }
}

@Composable
fun AppLogScreen(entries: List<LogEntry>, contentPadding: PaddingValues, titleOf: (String) -> String? = { null }) {
    // Successful changes belong to the audit log; this page lists only warnings and errors.
    val shown = entries.asReversed().filter { it.level != LogLevel.INFO }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM) }
    if (shown.isEmpty()) {
        EmptyState(
            title = "No problems",
            body = "Failed changes, settings Android put back, and settings changed outside this app are listed here.",
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    LazyColumn(Modifier.padding(contentPadding)) {
        items(shown, key = { "${it.atEpochMs}-${it.title}-${it.controlId}" }) { e ->
            val about = e.controlId?.let { id -> titleOf(id) ?: id }
            DetailCard(listOfNotNull(levelLabel(e.level), e.title).joinToString(": ")) {
                about?.let { LabeledValue("Setting", it) }
                if (e.detail.isNotEmpty()) LabeledValue("Details", e.detail)
                LabeledValue("When", fmt.format(Date(e.atEpochMs)))
            }
        }
    }
}

private fun levelLabel(level: LogLevel): String? = when (level) {
    LogLevel.INFO -> null
    LogLevel.WARNING -> "Warning"
    LogLevel.ERROR -> "Error"
}

@Preview(name = "Log light")
@Composable
private fun AppLogPreview() = AppTheme {
    AppLogScreen(
        listOf(
            LogEntry(1_000, LogLevel.INFO, "Changed", "Now 0", "radio.wifi-wakeup-off"),
            LogEntry(2_000, LogLevel.WARNING, "Changed back outside this app", "This app set 0, it's now 1", "radio.wifi-wakeup-off"),
            LogEntry(3_000, LogLevel.ERROR, "Change failed", "Needs Shizuku", "perm.camera"),
        ),
        PaddingValues(),
    )
}
