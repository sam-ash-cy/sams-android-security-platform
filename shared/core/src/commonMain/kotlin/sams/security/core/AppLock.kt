package sams.security.core

/**
 * When the app lock asks for the user's fingerprint or screen lock (ADR 0018). State is in memory only, so
 * a new process always starts locked. The lock gates the UI; it encrypts nothing, so a forgotten unlock
 * can't lose data.
 */
class AppLock(private val clock: () -> Long) {
    private var unlocked = false
    private var lastAuthAt: Long? = null
    private var hiddenAt: Long? = null
    private var prompting = false
    private var shownDuringPrompt = false
    private var promptAt = 0L
    private var trip = false
    private var tripAt = 0L

    /**
     * A prompt is open. The screen-lock fallback can be its own activity, so the app is hidden and shown
     * around it; those don't count as leaving the app until the prompt ends.
     */
    fun promptStarted() {
        prompting = true
        promptAt = clock()
    }

    /**
     * The app is about to open another app's screen on purpose (Shizuku's permission dialog, a Settings
     * page). The next return gets [TRIP_GRACE_MS] even with "Immediately", so the user isn't asked to unlock
     * after every step they were sent on.
     */
    fun tripStarted() {
        trip = true
        tripAt = clock()
    }

    /** A prompt whose result never came back stops counting after [PROMPT_TIMEOUT_MS], so the lock can't stay off. */
    private fun promptOpen(): Boolean {
        if (prompting && clock() - promptAt >= PROMPT_TIMEOUT_MS) {
            prompting = false
            shownDuringPrompt = false
        }
        return prompting
    }

    /** Success unlocks and starts the grace period. A cancel still counts the time away before the prompt. */
    fun promptEnded(success: Boolean, lockAfterMinutes: Int) {
        prompting = false
        val wasShown = shownDuringPrompt
        shownDuringPrompt = false
        if (success) {
            unlocked = true
            lastAuthAt = clock()
            hiddenAt = null
        } else if (wasShown) {
            // Back on screen already: settle the time away now. Still hidden (e.g. Home during the
            // prompt, which cancels it), the real return does that.
            shown(lockAfterMinutes)
        }
    }

    /**
     * The app left the screen. Not called for a rotation, which would otherwise lock with "Immediately".
     * With "Immediately" it locks now, so the first frame back is the lock screen, not the last screen.
     */
    fun hidden(lockAfterMinutes: Int) {
        // A trip that didn't leave the app soon (a dialog that never stopped it) mustn't excuse a later exit.
        if (trip && clock() - tripAt > TRIP_START_MS) trip = false
        if (hiddenAt == null) hiddenAt = clock()
        if (lockAfterMinutes == 0 && !trip && !promptOpen()) unlocked = false
    }

    /** The app is back on screen: locks again once it was away for [lockAfterMinutes] or longer. */
    fun shown(lockAfterMinutes: Int) {
        if (promptOpen()) { shownDuringPrompt = true; return }
        val away = hiddenAt?.let { clock() - it }
        val limit = if (trip) maxOf(lockAfterMinutes * MINUTE_MS, TRIP_GRACE_MS) else lockAfterMinutes * MINUTE_MS
        hiddenAt = null
        trip = false
        if (away != null && away >= limit) unlocked = false
    }

    /** True when the lock screen must show. [active] is the setting on and a screen lock to check against. */
    fun mustUnlock(active: Boolean): Boolean = active && !unlocked

    /**
     * True when an action must prompt again first. [ask] is whether this action asks at all: the
     * "Ask again before changes" setting for device changes, always for lowering the app's own protections.
     */
    fun needsReauth(active: Boolean, ask: Boolean): Boolean {
        if (!active || !ask) return false
        val last = lastAuthAt ?: return true
        return clock() - last >= GRACE_MS
    }

    companion object {
        const val MINUTE_MS = 60_000L

        /** One unlock covers the changes made in the next minute, so a bundle and its undo don't ask twice. */
        const val GRACE_MS = 60_000L

        /** Longer than any real prompt; past this an open prompt no longer holds off the lock. */
        const val PROMPT_TIMEOUT_MS = 120_000L

        /** Time allowed for a trip the app started to another app's screen. */
        const val TRIP_GRACE_MS = 60_000L

        /** A trip counts only if the app leaves the screen this soon after it starts. */
        const val TRIP_START_MS = 10_000L
    }
}
