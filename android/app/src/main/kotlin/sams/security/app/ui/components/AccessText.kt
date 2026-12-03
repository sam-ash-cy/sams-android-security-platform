package sams.security.app.ui.components

import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.core.Tier

/**
 * How the detected access level reads on Setup and Settings. Null means detection hasn't finished.
 * SETTINGS_UI is a control tier, never a detected one (TierDetector), so it reads as read-only.
 */
fun accessLabel(tier: Tier?, canWriteSettings: Boolean = false): UiText = UiText.res(
    when (tier) {
        null -> R.string.access_checking
        Tier.NONE, Tier.SETTINGS_UI -> R.string.access_read_only
        Tier.WRITE_SECURE_SETTINGS -> R.string.access_secure_settings
        Tier.SHIZUKU -> if (canWriteSettings) R.string.access_shizuku_and_secure_settings else R.string.access_shizuku
    },
)
