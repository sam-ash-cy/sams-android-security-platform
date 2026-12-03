package sams.security.store

import sams.security.core.Control
import sams.security.core.Mechanism
import sams.security.core.Namespace
import sams.security.core.DenyList
import sams.security.core.SettingCommands
import sams.security.core.ShellCommands
import sams.security.core.Tier

/** What a bundle will do with one of its controls, shown in the preview before anything changes. */
sealed interface BundleStep {
    val control: Control

    /** Will be written through [ChangeManager] (snapshot, write, read back); [choice] is one of its `options`. */
    data class Apply(override val control: Control, val choice: String? = null) : BundleStep
    /** Already at its hardened value; nothing to do. */
    data class Done(override val control: Control) : BundleStep
    /** Left alone, with the reason shown to the user. */
    data class Skip(override val control: Control, val reason: String) : BundleStep
}

object BundlePlanner {
    const val NOT_HERE = "Not on this device"
    const val NEEDS_ACCESS = "Grant secure settings access in Setup first"
    const val NEEDS_SHIZUKU = "Needs Shizuku"
    const val IN_SETTINGS = "Change it in Settings"
    const val AUDIT_ONLY = "Report only"
    const val EXPORT = "Export the list from its page"
    const val PICK_APP = "Applies per app. Choose the app on its page"
    const val NO_UNDO = "Not set on this phone and has no known default, so it couldn't be undone"

    /**
     * [controls] in bundle order. [available] holds the ids shown on this device, [passing] those
     * already hardened, [unset] those whose key has no value now, and [tier] the access the app has now.
     * Nothing here touches the device.
     */
    fun plan(
        controls: List<Control>,
        tier: Tier,
        available: Set<String>,
        passing: Set<String>,
        // Settings writes need the app's own grant even at tier `shizuku` (ADR 0006).
        canWriteSettings: Boolean = tier == Tier.WRITE_SECURE_SETTINGS,
        unset: Set<String> = emptySet(),
        /** Options picked for some controls, e.g. by an imported profile; checked again when written. */
        choices: Map<String, String> = emptyMap(),
    ): List<BundleStep> = controls.map { c ->
        skipReason(c, tier, canWriteSettings, available, passing, unset)?.let { BundleStep.Skip(c, it) }
            ?: if (c.id in passing) BundleStep.Done(c) else BundleStep.Apply(c, choices[c.id])
    }

    /**
     * [NO_UNDO] when [ChangeManager] would refuse the write: Android won't delete a System key, so an unset one
     * with no known default couldn't be put back. [unset] is whether the key has no value now.
     */
    fun noUndo(c: Control, unset: Boolean): String? =
        NO_UNDO.takeIf { unset && c.default == null && (c.mechanism as? Mechanism.Setting)?.namespace == Namespace.SYSTEM }

    private fun skipReason(
        c: Control,
        tier: Tier,
        canWriteSettings: Boolean,
        available: Set<String>,
        passing: Set<String>,
        unset: Set<String>,
    ): String? = when {
        c.id !in available -> NOT_HERE
        c.id in passing -> null
        c.mechanism is Mechanism.DomainList -> EXPORT
        c.mechanism is Mechanism.Info -> AUDIT_ONLY
        c.tier == Tier.SETTINGS_UI || c.mechanism is Mechanism.Intent -> IN_SETTINGS
        c.mechanism is Mechanism.Setting -> when {
            c.tier == Tier.NONE -> AUDIT_ONLY
            c.tier == Tier.SHIZUKU -> NEEDS_SHIZUKU // a Shizuku-only settings key has no executor yet
            else -> SettingCommands.unwritableReason(c) ?: NEEDS_ACCESS.takeIf { !canWriteSettings }
                ?: noUndo(c, unset = c.id in unset)
        }
        // M3 executors: packages, app-ops, permissions, sensors, network policy.
        !ShellCommands.handles(c) -> NEEDS_SHIZUKU
        ShellCommands.needsApp(c) -> PICK_APP
        else -> DenyList.violation(c) ?: NEEDS_SHIZUKU.takeIf { tier != Tier.SHIZUKU }
    }
}

/** Applies a plan and undoes a bundle, one control at a time through [ChangeManager]. */
class BundleRunner(private val changes: ChangeManager) {
    /**
     * Writes each [BundleStep.Apply] in order. One failure never stops the rest. When [title] is given and
     * there is something to write, a restore point named after the bundle is made first. Each write is tagged
     * with [bundleId], so [undo] can tell it from a change made by hand.
     */
    fun apply(steps: List<BundleStep>, title: String? = null, bundleId: String? = null): List<Pair<Control, ChangeResult>> {
        val writes = steps.filterIsInstance<BundleStep.Apply>()
        if (title != null && writes.isNotEmpty()) changes.createRestorePoint("Before $title")
        return writes.map { it.control to changes.apply(it.control, null, it.choice, bundleId) }
    }

    /**
     * Restores each pending change [bundleId] made, newest first. A change to the same controls made on a
     * control's own page, by another bundle or by a restore point is left for the audit log's Undo.
     */
    fun undo(bundleId: String): Map<String, ChangeResult> =
        ownPending(bundleId).sortedByDescending { it.atEpochMs }.associate { it.controlId to changes.revert(it.controlId) }

    fun undoable(bundleId: String): Int = ownPending(bundleId).size

    private fun ownPending(bundleId: String) = changes.pending().values.filter { it.bundleId == bundleId }
}
