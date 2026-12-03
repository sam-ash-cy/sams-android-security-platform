package sams.security.store

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LogLevel {
    @SerialName("info") INFO,
    @SerialName("warning") WARNING,
    @SerialName("error") ERROR,
}

/**
 * One line in the app log: what the app did, and anything that went wrong. Holds no values beyond
 * settings keys and their states, which are already in the snapshot history (ADR 0010).
 */
@Serializable
data class LogEntry(
    val atEpochMs: Long,
    val level: LogLevel,
    val title: String,
    val detail: String = "",
    /** The control it is about, when there is one. */
    val controlId: String? = null,
)

/** The app log. Platform implementations keep it in app-internal storage and drop the oldest entries past a cap. */
interface EventLog {
    fun add(entry: LogEntry)
    fun entries(): List<LogEntry>

    /** Drops entries older than [maxAgeMs] ([LogRetention.events]). */
    fun prune(now: Long, maxAgeMs: Long)

    fun clear()
}

class InMemoryEventLog(private val cap: Int = EVENT_LOG_CAP) : EventLog {
    private val items = ArrayDeque<LogEntry>()
    override fun add(entry: LogEntry) {
        items.addLast(entry)
        while (items.size > cap) items.removeFirst()
    }
    override fun entries(): List<LogEntry> = items.toList()
    override fun prune(now: Long, maxAgeMs: Long) {
        val kept = LogRetention.events(items.toList(), now, maxAgeMs, cap)
        items.clear(); items += kept
    }
    override fun clear() = items.clear()
}

const val EVENT_LOG_CAP = 500
