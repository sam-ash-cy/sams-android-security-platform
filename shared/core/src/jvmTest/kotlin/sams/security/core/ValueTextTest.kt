package sams.security.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ValueTextTest {
    @Test fun millisecondsReadAsDurations() {
        val c = control("<=60000").copy(unit = "ms")
        assertEquals("Should be 1 minute or less, currently Never", ValueText.comparison(c, "2147483647"))
        assertEquals("5 seconds", ValueText.label(c, "5000"))
        assertEquals("7 days", ValueText.label(c, "604800000"))
        assertEquals("1 minute 30 seconds", ValueText.label(c, "90000"))
        assertEquals("Immediately", ValueText.label(c, "0"))
    }

    private fun control(hardened: String?, labels: Map<String, String> = emptyMap()) = Control(
        id = "t.c", title = "T", summary = "S", category = "x",
        mechanism = Mechanism.Setting(Namespace.GLOBAL, "adb_enabled"), hardened = hardened, labels = labels,
        tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    @Test fun appOpModesReadAsWords() {
        val c = control("ignore").copy(mechanism = Mechanism.AppOp("SYSTEM_ALERT_WINDOW"))
        assertEquals("Denied", ValueText.label(c, "ignore"))
        assertEquals("Should be Denied, currently Allowed", ValueText.comparison(c, "allow"))
        // A settings value that happens to read "allow" is left as it is.
        assertEquals("allow", ValueText.label(control("x"), "allow"))
    }

    @Test fun booleanReadsAsOnOff() =
        assertEquals("Should be Off, currently On", ValueText.comparison(control("0"), "1"))

    @Test fun labelsWin() =
        assertEquals("Strict", ValueText.label(control("2", mapOf("2" to "Strict")), "2"))

    @Test fun rangesInWords() = assertEquals("30 or less", ValueText.target(control("<=30")))

    @Test fun nonBooleanStaysRaw() = assertEquals("5", ValueText.label(control("3"), "5"))
}
