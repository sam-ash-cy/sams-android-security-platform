package sams.security.app.ui.screens.control

import sams.security.app.ui.components.PrimaryButton
import sams.security.app.ui.components.SecondaryButton
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import sams.security.core.SettingCommands
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import sams.security.app.ui.components.BulletList
import sams.security.app.ui.components.DetailCard
import sams.security.app.ui.components.LabeledValue
import sams.security.app.ui.components.ValuePicker
import sams.security.app.ui.components.EmptyState
import sams.security.app.ui.components.ErrorState
import sams.security.app.ui.components.LoadingState
import sams.security.app.ui.components.StatusLabel
import sams.security.app.ui.theme.AppTheme
import sams.security.app.ui.theme.LocalSpacing
import sams.security.core.Status
import sams.security.app.ui.components.ToggleRow
import androidx.compose.ui.res.stringResource
import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.resolve

/** What the detail screen may offer. [unwritable] is null when the app can write this control itself. */
@Immutable
data class ControlWriteUi(
    val unwritable: String?,
    val granted: Boolean,
    val undoable: Boolean,
    /** Why the switch is off until access is set up. */
    val grantHint: UiText,
    val message: UiText? = null,
    /** The "Set up access" button opens the wizard for Shizuku, not just hidden settings. */
    val setupNeedsShizuku: Boolean = false,
    /** The control applies to any app, so the user names one (Shizuku tier). */
    val needsApp: Boolean = false,
)

@Composable
fun ControlDetailScreen(
    state: ControlDetailUiState,
    contentPadding: PaddingValues,
    onOpenSettings: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    write: ControlWriteUi? = null,
    onApply: () -> Unit = {},
    onUndo: () -> Unit = {},
    app: String = "",
    onAppChange: (String) -> Unit = {},
    onOpenList: (String) -> Unit = {},
    choice: String? = null,
    onChoice: (String) -> Unit = {},
    onConfirm: (Boolean) -> Unit = {},
    onOpenSetup: (needsShizuku: Boolean) -> Unit = {},
) {
    val spacing = LocalSpacing.current
    when (state) {
        ControlDetailUiState.Loading -> LoadingState(modifier.padding(contentPadding))
        is ControlDetailUiState.Error -> ErrorState(state.message, onRetry, modifier.padding(contentPadding))
        ControlDetailUiState.Missing -> EmptyState(
            stringResource(R.string.control_missing_title),
            stringResource(R.string.control_missing_body),
            modifier.padding(contentPadding),
        )
        is ControlDetailUiState.Content -> {
            val c = state.control
            Column(modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
                ControlActions(
                    c, write, app, choice,
                    onOpenSettings = onOpenSettings, onApply = onApply, onUndo = onUndo, onAppChange = onAppChange,
                    onOpenList = onOpenList, onChoice = onChoice, onConfirm = onConfirm, onOpenSetup = onOpenSetup,
                )
                ControlInfoCards(c)
            }
        }
    }
}

/** What the user can do about this control: change it here, in Settings, or confirm they did. */
@Composable
private fun ControlActions(
    c: ControlDetailUi,
    write: ControlWriteUi?,
    app: String,
    choice: String?,
    onOpenSettings: (String) -> Unit,
    onApply: () -> Unit,
    onUndo: () -> Unit,
    onAppChange: (String) -> Unit,
    onOpenList: (String) -> Unit,
    onChoice: (String) -> Unit,
    onConfirm: (Boolean) -> Unit,
    onOpenSetup: (needsShizuku: Boolean) -> Unit,
) {
    val spacing = LocalSpacing.current
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.gutter, vertical = spacing.s)) {
        StatusLabel(c.status)
        Text(c.summary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.m))
        // The app can change it: a switch is the main action. Otherwise the user changes it in Settings.
        val noActions = c.reportOnly || c.unavailable
        val appWritable = !noActions && write != null && write.unwritable == null && !write.needsApp
        val inSettings = !noActions && !appWritable && c.settingsAction != null
        // Missing hardware is already said in "Current state", so only report-only needs a line here.
        if (c.reportOnly) {
            Text(SettingCommands.REPORT_ONLY, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = spacing.m))
        }
        // A per-app control the app can write: the package field below is the main action, Settings the other way.
        val perApp = write != null && write.needsApp && write.unwritable == null
        if (inSettings) {
            Text(
                stringResource(if (perApp) R.string.control_per_app_in_settings else R.string.control_cant_change_in_app),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = spacing.m),
            )
            if (perApp) {
                SecondaryButton(stringResource(R.string.control_change_in_settings), { onOpenSettings(c.settingsAction) }, Modifier.padding(top = spacing.s))
            } else {
                PrimaryButton(stringResource(R.string.control_change_in_settings), { onOpenSettings(c.settingsAction) }, Modifier.padding(top = spacing.s))
            }
            when (c.confirm) {
                ConfirmUi.UNCONFIRMED -> SecondaryButton(stringResource(R.string.control_confirm_changed), { onConfirm(true) }, Modifier.padding(top = spacing.s))
                ConfirmUi.CONFIRM_AGAIN -> SecondaryButton(stringResource(R.string.control_confirm_again), { onConfirm(true) }, Modifier.padding(top = spacing.s))
                ConfirmUi.CONFIRMED -> SecondaryButton(stringResource(R.string.control_confirm_undo), { onConfirm(false) }, Modifier.padding(top = spacing.s))
                ConfirmUi.NOT_CONFIRMABLE -> Unit
            }
        }
        if (c.listId != null) {
            PrimaryButton(stringResource(R.string.control_open_list), { onOpenList(c.listId) }, Modifier.padding(top = spacing.m))
        }
        if (write != null && appWritable) {
            val hardened = c.status == Status.PASS
            val reason = when {
                !write.granted -> write.grantHint.resolve()
                hardened && !write.undoable -> stringResource(R.string.control_already_hardened_no_undo)
                else -> null
            }
            val stateLabel = stringResource(if (hardened) R.string.status_pass else R.string.status_fail)
            ToggleRow(
                headline = stateLabel,
                // Current and recommended values are in "Current state" below, so no "Should be X" here.
                supporting = reason,
                checked = hardened,
                enabled = reason == null,
                stateLabel = stateLabel,
                onCheckedChange = { on -> if (on) onApply() else onUndo() },
                modifier = Modifier.padding(top = spacing.m),
            )
            if (!write.granted) SecondaryButton(stringResource(R.string.setup_set_up_access), { onOpenSetup(write.setupNeedsShizuku) }, Modifier.padding(top = spacing.s))
            if (c.options.isNotEmpty()) {
                val picked = choice ?: c.currentRaw?.takeIf { it in c.options.map { n -> n.first } } ?: c.options.last().first
                ValuePicker(c.options, picked, enabled = write.granted, onPick = onChoice, onSet = { onApply() })
            }
            write.message?.let { Text(it.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.s)) }
        } else if (write != null && !noActions && !(inSettings && write.unwritable != null && !write.undoable)) {
            if (write.needsApp && write.unwritable == null) {
                OutlinedTextField(
                    value = app,
                    onValueChange = onAppChange,
                    label = { Text(stringResource(R.string.control_package_name)) },
                    placeholder = { Text(stringResource(R.string.control_package_name_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.m),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.padding(top = spacing.m)) {
                if (write.unwritable == null) {
                    PrimaryButton(stringResource(R.string.control_apply_hardened), onApply, enabled = write.granted && (!write.needsApp || app.isNotBlank()))
                }
                if (write.undoable) SecondaryButton(stringResource(R.string.action_undo), onUndo)
            }
            if (write.unwritable == null && !write.granted) {
                Text(write.grantHint.resolve(), style = MaterialTheme.typography.bodyMedium)
                SecondaryButton(stringResource(R.string.setup_set_up_access), { onOpenSetup(write.setupNeedsShizuku) }, Modifier.padding(top = spacing.s))
            }
            if (!inSettings) write.unwritable?.let { Text(stringResource(R.string.control_cant_apply, it), style = MaterialTheme.typography.bodyMedium) }
            write.message?.let { Text(it.resolve(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.s)) }
        }
    }
}

/** The control's current and recommended values, trade-offs and sources. */
@Composable
private fun ControlInfoCards(c: ControlDetailUi) {
    val spacing = LocalSpacing.current
    DetailCard(stringResource(R.string.control_current_state), Modifier.padding(top = spacing.s)) {
        if (c.unavailable) LabeledValue(stringResource(R.string.control_on_phone_now), stringResource(R.string.control_no_hardware))
        else if (c.currentValue != null) LabeledValue(stringResource(R.string.control_on_phone_now), c.currentValue)
        else LabeledValue(stringResource(R.string.control_what_to_do), c.reason)
        c.hardenedValue?.let { LabeledValue(stringResource(R.string.control_recommended), it) }
    }
    c.details?.let { DetailCard(stringResource(R.string.control_what_it_does)) { Text(it, style = MaterialTheme.typography.bodyMedium) } }
    if (c.pros.isNotEmpty()) {
        DetailCard(stringResource(if (c.reportOnly) R.string.control_why_it_matters else R.string.control_advantages)) { BulletList(c.pros) }
    }
    if (c.cons.isNotEmpty() && !c.reportOnly) DetailCard(stringResource(R.string.control_disadvantages)) { BulletList(c.cons) }
    if (!c.reportOnly) {
        DetailCard(stringResource(R.string.control_risks)) {
            LabeledValue(stringResource(R.string.control_risk_of_breaking), c.risk.resolve())
            LabeledValue(stringResource(R.string.control_may_break), c.breaks ?: stringResource(R.string.control_nothing_known))
        }
    }
    DetailCard(stringResource(R.string.control_about_check), Modifier.padding(bottom = spacing.m)) {
        LabeledValue(stringResource(R.string.control_who_can_change), c.access.resolve())
        LabeledValue(stringResource(R.string.control_how_sure), c.confidence.resolve())
        if (c.sources.isNotEmpty()) LabeledValue(stringResource(R.string.control_sources), c.sources.joinToString("\n"))
    }
}

@Preview(name = "Control light")
@Preview(name = "Control dark", uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ControlPreview() = AppTheme {
    ControlDetailScreen(
        state = ControlDetailUiState.Content(
            ControlDetailUi(
                title = "USB debugging", summary = "USB debugging is on. Anyone with physical access can install apps.",
                status = Status.FAIL, reason = "Should be Off, currently On", currentValue = "On", hardenedValue = "Off", risk = UiText.Raw("Low"),
                breaks = "Android Studio and adb stop working until you turn it back on.", access = UiText.Raw("Secure settings access (one-time computer setup)"),
                confidence = UiText.Raw("Verified"), sources = listOf("developer.android.com"), settingsAction = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
            ),
        ),
        contentPadding = PaddingValues(), onOpenSettings = {}, onRetry = {},
    )
}
