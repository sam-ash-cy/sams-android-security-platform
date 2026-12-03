package sams.security.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import sams.security.app.R
import sams.security.app.ui.theme.LocalSpacing

/**
 * A radio group: one row per option, with the [current] one selected.
 * [options] are (stored value, label) pairs. A brand that locks the setting ([lockedBy]) disables every row
 * and says so under the selected one.
 */
@Composable
fun ChoiceRows(
    options: List<Pair<String, String>>,
    current: String,
    lockedBy: String?,
    onPick: (String) -> Unit,
    headline: (String) -> String = { it },
) {
    val spacing = LocalSpacing.current
    val enabled = lockedBy == null
    Column(Modifier.selectableGroup()) {
        options.forEach { (value, label) ->
            val selected = current == value
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { if (!selected) onPick(value) }
                    .padding(horizontal = spacing.gutter, vertical = spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null, enabled = enabled)
                Column(Modifier.padding(start = spacing.m)) {
                    Text(
                        headline(label),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (selected && lockedBy != null) {
                        Text(
                            stringResource(R.string.choice_set_by, lockedBy),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
