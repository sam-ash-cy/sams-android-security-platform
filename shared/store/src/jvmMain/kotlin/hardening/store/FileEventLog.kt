package hardening.store

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Persistent [EventLog] in one JSON file in app-internal storage, keeping the newest [cap] entries.
 * Writes go through a temp file and an atomic rename, like [FileSnapshotStore]. A log that can't be
 * read is replaced, since unlike the snapshots nothing depends on it to undo a change.
 */
class FileEventLog(private val file: File, private val cap: Int = EVENT_LOG_CAP) : EventLog {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(LogEntry.serializer())
    private val items: MutableList<LogEntry> = load().toMutableList()

    @Synchronized
    override fun add(entry: LogEntry) {
        val next = (items + entry).takeLast(cap)
        try {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(serializer, next))
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            // Logging must never break a change; the entry is still kept for this run.
        }
        items.clear()
        items += next
    }

    @Synchronized
    override fun entries(): List<LogEntry> = items.toList()

    private fun load(): List<LogEntry> =
        if (!file.exists()) emptyList() else runCatching { json.decodeFromString(serializer, file.readText()) }.getOrDefault(emptyList())
}
