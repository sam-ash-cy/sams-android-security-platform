package hardening.app.ui.screens.control

import hardening.app.ui.components.ChangeGateDialog
import hardening.app.ui.components.ConfirmText
import hardening.app.ui.components.Reauth
import hardening.app.ui.components.rememberChangeGate
import hardening.app.ui.components.PrimaryButton
import hardening.app.ui.components.SecondaryButton
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import hardening.core.SettingCommands
import hardening.core.DenyList
import hardening.core.ShellCommands
import hardening.privilege.ShizukuState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import hardening.store.BundlePlanner
import hardening.store.ChangeResult
import hardening.store.LogLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import hardening.app.data.AuditLoad
import hardening.app.data.AuditRepository
import hardening.app.di.appContainer
import hardening.app.ui.components.BulletList
import hardening.app.ui.components.DetailCard
import hardening.app.ui.components.LabeledValue
import hardening.app.ui.components.ValuePicker
import hardening.app.ui.components.EmptyState
import hardening.app.ui.components.ErrorState
import hardening.app.ui.components.LoadingState
import hardening.app.ui.components.SectionHeader
import hardening.app.ui.components.StatusLabel
import hardening.app.ui.navigation.AppScaffold
import hardening.app.ui.navigation.Navigator
import hardening.app.ui.navigation.Route
import hardening.app.ui.theme.AppTheme
import hardening.app.ui.theme.LocalSpacing
import hardening.core.Confidence
import hardening.core.Confirmations
import hardening.core.Evaluator
import hardening.core.Finding
import hardening.core.Mechanism
import hardening.core.Status
import hardening.core.Tier
import hardening.core.ValueText
import hardening.app.ui.components.ToggleRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class ControlDetailUi(
    val title: String,
    val summary: String,
    val status: Status,
    val reason: String,
    val currentValue: String?,
    val hardenedValue: String?,
    val risk: String,
    val breaks: String?,
    val access: String,
    val confidence: String,
    val sources: List<String>,
    /** Settings screen action, when the catalogue names one. */
    val settingsAction: String?,
    /** Domain list to export, for a `domain-list` control. */
    val listId: String? = null,
    val details: String? = null,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    /** Pickable hardened values as (raw, readable) pairs, e.g. ("30000", "30 seconds"). */
    val options: List<Pair<String, String>> = emptyList(),
    /** The raw value on the device, to preselect a matching option. */
    val currentRaw: String? = null,
    /** Shows state only: no switch and no Settings button. */
    val reportOnly: Boolean = false,
    /** The phone lacks the hardware this needs: nothing to change, so no switch and no Settings button. */
    val unavailable: Boolean = false,
    /** Settings-only: whether the user has said they changed it (ADR 0007). */
    val confirm: ConfirmUi = ConfirmUi.NOT_CONFIRMABLE,
)

enum class ConfirmUi { NOT_CONFIRMABLE, UNCONFIRMED, CONFIRMED, CONFIRM_AGAIN }

sealed interface ControlDetailUiState {
    data object Loading : ControlDetailUiState
    data class Error(val message: String) : ControlDetailUiState
    data object Missing : ControlDetailUiState
    data class Content(val control: ControlDetailUi) : ControlDetailUiState
}

class ControlDetailViewModel(private val audit: AuditRepository, private val controlId: String) : ViewModel() {
    val uiState: StateFlow<ControlDetailUiState> = audit.state
        .map { toUi(it, controlId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ControlDetailUiState.Loading)

    fun retry() = audit.refresh()

    companion object {
        fun toUi(load: AuditLoad, controlId: String): ControlDetailUiState = when (load) {
            AuditLoad.Loading -> ControlDetailUiState.Loading
            is AuditLoad.Failed -> ControlDetailUiState.Error(load.message)
            is AuditLoad.Ready -> load.snapshot.finding(controlId)?.let { ControlDetailUiState.Content(detail(it)) }
                ?: ControlDetailUiState.Missing
        }

        private fun detail(f: Finding): ControlDetailUi {
            val c = f.control
            val intent = (c.mechanism as? Mechanism.Intent) ?: (c.fallback as? Mechanism.Intent)
            return ControlDetailUi(
                title = c.title,
                summary = c.summary,
                status = f.status,
                reason = ValueText.comparison(c, f.value) ?: f.reason,
                currentValue = f.value?.let { ValueText.label(c, it) },
                hardenedValue = ValueText.target(c),
                risk = c.risk.name.lowercase().replaceFirstChar { it.uppercase() },
                breaks = c.breaks,
                access = when (c.tier) {
                    Tier.NONE -> "No special access needed"
                    Tier.WRITE_SECURE_SETTINGS -> "This app, after a one-time setup from a computer"
                    Tier.SHIZUKU -> "This app, while the Shizuku helper app is running"
                    Tier.SETTINGS_UI -> "Only you, in your phone's Settings app"
                },
                confidence = when (c.confidence) { Confidence.VERIFIED -> "Confirmed on real phones"; Confidence.PARTIAL -> "Partly confirmed"; Confidence.UNVERIFIED -> "Not confirmed yet" },
                sources = c.sources,
                settingsAction = intent?.action ?: if (intent != null) Settings.ACTION_SETTINGS else null,
                listId = (c.mechanism as? Mechanism.DomainList)?.list,
                details = c.details,
                pros = c.pros,
                cons = c.cons,
                options = c.options.map { it to ValueText.label(c, it) },
                currentRaw = f.value,
                reportOnly = c.tier == Tier.NONE && c.hardened == null && c.mechanism !is Mechanism.DomainList,
                unavailable = f.reason == Evaluator.NO_HARDWARE,
                confirm = when {
                    !Confirmations.confirmable(f) -> ConfirmUi.NOT_CONFIRMABLE
                    f.reason == Confirmations.CONFIRMED -> ConfirmUi.CONFIRMED
                    f.reason == Confirmations.CONFIRM_AGAIN -> ConfirmUi.CONFIRM_AGAIN
                    else -> ConfirmUi.UNCONFIRMED
                },
            )
        }
    }
}

@Composable
fun ControlDetailRoute(controlId: String, nav: Navigator) {
    val audit = appContainer().audit
    val vm = viewModel { ControlDetailViewModel(audit, controlId) }
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = appContainer()
    val control = remember(controlId) { container.visibleControls.firstOrNull { it.id == controlId } } // brand-hidden controls never open
    var version by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var app by remember { mutableStateOf("") }
    var choice by remember { mutableStateOf<String?>(null) }
    val undoId = control?.let { if (ShellCommands.needsApp(it)) "${it.id}@${app.trim()}" else it.id } ?: controlId
    // Collected, not queried: asking Shizuku here would be binder IPC on the main thread per keystroke.
    val shizukuReady = container.shizuku.state.collectAsStateWithLifecycle().value == ShizukuState.READY
    // An unset key the audit could read: a System one with no default can't be undone, so the switch is off.
    val unset = (state as? ControlDetailUiState.Content)?.control?.let { it.currentRaw == null && it.status != Status.UNKNOWN } ?: false
    val write = remember(control, version, undoId, shizukuReady, unset) {
        control?.let {
            when {
                it.mechanism is Mechanism.Setting -> ControlWriteUi(
                    unwritable = SettingCommands.unwritableReason(it) ?: BundlePlanner.noUndo(it, unset),
                    granted = container.canWriteSettings(),
                    undoable = it.id in container.changes.pending(),
                    grantHint = "Grant secure settings access in Setup first.",
                )
                ShellCommands.handles(it) -> ControlWriteUi(
                    unwritable = DenyList.violation(it),
                    granted = shizukuReady,
                    undoable = undoId in container.changes.pending(),
                    grantHint = "Start Shizuku and allow this app in Setup first.",
                    needsApp = ShellCommands.needsApp(it),
                )
                else -> null
            }
        }
    }
    fun change(action: () -> ChangeResult) {
        scope.launch {
            message = withContext(Dispatchers.IO) { action() }.describe { v -> control?.let { ValueText.label(it, v) } ?: v }
            version++
            vm.retry()
        }
    }
    val gate = rememberChangeGate()
    ChangeGateDialog(gate)
    val applyText = ConfirmText(
        "Apply this change?",
        "\"${control?.title.orEmpty()}\" will be changed on your phone. You can undo it here or from the Audit log.",
        "Apply",
    )
    AppScaffold(title = (state as? ControlDetailUiState.Content)?.control?.title ?: "Setting", nav = nav) { padding ->
        ControlDetailScreen(
            state, padding,
            onOpenSettings = { container.startTrip(); if (!openSystemSettings(context, it)) container.report(LogLevel.WARNING, "Couldn't open Settings", it, controlId) },
            onRetry = vm::retry,
            write = write?.copy(message = message),
            // Hardening one setting only confirms; undoing makes the phone less safe, so it can ask again (ADR 0018).
            onApply = {
                control?.let { c ->
                    // A picked value other than the hardened one weakens the phone, so it asks again like undo.
                    val weaker = choice != null && c.hardened?.let { h -> !Evaluator.matches(h, choice!!) } != false
                    gate.run(applyText, if (weaker) Reauth.CHANGES else Reauth.NONE) { change { container.changes.apply(c, app, choice) } }
                }
            },
            onUndo = { gate.run(reauth = Reauth.CHANGES) { change { container.changes.revert(undoId) } } },
            app = app,
            onAppChange = { app = it; message = null },
            choice = choice,
            onChoice = { choice = it; message = null },
            onOpenList = { nav.open(Route.DomainList(it)) },
            onConfirm = { container.setConfirmed(controlId, it) },
        )
    }
}

/** What the detail screen may offer. [unwritable] is null when the app can write this control itself. */
@Immutable
data class ControlWriteUi(
    val unwritable: String?,
    val granted: Boolean,
    val undoable: Boolean,
    val message: String? = null,
    val grantHint: String = "",
    /** The control applies to any app, so the user names one (Shizuku tier). */
    val needsApp: Boolean = false,
)

fun ChangeResult.describe(shown: (String) -> String = { it }): String = when (this) {
    is ChangeResult.Verified -> "Done. It's now ${value?.let(shown) ?: "not set"}"
    is ChangeResult.Rejected -> "Android itself reset this to ${readBack?.let(shown) ?: "not set"}, so nothing changed. This isn't a permission the app can ask for. Try changing it in Settings"
    is ChangeResult.Failed -> "Not changed: $reason"
}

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
                    }
                    if (inSettings) {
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
                        }
                        if (!inSettings) write.unwritable?.let { Text("The app can't apply this: $it", style = MaterialTheme.typography.bodyMedium) }
                        write.message?.let { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = spacing.s)) }
                    }
                }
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
        }
    }
}

/**
 * Opens only system Settings actions; anything else, or a screen this phone lacks, falls back to the main
 * Settings screen. Returns false when neither could be opened.
 */
private fun openSystemSettings(context: Context, action: String): Boolean {
    val safe = action.takeIf { it.startsWith("android.settings.") || it.startsWith("android.app.action.") } ?: Settings.ACTION_SETTINGS
    return listOf(safe, Settings.ACTION_SETTINGS).any { a ->
        try {
            context.startActivity(Intent(a))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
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
