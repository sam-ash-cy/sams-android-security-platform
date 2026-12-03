package sams.security.store

import sams.security.core.Control
import sams.security.core.DeniedException
import sams.security.core.DenyList
import sams.security.core.ShellCommands
import sams.security.core.ShellKind
import sams.security.core.ShellRunner
import sams.security.core.ShellState
import sams.security.core.ShellTarget

/**
 * Snapshot, write, read back, revert (ADR 0007) for Shizuku-tier controls: packages, app-ops,
 * runtime permissions and background data. Same rules as [ChangeManager]: the undo command is
 * built and the snapshot stored before anything is written, and every argv comes from [ShellCommands].
 */
class ShellChangeManager(
    private val store: SnapshotStore,
    private val runner: ShellRunner,
    private val buildFingerprint: String,
    private val clock: () -> Long,
) {
    private data class Current(val state: String, val uid: Int?)

    fun apply(c: Control, app: String?, bundleId: String? = null): ChangeResult {
        DenyList.violation(c)?.let { return ChangeResult.Failed(it) }
        val t = try {
            ShellCommands.target(c, app)
        } catch (e: IllegalArgumentException) {
            return ChangeResult.Failed(e.message ?: "Not a Shizuku change")
        } catch (e: DeniedException) {
            return ChangeResult.Failed(e.message ?: "Denied")
        }
        val id = ShellCommands.snapshotId(c, t)
        val want = ShellCommands.hardenedState(c, t)
        val now = when (val r = read(t)) {
            is Read.Ok -> r.current
            is Read.Fail -> return ChangeResult.Failed(r.reason)
        }
        if (now.state == want) return ChangeResult.Verified(now.state)

        val (write, undo) = try {
            ShellCommands.writeArgv(t, want, now.uid) to ShellCommands.writeArgv(t, now.state, now.uid)
        } catch (e: DeniedException) {
            return ChangeResult.Failed("The current state can't be restored safely, so it was left alone")
        }
        try {
            store.record(snapshot(id, t, now.state, want, SnapshotKind.APPLY).copy(bundleId = bundleId))
        } catch (_: Exception) {
            return ChangeResult.Failed("Couldn't save the undo snapshot, so nothing was changed")
        }

        val failure = exec(write)
        val back = (read(t) as? Read.Ok)?.current?.state
        if (failure != null) {
            if (back == now.state) runCatching { store.record(snapshot(id, t, now.state, now.state, SnapshotKind.REJECTED)) }
            return ChangeResult.Failed(failure)
        }
        if (back == want) return ChangeResult.Verified(back)

        exec(undo)
        if ((read(t) as? Read.Ok)?.current?.state != now.state) {
            return ChangeResult.Failed("Rejected by system (read back ${back ?: "unknown"}) and the old state couldn't be put back. Use Undo")
        }
        if (runCatching { store.record(snapshot(id, t, back, now.state, SnapshotKind.REJECTED)) }.isFailure) {
            return ChangeResult.Failed(ChangeManager.NOT_RECORDED)
        }
        // Android keeps an app-op at `default` for an app that doesn't ask for its permission.
        if (t.kind == ShellKind.APPOP && now.state == "default" && back == "default") {
            return ChangeResult.Failed(APP_DOESNT_ASK)
        }
        return ChangeResult.Rejected(back)
    }

    fun revert(s: Snapshot): ChangeResult {
        val kind = ShellKind.fromWire(s.namespace) ?: return ChangeResult.Failed("Snapshot is not a Shizuku change")
        val key = s.key ?: return ChangeResult.Failed("Snapshot has no target")
        val before = s.before ?: return ChangeResult.Failed("Snapshot has no previous state")
        val t = try {
            ShellTarget.fromKey(kind, key)
        } catch (e: IllegalArgumentException) {
            return ChangeResult.Failed(e.message ?: "Bad snapshot")
        }
        val now = when (val r = read(t)) {
            is Read.Ok -> r.current
            is Read.Fail -> return ChangeResult.Failed(r.reason)
        }
        val cmd = try {
            ShellCommands.writeArgv(t, before, now.uid)
        } catch (e: DeniedException) {
            return ChangeResult.Failed(e.message ?: "Denied")
        }
        if (now.state != before) exec(cmd)?.let { return ChangeResult.Failed(it) }
        val back = (read(t) as? Read.Ok)?.current?.state
        if (back != before) return ChangeResult.Failed("Read back ${back ?: "unknown"}, expected $before")
        if (runCatching { store.record(Snapshot(s.controlId, now.state, before, clock(), kind.wire, key, buildFingerprint, SnapshotKind.REVERT)) }.isFailure) {
            return ChangeResult.Failed(ChangeManager.NOT_RECORDED)
        }
        return ChangeResult.Verified(back)
    }

    /**
     * Read-only state of [c] for the audit, for controls with a fixed target. Runs only read verbs;
     * per-app controls are [ShellState.NotChecked] because no app has been chosen.
     */
    fun state(c: Control): ShellState {
        if (ShellCommands.needsApp(c)) return ShellState.NotChecked
        val t = try { ShellCommands.target(c, null) } catch (e: Exception) {
            return ShellState.Unreadable(e.message ?: "Can't be checked")
        }
        return when (val r = read(t)) {
            is Read.Ok -> ShellState.Current(r.current.state)
            is Read.Fail -> when {
                r.notInstalled -> ShellState.NotInstalled
                r.noShell -> ShellState.NotChecked
                else -> ShellState.Unreadable(r.reason)
            }
        }
    }

    /**
     * The state now for the target a snapshot recorded, or null when it can't be read (Shizuku off,
     * app gone, not a Shizuku snapshot). Used by [ChangeManager.checkDrift].
     */
    fun stateNow(s: Snapshot): String? {
        val kind = ShellKind.fromWire(s.namespace) ?: return null
        val t = runCatching { ShellTarget.fromKey(kind, s.key ?: return null) }.getOrNull() ?: return null
        return (read(t) as? Read.Ok)?.current?.state
    }

    private sealed interface Read {
        data class Ok(val current: Current) : Read
        data class Fail(val reason: String, val notInstalled: Boolean = false, val noShell: Boolean = false) : Read
    }

    private fun read(t: ShellTarget): Read {
        if (t.kind == ShellKind.SENSOR) {
            // Device-wide switch: no app to look up.
            val out = run(ShellCommands.readArgv(t)) ?: return Read.Fail(NO_SHELL, noShell = true)
            val state = ShellCommands.sensorState(out.stdout, t.pkg) ?: return Read.Fail("Couldn't read the current state")
            return Read.Ok(Current(state, null))
        }
        val listed = run(ShellCommands.installed(t.pkg)) ?: return Read.Fail(NO_SHELL, noShell = true)
        val uid = ShellCommands.uid(listed.stdout, t.pkg) ?: return Read.Fail("${t.pkg} isn't installed for this user", notInstalled = true)
        val out = run(ShellCommands.readArgv(t)) ?: return Read.Fail(NO_SHELL, noShell = true)
        if (out.exitCode != 0) return Read.Fail(out.stderr.ifBlank { "Couldn't read the current state" }.trim())
        val state = ShellCommands.parseState(t, out.stdout, uid)
            ?: return Read.Fail(if (t.kind == ShellKind.PERMISSION) "${t.pkg} doesn't use this permission" else "Couldn't read the current state")
        return Read.Ok(Current(state, uid))
    }

    /** Null on success, else a readable reason. */
    private fun exec(argv: List<String>): String? {
        val out = run(argv) ?: return "Shizuku isn't available"
        if (out.exitCode == 0 && !out.stdout.contains("Exception") && !out.stderr.contains("Exception")) return null
        return (out.stderr.ifBlank { out.stdout }).lineSequence().firstOrNull { it.isNotBlank() }?.trim()
            ?: "Command failed (exit ${out.exitCode})"
    }

    private fun run(argv: List<String>) = try { runner.run(argv) } catch (_: Exception) { null }

    private companion object {
        const val NO_SHELL = "Shizuku isn't available"
        const val APP_DOESNT_ASK = "This app doesn't ask for this permission, so Android keeps it at the default and the app can't use it"
    }

    private fun snapshot(id: String, t: ShellTarget, before: String?, after: String?, kind: SnapshotKind) =
        Snapshot(id, before, after, clock(), t.kind.wire, t.key, buildFingerprint, kind)
}
