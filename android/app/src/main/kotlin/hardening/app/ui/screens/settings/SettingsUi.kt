package hardening.app.ui.screens.settings

import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import hardening.core.AppSettings
import hardening.core.BackgroundChecks
import hardening.core.Tier
import hardening.app.ui.UiText
import hardening.app.ui.components.accessLabel

/** One switch on the page. [lockedBy] names the brand when the user can't change it. */
@Immutable
data class SwitchUi(val key: String, val title: String, val supporting: String, val on: Boolean, val lockedBy: String? = null, val enabled: Boolean = true)

@Immutable
data class SettingsUi(
    /** The lock switch, then "Ask again before changes" while the lock is on. */
    val lock: List<SwitchUi>,
    /** Minutes from [AppSettings.LOCK_AFTER_MINUTES], or null while the lock is off or the row is hidden. */
    val lockAfter: String?,
    val lockAfterLockedBy: String?,
    val security: List<SwitchUi>,
    val changes: List<SwitchUi>,
    /** "Check in the background", then the notification switches while it is on. */
    val background: List<SwitchUi>,
    /** Hours from [AppSettings.CHECK_EVERY_HOURS], or null while the check is off or the row is hidden. */
    val checkEvery: String?,
    val checkEveryLockedBy: String?,
    /** A notification is on (or was just refused) but the phone blocks this app's notifications. */
    val notificationsBlocked: Boolean,
    /** Battery row text while the check is on; null otherwise. */
    val battery: String?,
    val theme: String?,
    val themeLockedBy: String?,
    val access: UiText,
    val version: String,
)

object SettingsMapper {
    /** Builds the page from effective [values]; rows the brand hides are left out (ADR 0018). */
    fun toUi(
        values: Map<String, String>,
        locked: (String) -> Boolean,
        hidden: (String) -> Boolean,
        appName: String,
        tier: Tier?,
        sdk: Int,
        version: String,
        lockReady: Boolean = true,
        lockMethod: String = "your screen lock",
        notificationsAllowed: Boolean = true,
        notificationsRefused: Boolean = false,
        batteryUnrestricted: Boolean = true,
    ): SettingsUi {
        fun switch(key: String, title: String, supporting: String, enabled: Boolean = true) =
            SwitchUi(key, title, supporting, values[key] == "true", appName.takeIf { locked(key) }, enabled)
                .takeUnless { hidden(key) }
        val lockOn = values[AppSettings.LOCK_APP] == "true"
        val checkOn = values[AppSettings.BACKGROUND_CHECK] == "true" && !hidden(AppSettings.BACKGROUND_CHECK)
        return SettingsUi(
            lock = listOfNotNull(
                switch(
                    AppSettings.LOCK_APP, "Lock app",
                    when {
                        !lockReady && lockOn -> "Off until the phone has a screen lock again."
                        !lockReady -> "Set a screen lock in the phone's Settings first."
                        else -> "Recommended. Asks for $lockMethod when you open the app."
                    },
                    // Turning it off still works without a screen lock; turning it on needs one.
                    enabled = lockReady || lockOn,
                ),
                if (lockOn) switch(AppSettings.ASK_BEFORE_CHANGES, "Ask again before changes", "Asks again before a bundle, undo or restore, at most once a minute.") else null,
            ),
            lockAfter = values[AppSettings.LOCK_AFTER].takeIf { lockOn && !hidden(AppSettings.LOCK_AFTER) && !hidden(AppSettings.LOCK_APP) },
            lockAfterLockedBy = appName.takeIf { locked(AppSettings.LOCK_AFTER) },
            security = listOfNotNull(
                switch(AppSettings.HIDE_IN_RECENTS, "Hide in Recents", "Recent apps shows a blank card instead of this app's screen."),
                switch(AppSettings.BLOCK_SCREENSHOTS, "Block screenshots", "Stops screenshots and screen recording of this app."),
                switch(
                    AppSettings.BLOCK_OVERLAYS, "Block other apps' overlays",
                    if (sdk >= Build.VERSION_CODES.S) "Hides other apps' floating windows while this app is open, so they can't cover a button."
                    else "Needs Android 12 or later.",
                    enabled = sdk >= Build.VERSION_CODES.S,
                ),
            ),
            changes = listOfNotNull(
                switch(AppSettings.CONFIRM_BEFORE_APPLYING, "Confirm before applying", "Asks before a change or bundle is applied."),
                switch(AppSettings.SHOW_ADVANCED, "Show advanced controls", "Also lists preinstalled apps that are risky to turn off. Some features or apps may stop working."),
                switch(AppSettings.SHOW_EXPERIMENTAL, "Show experimental controls", "Also lists checks not yet confirmed on real phones. They may not work on yours."),
                switch(AppSettings.AUTO_RESTORE_POINT, "Restore point before a bundle", "Saves a restore point before a bundle changes anything."),
            ),
            background = listOfNotNull(
                switch(AppSettings.BACKGROUND_CHECK, "Check in the background", "Checks the settings this app changed while the battery isn't low. Nothing leaves the phone."),
                // Notifications come only from the background check, so they show only while it is on.
                if (checkOn) switch(AppSettings.NOTIFY_DRIFT, "Notify when a setting is changed back", "Names the settings, never their values.") else null,
                if (checkOn) switch(AppSettings.NOTIFY_SHIZUKU, "Notify when Shizuku stops", "Changes made with Shizuku aren't checked while it's stopped.") else null,
                if (checkOn) switch(AppSettings.NOTIFY_OLD_PATCH, "Notify when the security update is old", "Over ${BackgroundChecks.OLD_PATCH_DAYS} days old.") else null,
            ),
            checkEvery = values[AppSettings.CHECK_EVERY].takeIf { checkOn && !hidden(AppSettings.CHECK_EVERY) },
            checkEveryLockedBy = appName.takeIf { locked(AppSettings.CHECK_EVERY) },
            notificationsBlocked = !notificationsAllowed && (notificationsRefused || (checkOn && NOTIFY_KEYS.any { values[it] == "true" })),
            battery = if (!checkOn) null
            else if (batteryUnrestricted) "Not limited. Checks run on schedule."
            else "Samsung may put this app to sleep and stop the checks. In the app's Battery page, choose Unrestricted.",
            theme = values[AppSettings.THEME].takeUnless { hidden(AppSettings.THEME) },
            themeLockedBy = appName.takeIf { locked(AppSettings.THEME) },
            access = accessLabel(tier),
            version = version,
        )
    }

    val CHECK_EVERY = listOf("12" to "Every 12 hours", "24" to "Every day", "168" to "Every week")

    val LOCK_AFTER = listOf("0" to "Immediately", "1" to "After 1 minute", "5" to "After 5 minutes", "15" to "After 15 minutes")

    /** True when turning [key] to [on] makes the app's own protection weaker. */
    fun lowers(key: String, on: Boolean): Boolean = AppSettings.keys[key]?.secure?.let { it != on.toString() } == true

    val THEMES = listOf("system" to "Same as the phone", "light" to "Light", "dark" to "Dark")
}

/** Notification switches; turning one on may need Android's notification permission first. */
internal val NOTIFY_KEYS = setOf(AppSettings.NOTIFY_DRIFT, AppSettings.NOTIFY_SHIZUKU, AppSettings.NOTIFY_OLD_PATCH)
