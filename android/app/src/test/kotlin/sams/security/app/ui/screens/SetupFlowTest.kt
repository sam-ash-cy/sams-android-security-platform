package sams.security.app.ui.screens

import sams.security.app.R
import sams.security.app.ui.UiText
import sams.security.app.ui.screens.setup.SetupFlow
import sams.security.app.ui.screens.setup.SetupStep
import sams.security.privilege.ShizukuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupFlowTest {
    private fun step(
        shizuku: ShizukuState,
        canWrite: Boolean = false,
        needsShizuku: Boolean = false,
        wireless: Boolean = false,
        said: Boolean = false,
        welcomeDone: Boolean = true,
    ) = SetupFlow.step(welcomeDone, canWrite, shizuku, needsShizuku, wireless, said)

    @Test fun firstRunStartsAtWelcomeWhateverTheState() {
        assertEquals(SetupStep.WELCOME, step(ShizukuState.READY, canWrite = true, welcomeDone = false))
    }

    @Test fun stepsFollowShizukuState() {
        assertEquals(SetupStep.GET_SHIZUKU, step(ShizukuState.NOT_INSTALLED))
        assertEquals(SetupStep.GET_SHIZUKU, step(ShizukuState.UNSUPPORTED))
        assertEquals(SetupStep.WIRELESS_DEBUGGING, step(ShizukuState.NOT_RUNNING))
        assertEquals(SetupStep.START_SHIZUKU, step(ShizukuState.NOT_RUNNING, wireless = true))
        assertEquals(SetupStep.START_SHIZUKU, step(ShizukuState.NOT_RUNNING, said = true))
        assertEquals(SetupStep.ALLOW, step(ShizukuState.PERMISSION_NEEDED))
        assertEquals(SetupStep.ALLOW, step(ShizukuState.PERMISSION_DENIED))
        assertEquals(SetupStep.ALLOW, step(ShizukuState.READY))
        assertEquals(SetupStep.DONE, step(ShizukuState.READY, canWrite = true))
    }

    @Test fun hiddenSettingsAloneFinishOnlyWhenShizukuIsNotNeeded() {
        // A grant from a computer finishes the settings wizard without Shizuku...
        assertEquals(SetupStep.DONE, step(ShizukuState.NOT_INSTALLED, canWrite = true))
        // ...but not one opened from a Shizuku-tier control.
        assertEquals(SetupStep.GET_SHIZUKU, step(ShizukuState.NOT_INSTALLED, canWrite = true, needsShizuku = true))
        assertEquals(SetupStep.DONE, step(ShizukuState.READY, canWrite = true, needsShizuku = true))
    }

    @Test fun overviewNagsAboutShizukuOnlyOnceItIsInstalled() {
        assertEquals(false, SetupFlow.overviewNote(false, ShizukuState.READY)?.needsShizuku)
        // With Shizuku running the app isn't read-only, so the banner says what's left instead.
        assertEquals(UiText.res(R.string.setup_finish), SetupFlow.overviewNote(false, ShizukuState.READY)?.action)
        assertEquals(UiText.res(R.string.setup_set_up_access), SetupFlow.overviewNote(false, ShizukuState.NOT_INSTALLED)?.action)
        assertNull(SetupFlow.overviewNote(true, ShizukuState.NOT_INSTALLED))
        assertNull(SetupFlow.overviewNote(true, ShizukuState.READY))
        assertEquals(true, SetupFlow.overviewNote(true, ShizukuState.NOT_RUNNING)?.needsShizuku)
        assertEquals(UiText.res(R.string.setup_start_shizuku), SetupFlow.overviewNote(true, ShizukuState.PERMISSION_DENIED)?.action)
    }
}
