package hardening.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ValueTextTest {
    private fun control(hardened: String?, labels: Map<String, String> = emptyMap()) = Control(
        id = "t.c", title = "T", summary = "S", category = "x",
        mechanism = Mechanism.Setting(Namespace.GLOBAL, "adb_enabled"), hardened = hardened, labels = labels,
        tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    @Test fun booleanReadsAsOnOff() =
        assertEquals("Should be Off · Currently On", ValueText.comparison(control("0"), "1"))

    @Test fun labelsWin() =
        assertEquals("Strict", ValueText.label(control("2", mapOf("2" to "Strict")), "2"))

    @Test fun rangesInWords() = assertEquals("30 or less", ValueText.target(control("<=30")))

    @Test fun nonBooleanStaysRaw() = assertEquals("5", ValueText.label(control("3"), "5"))
}
