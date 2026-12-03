package sams.security.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLockTest {
    private var now = 0L
    private val lock = AppLock { now }

    private fun unlock() { lock.promptStarted(); lock.promptEnded(success = true, lockAfterMinutes = 1) }

    @Test fun startsLockedOnlyWhenActive() {
        assertTrue(lock.mustUnlock(active = true))
        assertFalse(lock.mustUnlock(active = false))
        unlock()
        assertFalse(lock.mustUnlock(active = true))
    }

    @Test fun locksAgainAfterBeingAwayLongEnough() {
        unlock()
        lock.hidden(1); now += 59_000; lock.shown(lockAfterMinutes = 1)
        assertFalse(lock.mustUnlock(true))
        lock.hidden(1); now += 60_000; lock.shown(lockAfterMinutes = 1)
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun immediatelyLocksOnAnyReturnButNotWithoutLeaving() {
        unlock()
        lock.shown(lockAfterMinutes = 0) // shown without a hide, e.g. first start
        assertFalse(lock.mustUnlock(true))
        lock.hidden(0); lock.shown(lockAfterMinutes = 0)
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun reauthHonoursGraceAndSettings() {
        assertTrue(lock.needsReauth(active = true, ask = true)) // never authenticated
        unlock()
        now += 30_000
        assertFalse(lock.needsReauth(active = true, ask = true))
        now += 30_000
        assertTrue(lock.needsReauth(active = true, ask = true))
        assertFalse(lock.needsReauth(active = true, ask = false))
        assertFalse(lock.needsReauth(active = false, ask = true))
    }

    @Test fun screenLockFallbackActivityDoesNotRelock() {
        unlock()
        lock.promptStarted()
        lock.hidden(0); now += 5_000; lock.shown(lockAfterMinutes = 0) // the PIN screen covers the app
        lock.promptEnded(success = true, lockAfterMinutes = 0)
        assertFalse(lock.mustUnlock(true))
    }

    @Test fun cancelledPromptStillCountsTimeAway() {
        unlock()
        lock.promptStarted()
        lock.hidden(1); now += 90_000; lock.shown(lockAfterMinutes = 1) // over Lock after, under PROMPT_TIMEOUT_MS
        assertFalse(lock.mustUnlock(true)) // decided when the prompt ends
        lock.promptEnded(success = false, lockAfterMinutes = 1)
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun leavingDuringAPromptStillLocksOnReturn() {
        unlock()
        lock.promptStarted()
        lock.hidden(1) // Home: the prompt is cancelled while the app is away
        lock.promptEnded(success = false, lockAfterMinutes = 1)
        now += 120_000
        lock.shown(lockAfterMinutes = 1)
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun aPromptThatNeverEndsStopsHoldingOffTheLock() {
        unlock()
        lock.promptStarted() // its result is lost
        now += AppLock.PROMPT_TIMEOUT_MS
        lock.hidden(1); now += 60_000; lock.shown(lockAfterMinutes = 1)
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun immediatelyLocksAsTheAppLeaves() {
        unlock()
        lock.hidden(0)
        assertTrue(lock.mustUnlock(true)) // before the app is shown again
    }

    @Test fun aTripTheAppStartedGetsAGracePeriod() {
        unlock()
        lock.tripStarted()
        lock.hidden(0); now += 30_000; lock.shown(lockAfterMinutes = 0)
        assertFalse(lock.mustUnlock(true))
        lock.tripStarted()
        lock.hidden(0); now += 61_000; lock.shown(lockAfterMinutes = 0)
        assertTrue(lock.mustUnlock(true))
        unlock()
        lock.hidden(0) // the grace was for one trip only
        assertTrue(lock.mustUnlock(true))
    }

    @Test fun aTripThatNeverLeftDoesNotExcuseALaterExit() {
        unlock()
        lock.tripStarted() // e.g. a dialog that only paused the app
        now += 30_000
        lock.hidden(0)
        assertTrue(lock.mustUnlock(true))
    }
}
