package hardening.app.ui.components

import androidx.compose.ui.res.stringResource
import hardening.app.R
import androidx.compose.runtime.Composable

/**
 * One row per option, with the [current] one checked, like a radio group built from [ToggleRow]s.
 * [options] are (stored value, label) pairs. A brand that locks the setting ([lockedBy]) disables every row
 * and says so under the checked one. The checked row is disabled too, since picking it again does nothing.
 */
@Composable
fun ChoiceRows(
    options: List<Pair<String, String>>,
    current: String,
    lockedBy: String?,
    onPick: (String) -> Unit,
    headline: (String) -> String = { it },
) {
    options.forEach { (value, label) ->
        val checked = current == value
        ToggleRow(
            headline = headline(label),
            checked = checked,
            onCheckedChange = { if (it) onPick(value) },
            supporting = if (checked) lockedBy?.let { stringResource(R.string.choice_set_by, it) } else null,
            enabled = lockedBy == null && !checked,
            stateLabel = stringResource(if (checked) R.string.choice_selected else R.string.choice_not_selected),
        )
    }
}
