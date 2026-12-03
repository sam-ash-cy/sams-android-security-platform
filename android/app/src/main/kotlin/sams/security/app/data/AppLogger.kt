package sams.security.app.data

import android.content.Context
import sams.security.store.EventLog
import sams.security.store.FileEventLog
import sams.security.store.LogEntry
import sams.security.store.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** The app log and the banner count of problems the user hasn't seen yet. */
class AppLogger(private val appContext: Context, private val scope: CoroutineScope) {
    /** What the app did and what went wrong, newest last. App-internal storage only (ADR 0010). */
    val events: EventLog by lazy { FileEventLog(File(appContext.filesDir, "events.json")) }

    private val prefs by lazy { appContext.getSharedPreferences("app", Context.MODE_PRIVATE) }
    private val problemsFlow = MutableStateFlow(0)

    /** Warnings and errors logged since the user last opened the log; drives the banner. */
    val unseenProblems: StateFlow<Int> = problemsFlow.asStateFlow()

    fun countUnseen() {
        val seen = prefs.getLong(LOG_SEEN_AT, 0L)
        problemsFlow.value = events.entries().count { it.level != LogLevel.INFO && it.atEpochMs > seen }
    }

    /**
     * Writes a warning or error to the app log (ADR 0007) and updates the banner. For failures outside
     * the change manager, which logs its own. The same problem twice in a row is written once.
     */
    fun report(level: LogLevel, title: String, detail: String = "", controlId: String? = null) {
        scope.launch(Dispatchers.IO) {
            val last = events.entries().lastOrNull()
            if (last == null || last.title != title || last.detail != detail || last.controlId != controlId) {
                runCatching { events.add(LogEntry(System.currentTimeMillis(), level, title, detail, controlId)) }
            }
            countUnseen()
        }
    }

    fun markLogSeen() {
        prefs.edit().putLong(LOG_SEEN_AT, System.currentTimeMillis()).apply()
        problemsFlow.value = 0
    }

    private companion object {
        const val LOG_SEEN_AT = "log_seen_at"
    }
}
