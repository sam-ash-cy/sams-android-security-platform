package sams.security.app.ui.screens.applog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.PageControls
import sams.security.app.ui.components.Paging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import sams.security.app.R
import androidx.compose.ui.tooling.preview.Preview
import sams.security.app.di.appContainer
import sams.security.app.ui.components.DetailCard
import sams.security.app.ui.components.EmptyState
import sams.security.app.ui.components.LabeledValue
import sams.security.app.ui.navigation.AppScaffold
import sams.security.app.ui.navigation.Navigator
import sams.security.app.ui.theme.AppTheme
import sams.security.store.LogEntry
import sams.security.store.LogLevel
import java.text.DateFormat
import java.util.Date

/** App log: what the app did and what went wrong, newest first. Opening it clears the problem banner. */
@Composable
fun AppLogRoute(nav: Navigator) {
    val container = appContainer()
    // The first read may load the log file, so it happens off the main thread.
    val entries by produceState<List<LogEntry>?>(null) { value = withContext(Dispatchers.IO) { container.log.events.entries() } }
    var page by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { container.log.markLogSeen() }
    AppScaffold(title = stringResource(R.string.app_log_title), nav = nav, showProblemBanner = false) { padding ->
        val loaded = entries ?: return@AppScaffold LoadingState(Modifier.padding(padding))
        AppLogScreen(loaded, padding, titleOf = { id -> container.catalogue[id.substringBefore('@')]?.title }, page = page, onPage = { page = it })
    }
}

@Composable
fun AppLogScreen(
    entries: List<LogEntry>,
    contentPadding: PaddingValues,
    titleOf: (String) -> String? = { null },
    page: Int = 0,
    onPage: (Int) -> Unit = {},
) {
    // Successful changes belong to the audit log; this page lists only warnings and errors.
    val shown = Paging.page(entries.asReversed().filter { it.level != LogLevel.INFO }, page)
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM) }
    if (shown.items.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.app_log_empty_title),
            body = stringResource(R.string.app_log_empty_body),
            modifier = Modifier.padding(contentPadding),
        )
        return
    }
    LazyColumn(Modifier.padding(contentPadding)) {
        item(key = "pages-top") { PageControls(shown, onPage) }
        items(shown.items, key = { "${it.atEpochMs}-${it.title}-${it.controlId}" }) { e ->
            val about = e.controlId?.let { id -> titleOf(id) ?: id }
            DetailCard(listOfNotNull(levelLabel(e.level)?.let { stringResource(it) }, e.title).joinToString(": ")) {
                about?.let { LabeledValue(stringResource(R.string.app_log_setting), it) }
                if (e.detail.isNotEmpty()) LabeledValue(stringResource(R.string.app_log_details), e.detail)
                LabeledValue(stringResource(R.string.app_log_when), fmt.format(Date(e.atEpochMs)))
            }
        }
        item(key = "pages-bottom") { PageControls(shown, onPage) }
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
