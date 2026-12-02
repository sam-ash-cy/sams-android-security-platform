package hardening.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Status

/** Section title, announced by TalkBack as a heading. */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    val spacing = LocalSpacing.current
    Text(
        text = title,
        // Same weight and colour as DetailCard titles, one size up so sections stand out on long lists.
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = spacing.gutter, end = spacing.gutter, top = spacing.section, bottom = spacing.s)
            .semantics { heading() },
    )
}

/** Hairline divider inset to the text column. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(start = LocalSpacing.current.gutter), color = MaterialTheme.colorScheme.outlineVariant)
}

/** A control with its current [status]. Tapping it, when [onClick] is set, opens its detail. */
@Composable
fun StatusRow(
    headline: String,
    status: Status,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        trailingContent = { StatusLabel(status) },
        colors = rowColors(enabled),
        modifier = modifier
            .heightIn(min = LocalSpacing.current.minRow)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClickLabel = "Open details", onClick = onClick) else Modifier),
    )
}

/** A row that leads to another page, with a chevron and an optional short [trailing] value. */
@Composable
fun NavRow(
    headline: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    trailing: String? = null,
) {
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        },
        colors = rowColors(true),
        modifier = modifier.heightIn(min = LocalSpacing.current.minRow).clickable(onClick = onClick),
    )
}

/**
 * The whole row is one switch target (Role.Switch). [stateLabel] replaces "On"/"Off" for
 * TalkBack when a better word exists, e.g. "Hardened".
 */
@Composable
fun ToggleRow(
    headline: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    enabled: Boolean = true,
    stateLabel: String? = null,
) {
    ListItem(
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        colors = rowColors(enabled),
        modifier = modifier
            .heightIn(min = LocalSpacing.current.minRow)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .then(if (stateLabel != null) Modifier.semantics { stateDescription = stateLabel } else Modifier),
    )
}

/** A label above its value, for detail pages. */
@Composable
fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    ListItem(
        overlineContent = { Text(label) },
        headlineContent = { Text(value, style = MaterialTheme.typography.bodyLarge) },
        colors = rowColors(true),
        modifier = modifier,
    )
}

/** A bordered box with a heading, grouping one topic on a detail page (monochrome, ADR 0017). */
@Composable
fun DetailCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val spacing = LocalSpacing.current
    OutlinedCard(
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s),
    ) {
        Column(Modifier.padding(spacing.m), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

/** A small label above a value, for use inside a [DetailCard]. */
@Composable
fun LabeledValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Lets the user pick one hardened value ([options] as raw to readable pairs), then set it. */
@Composable
fun ValuePicker(
    options: List<Pair<String, String>>,
    picked: String,
    enabled: Boolean,
    onPick: (String) -> Unit,
    onSet: () -> Unit,
) {
    DetailCard("Choose a value", Modifier.padding(top = LocalSpacing.current.s)) {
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
        PrimaryButton("Set to ${options.firstOrNull { it.first == picked }?.second ?: picked}", onSet, enabled = enabled)
    }
}

/** One short paragraph per item, spaced apart, for advantages and disadvantages. */
@Composable
fun BulletList(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(LocalSpacing.current.s)) {
        items.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun rowColors(enabled: Boolean) = ListItemDefaults.colors(
    containerColor = MaterialTheme.colorScheme.surface,
    headlineColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
)
