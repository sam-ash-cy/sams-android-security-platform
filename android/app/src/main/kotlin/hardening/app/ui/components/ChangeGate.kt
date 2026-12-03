package hardening.app.ui.components

import hardening.app.R
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import hardening.app.di.AppContainer
import hardening.app.di.appContainer
import hardening.app.security.Biometrics
import hardening.core.AppSettings
import hardening.store.LogLevel

/** Whether an action asks for the fingerprint or screen lock again while the app lock is on (ADR 0018). */
enum class Reauth {
    /** Never: hardening a single setting. */
    NONE,

    /** When "Ask again before changes" is on: bundles, undo and restore. */
    CHANGES,

    /** Always: lowering the app's own protections, which the setting above can't switch off. */
    ALWAYS,
}

data class ConfirmText(val title: String, val text: String, val confirmLabel: String)

/**
 * Runs a change after the "Confirm before applying" dialog and, with the lock on, a fresh unlock. A cancelled
 * or failed prompt runs nothing. Show [ChangeGateDialog] on the same screen.
 */
@Stable
class ChangeGate internal constructor(private val container: AppContainer, private val activity: FragmentActivity?) {
    internal var pending by mutableStateOf<Pair<ConfirmText, () -> Unit>?>(null)

    /** [confirm] is shown only while "Confirm before applying" is on; pass null for changes that undo. */
    fun run(confirm: ConfirmText? = null, reauth: Reauth = Reauth.CHANGES, action: () -> Unit) {
        if (confirm != null && container.settings.isOn(AppSettings.CONFIRM_BEFORE_APPLYING)) {
            pending = confirm to { checkIdentity(reauth, action) }
        } else {
            checkIdentity(reauth, action)
        }
    }

    private fun checkIdentity(reauth: Reauth, action: () -> Unit) {
        val ask = when (reauth) {
            Reauth.NONE -> false
            Reauth.CHANGES -> container.settings.isOn(AppSettings.ASK_BEFORE_CHANGES)
            Reauth.ALWAYS -> true
        }
        if (!container.lock.appLock.needsReauth(container.lock.isLockEnabled(), ask)) return action()
        // No activity to show the prompt from: refuse rather than skip the check.
        val host = activity ?: return container.log.report(LogLevel.WARNING, "Couldn't confirm it's you", "No screen to show the prompt on")
        container.lock.authenticate(host, host.getString(R.string.change_gate_prompt_title), host.getString(R.string.change_gate_prompt_subtitle)) { result ->
            when (result) {
                Biometrics.Result.Success -> action()
                Biometrics.Result.Cancelled -> Unit
                is Biometrics.Result.Error -> container.log.report(LogLevel.WARNING, "Couldn't confirm it's you", result.message)
            }
        }
    }
}

@Composable
fun rememberChangeGate(): ChangeGate {
    val container = appContainer()
    val activity = LocalActivity.current as? FragmentActivity
    return remember(container, activity) { ChangeGate(container, activity) }
}

@Composable
fun ChangeGateDialog(gate: ChangeGate) {
    val (text, go) = gate.pending ?: return
    ConfirmDialog(text, onConfirm = { gate.pending = null; go() }, onDismiss = { gate.pending = null })
}
