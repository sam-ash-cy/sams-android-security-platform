package hardening.privilege

import android.content.Context
import android.content.pm.PackageManager
import hardening.core.Tier

/** Detects the highest privilege tier available (ADR 0006). */
class TierDetector(private val context: Context, private val shizuku: ShizukuAccess? = null) {
    fun current(): Tier = when {
        shizuku?.isReady() == true -> Tier.SHIZUKU
        canWriteSettings() -> Tier.WRITE_SECURE_SETTINGS
        else -> Tier.NONE
    }

    /** Settings writes use the app's own permission, so they need this grant even at tier `shizuku`. */
    fun canWriteSettings(): Boolean =
        context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED
}
