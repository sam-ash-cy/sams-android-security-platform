package hardening.app.ui

import hardening.core.Control
import hardening.store.ChangeResult

/**
 * What the user reads after a change, undo or restore. Kept in one place so every screen words the same
 * result the same way. Failures point to the App log, where the reasons are kept.
 */
object ChangeMessages {
    /** One control was set. [shown] turns a stored value into its label. */
    fun changed(result: ChangeResult, shown: (String) -> String = { it }): String = when (result) {
        is ChangeResult.Verified -> "Done. It's now ${result.value?.let(shown) ?: "not set"}"
        is ChangeResult.Rejected -> "Android itself reset this to ${result.readBack?.let(shown) ?: "not set"}, so nothing changed. This isn't a permission the app can ask for. Try changing it in Settings"
        is ChangeResult.Failed -> "Not changed: ${result.reason}"
    }

    fun bundleApplied(results: List<Pair<Control, ChangeResult>>, skipped: Int): String {
        if (results.isEmpty()) return "Nothing to apply."
        val verified = results.count { it.second is ChangeResult.Verified }
        val rejected = results.count { it.second is ChangeResult.Rejected }
        val failed = results.size - verified - rejected
        return listOfNotNull(
            "$verified of ${results.size} applied and verified",
            rejected.takeIf { it > 0 }?.let { "$it rejected by the system" },
            failed.takeIf { it > 0 }?.let { "$it not changed" },
            skipped.takeIf { it > 0 }?.let { "$it skipped" },
        ).joinToString(", ") + "."
    }

    fun bundleUndone(results: Map<String, ChangeResult>): String {
        if (results.isEmpty()) return "Nothing to undo."
        val ok = results.values.count { it is ChangeResult.Verified }
        return when {
            ok == results.size -> if (ok == 1) "Undid 1 change." else "Undid $ok changes."
            else -> "Undid $ok of ${results.size} changes. See the App log for the rest."
        }
    }

    fun restored(results: Collection<ChangeResult>): String {
        val failed = results.count { it !is ChangeResult.Verified }
        return when {
            results.isEmpty() -> "Nothing changed since that restore point"
            failed == 0 -> if (results.size == 1) "Restored 1 setting" else "Restored ${results.size} settings"
            else -> "Restored ${results.size - failed} of ${results.size}. See the App log for the rest"
        }
    }

    fun allUndone(results: Collection<ChangeResult>): String {
        val failed = results.count { it !is ChangeResult.Verified }
        return "Undid ${results.size - failed} of ${results.size}" + if (failed > 0) " ($failed could not be undone)" else ""
    }

    fun undone(result: ChangeResult): String =
        if (result is ChangeResult.Verified) "Undone, put back as it was"
        else "Couldn't undo it: ${(result as? ChangeResult.Failed)?.reason ?: "Android kept another value"}"
}
