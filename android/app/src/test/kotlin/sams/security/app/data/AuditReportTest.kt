package sams.security.app.data

import sams.security.core.Confidence
import sams.security.core.Control
import sams.security.core.ControlFile
import sams.security.core.Finding
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.Risk
import sams.security.core.Status
import sams.security.core.Tier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditReportTest {
    private fun control(id: String, title: String) = Control(
        id = id, title = title, summary = "S", category = "net", mechanism = Mechanism.Setting(Namespace.GLOBAL, id),
        hardened = "", tier = Tier.WRITE_SECURE_SETTINGS, risk = Risk.LOW, confidence = Confidence.VERIFIED,
    )

    private val findings = listOf(
        Finding(control("a", "No proxy"), Status.PASS, "", "Matches"),
        Finding(control("b", "Proxy | host\nset"), Status.FAIL, "evil.example:8080", "Expected empty"),
    )
    private val snapshot = AuditSnapshot(
        Tier.SHIZUKU, listOf(ControlFile("net", "Network", findings.map { it.control }), ControlFile("none", "Empty", emptyList())), findings,
    )
    // The English from strings.xml, so the report is checked without Android resources.
    private val text = ReportText(
        title = { "$it audit report" },
        date = { "Date: $it" },
        phone = { maker, model, android, sdk -> "Phone: $maker $model, Android $android (API $sdk)" },
        securityUpdate = { "Security update: $it" },
        access = { t -> "Access: " + if (t == Tier.SHIZUKU) "Shizuku" else if (t == Tier.WRITE_SECURE_SETTINGS) "Hidden settings" else "Read-only" },
        hardened = { pass, scored -> "Hardened: $pass of $scored scored checks" },
        check = "Check",
        status = "Status",
        label = { s -> if (s == Status.PASS) "Hardened" else if (s == Status.FAIL) "Not hardened" else s.name },
    )
    private val report = AuditReport.markdown("Device Guard", snapshot, DeviceInfo("samsung", "SM-S721B", "16", 36, "2026-11-01"), "2026-12-03", text)

    @Test fun listsChecksByCategoryWithStatusFirstThingsToFix() {
        assertTrue(report.startsWith("# Device Guard audit report"))
        assertTrue("- Hardened: 1 of 2 scored checks" in report)
        assertTrue("- Access: Shizuku" in report)
        assertTrue("## Network" in report)
        assertFalse("## Empty" in report)
        assertTrue(report.indexOf("Not hardened") < report.indexOf("| No proxy | Hardened |"))
    }

    @Test fun valuesAreLeftOutAndTitlesCantBreakTheTable() {
        assertFalse("evil.example" in report)
        val row = report.lines().single { "Proxy" in it }
        assertEquals("| Proxy \\| host set | Not hardened |", row)
    }
}
