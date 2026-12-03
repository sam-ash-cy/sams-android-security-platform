package sams.security.store

import sams.security.core.Control
import sams.security.core.DeniedException
import sams.security.core.DenyList
import sams.security.core.Evaluator
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.SettingCommands
import sams.security.core.SettingsAccess
import sams.security.core.ShellKind
import sams.security.core.wire

sealed interface ChangeResult {
    /** The value read back matches what was wanted. */
    data class Verified(val value: String?) : ChangeResult
    /** The write went through but the system kept another value; the old value was put back. */
    data class Rejected(val readBack: String?) : ChangeResult
    data class Failed(val reason: String) : ChangeResult
}

/**
 * Snapshot, write, read back, revert (ADR 0007). The snapshot is stored before any write,
 * and every command is built by [SettingCommands] so it passes the allowlist and deny list.
 */
class ChangeManager(
    private val store: SnapshotStore,
    private val access: SettingsAccess,
    private val buildFingerprint: String,
    /** Shizuku-tier changes (M3); null when the platform has no shell executor. */
    private val shell: ShellChangeManager? = null,
    /** Where outcomes are written for the app log; null in tests that don't need it. */
    private val log: EventLog? = null,
    private val clock: () -> Long,
) {
    fun pending(): Map<String, Snapshot> = store.pending()
    fun history(): List<Snapshot> = store.history()

    /** Applies [c]; [app] picks the app for controls that apply to any app (ADR 0006, Shizuku tier). */
    fun apply(c: Control, app: String?, choice: String? = null, bundleId: String? = null): ChangeResult = logApply(c.id) {
        if (c.mechanism is Mechanism.Setting) applyValue(c, choice, bundleId)
        else shell?.apply(c, app, bundleId) ?: ChangeResult.Failed("Needs Shizuku")
    }

    fun apply(c: Control): ChangeResult = logApply(c.id) { applyValue(c, null) }

    private inline fun logApply(id: String, run: () -> ChangeResult): ChangeResult = run().also { r ->
        when (r) {
            // Successful changes are already in the audit log; the app log holds only what went wrong.
            is ChangeResult.Verified -> Unit
            is ChangeResult.Rejected -> note(LogLevel.WARNING, "Android reset the change", "Android kept ${r.readBack.text()}, so nothing changed", id)
            is ChangeResult.Failed -> note(LogLevel.ERROR, "Change failed", r.reason, id)
        }
    }

    private fun note(level: LogLevel, title: String, detail: String, id: String? = null) {
        runCatching { log?.add(LogEntry(clock(), level, title, detail, id)) }
    }

    private fun String?.text(): String = when { this == null -> "not set"; isEmpty() -> "empty"; else -> this }

    /** [choice], when given, must be one of the control's catalogue `options` (a value the user picked). */
    fun applyValue(c: Control, choice: String?, bundleId: String? = null): ChangeResult {
        SettingCommands.unwritableReason(c)?.let { return ChangeResult.Failed(it) }
        DenyList.violation(c)?.let { return ChangeResult.Failed(it) }
        val m = c.mechanism as Mechanism.Setting
        if (choice != null && choice !in c.options) return ChangeResult.Failed("That value isn't one of the allowed choices")
        val want = choice ?: SettingCommands.hardenedValue(c)!!
        val hardened = c.hardened!!
        // A key this app may not read can't be verified or restored, so it is never written.
        val current = try {
            access.read(m.namespace, m.key)
        } catch (_: SecurityException) {
            return ChangeResult.Failed("Android doesn't let this app read this key, so it can't verify or undo a change")
        }
        if (current != null && (if (choice != null) current == choice else Evaluator.matches(hardened, current))) return ChangeResult.Verified(current)
        // Android won't delete System keys, so an unset System key is restored to the platform default.
        val before = if (current == null && m.namespace == Namespace.SYSTEM) {
            c.default ?: return ChangeResult.Failed("This key is unset and has no known default, so it couldn't be undone")
        } else {
            current
        }

        val write = try {
            SettingCommands.put(m.namespace, m.key, want)
        } catch (e: DeniedException) {
            return ChangeResult.Failed(e.message ?: "Denied")
        }
        // Refuse a change we could not undo, e.g. a current value the allowlist regex won't accept.
        val undo = try {
            SettingCommands.restore(m.namespace, m.key, before)
        } catch (_: DeniedException) {
            return ChangeResult.Failed("The current value can't be restored safely, so it was left alone")
        }

        try {
            store.record(snapshot(c.id, m, before, want, SnapshotKind.APPLY).copy(bundleId = bundleId))
        } catch (e: Exception) {
            return ChangeResult.Failed("Couldn't save the undo snapshot, so nothing was changed")
        }
        try {
            access.run(write)
        } catch (e: Exception) {
            if (read(m.namespace, m.key) == before) {
                runCatching { store.record(snapshot(c.id, m, before, before, SnapshotKind.REJECTED)) }
            }
            return ChangeResult.Failed(e.message ?: e::class.simpleName ?: "Write failed")
        }
        val back = read(m.namespace, m.key)
        if (back != null && Evaluator.matches(hardened, back)) return ChangeResult.Verified(back)

        // Rejected by system (One UI does this silently for some keys): put the old value back.
        runCatching { access.run(undo) }
        if (read(m.namespace, m.key) != before) {
            // Keep the APPLY pending so Undo can still restore the original.
            return ChangeResult.Failed("Rejected by system (read back ${back ?: "unset"}) and the old value couldn't be put back. Use Undo")
        }
        if (!recorded { store.record(snapshot(c.id, m, back, before, SnapshotKind.REJECTED)) }) return ChangeResult.Failed(NOT_RECORDED)
        return ChangeResult.Rejected(back)
    }

    fun revert(controlId: String): ChangeResult = revertQuietly(controlId).also { r ->
        when (r) {
            is ChangeResult.Verified -> Unit
            is ChangeResult.Rejected -> note(LogLevel.WARNING, "Undo didn't stick", "Android kept ${r.readBack.text()}", controlId)
            is ChangeResult.Failed -> note(LogLevel.ERROR, "Undo failed", r.reason, controlId)
        }
    }

    private fun revertQuietly(controlId: String): ChangeResult {
        val s = store.pending()[controlId] ?: return ChangeResult.Failed("Nothing to undo")
        if (ShellKind.fromWire(s.namespace) != null) return shell?.revert(s) ?: ChangeResult.Failed("Needs Shizuku")
        val ns = Namespace.entries.firstOrNull { it.wire == s.namespace }
            ?: return ChangeResult.Failed("Snapshot has no settings key")
        val key = s.key ?: return ChangeResult.Failed("Snapshot has no settings key")
        val cmd = try {
            SettingCommands.restore(ns, key, s.before)
        } catch (e: DeniedException) {
            return ChangeResult.Failed(e.message ?: "Denied")
        }
        val current = read(ns, key)
        try {
            access.run(cmd)
        } catch (e: Exception) {
            return ChangeResult.Failed(e.message ?: e::class.simpleName ?: "Undo failed")
        }
        val back = read(ns, key)
        if (back != s.before) return ChangeResult.Failed("Read back ${back ?: "unset"}, expected ${s.before ?: "unset"}")
        if (!recorded { store.record(Snapshot(controlId, current, s.before, clock(), s.namespace, key, buildFingerprint, SnapshotKind.REVERT)) }) {
            return ChangeResult.Failed(NOT_RECORDED)
        }
        return ChangeResult.Verified(back)
    }

    /** "Undo all": restores every pending change, newest first. */
    fun revertAll(): Map<String, ChangeResult> =
        store.pending().values.sortedByDescending { it.atEpochMs }.associate { it.controlId to revert(it.controlId) }

    /**
     * Marks how things are now so they can be put back later. Nothing on the phone changes.
     * Returns null, and writes the reason to the app log, when the point couldn't be saved.
     */
    fun createRestorePoint(label: String): Snapshot? {
        val p = Snapshot(RESTORE_POINT_ID, null, null, clock(), buildFingerprint = buildFingerprint, kind = SnapshotKind.CHECKPOINT, label = label.take(80))
        if (!recorded { store.record(p) }) {
            note(LogLevel.ERROR, "Couldn't save the restore point", p.label.orEmpty())
            return null
        }
        return p
    }

    /** Runs a store write; false when it failed, so the caller can report it instead of crashing. */
    private inline fun recorded(write: () -> Unit): Boolean = runCatching { write() }.isSuccess

    fun restorePoints(): List<Snapshot> = store.history().filter { it.kind == SnapshotKind.CHECKPOINT }

    /**
     * Puts every control changed since [point] back to the value it had then: the `before` of its first
     * recorded change after the point. Settings are recorded as RESTORE before the write, so the restore
     * can itself be undone. Shizuku changes go back through [ShellChangeManager.revert].
     */
    fun restoreTo(point: Snapshot): Map<String, ChangeResult> {
        val history = store.history()
        val at = history.indexOf(point)
        if (at < 0 || point.kind != SnapshotKind.CHECKPOINT) return emptyMap()
        val firsts = linkedMapOf<String, Snapshot>()
        history.drop(at + 1).forEach { s ->
            if (s.kind == SnapshotKind.APPLY || s.kind == SnapshotKind.RESTORE || s.kind == SnapshotKind.REVERT) firsts.putIfAbsent(s.controlId, s)
        }
        val results = firsts.values.sortedByDescending { it.atEpochMs }.associate { it.controlId to restoreOne(it) }
        val failed = results.count { it.value !is ChangeResult.Verified }
        results.forEach { (id, r) -> if (r is ChangeResult.Failed) note(LogLevel.ERROR, "Couldn't put back", r.reason, id) }
        if (failed > 0) {
            note(LogLevel.WARNING, "Restore point only partly restored", "${point.label.orEmpty()}: ${results.size - failed} of ${results.size} put back")
        }
        return results
    }

    private fun restoreOne(s: Snapshot): ChangeResult {
        if (ShellKind.fromWire(s.namespace) != null) return shell?.revert(s) ?: ChangeResult.Failed("Needs Shizuku")
        val ns = Namespace.entries.firstOrNull { it.wire == s.namespace } ?: return ChangeResult.Failed("Snapshot has no settings key")
        val key = s.key ?: return ChangeResult.Failed("Snapshot has no settings key")
        val current = try { access.read(ns, key) } catch (_: SecurityException) {
            return ChangeResult.Failed("Android doesn't let this app read this key")
        }
        if (current == s.before) return ChangeResult.Verified(current)
        val cmd = try { SettingCommands.restore(ns, key, s.before) } catch (e: DeniedException) {
            return ChangeResult.Failed(e.message ?: "Denied")
        }
        try {
            store.record(Snapshot(s.controlId, current, s.before, clock(), s.namespace, key, buildFingerprint, SnapshotKind.RESTORE))
        } catch (_: Exception) {
            return ChangeResult.Failed("Couldn't save the undo snapshot, so nothing was changed")
        }
        try {
            access.run(cmd)
        } catch (e: Exception) {
            return ChangeResult.Failed(e.message ?: e::class.simpleName ?: "Write failed")
        }
        val back = read(ns, key)
        return if (back == s.before) ChangeResult.Verified(back) else ChangeResult.Failed("Read back ${back.text()}, expected ${s.before.text()}")
    }

    /**
     * Settings this app changed that no longer hold the value it wrote, e.g. reset by Android after an
     * update or changed in Settings. Each new one is written to the log once; returns how many there are.
     */
    fun checkDrift(): Int {
        val history = store.history()
        val latest = mutableMapOf<String, Snapshot>()
        history.forEach { if (it.kind == SnapshotKind.APPLY || it.kind == SnapshotKind.RESTORE) latest[it.controlId] = it }
        val drifted = store.pending().keys.mapNotNull { id ->
            val s = latest[id] ?: return@mapNotNull null
            val ns = Namespace.entries.firstOrNull { it.wire == s.namespace }
            val now = if (ns == null) {
                // A Shizuku change: checked only while Shizuku runs; unreadable means not checked, never drifted.
                if (ShellKind.fromWire(s.namespace) == null) return@mapNotNull null
                shell?.stateNow(s) ?: return@mapNotNull null
            } else {
                val key = s.key ?: return@mapNotNull null
                try { access.read(ns, key) } catch (_: SecurityException) { return@mapNotNull null }
            }
            if (now == s.after) null else Triple(s, now, id)
        }
        val logged = log?.entries().orEmpty()
        drifted.forEach { (s, now, id) ->
            val seen = logged.any { it.controlId == id && it.title == DRIFT_TITLE && it.atEpochMs >= s.atEpochMs }
            if (!seen) note(LogLevel.WARNING, DRIFT_TITLE, "This app set ${s.after.text()}, it's now ${now.text()}", id)
        }
        return drifted.size
    }

    private fun read(ns: Namespace, key: String): String? = try { access.read(ns, key) } catch (_: SecurityException) { null }

    companion object {
        /** Restore points share one id in the history; they are told apart by time and label. */
        const val RESTORE_POINT_ID = "restore-point"
        const val DRIFT_TITLE = "Changed back outside this app"
        /** The setting changed, but the audit log couldn't be written, so the change isn't listed there. */
        const val NOT_RECORDED = "The setting changed, but it couldn't be saved to the audit log"
    }

    private fun snapshot(id: String, m: Mechanism.Setting, before: String?, after: String?, kind: SnapshotKind) =
        Snapshot(id, before, after, clock(), m.namespace.wire, m.key, buildFingerprint, kind)
}
