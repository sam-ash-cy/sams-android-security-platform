package sams.security.app.ui.screens

import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditSnapshot
import sams.security.app.ui.catalogue.ItemUi
import sams.security.app.ui.screens.category.CategoryListUiState
import sams.security.app.ui.screens.category.CategoryListViewModel
import sams.security.app.ui.screens.control.ConfirmUi
import sams.security.app.ui.screens.control.ControlDetailUiState
import sams.security.app.ui.screens.control.ControlDetailViewModel
import sams.security.app.ui.screens.overview.OverviewUiState
import sams.security.app.ui.screens.overview.OverviewViewModel
import sams.security.app.ui.screens.review.ReviewUiState
import sams.security.app.ui.screens.review.ReviewViewModel
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.core.Confidence
import sams.security.core.AppSettings
import sams.security.app.ui.screens.settings.SettingsMapper
import sams.security.core.Confirmations
import sams.security.core.Control
import sams.security.core.ControlFile
import sams.security.core.Finding
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.Risk
import sams.security.core.Status
import sams.security.core.Tier
import sams.security.privilege.ShizukuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenStateTest {
    private fun control(id: String, mechanism: Mechanism = Mechanism.Setting(Namespace.GLOBAL, "k")) = Control(
        id = id, title = "Title $id", summary = "Summary", category = "cat", mechanism = mechanism,
        hardened = "0", tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val findings = listOf(
        Finding(control("a"), Status.PASS, "0", "Matches 0"),
        Finding(control("b"), Status.FAIL, "1", "Expected 0"),
        Finding(control("c", Mechanism.Intent(action = "android.settings.SETTINGS")), Status.MANUAL, null, "Check"),
    )
    private val ready = AuditLoad.Ready(
        AuditSnapshot(Tier.NONE, listOf(ControlFile("cat", "Category", findings.map { it.control }), ControlFile("empty", "Empty", emptyList())), findings),
    )

    @Test fun overviewScoresAndSkipsEmptyCategories() {
        val ui = OverviewViewModel.toUi(ready, canWriteSettings = false, shizuku = ShizukuState.NOT_INSTALLED) as OverviewUiState.Content
        assertEquals(1, ui.hardened)
        assertEquals(2, ui.scored)
        assertEquals(2, ui.attention)
        assertEquals(false, ui.access?.needsShizuku)
        assertEquals(listOf("cat"), ui.categories.map { it.id })
        assertEquals("1/2", ui.categories.single().count)
    }

    @Test fun categoryListsAttentionFirstAndMapsMechanisms() {
        val ui = CategoryListViewModel.toUi(ready, "cat") as CategoryListUiState.Content
        assertEquals(listOf("b", "c", "a"), ui.items.map { it.id })
        assertTrue(ui.items[1] is ItemUi.SystemScreen)
        assertEquals(CategoryListUiState.Missing, CategoryListViewModel.toUi(ready, "empty"))
        assertEquals(CategoryListUiState.Missing, CategoryListViewModel.toUi(ready, "nope"))
    }

    @Test fun reviewGroupsFailedThenManualWithCounts() {
        val ui = ReviewViewModel.toUi(ready) as ReviewUiState.Content
        assertEquals(
            listOf(UiText.res(R.string.review_section_not_hardened, 1), UiText.res(R.string.review_section_check_yourself, 1)),
            ui.sections.map { it.title },
        )
        assertEquals(listOf(listOf("b"), listOf("c")), ui.sections.map { s -> s.items.map { it.id } })
    }

    @Test fun controlDetail() {
        val b = (ControlDetailViewModel.toUi(ready, "b") as ControlDetailUiState.Content).control
        assertEquals("On", b.currentValue)
        assertEquals("Should be Off, currently On", b.reason)
        assertNull(b.settingsAction)
        val c = (ControlDetailViewModel.toUi(ready, "c") as ControlDetailUiState.Content).control
        assertEquals("android.settings.SETTINGS", c.settingsAction)
        assertEquals(ControlDetailUiState.Missing, ControlDetailViewModel.toUi(ready, "zzz"))
    }

    @Test fun settingsOnlyControlOffersConfirmation() {
        fun confirm(reason: String): ConfirmUi {
            val f = Finding(control("c", Mechanism.Intent(action = "android.settings.SETTINGS")), Status.MANUAL, null, reason)
            val load = AuditLoad.Ready(AuditSnapshot(Tier.NONE, listOf(ControlFile("cat", "Category", listOf(f.control))), listOf(f)))
            return (ControlDetailViewModel.toUi(load, "c") as ControlDetailUiState.Content).control.confirm
        }
        assertEquals(ConfirmUi.UNCONFIRMED, confirm("Check"))
        assertEquals(ConfirmUi.CONFIRMED, confirm(Confirmations.CONFIRMED))
        assertEquals(ConfirmUi.CONFIRM_AGAIN, confirm(Confirmations.CONFIRM_AGAIN))
        assertEquals(ConfirmUi.NOT_CONFIRMABLE, (ControlDetailViewModel.toUi(ready, "b") as ControlDetailUiState.Content).control.confirm)
    }

    @Test fun settingsPageHonoursBrandLocksAndHiddenRows() {
        val values = AppSettings.keys.mapValues { it.value.default }
        val ui = SettingsMapper.toUi(
            values, locked = { it == AppSettings.HIDE_IN_RECENTS }, hidden = { it == AppSettings.SHOW_EXPERIMENTAL || it == AppSettings.THEME },
            appName = "Device Guard", tier = Tier.NONE, sdk = 30,
        )
        assertEquals("Device Guard", ui.security.single { it.key == AppSettings.HIDE_IN_RECENTS }.lockedBy)
        assertTrue(ui.changes.none { it.key == AppSettings.SHOW_EXPERIMENTAL })
        assertNull(ui.theme)
        assertTrue(!ui.security.single { it.key == AppSettings.BLOCK_OVERLAYS }.enabled) // Android 11: no overlay hiding
        assertEquals(sams.security.app.ui.UiText.res(sams.security.app.R.string.access_read_only), ui.access)
    }

    @Test fun appLockRowsFollowTheLockAndScreenLock() {
        val off = AppSettings.keys.mapValues { it.value.default }
        val noScreenLock = SettingsMapper.toUi(off, { false }, { false }, "Device Guard", Tier.NONE, 36, lockReady = false)
        assertTrue(!noScreenLock.lock.single().enabled) // can't turn it on without a screen lock
        assertNull(noScreenLock.lockAfter)

        val on = off + (AppSettings.LOCK_APP to "true")
        val ui = SettingsMapper.toUi(on, { false }, { false }, "Device Guard", Tier.NONE, 36, lockReady = true)
        assertEquals(listOf(AppSettings.LOCK_APP, AppSettings.ASK_BEFORE_CHANGES), ui.lock.map { it.key })
        assertEquals("1", ui.lockAfter)
        // Lock on but the screen lock was removed: the switch still turns it off.
        assertTrue(SettingsMapper.toUi(on, { false }, { false }, "Device Guard", Tier.NONE, 36, lockReady = false).lock.first().enabled)
    }

    @Test fun backgroundRowsAppearOnlyWhileTheCheckIsOn() {
        val off = AppSettings.keys.mapValues { it.value.default }
        val ui = SettingsMapper.toUi(off, { false }, { false }, "Device Guard", Tier.NONE, 36)
        assertEquals(listOf(AppSettings.BACKGROUND_CHECK), ui.background.map { it.key })
        assertNull(ui.checkEvery)
        assertNull(ui.battery)

        val on = off + (AppSettings.BACKGROUND_CHECK to "true") + (AppSettings.NOTIFY_DRIFT to "true")
        val blocked = SettingsMapper.toUi(on, { false }, { false }, "Device Guard", Tier.NONE, 36, notificationsAllowed = false, batteryUnrestricted = false)
        assertEquals(4, blocked.background.size)
        assertEquals("24", blocked.checkEvery)
        assertTrue(blocked.notificationsBlocked)
        assertEquals(UiText.res(R.string.settings_battery_limited), blocked.battery)
        // Nothing turned on and nothing refused: no banner even though notifications are off.
        assertTrue(!SettingsMapper.toUi(off, { false }, { false }, "Device Guard", Tier.NONE, 36, notificationsAllowed = false).notificationsBlocked)
    }

    @Test fun loweringAProtectionIsDetected() {
        assertTrue(SettingsMapper.lowers(AppSettings.LOCK_APP, false))
        assertTrue(SettingsMapper.lowers(AppSettings.HIDE_IN_RECENTS, false))
        assertTrue(!SettingsMapper.lowers(AppSettings.LOCK_APP, true))
        assertTrue(!SettingsMapper.lowers(AppSettings.SHOW_EXPERIMENTAL, true))
    }

    @Test fun loadingAndFailurePassThrough() {
        assertEquals(OverviewUiState.Loading, OverviewViewModel.toUi(AuditLoad.Loading, false, ShizukuState.READY))
        assertEquals(OverviewUiState.Error("x"), OverviewViewModel.toUi(AuditLoad.Failed("x"), false, ShizukuState.READY))
    }
}
