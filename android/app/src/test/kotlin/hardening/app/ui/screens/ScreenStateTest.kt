package hardening.app.ui.screens

import hardening.app.data.AuditLoad
import hardening.app.data.AuditSnapshot
import hardening.app.ui.catalogue.ItemUi
import hardening.app.ui.screens.category.CategoryListUiState
import hardening.app.ui.screens.category.CategoryListViewModel
import hardening.app.ui.screens.control.ConfirmUi
import hardening.app.ui.screens.control.ControlDetailUiState
import hardening.app.ui.screens.control.ControlDetailViewModel
import hardening.app.ui.screens.overview.OverviewUiState
import hardening.app.ui.screens.overview.OverviewViewModel
import hardening.core.Confidence
import hardening.core.Confirmations
import hardening.core.Control
import hardening.core.ControlFile
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Namespace
import hardening.core.Risk
import hardening.core.Status
import hardening.core.Tier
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
        val ui = OverviewViewModel.toUi(ready) as OverviewUiState.Content
        assertEquals(1, ui.hardened)
        assertEquals(2, ui.scored)
        assertEquals(2, ui.attention)
        assertTrue(ui.accessNote != null)
        assertEquals(listOf("cat"), ui.categories.map { it.id })
        assertEquals("1/2", ui.categories.single().count)
        assertTrue(!ui.canChangeSettings)
    }

    @Test fun categoryListsAttentionFirstAndMapsMechanisms() {
        val ui = CategoryListViewModel.toUi(ready, "cat") as CategoryListUiState.Content
        assertEquals(listOf("b", "c", "a"), ui.items.map { it.id })
        assertTrue(ui.items[1] is ItemUi.SystemScreen)
        assertEquals(CategoryListUiState.Missing, CategoryListViewModel.toUi(ready, "empty"))
        assertEquals(CategoryListUiState.Missing, CategoryListViewModel.toUi(ready, "nope"))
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

    @Test fun loadingAndFailurePassThrough() {
        assertEquals(OverviewUiState.Loading, OverviewViewModel.toUi(AuditLoad.Loading))
        assertEquals(OverviewUiState.Error("x"), OverviewViewModel.toUi(AuditLoad.Failed("x")))
    }
}
