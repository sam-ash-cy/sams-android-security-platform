package hardening.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import hardening.core.Tier
import hardening.store.ChangeResult
import hardening.store.Snapshot
import hardening.store.SnapshotKind
import java.text.DateFormat
import java.util.Date

/** How to grant WRITE_SECURE_SETTINGS once over adb (ADR 0006). The app never turns ADB off itself. */
@Composable
fun SetupScreen(tier: Tier, packageName: String, onCopy: (String) -> Unit, onRecheck: () -> Unit) {
    val command = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    LazyColumn(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Set up write access", style = MaterialTheme.typography.headlineSmall) }
        item {
            Text(
                if (tier == Tier.NONE) "Status: not granted. The app can read settings but not change them."
                else "Status: granted. The app can change and undo settings.",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        item { Text("You do this once, from a computer with Android platform tools (adb) installed.") }
        val steps = listOf(
            "On the phone, turn on Developer options: Settings > About phone > Software information, then tap Build number 7 times.",
            "If Auto Blocker is on, USB debugging may be blocked. Use wireless debugging instead: Settings > Developer options > Wireless debugging > Pair device with pairing code.",
            "On the computer, run: adb pair <ip>:<pairing port>, enter the code, then adb connect <ip>:<port>.",
            "Run the command below. It gives only this app permission to change system settings.",
            "Come back here and tap Check again.",
            "Turn wireless debugging (or USB debugging) off again yourself. The app never does this for you.",
        )
        steps.forEachIndexed { i, s -> item { Text("${i + 1}. $s") } }
        item {
            SelectionContainer {
                Text(command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCopy(command) }) { Text("Copy command") }
                Button(onClick = onRecheck) { Text("Check again") }
            }
        }
        item {
            Text(
                "To remove the permission later: adb shell pm revoke $packageName android.permission.WRITE_SECURE_SETTINGS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Every recorded change, newest first, with Undo all for what is still applied. */
@Composable
fun HistoryScreen(history: List<Snapshot>, pendingCount: Int, titleOf: (String) -> String, onUndoAll: () -> Unit, message: String?) {
    val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
    LazyColumn(Modifier.padding(16.dp)) {
        item {
            Text("History", style = MaterialTheme.typography.headlineSmall)
            Text("$pendingCount change(s) can be undone", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onUndoAll, enabled = pendingCount > 0, modifier = Modifier.padding(vertical = 8.dp)) {
                Text("Undo all")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            HorizontalDivider()
        }
        if (history.isEmpty()) item { Text("No changes yet.", Modifier.padding(vertical = 12.dp)) }
        items(history.asReversed()) { s ->
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                val verb = when (s.kind) {
                    SnapshotKind.APPLY -> "Applied"; SnapshotKind.REVERT -> "Undone"; SnapshotKind.REJECTED -> "Rejected by system"
                }
                Text("$verb · ${titleOf(s.controlId)}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "${s.before.shown()} → ${s.after.shown()} · ${fmt.format(Date(s.atEpochMs))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
        }
    }
}

private fun String?.shown(): String = when { this == null -> "unset"; isEmpty() -> "(empty)"; else -> this }

fun ChangeResult.describe(): String = when (this) {
    is ChangeResult.Verified -> "Verified: read back ${value ?: "unset"}"
    is ChangeResult.Rejected -> "Rejected by system (read back ${readBack ?: "unset"}); the old value was put back"
    is ChangeResult.Failed -> "Not changed: $reason"
}
