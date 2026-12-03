package hardening.app.ui.screens.applog

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hardening.app.R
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
    AppScaffold(title = stringResource(R.string.app_log_title), nav = nav, showProblemBanner = false) { padding ->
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
            title = stringResource(R.string.app_log_empty_title),
            body = stringResource(R.string.app_log_empty_body),
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    LazyColumn(Modifier.padding(contentPadding)) {
        items(shown, key = { "${it.atEpochMs}-${it.title}-${it.controlId}" }) { e ->
            val about = e.controlId?.let { id -> titleOf(id) ?: id }
            DetailCard(listOfNotNull(levelLabel(e.level)?.let { stringResource(it) }, e.title).joinToString(": ")) {
                about?.let { LabeledValue(stringResource(R.string.app_log_setting), it) }
                if (e.detail.isNotEmpty()) LabeledValue(stringResource(R.string.app_log_details), e.detail)
                LabeledValue(stringResource(R.string.app_log_when), fmt.format(Date(e.atEpochMs)))
            }
        }
    }
}

@StringRes
private fun levelLabel(level: LogLevel): Int? = when (level) {
    LogLevel.INFO -> null
    LogLevel.WARNING -> R.string.app_log_warning
    LogLevel.ERROR -> R.string.app_log_error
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
