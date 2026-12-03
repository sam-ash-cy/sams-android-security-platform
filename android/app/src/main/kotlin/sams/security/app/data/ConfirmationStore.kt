package sams.security.app.data

import android.content.Context
import android.os.Build
import sams.security.core.Confirmation
import sams.security.core.Confirmations

/** Settings-only controls the user said they changed (ADR 0007). [onChange] re-runs the audit. */
class ConfirmationStore(private val appContext: Context, private val onChange: () -> Unit) {
    private val confirmPrefs by lazy { appContext.getSharedPreferences("confirmations", Context.MODE_PRIVATE) }

    /** Settings-only controls the user said they changed, by control id (ADR 0007). */
    fun confirmations(): Map<String, Confirmation> =
        confirmPrefs.all.mapNotNull { (id, v) -> (v as? String)?.let(Confirmations::decode)?.let { id to it } }.toMap()

    /** Records that the user changed [controlId] in Settings on this build, or clears it. Re-runs the audit. */
    fun setConfirmed(controlId: String, confirmed: Boolean) {
        confirmPrefs.edit().apply {
            if (confirmed) putString(controlId, Confirmations.encode(Confirmation(System.currentTimeMillis(), Build.FINGERPRINT)))
            else remove(controlId)
        }.apply()
        onChange()
    }
}
