package sams.security.app.data

import sams.security.app.ui.components.StatusDefaults
import sams.security.core.Status
import sams.security.core.Tier

/** The phone the report describes. Passed in, so the report can be built in a unit test. */
data class DeviceInfo(val maker: String, val model: String, val android: String, val sdk: Int, val securityPatch: String)

/**
 * The report's own words, resolved from strings.xml by the caller (ADR 0008 Update M5) so [AuditReport] stays a
 * pure function a unit test can run without Android resources. Markdown syntax stays in [AuditReport].
 */
class ReportText(
    val title: (appName: String) -> String,
    val date: (date: String) -> String,
    val phone: (maker: String, model: String, android: String, sdk: Int) -> String,
    val securityUpdate: (patch: String) -> String,
    /** The whole "Access: …" line for the tier. */
    val access: (Tier) -> String,
    val hardened: (pass: Int, scored: Int) -> String,
    val check: String,
    val status: String,
    val label: (Status) -> String,
)

/**
 * A Markdown audit report the user saves through the system file picker (ADR 0010 Update M6). It names each
 * check and its status, never the values read, so sharing it doesn't leak proxy hosts, device names or app lists.
 */
object AuditReport {
    fun markdown(appName: String, s: AuditSnapshot, device: DeviceInfo, date: String, text: ReportText): String = buildString {
        val pass = s.findings.count { it.status == Status.PASS }
        val scored = pass + s.findings.count { it.status == Status.FAIL }
        appendLine("# ${text.title(cell(appName))}")
        appendLine()
        appendLine("- ${text.date(date)}")
        appendLine("- ${text.phone(cell(device.maker), cell(device.model), cell(device.android), device.sdk)}")
        appendLine("- ${text.securityUpdate(cell(device.securityPatch))}")
        appendLine("- ${text.access(s.tier)}")
        appendLine("- ${text.hardened(pass, scored)}")
        s.files.forEach { file ->
            val findings = s.findingsIn(file.category)
            if (findings.isEmpty()) return@forEach
            appendLine()
            appendLine("## ${cell(file.title)}")
            appendLine()
            appendLine("| ${text.check} | ${text.status} |")
            appendLine("|---|---|")
            findings.sortedBy { StatusDefaults.attentionOrder.indexOf(it.status) }.forEach { f ->
                appendLine("| ${cell(f.control.title)} | ${text.label(f.status)} |")
            }
        }
    }

    /** One table cell or heading: no line breaks, and a pipe can't start a new column. */
    private fun cell(text: String) = text.replace(Regex("[\\r\\n]+"), " ").replace("|", "\\|")
}
