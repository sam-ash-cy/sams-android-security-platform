package hardening.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hardening.core.ControlFile
import hardening.core.Evaluator
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Status
import hardening.core.Tier

/** Monochrome status label (ADR 0009): text, not colour, carries the meaning. */
@Composable
fun StatusTag(status: Status) {
    val label = when (status) {
        Status.PASS -> "PASS"; Status.FAIL -> "FAIL"; Status.UNKNOWN -> "UNKNOWN"
        Status.MANUAL -> "CHECK"; Status.INFO -> "INFO"
    }
    val strong = status == Status.FAIL
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (strong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (strong) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Text(label, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall) }
}

@Composable
fun OverviewScreen(
    tier: Tier,
    files: List<ControlFile>,
    findings: List<Finding>,
    onCategory: (String) -> Unit,
    onSetup: () -> Unit,
    onHistory: () -> Unit,
) {
    val score = Evaluator.score(findings)
    LazyColumn(Modifier.padding(16.dp)) {
        item {
            Text("Security audit", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Tier: ${tier.name.lowercase()} · ${if (tier == Tier.NONE) "read-only" else "can write settings"}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = onSetup) { Text(if (tier == Tier.NONE) "Set up write access" else "Write access") }
                OutlinedButton(onClick = onHistory) { Text("History") }
            }
            Spacer(Modifier.padding(8.dp))
            Text(score.percent?.let { "$it%" } ?: "—", style = MaterialTheme.typography.displayMedium)
            Text(
                "${score.pass} pass · ${score.fail} fail · ${score.unknown} unknown · ${score.manual} to check · ${score.info} info",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.padding(8.dp))
            HorizontalDivider()
        }
        items(files.filter { f -> findings.any { it.control.category == f.category } }, key = { it.category }) { f ->
            val own = findings.filter { it.control.category == f.category }
            val s = Evaluator.score(own)
            Row(
                Modifier.fillMaxWidth().clickable { onCategory(f.category) }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(f.title, style = MaterialTheme.typography.titleMedium)
                    Text("${own.size} controls · ${s.fail} fail · ${s.unknown} unknown", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(s.percent?.let { "$it%" } ?: "—", style = MaterialTheme.typography.titleMedium)
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun CategoryScreen(title: String, findings: List<Finding>, onControl: (String) -> Unit) {
    val order = listOf(Status.FAIL, Status.UNKNOWN, Status.MANUAL, Status.INFO, Status.PASS)
    LazyColumn(Modifier.padding(16.dp)) {
        item { Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 8.dp)) }
        items(findings.sortedBy { order.indexOf(it.status) }, key = { it.control.id }) { f ->
            Row(
                Modifier.fillMaxWidth().clickable { onControl(f.control.id) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(f.control.title, style = MaterialTheme.typography.titleMedium)
                    Text(f.control.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                StatusTag(f.status)
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun DetailScreen(
    f: Finding,
    write: WriteState,
    onOpenSettings: (Mechanism.Intent) -> Unit,
    onApply: () -> Unit,
    onUndo: () -> Unit,
) {
    val c = f.control
    val intent = (c.mechanism as? Mechanism.Intent) ?: (c.fallback as? Mechanism.Intent)
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(c.title, style = MaterialTheme.typography.headlineSmall)
        StatusTag(f.status)
        Text(c.summary, style = MaterialTheme.typography.bodyLarge)
        Field("Status", f.reason)
        f.value?.let { Field("Current value", it.ifEmpty { "(empty)" }) }
        c.hardened?.let { Field("Hardened value", it.ifEmpty { "(empty)" }) }
        Field("Risk", c.risk.name.lowercase())
        c.breaks?.let { Field("May break", it) }
        Field("Needs", c.tier.name.lowercase().replace('_', ' '))
        Field("Confidence", c.confidence.name.lowercase())
        Field(
            "Fix it yourself",
            if (intent != null) "Open the Settings screen below and change it there." else "Look for \"${c.title}\" in Settings.",
        )
        if (write.unwritable == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApply, enabled = write.granted) { Text("Apply hardened value") }
                if (write.undoable) OutlinedButton(onClick = onUndo) { Text("Undo") }
            }
            if (!write.granted) Text("Set up write access first (Overview > Set up write access).", style = MaterialTheme.typography.bodySmall)
        } else {
            if (c.mechanism is Mechanism.Setting) Field("App can't apply this", write.unwritable)
            if (write.undoable) OutlinedButton(onClick = onUndo) { Text("Undo") }
        }
        write.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (intent != null) OutlinedButton(onClick = { onOpenSettings(intent) }) { Text("Open Settings") }
    }
}

/** What the detail screen may offer: [unwritable] is null when the app can write this control itself. */
data class WriteState(val unwritable: String?, val granted: Boolean, val undoable: Boolean, val message: String?)

@Composable
private fun Field(label: String, value: String) = Column {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.bodyMedium)
}
