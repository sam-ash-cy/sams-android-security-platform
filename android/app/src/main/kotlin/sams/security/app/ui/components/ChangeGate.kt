package sams.security.app.ui.components

import sams.security.app.R
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import sams.security.app.ui.UiText
import kotlinx.coroutines.CoroutineScope
import java.lang.ref.WeakReference
import androidx.lifecycle.viewmodel.compose.viewModel
import sams.security.app.di.AppContainer
import sams.security.app.di.appContainer
import sams.security.app.security.Biometrics
import sams.security.core.AppSettings
import sams.security.store.LogLevel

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
 *
 * Kept in the screen's ViewModel, so the dialog stays open across a rotation; [activity] is the current one.
 */
@Stable
class ChangeGate internal constructor(private val container: AppContainer) : ViewModel() {
    internal var pending by mutableStateOf<Pair<ConfirmText, () -> Unit>?>(null)
    /** Weak, so this ViewModel never keeps an activity alive; the effect in [rememberChangeGate] keeps it current. */
    private var activityRef: WeakReference<FragmentActivity>? = null
    internal var activity: FragmentActivity?
        get() = activityRef?.get()
        set(value) { activityRef = value?.let(::WeakReference) }

    /** For the work a gated action starts: a rotation doesn't cancel it, unlike a composition's scope. */
    val scope: CoroutineScope get() = viewModelScope

    /** The screen's last change message and reload counter, kept across a rotation with the work above. */
    var message by mutableStateOf<UiText?>(null)
    var version by mutableIntStateOf(0)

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
    val gate = viewModel { ChangeGate(container) }
    // The gate outlives the activity, so it holds only the one on screen now, never a destroyed one.
    DisposableEffect(gate, activity) {
        gate.activity = activity
        onDispose { if (gate.activity === activity) gate.activity = null }
    }
    return gate
}

@Composable
fun ChangeGateDialog(gate: ChangeGate) {
    val (text, go) = gate.pending ?: return
    ConfirmDialog(text, onConfirm = { gate.pending = null; go() }, onDismiss = { gate.pending = null })
}
