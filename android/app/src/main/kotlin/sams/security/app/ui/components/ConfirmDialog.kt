package sams.security.app.ui.components

import androidx.compose.ui.res.stringResource
import sams.security.app.R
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
        dismissButton = { LinkButton(stringResource(R.string.action_cancel), onClick = onDismiss) },
    )
}
