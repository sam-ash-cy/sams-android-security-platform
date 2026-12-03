package sams.security.app.ui

import sams.security.app.R
import sams.security.core.Control
import sams.security.store.ChangeResult

/**
 * What the user reads after a change, undo or restore. Kept in one place so every screen words the same
 * result the same way. Failures point to the App log, where the reasons are kept. Reasons come from
 * `:shared:store` and stay as they are; stored values arrive already turned into labels.
 */
object ChangeMessages {
    /** One control was set. [shown] turns a stored value into its label. */
    fun changed(result: ChangeResult, shown: (String) -> String = { it }): UiText = when (result) {
        is ChangeResult.Verified -> UiText.res(R.string.change_done_now, valueOrNotSet(result.value, shown))
        is ChangeResult.Rejected -> UiText.res(R.string.change_rejected, valueOrNotSet(result.readBack, shown))
        is ChangeResult.Failed -> UiText.res(R.string.change_failed, result.reason)
    }

    private fun valueOrNotSet(value: String?, shown: (String) -> String): Any =
        value?.let(shown) ?: UiText.res(R.string.change_not_set)

    /** "N of M applied and verified, …" with only the parts that apply, joined pairwise so it stays a resource. */
    fun bundleApplied(results: List<Pair<Control, ChangeResult>>, skipped: Int): UiText {
        if (results.isEmpty()) return UiText.res(R.string.change_bundle_nothing_to_apply)
        val verified = results.count { it.second is ChangeResult.Verified }
        val rejected = results.count { it.second is ChangeResult.Rejected }
        val failed = results.size - verified - rejected
        val parts = listOfNotNull(
            UiText.plural(R.plurals.change_bundle_applied, verified, verified, results.size),
            rejected.takeIf { it > 0 }?.let { UiText.plural(R.plurals.change_bundle_rejected, it) },
            failed.takeIf { it > 0 }?.let { UiText.plural(R.plurals.change_bundle_not_changed, it) },
            skipped.takeIf { it > 0 }?.let { UiText.plural(R.plurals.change_bundle_skipped, it) },
        )
        return UiText.res(R.string.change_sentence, parts.reduce { acc, next -> UiText.res(R.string.change_list_join, acc, next) })
    }

    fun bundleUndone(results: Map<String, ChangeResult>): UiText {
        if (results.isEmpty()) return UiText.res(R.string.change_bundle_nothing_to_undo)
        val ok = results.values.count { it is ChangeResult.Verified }
        return when {
            ok == results.size -> UiText.plural(R.plurals.change_bundle_undid, ok)
            else -> UiText.plural(R.plurals.change_bundle_undid_some, results.size, ok, results.size)
        }
    }

    fun restored(results: Collection<ChangeResult>): UiText {
        val failed = results.count { it !is ChangeResult.Verified }
        return when {
            results.isEmpty() -> UiText.res(R.string.change_restored_nothing)
            failed == 0 -> UiText.plural(R.plurals.change_restored, results.size)
            else -> UiText.res(R.string.change_restored_some, results.size - failed, results.size)
        }
    }

    fun allUndone(results: Collection<ChangeResult>): UiText {
        val failed = results.count { it !is ChangeResult.Verified }
        return if (failed > 0) UiText.plural(R.plurals.change_all_undone_some_failed, failed, results.size - failed, results.size, failed)
        else UiText.res(R.string.change_all_undone, results.size - failed, results.size)
    }

    fun undone(result: ChangeResult): UiText =
        if (result is ChangeResult.Verified) UiText.res(R.string.change_undone)
        else UiText.res(R.string.change_undo_failed, (result as? ChangeResult.Failed)?.reason ?: UiText.res(R.string.change_undo_kept_other))
}
