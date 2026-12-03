package hardening.app.ui.screens.setup

import hardening.privilege.ShizukuState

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
data class AccessNote(val text: String, val action: String, val needsShizuku: Boolean)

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
            "Shizuku is running, but the app can't change hidden settings yet.",
            "Finish setup",
            needsShizuku = false,
        )
        !canWriteSettings -> AccessNote("Read-only. The app can check settings but not change them.", "Set up access", needsShizuku = false)
        shizuku == ShizukuState.NOT_INSTALLED || shizuku == ShizukuState.READY -> null
        else -> AccessNote(
            "Shizuku isn't running, so the app can't change apps, permissions or sensors. Hidden settings still work.",
            "Start Shizuku",
            needsShizuku = true,
        )
    }

    fun shizukuStatus(state: ShizukuState): String = when (state) {
        ShizukuState.NOT_INSTALLED -> "Not installed"
        ShizukuState.NOT_RUNNING -> "Installed, not running"
        ShizukuState.UNSUPPORTED -> "Too old, update Shizuku"
        ShizukuState.PERMISSION_NEEDED -> "Running, but this app isn't allowed yet"
        ShizukuState.PERMISSION_DENIED -> "Running, but this app was denied"
        ShizukuState.READY -> "Running"
    }
}
