package sams.security.core

import sams.security.core.BackgroundChecks.Kind
import sams.security.core.BackgroundChecks.Seen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BackgroundChecksTest {
    private val all = Kind.entries.toSet()
    private val today = BackgroundChecks.epochDay("2026-12-03")!!

    @Test fun epochDayMatchesKnownDates() {
        assertEquals(0L, BackgroundChecks.epochDay("1970-01-01"))
        assertEquals(20_454L, BackgroundChecks.epochDay("2026-01-01"))
        assertEquals(null, BackgroundChecks.epochDay("2026-13-01"))
        assertEquals(null, BackgroundChecks.epochDay("not a date"))
    }

    @Test fun driftIsReportedOnceAndNamesControlsNotValues() {
        val drift = listOf(10L to "USB debugging", 20L to "Install unknown apps")
        val first = BackgroundChecks.check(Seen(), all, drift, shizukuReady = false, patch = null, todayEpochDay = today)
        assertEquals("2 settings were changed back", first.alerts.single().title)
        assertTrue(first.alerts.single().text.startsWith("USB debugging, Install unknown apps"))
        val again = BackgroundChecks.check(first.seen, all, drift, false, null, today)
        assertTrue(again.alerts.isEmpty())
    }

    @Test fun backlogIsSkippedWhenTheNotificationWasOff() {
        val off = BackgroundChecks.check(Seen(), emptySet(), listOf(10L to "USB debugging"), false, null, today)
        assertTrue(off.alerts.isEmpty())
        val on = BackgroundChecks.check(off.seen, all, listOf(10L to "USB debugging"), false, null, today)
        assertTrue(on.alerts.isEmpty())
    }

    @Test fun shizukuStoppedOnlyAfterItWasReady() {
        assertTrue(BackgroundChecks.check(Seen(shizukuWasReady = false), all, emptyList(), false, null, today).alerts.isEmpty())
        val stopped = BackgroundChecks.check(Seen(shizukuWasReady = true), all, emptyList(), false, null, today)
        assertEquals(Kind.SHIZUKU_STOPPED, stopped.alerts.single().kind)
        assertTrue(BackgroundChecks.check(stopped.seen, all, emptyList(), false, null, today).alerts.isEmpty())
    }

    @Test fun oldPatchReportedOncePerPatchLevel() {
        val old = BackgroundChecks.check(Seen(), all, emptyList(), false, "2026-08-01", today)
        assertEquals("Security update is 124 days old", old.alerts.single().title)
        assertTrue(BackgroundChecks.check(old.seen, all, emptyList(), false, "2026-08-01", today).alerts.isEmpty())
        assertTrue(BackgroundChecks.check(Seen(), all, emptyList(), false, "2026-11-01", today).alerts.isEmpty())
    }
}
