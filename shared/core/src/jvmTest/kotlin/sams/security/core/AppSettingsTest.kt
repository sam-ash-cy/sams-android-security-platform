package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppSettingsTest {
    @Test fun brandMayRaiseButNotLowerSecurity() {
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("block_screenshots" to "true"))).isEmpty())
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("hide_in_recents" to "false"))).isNotEmpty())
    }

    @Test fun securitySettingCantBeLockedOrHiddenOff() {
        // block_screenshots is off by default, so locking it without raising it locks it off.
        assertTrue(AppSettings.violations(BrandSettings(locked = listOf("block_screenshots"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(hidden = listOf("block_screenshots"))).isNotEmpty())
        val on = BrandSettings(defaults = mapOf("block_screenshots" to "true"), locked = listOf("block_screenshots"))
        assertTrue(AppSettings.violations(on).isEmpty())
    }

    @Test fun protectedRowsAndUnknownNamesRejected() {
        AppSettings.alwaysShown.forEach { assertTrue(AppSettings.violations(BrandSettings(hidden = listOf(it))).isNotEmpty(), it) }
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("nope" to "true"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("theme" to "purple"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(hidden = listOf("show_experimental", "clear_log", "theme", "profiles"))).isEmpty())
    }

    @Test fun effectiveValueOrder() {
        val brand = BrandSettings(defaults = mapOf("theme" to "dark", "block_screenshots" to "true"), locked = listOf("block_screenshots"))
        assertEquals("system", AppSettings.effective("theme", null, null))
        assertEquals("dark", AppSettings.effective("theme", null, brand))
        assertEquals("light", AppSettings.effective("theme", "light", brand))
        assertEquals("true", AppSettings.effective("block_screenshots", "false", brand)) // locked wins
        assertEquals("system", AppSettings.effective("theme", "garbage", null))
    }

    @Test fun brandMayForceTheLockOnButNeverOff() {
        val forced = BrandSettings(defaults = mapOf("lock_app" to "true"), locked = listOf("lock_app"))
        assertTrue(AppSettings.violations(forced).isEmpty())
        assertTrue(AppSettings.violations(BrandSettings(locked = listOf("lock_app"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("ask_before_changes" to "false"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("lock_after" to "60"))).isNotEmpty())
        assertEquals("1", AppSettings.effective("lock_after", null, null))
    }

    @Test fun backgroundCheckAndNotificationsAreOptIn() {
        listOf("background_check", "notify_drift", "notify_shizuku", "notify_old_patch").forEach {
            assertEquals("false", AppSettings.effective(it, null, null), it)
        }
        assertEquals("24", AppSettings.effective("check_every", null, null))
        assertTrue(AppSettings.violations(BrandSettings(defaults = mapOf("check_every" to "1"))).isNotEmpty())
        assertTrue(AppSettings.violations(BrandSettings(hidden = listOf("notification_permission"))).isNotEmpty())
    }
}
