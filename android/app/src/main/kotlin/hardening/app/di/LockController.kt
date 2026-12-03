package hardening.app.di

import android.content.Context
import androidx.fragment.app.FragmentActivity
import hardening.app.data.SettingsRepository
import hardening.app.security.Biometrics
import hardening.core.AppLock
import hardening.core.AppSettings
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

    /** Every lock prompt goes through here, so the lock state and [locked] stay in step with it. */
    fun authenticate(activity: FragmentActivity, title: String, subtitle: String?, onResult: (Biometrics.Result) -> Unit) {
        appLock.promptStarted()
        Biometrics.prompt(activity, title, subtitle) { result ->
            appLock.promptEnded(result == Biometrics.Result.Success, lockAfterMinutes())
            refreshLock()
            onResult(result)
        }
    }
}
