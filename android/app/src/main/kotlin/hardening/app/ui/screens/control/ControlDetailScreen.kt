package hardening.app.ui.screens.control

import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import hardening.core.SettingCommands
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
import hardening.app.ui.components.BulletList
import hardening.app.ui.components.DetailCard
import hardening.app.ui.components.LabeledValue
import hardening.app.ui.components.ValuePicker
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.ErrorState
import hardening.app.ui.components.LoadingState
import hardening.app.ui.components.StatusLabel
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Status
import hardening.app.ui.components.ToggleRow

/** What the detail screen may offer. [unwritable] is null when the app can write this control itself. */
@Immutable
data class ControlWriteUi(
    val unwritable: String?,
    val granted: Boolean,
    val undoable: Boolean,
    val message: String? = null,
    val grantHint: String = "",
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
            "Not available here",
            "This setting doesn't apply to this device.",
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
                if (perApp) {
                    "Enter an app's package name below to change it for that app, or change it in your phone's Settings."
                } else {
                    "This app can't change this one. Tap below to open the right page in your phone's Settings."
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = spacing.m),
            )
            if (perApp) {
                SecondaryButton("Change in Settings", { onOpenSettings(c.settingsAction) }, Modifier.padding(top = spacing.s))
            } else {
                PrimaryButton("Change in Settings", { onOpenSettings(c.settingsAction) }, Modifier.padding(top = spacing.s))
            }
            when (c.confirm) {
                ConfirmUi.UNCONFIRMED -> SecondaryButton("I've changed it in Settings", { onConfirm(true) }, Modifier.padding(top = spacing.s))
                ConfirmUi.CONFIRM_AGAIN -> SecondaryButton("Confirm again", { onConfirm(true) }, Modifier.padding(top = spacing.s))
                ConfirmUi.CONFIRMED -> SecondaryButton("Not changed after all", { onConfirm(false) }, Modifier.padding(top = spacing.s))
                ConfirmUi.NOT_CONFIRMABLE -> Unit
            }
        }
        if (c.listId != null) {
            PrimaryButton("Open the list", { onOpenList(c.listId) }, Modifier.padding(top = spacing.m))
        }
        if (write != null && appWritable) {
            val hardened = c.status == Status.PASS
            val reason = when {
                !write.granted -> write.grantHint
                hardened && !write.undoable -> "Already hardened on this device. There's no earlier value to go back to."
                else -> null
            }
            ToggleRow(
                headline = if (hardened) "Hardened" else "Not hardened",
                // Current and recommended values are in "Current state" below, so no "Should be X" here.
                supporting = reason,
                checked = hardened,
                enabled = reason == null,
                stateLabel = if (hardened) "Hardened" else "Not hardened",
                onCheckedChange = { on -> if (on) onApply() else onUndo() },
                modifier = Modifier.padding(top = spacing.m),
            )
            if (!write.granted) SecondaryButton("Set up access", { onOpenSetup(write.setupNeedsShizuku) }, Modifier.padding(top = spacing.s))
            if (c.options.isNotEmpty()) {
                val picked = choice ?: c.currentRaw?.takeIf { it in c.options.map { n -> n.first } } ?: c.options.last().first
                ValuePicker(c.options, picked, enabled = write.granted, onPick = onChoice, onSet = { onApply() })
            }
            write.message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.s)) }
        } else if (write != null && !noActions && !(inSettings && write.unwritable != null && !write.undoable)) {
            if (write.needsApp && write.unwritable == null) {
                OutlinedTextField(
                    value = app,
                    onValueChange = onAppChange,
                    label = { Text("App package name") },
                    placeholder = { Text("com.example.app") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth().padding(top = spacing.m),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.padding(top = spacing.m)) {
                if (write.unwritable == null) {
                    PrimaryButton("Apply hardened value", onApply, enabled = write.granted && (!write.needsApp || app.isNotBlank()))
                }
                if (write.undoable) SecondaryButton("Undo", onUndo)
            }
            if (write.unwritable == null && !write.granted) {
                Text(write.grantHint, style = MaterialTheme.typography.bodyMedium)
                SecondaryButton("Set up access", { onOpenSetup(write.setupNeedsShizuku) }, Modifier.padding(top = spacing.s))
            }
            if (!inSettings) write.unwritable?.let { Text("The app can't apply this: $it", style = MaterialTheme.typography.bodyMedium) }
            write.message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.s)) }
        }
    }
}

/** The control's current and recommended values, trade-offs and sources. */
@Composable
private fun ControlInfoCards(c: ControlDetailUi) {
    val spacing = LocalSpacing.current
    DetailCard("Current state", Modifier.padding(top = spacing.s)) {
        if (c.unavailable) LabeledValue("On this phone now", "Not available: this phone doesn't have the hardware")
        else if (c.currentValue != null) LabeledValue("On this phone now", c.currentValue)
        else LabeledValue("What to do", c.reason)
        c.hardenedValue?.let { LabeledValue("Recommended for security", it) }
    }
    c.details?.let { DetailCard("What it does") { Text(it, style = MaterialTheme.typography.bodyMedium) } }
    if (c.pros.isNotEmpty()) DetailCard(if (c.reportOnly) "Why it matters" else "Advantages") { BulletList(c.pros) }
    if (c.cons.isNotEmpty() && !c.reportOnly) DetailCard("Disadvantages") { BulletList(c.cons) }
    if (!c.reportOnly) {
        DetailCard("Risks") {
            LabeledValue("Risk of something breaking", c.risk)
            LabeledValue("May break", c.breaks ?: "Nothing known")
        }
    }
    DetailCard("About this check", Modifier.padding(bottom = spacing.m)) {
        LabeledValue("Who can change it", c.access)
        LabeledValue("How sure we are", c.confidence)
        if (c.sources.isNotEmpty()) LabeledValue("Sources", c.sources.joinToString("\n"))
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
                status = Status.FAIL, reason = "Should be Off, currently On", currentValue = "On", hardenedValue = "Off", risk = "Low",
                breaks = "Android Studio and adb stop working until you turn it back on.", access = "Secure settings access (one-time computer setup)",
                confidence = "Verified", sources = listOf("developer.android.com"), settingsAction = "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
            ),
        ),
        contentPadding = PaddingValues(), onOpenSettings = {}, onRetry = {},
    )
}
