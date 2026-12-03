package sams.security.app.ui.screens

import sams.security.app.data.AuditLoad
import sams.security.app.data.AuditSnapshot
import sams.security.app.ui.screens.domainlist.toUi
import sams.security.app.ui.screens.bundle.BundlePreviewUiState
import sams.security.app.ui.screens.bundle.BundlePreviewViewModel
import sams.security.core.Bundle
import sams.security.core.Confidence
import sams.security.core.Control
import sams.security.core.DomainListFile
import sams.security.core.Finding
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.Risk
import sams.security.core.Status
import sams.security.core.Tier
import sams.security.store.BundlePlanner
import sams.security.store.ChangeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sams.security.app.ui.ChangeMessages
import sams.security.app.R
import sams.security.app.ui.UiText

class BundleStateTest {
    private fun c(id: String, m: Mechanism, tier: Tier, hardened: String? = "0") =
        Control(id = id, title = id, summary = "S", category = "x", mechanism = m, hardened = hardened, tier = tier, risk = Risk.LOW, confidence = Confidence.VERIFIED)

    private val w = c("w.key", Mechanism.Setting(Namespace.GLOBAL, "k"), Tier.WRITE_SECURE_SETTINGS)
    private val done = c("w.done", Mechanism.Setting(Namespace.GLOBAL, "d"), Tier.WRITE_SECURE_SETTINGS)
    private val list = c("d.list", Mechanism.DomainList("l"), Tier.NONE, hardened = null)
    private val controls = listOf(w, done, list)
    private val bundle = Bundle("b", "B", "Summary", controls.map { it.id })

    private fun snapshot(tier: Tier) = AuditLoad.Ready(
        AuditSnapshot(tier, emptyList(), listOf(Finding(w, Status.FAIL, "1", "r"), Finding(done, Status.PASS, "0", "r"), Finding(list, Status.INFO, null, "r"))),
    )

    @Test fun previewGroupsStepsAndLinksLists() {
        val s = BundlePreviewViewModel.toUi(snapshot(Tier.WRITE_SECURE_SETTINGS), bundle, controls, undoable = 0, canWriteSettings = true) as BundlePreviewUiState.Content
        assertEquals(listOf("w.key"), s.bundle.toApply.map { it.id })
        assertEquals(listOf("w.done"), s.bundle.done.map { it.id })
        assertEquals("l", s.bundle.skipped.single().listId)
        assertFalse(s.bundle.needsAccess)
    }

    @Test fun importedChoiceIsShownOnItsRow() {
        val picked = w.copy(options = listOf("0", "2"), breaks = "Nearby share")
        val s = BundlePreviewViewModel.toUi(
            snapshot(Tier.WRITE_SECURE_SETTINGS), bundle, listOf(picked, done, list), undoable = 0, canWriteSettings = true, choices = mapOf("w.key" to "2"),
        ) as BundlePreviewUiState.Content
        assertEquals(UiText.res(R.string.bundle_set_to_may_break, "2", "Nearby share"), s.bundle.toApply.single().note)
        val plain = BundlePreviewViewModel.toUi(snapshot(Tier.WRITE_SECURE_SETTINGS), bundle, controls, undoable = 0, canWriteSettings = true) as BundlePreviewUiState.Content
        assertEquals(null, plain.bundle.toApply.single().note)
    }

    @Test fun readOnlyAccessAsksForSetup() {
        val s = BundlePreviewViewModel.toUi(snapshot(Tier.NONE), bundle, controls, undoable = 0, canWriteSettings = false) as BundlePreviewUiState.Content
        assertTrue(s.bundle.toApply.isEmpty())
        assertTrue(s.bundle.needsAccess)
        assertEquals(UiText.Raw(BundlePlanner.NEEDS_ACCESS), s.bundle.skipped.first().note)
    }

    @Test fun missingBundleAndSummaries() {
        assertEquals(BundlePreviewUiState.Missing, BundlePreviewViewModel.toUi(AuditLoad.Loading, null, emptyList(), 0, false))
        // "1 of 2 applied and verified, 1 rejected by the system, 3 skipped."
        assertEquals(
            UiText.res(
                R.string.change_sentence,
                UiText.res(
                    R.string.change_list_join,
                    UiText.res(R.string.change_list_join, UiText.plural(R.plurals.change_bundle_applied, 1, 1, 2), UiText.plural(R.plurals.change_bundle_rejected, 1)),
                    UiText.plural(R.plurals.change_bundle_skipped, 3),
                ),
            ),
            ChangeMessages.bundleApplied(listOf(w to ChangeResult.Verified("0"), done to ChangeResult.Rejected("1")), skipped = 3),
        )
        assertEquals(UiText.res(R.string.change_bundle_nothing_to_undo), ChangeMessages.bundleUndone(emptyMap()))
    }

    @Test fun privateDnsHostnameIsFlagged() {
        val l = DomainListFile("l", "L", "S", block = listOf("a.com"))
        assertTrue(l.toUi(Status.FAIL).privateDnsConflict)
        assertFalse(l.toUi(Status.PASS).privateDnsConflict)
        assertEquals(null, l.toUi(null).allowText)
    }
}
