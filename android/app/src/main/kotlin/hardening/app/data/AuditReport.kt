package hardening.app.data

import hardening.app.ui.components.StatusDefaults
import hardening.core.Status
import hardening.core.Tier

/** The phone the report describes. Passed in, so the report can be built in a unit test. */
data class DeviceInfo(val maker: String, val model: String, val android: String, val sdk: Int, val securityPatch: String)

/**
 * A Markdown audit report the user saves through the system file picker (ADR 0010 Update M6). It names each
 * check and its status, never the values read, so sharing it doesn't leak proxy hosts, device names or app lists.
 */
object AuditReport {
    fun markdown(appName: String, s: AuditSnapshot, device: DeviceInfo, date: String): String = buildString {
        val pass = s.findings.count { it.status == Status.PASS }
        val scored = pass + s.findings.count { it.status == Status.FAIL }
        appendLine("# ${cell(appName)} audit report")
        appendLine()
        appendLine("- Date: $date")
        appendLine("- Phone: ${cell(device.maker)} ${cell(device.model)}, Android ${cell(device.android)} (API ${device.sdk})")
        appendLine("- Security update: ${cell(device.securityPatch)}")
        appendLine("- Access: ${access(s.tier)}")
        appendLine("- Hardened: $pass of $scored scored checks")
        s.files.forEach { file ->
            val findings = s.findingsIn(file.category)
            if (findings.isEmpty()) return@forEach
            appendLine()
            appendLine("## ${cell(file.title)}")
            appendLine()
            appendLine("| Check | Status |")
            appendLine("|---|---|")
            findings.sortedBy { StatusDefaults.attentionOrder.indexOf(it.status) }.forEach { f ->
                appendLine("| ${cell(f.control.title)} | ${StatusDefaults.label(f.status)} |")
            }
        }
    }

    private fun access(t: Tier) = when (t) {
        Tier.NONE, Tier.SETTINGS_UI -> "Read-only"
        Tier.WRITE_SECURE_SETTINGS -> "Hidden settings"
        Tier.SHIZUKU -> "Shizuku"
    }

    /** One table cell or heading: no line breaks, and a pipe can't start a new column. */
    private fun cell(text: String) = text.replace(Regex("[\\r\\n]+"), " ").replace("|", "\\|")
}
