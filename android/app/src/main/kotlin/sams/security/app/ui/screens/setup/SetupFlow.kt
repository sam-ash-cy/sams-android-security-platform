package sams.security.app.ui.screens.setup

import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.privilege.ShizukuState

/** The wizard's pages. Numbered steps show "Step n of [SetupFlow.STEPS]"; Welcome and Done are unnumbered. */
enum class SetupStep(val number: Int?) {
    WELCOME(null),
    GET_SHIZUKU(1),
    WIRELESS_DEBUGGING(2),
    START_SHIZUKU(3),
    ALLOW(4),
    DONE(null),
}

/** A banner asking for more access, and whether the wizard it opens is for Shizuku or for hidden settings. */
data class AccessNote(val text: UiText, val action: UiText, val needsShizuku: Boolean)

/**
 * Which wizard page to show, worked out from live state so the wizard moves on by itself when the user
 * comes back from Shizuku or Settings (ADR 0017 Update M4). Only Wireless debugging can't always be
 * read, so the user can also say they've turned it on.
 */
object SetupFlow {
    const val STEPS = 4

    fun step(
        welcomeDone: Boolean,
        canWriteSettings: Boolean,
        shizuku: ShizukuState,
        /** Opened from a Shizuku-tier control: hidden settings access alone isn't enough. */
        needsShizuku: Boolean,
        wirelessDebuggingOn: Boolean,
        saidWirelessIsOn: Boolean,
    ): SetupStep = when {
        !welcomeDone -> SetupStep.WELCOME
        canWriteSettings && (!needsShizuku || shizuku == ShizukuState.READY) -> SetupStep.DONE
        else -> when (shizuku) {
            ShizukuState.NOT_INSTALLED, ShizukuState.UNSUPPORTED -> SetupStep.GET_SHIZUKU
            ShizukuState.NOT_RUNNING ->
                if (wirelessDebuggingOn || saidWirelessIsOn) SetupStep.START_SHIZUKU else SetupStep.WIRELESS_DEBUGGING
            ShizukuState.PERMISSION_NEEDED, ShizukuState.PERMISSION_DENIED, ShizukuState.READY -> SetupStep.ALLOW
        }
    }

    /**
     * Overview's banner. Read-only gets one; so does a stopped Shizuku after hidden settings were granted,
     * but only once Shizuku is installed, so people who never wanted Shizuku aren't nagged about it.
     */
    fun overviewNote(canWriteSettings: Boolean, shizuku: ShizukuState): AccessNote? = when {
        // Shizuku can already change apps and permissions here, so "read-only" would be wrong; one tap finishes.
        !canWriteSettings && shizuku == ShizukuState.READY -> AccessNote(
            UiText.res(R.string.setup_note_finish),
            UiText.res(R.string.setup_finish),
            needsShizuku = false,
        )
        !canWriteSettings -> AccessNote(UiText.res(R.string.setup_note_read_only), UiText.res(R.string.setup_set_up_access), needsShizuku = false)
        shizuku == ShizukuState.NOT_INSTALLED || shizuku == ShizukuState.READY -> null
        else -> AccessNote(
            UiText.res(R.string.setup_note_shizuku_stopped),
            UiText.res(R.string.setup_start_shizuku),
            needsShizuku = true,
        )
    }

    fun shizukuStatus(state: ShizukuState): UiText = UiText.res(
        when (state) {
            ShizukuState.NOT_INSTALLED -> R.string.setup_shizuku_not_installed
            ShizukuState.NOT_RUNNING -> R.string.setup_shizuku_not_running
            ShizukuState.UNSUPPORTED -> R.string.setup_shizuku_unsupported
            ShizukuState.PERMISSION_NEEDED -> R.string.setup_shizuku_permission_needed
            ShizukuState.PERMISSION_DENIED -> R.string.setup_shizuku_permission_denied
            ShizukuState.READY -> R.string.setup_shizuku_ready
        },
    )
}
