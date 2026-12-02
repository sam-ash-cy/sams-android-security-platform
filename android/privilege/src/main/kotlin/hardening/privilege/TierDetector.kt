package hardening.privilege

import android.content.Context
import android.content.pm.PackageManager
import hardening.core.Tier

/** Detects the highest privilege tier available (ADR 0006). Shizuku arrives in M3. */
class TierDetector(private val context: Context) {
    fun current(): Tier =
        if (context.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED) {
            Tier.WRITE_SECURE_SETTINGS
        } else {
            Tier.NONE
        }
}
