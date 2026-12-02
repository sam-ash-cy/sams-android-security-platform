package hardening.store

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Persistent [SnapshotStore] in one JSON file. Pass a path in app-internal storage (ADR 0010).
 * Every [record] rewrites the file through a temp file and an atomic rename, so a crash mid-write
 * never leaves a half-written history.
 */
class FileSnapshotStore(private val file: File) : SnapshotStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val serializer = ListSerializer(Snapshot.serializer())
    private val items: MutableList<Snapshot> = load().toMutableList()

    @Synchronized
    override fun record(snapshot: Snapshot) {
        val next = items + snapshot
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(serializer, next))
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        items += snapshot // only once it is on disk
    }

    @Synchronized
    override fun history(): List<Snapshot> = items.toList()

    /** A file that can't be parsed is kept aside (never deleted) and the store starts empty. */
    private fun load(): List<Snapshot> {
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(serializer, file.readText())
        } catch (_: Exception) {
            val aside = File(file.parentFile, "${file.name}.unreadable-${System.currentTimeMillis()}")
            if (!file.renameTo(aside)) file.copyTo(aside) // throws rather than let record() overwrite it
            emptyList()
        }
    }
}
