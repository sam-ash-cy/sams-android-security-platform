package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConfirmationsTest {
    private fun control(id: String, m: Mechanism) = Control(
        id = id, title = "T", summary = "S", category = "x", mechanism = m,
        tier = Tier.SETTINGS_UI, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val intent = Finding(control("a", Mechanism.Intent("android.settings.SECURITY_SETTINGS")), Status.MANUAL, null, "Check and change this in Settings")
    private val setting = Finding(control("b", Mechanism.Setting(Namespace.GLOBAL, "adb_enabled")), Status.FAIL, "1", "Expected 0")

    @Test fun confirmedOnSameBuild() {
        val out = Confirmations.annotate(listOf(intent), mapOf("a" to Confirmation(1, "fp1")), "fp1")
        assertEquals(Confirmations.CONFIRMED, out.single().reason)
        assertEquals(Status.MANUAL, out.single().status) // never scored
    }

    @Test fun confirmAgainAfterOsUpdate() {
        val out = Confirmations.annotate(listOf(intent), mapOf("a" to Confirmation(1, "fp1")), "fp2")
        assertEquals(Confirmations.CONFIRM_AGAIN, out.single().reason)
    }

    @Test fun readableControlsIgnoreConfirmations() {
        val out = Confirmations.annotate(listOf(setting), mapOf("b" to Confirmation(1, "fp1")), "fp1")
        assertEquals(setting, out.single())
        assertFalse(Confirmations.confirmable(setting))
        assertTrue(Confirmations.confirmable(intent))
    }

    @Test fun roundTripAndBadInput() {
        val c = Confirmation(1733200000000, "samsung/x/y:16/BP2A/1:user/release-keys")
        assertEquals(c, Confirmations.decode(Confirmations.encode(c)))
        assertNull(Confirmations.decode("not a number|fp"))
    }
}
