package hardening.store

import hardening.core.Control
import hardening.core.DeniedException
import hardening.core.DenyList
import hardening.core.Evaluator
import hardening.core.Mechanism
import hardening.core.Namespace
import hardening.core.SettingCommands
import hardening.core.SettingsAccess
import hardening.core.ShellKind
import hardening.core.wire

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
    private val clock: () -> Long,
) {
    fun pending(): Map<String, Snapshot> = store.pending()
    fun history(): List<Snapshot> = store.history()

    /** Applies [c]; [app] picks the app for controls that apply to any app (ADR 0006, Shizuku tier). */
    fun apply(c: Control, app: String?): ChangeResult =
        if (c.mechanism is Mechanism.Setting) apply(c)
        else shell?.apply(c, app) ?: ChangeResult.Failed("Needs Shizuku")

    fun apply(c: Control): ChangeResult {
        SettingCommands.unwritableReason(c)?.let { return ChangeResult.Failed(it) }
        DenyList.check(c)
        val m = c.mechanism as Mechanism.Setting
        val want = SettingCommands.hardenedValue(c)!!
        val hardened = c.hardened!!
        // A key this app may not read can't be verified or restored, so it is never written.
        val current = try {
            access.read(m.namespace, m.key)
        } catch (_: SecurityException) {
            return ChangeResult.Failed("Android doesn't let this app read this key, so it can't verify or undo a change")
        }
        if (current != null && Evaluator.matches(hardened, current)) return ChangeResult.Verified(current)
        // Android won't delete System keys, so an unset System key is restored to the platform default.
        val before = if (current == null && m.namespace == Namespace.SYSTEM) {
            c.default ?: return ChangeResult.Failed("This key is unset and has no known default, so it couldn't be undone")
        } else {
            current
        }

        val write = SettingCommands.put(m.namespace, m.key, want)
        // Refuse a change we could not undo, e.g. a current value the allowlist regex won't accept.
        val undo = try {
            SettingCommands.restore(m.namespace, m.key, before)
        } catch (_: DeniedException) {
            return ChangeResult.Failed("The current value can't be restored safely, so it was left alone")
        }

        try {
            store.record(snapshot(c.id, m, before, want, SnapshotKind.APPLY))
        } catch (e: Exception) {
            return ChangeResult.Failed("Couldn't save the undo snapshot, so nothing was changed")
        }
        try {
            access.run(write)
        } catch (e: Exception) {
            if (read(m.namespace, m.key) == before) {
                store.record(snapshot(c.id, m, before, before, SnapshotKind.REJECTED))
            }
            return ChangeResult.Failed(e.message ?: e::class.simpleName ?: "Write failed")
        }
        val back = read(m.namespace, m.key)
        if (back != null && Evaluator.matches(hardened, back)) return ChangeResult.Verified(back)

        // Rejected by system (One UI does this silently for some keys): put the old value back.
        runCatching { access.run(undo) }
        if (read(m.namespace, m.key) != before) {
            // Keep the APPLY pending so Undo can still restore the original.
            return ChangeResult.Failed("Rejected by system (read back ${back ?: "unset"}) and the old value couldn't be put back; use Undo")
        }
        store.record(snapshot(c.id, m, back, before, SnapshotKind.REJECTED))
        return ChangeResult.Rejected(back)
    }

    fun revert(controlId: String): ChangeResult {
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
        store.record(Snapshot(controlId, current, s.before, clock(), s.namespace, key, buildFingerprint, SnapshotKind.REVERT))
        return ChangeResult.Verified(back)
    }

    /** "Undo all": restores every pending change, newest first. */
    fun revertAll(): Map<String, ChangeResult> =
        store.pending().values.sortedByDescending { it.atEpochMs }.associate { it.controlId to revert(it.controlId) }

    private fun read(ns: Namespace, key: String): String? = try { access.read(ns, key) } catch (_: SecurityException) { null }

    private fun snapshot(id: String, m: Mechanism.Setting, before: String?, after: String?, kind: SnapshotKind) =
        Snapshot(id, before, after, clock(), m.namespace.wire, m.key, buildFingerprint, kind)
}
