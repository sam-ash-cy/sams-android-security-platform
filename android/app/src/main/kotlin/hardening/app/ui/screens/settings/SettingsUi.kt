package hardening.app.ui.screens.settings

import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import hardening.app.R
import hardening.core.AppSettings
import hardening.core.BackgroundChecks
import hardening.core.Tier
import hardening.app.ui.UiText
import hardening.app.ui.components.accessLabel

/** One switch on the page. [lockedBy] names the brand when the user can't change it. */
@Immutable
data class SwitchUi(val key: String, val title: UiText, val supporting: UiText, val on: Boolean, val lockedBy: String? = null, val enabled: Boolean = true)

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
    val battery: UiText?,
    val theme: String?,
    /** Days from [AppSettings.LOG_RETENTION_DAYS], or null when the brand hides the row. */
    val logRetention: String? = null,
    val logRetentionLockedBy: String? = null,
    /** "Clear app log" and "Clear audit log"; a brand may hide both ([AppSettings.CLEAR_LOG]). */
    val showClearLogs: Boolean = true,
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
        lockMethod: UiText = UiText.res(R.string.settings_lock_method_default),
        notificationsAllowed: Boolean = true,
        notificationsRefused: Boolean = false,
        batteryUnrestricted: Boolean = true,
    ): SettingsUi {
        fun switch(key: String, @StringRes title: Int, supporting: UiText, enabled: Boolean = true) =
            SwitchUi(key, UiText.res(title), supporting, values[key] == "true", appName.takeIf { locked(key) }, enabled)
                .takeUnless { hidden(key) }
        fun switch(key: String, @StringRes title: Int, @StringRes supporting: Int) = switch(key, title, UiText.res(supporting))
        val lockOn = values[AppSettings.LOCK_APP] == "true"
        val checkOn = values[AppSettings.BACKGROUND_CHECK] == "true" && !hidden(AppSettings.BACKGROUND_CHECK)
        return SettingsUi(
            lock = listOfNotNull(
                switch(
                    AppSettings.LOCK_APP, R.string.settings_lock_app,
                    when {
                        !lockReady && lockOn -> UiText.res(R.string.settings_lock_off_until_screen_lock)
                        !lockReady -> UiText.res(R.string.settings_lock_needs_screen_lock)
                        else -> UiText.res(R.string.settings_lock_recommended, lockMethod)
                    },
                    // Turning it off still works without a screen lock; turning it on needs one.
                    enabled = lockReady || lockOn,
                ),
                if (lockOn) switch(AppSettings.ASK_BEFORE_CHANGES, R.string.settings_ask_before_changes, R.string.settings_ask_before_changes_supporting) else null,
            ),
            lockAfter = values[AppSettings.LOCK_AFTER].takeIf { lockOn && !hidden(AppSettings.LOCK_AFTER) && !hidden(AppSettings.LOCK_APP) },
            lockAfterLockedBy = appName.takeIf { locked(AppSettings.LOCK_AFTER) },
            security = listOfNotNull(
                switch(AppSettings.HIDE_IN_RECENTS, R.string.settings_hide_in_recents, R.string.settings_hide_in_recents_supporting),
                switch(AppSettings.BLOCK_SCREENSHOTS, R.string.settings_block_screenshots, R.string.settings_block_screenshots_supporting),
                switch(
                    AppSettings.BLOCK_OVERLAYS, R.string.settings_block_overlays,
                    if (sdk >= Build.VERSION_CODES.S) UiText.res(R.string.settings_block_overlays_supporting)
                    else UiText.res(R.string.settings_block_overlays_needs_12),
                    enabled = sdk >= Build.VERSION_CODES.S,
                ),
            ),
            changes = listOfNotNull(
                switch(AppSettings.CONFIRM_BEFORE_APPLYING, R.string.settings_confirm_before_applying, R.string.settings_confirm_before_applying_supporting),
                switch(AppSettings.SHOW_ADVANCED, R.string.settings_show_advanced, R.string.settings_show_advanced_supporting),
                switch(AppSettings.SHOW_EXPERIMENTAL, R.string.settings_show_experimental, R.string.settings_show_experimental_supporting),
                switch(AppSettings.AUTO_RESTORE_POINT, R.string.settings_auto_restore_point, R.string.settings_auto_restore_point_supporting),
            ),
            background = listOfNotNull(
                switch(AppSettings.BACKGROUND_CHECK, R.string.settings_background_check, R.string.settings_background_check_supporting),
                // Notifications come only from the background check, so they show only while it is on.
                if (checkOn) switch(AppSettings.NOTIFY_DRIFT, R.string.settings_notify_drift, R.string.settings_notify_drift_supporting) else null,
                if (checkOn) switch(AppSettings.NOTIFY_SHIZUKU, R.string.settings_notify_shizuku, R.string.settings_notify_shizuku_supporting) else null,
                if (checkOn) {
                    switch(
                        AppSettings.NOTIFY_OLD_PATCH, R.string.settings_notify_old_patch,
                        UiText.plural(R.plurals.settings_notify_old_patch_supporting, BackgroundChecks.OLD_PATCH_DAYS),
                    )
                } else null,
            ),
            checkEvery = values[AppSettings.CHECK_EVERY].takeIf { checkOn && !hidden(AppSettings.CHECK_EVERY) },
            checkEveryLockedBy = appName.takeIf { locked(AppSettings.CHECK_EVERY) },
            notificationsBlocked = !notificationsAllowed && (notificationsRefused || (checkOn && NOTIFY_KEYS.any { values[it] == "true" })),
            battery = if (!checkOn) null
            else if (batteryUnrestricted) UiText.res(R.string.settings_battery_unrestricted)
            else UiText.res(R.string.settings_battery_limited),
            theme = values[AppSettings.THEME].takeUnless { hidden(AppSettings.THEME) },
            themeLockedBy = appName.takeIf { locked(AppSettings.THEME) },
            logRetention = values[AppSettings.LOG_RETENTION].takeUnless { hidden(AppSettings.LOG_RETENTION) },
            logRetentionLockedBy = appName.takeIf { locked(AppSettings.LOG_RETENTION) },
            showClearLogs = !hidden(AppSettings.CLEAR_LOG),
            access = accessLabel(tier),
            version = version,
        )
    }

    val CHECK_EVERY = listOf(
        "12" to UiText.res(R.string.settings_check_every_12_hours),
        "24" to UiText.res(R.string.settings_check_every_day),
        "168" to UiText.res(R.string.settings_check_every_week),
    )

    /** Whole row headlines ("Lock after 5 minutes"): a word can't be lower-cased into a sentence in every language. */
    val LOCK_AFTER = listOf(
        "0" to UiText.res(R.string.settings_lock_immediately),
        "1" to UiText.plural(R.plurals.settings_lock_after_minutes, 1),
        "5" to UiText.plural(R.plurals.settings_lock_after_minutes, 5),
        "15" to UiText.plural(R.plurals.settings_lock_after_minutes, 15),
    )

    /** True when turning [key] to [on] makes the app's own protection weaker. */
    fun lowers(key: String, on: Boolean): Boolean = AppSettings.keys[key]?.secure?.let { it != on.toString() } == true

    /** Whole headlines, like [LOCK_AFTER]. */
    val LOG_RETENTION = listOf(
        "30" to UiText.res(R.string.settings_keep_logs_30_days),
        "90" to UiText.res(R.string.settings_keep_logs_90_days),
        "365" to UiText.res(R.string.settings_keep_logs_year),
    )

    val THEMES = listOf(
        "system" to UiText.res(R.string.settings_theme_system),
        "light" to UiText.res(R.string.settings_theme_light),
        "dark" to UiText.res(R.string.settings_theme_dark),
    )
}

/** Notification switches; turning one on may need Android's notification permission first. */
internal val NOTIFY_KEYS = setOf(AppSettings.NOTIFY_DRIFT, AppSettings.NOTIFY_SHIZUKU, AppSettings.NOTIFY_OLD_PATCH)
