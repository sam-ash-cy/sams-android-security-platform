package sams.security.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/**
 * Starts the first intent something can handle. False when none could be opened. Samsung builds drop some
 * Settings screens, and a few need a permission the app doesn't hold, so callers pass a fallback.
 */
fun startFirst(context: Context, vararg intents: Intent): Boolean = intents.any { intent ->
    try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
