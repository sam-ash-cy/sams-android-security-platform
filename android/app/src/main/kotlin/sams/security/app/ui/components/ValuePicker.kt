package sams.security.app.ui.components

import androidx.compose.ui.res.stringResource
import sams.security.app.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import sams.security.app.ui.theme.LocalSpacing

/** Lets the user pick one hardened value ([options] as raw to readable pairs), then set it. */
@Composable
fun ValuePicker(
    options: List<Pair<String, String>>,
    picked: String,
    enabled: Boolean,
    onPick: (String) -> Unit,
    onSet: () -> Unit,
) {
    DetailCard(stringResource(R.string.value_picker_title), Modifier.padding(top = LocalSpacing.current.s)) {
        Column(Modifier.selectableGroup()) {
            options.forEach { (raw, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = raw == picked, enabled = enabled, role = Role.RadioButton) { onPick(raw) },
                ) {
                    RadioButton(selected = raw == picked, onClick = null, enabled = enabled)
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = LocalSpacing.current.s))
                }
            }
        }
        PrimaryButton(stringResource(R.string.value_picker_set, options.firstOrNull { it.first == picked }?.second ?: picked), onSet, enabled = enabled)
    }
}
