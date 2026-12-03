package hardening.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** The one confirm dialog: a title, a sentence, the action and Cancel. Back or tapping outside cancels. */
@Composable
fun ConfirmDialog(text: ConfirmText, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text.title) },
        text = { Text(text.text) },
        confirmButton = { LinkButton(text.confirmLabel, onClick = onConfirm) },
        dismissButton = { LinkButton("Cancel", onClick = onDismiss) },
    )
}
