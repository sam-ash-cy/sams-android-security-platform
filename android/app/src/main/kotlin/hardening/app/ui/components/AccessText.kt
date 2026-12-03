package hardening.app.ui.components

import hardening.core.Tier

/**
 * How the detected access level reads on Setup and Settings. Null means detection hasn't finished.
 * SETTINGS_UI is a control tier, never a detected one (TierDetector), so it reads as read-only.
 */
fun accessLabel(tier: Tier?, canWriteSettings: Boolean = false): String = when (tier) {
    null -> "Checking…"
    Tier.NONE, Tier.SETTINGS_UI -> "Read-only"
    Tier.WRITE_SECURE_SETTINGS -> "Secure settings"
    Tier.SHIZUKU -> if (canWriteSettings) "Shizuku and secure settings" else "Shizuku"
}
