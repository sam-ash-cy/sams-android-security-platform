package sams.security.app.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import sams.security.app.R
import sams.security.app.ui.UiText

/**
 * The app lock's prompt (ADR 0018). Strong biometrics or the screen lock, the pair Google recommends; with
 * DEVICE_CREDENTIAL there is always a PIN fallback. No CryptoObject: the lock gates the UI and encrypts
 * nothing, so enrolling a new fingerprint can't invalidate a key and lock the user out.
 */
object Biometrics {
    private const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    enum class Availability { READY, NO_SCREEN_LOCK, UNAVAILABLE }

    fun availability(context: Context): Availability = when (BiometricManager.from(context).canAuthenticate(AUTHENTICATORS)) {
        BiometricManager.BIOMETRIC_SUCCESS -> Availability.READY
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Availability.NO_SCREEN_LOCK
        else -> Availability.UNAVAILABLE
    }

    /**
     * How the prompt will look on this phone, read at runtime rather than per model: some phones (reported
     * for the S24) have no strong face unlock, so face isn't offered there.
     */
    fun method(context: Context): UiText = UiText.res(
        if (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS) R.string.lock_method_biometric
        else R.string.lock_method_screen_lock,
    )

    sealed interface Result {
        data object Success : Result
        data object Cancelled : Result
        data class Error(val message: String) : Result
    }

    /**
     * A prompt bound to [activity]. Build one in every `onCreate`: androidx.biometric keeps a prompt that is
     * showing across a rotation, but hands its result only to a prompt built for the new activity. [onResult]
     * runs on the main thread.
     */
    fun register(activity: FragmentActivity, onResult: (Result) -> Unit): BiometricPrompt {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(Result.Success)

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(
                when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_CANCELED, BiometricPrompt.ERROR_NEGATIVE_BUTTON -> Result.Cancelled
                    else -> Result.Error(errString.toString())
                },
            )
            // onAuthenticationFailed is one rejected finger; the prompt stays open, so nothing to do.
        }
        return BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
    }

    fun info(title: String, subtitle: String?): BiometricPrompt.PromptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .apply { subtitle?.let(::setSubtitle) }
        .setAllowedAuthenticators(AUTHENTICATORS)
        .build()
}
