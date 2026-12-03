package sams.security.app.di

import android.content.Context
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import sams.security.app.data.SettingsRepository
import sams.security.app.security.Biometrics
import sams.security.core.AppLock
import sams.security.core.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The app lock (ADR 0018): when it is on, when it locks, and every prompt that unlocks it. */
class LockController(private val appContext: Context, private val settings: () -> SettingsRepository) {
    /** App lock state (ADR 0018). In memory only, so a new process starts locked. */
    val appLock = AppLock(System::currentTimeMillis)

    /**
     * The lock is on and the phone has a screen lock to check against. Without one the lock stays off, so a
     * brand that forces it on can't lock the user out of the app.
     */
    fun isLockEnabled(): Boolean =
        settings().isOn(AppSettings.LOCK_APP) && Biometrics.availability(appContext) == Biometrics.Availability.READY

    fun lockAfterMinutes(): Int = settings().get(AppSettings.LOCK_AFTER).toIntOrNull() ?: 0

    private val lockedFlow = MutableStateFlow(true)

    /** Whether the lock screen shows instead of the app. Starts true; [onAppShown] settles it before the first frame. */
    val locked: StateFlow<Boolean> = lockedFlow.asStateFlow()

    /** Re-reads [locked] after the lock settings change. */
    fun refreshLock() {
        lockedFlow.value = appLock.mustUnlock(isLockEnabled())
    }

    fun onAppHidden() {
        appLock.hidden(lockAfterMinutes())
        refreshLock()
    }

    /** Call just before sending the user to another app's screen, so the return doesn't ask to unlock at once. */
    fun beforeLeavingApp() = appLock.tripStarted()

    fun onAppShown() {
        appLock.shown(lockAfterMinutes())
        refreshLock()
    }

    /** The prompt for the current activity, built in its `onCreate` ([attach]). */
    private var prompt: BiometricPrompt? = null

    /**
     * Who gets the result of the prompt that is showing. Kept here, outside the activity, so a rotation while the
     * prompt is up still delivers it: the new activity's [attach] reconnects the prompt to [deliver].
     */
    private var waiting: ((Biometrics.Result) -> Unit)? = null

    /** Call from every `onCreate`, before the prompt can be shown. */
    fun attach(activity: FragmentActivity) {
        prompt = Biometrics.register(activity, ::deliver)
    }

    /** Call from `onDestroy`, so the prompt doesn't keep a destroyed activity alive. */
    fun detach() {
        prompt = null
    }

    /** Every lock prompt goes through here, so the lock state and [locked] stay in step with it. */
    fun authenticate(activity: FragmentActivity, title: String, subtitle: String?, onResult: (Biometrics.Result) -> Unit) {
        appLock.promptStarted()
        waiting = onResult
        val p = prompt ?: Biometrics.register(activity, ::deliver).also { prompt = it }
        p.authenticate(Biometrics.info(title, subtitle))
    }

    private val unlockErrorFlow = MutableStateFlow<String?>(null)

    /** Why the last unlock from the lock screen failed; here, not in the screen, so a rotation keeps it. */
    val unlockError: StateFlow<String?> = unlockErrorFlow.asStateFlow()

    /** The lock screen's prompt. */
    fun unlock(activity: FragmentActivity, title: String) = authenticate(activity, title, null) { r ->
        unlockErrorFlow.value = (r as? Biometrics.Result.Error)?.message
    }

    private fun deliver(result: Biometrics.Result) {
        // Once per prompt: a late or repeated callback finds nothing waiting.
        val onResult = waiting ?: return
        waiting = null
        appLock.promptEnded(result == Biometrics.Result.Success, lockAfterMinutes())
        refreshLock()
        onResult(result)
    }
}
