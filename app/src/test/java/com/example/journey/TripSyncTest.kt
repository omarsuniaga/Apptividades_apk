package com.example.journey

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.SANTO_DOMINGO_ZONE
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TripSyncTest {
    private val c: Context = ApplicationProvider.getApplicationContext()
    private val minute = 60_000L

    @Test fun localMarkWaitsUntilSent() {
        JourneyStore.mark(c, "sync", "a", "route", false, 1000)
        val mark = JourneyStore.unsent(c, "sync").single()
        assertEquals(TripMarks("a", 1000, 0, 0, 1000), mark)
        JourneyStore.mark(c, "sync", "a", "", true, 5000)
        JourneyStore.sent(c, "sync", "a", mark.marked)
        assertEquals("a newer mark still has to go", 1, JourneyStore.unsent(c, "sync").size)
        JourneyStore.sent(c, "sync", "a", 5000)
        assertTrue(JourneyStore.unsent(c, "sync").isEmpty())
    }

    @Test fun newestMarkWins() {
        JourneyStore.mark(c, "merge", "a", "route", false, 1000)
        assertFalse(JourneyStore.merge(c, "merge", TripMarks("a", 0, 0, 0, 900)))
        assertTrue(JourneyStore.merge(c, "merge", TripMarks("a", 1000, 4000, 9000, 2000)))
        assertEquals(4000L, JourneyStore.read(c, "merge", "a").end)
        assertEquals(9000L, JourneyStore.showEnd(c, "merge", "a"))
        assertTrue(JourneyStore.unsent(c, "merge").isEmpty())
    }

    @Test fun correctionFromWatchAllowsMarkingAgain() {
        JourneyStore.mark(c, "undo", "a", "route", false, 1000)
        assertTrue(JourneyStore.merge(c, "undo", TripMarks("a", 0, 0, 0, 2000)))
        assertEquals(0L, JourneyStore.read(c, "undo", "a").start)
        assertTrue(JourneyStore.mark(c, "undo", "a", "route", false, 3000))
    }

    @Test fun alertsTenAndFiveMinutesBeforeTheEnd() {
        val plan = GigPlan("a", "o", "2026-12-27", "19:00", "Hotel", "", "", null, "", "", null, null, null,
            ActivityTimelineOverride(activityId = "a", eventMinutes = 90))
        val end = LocalDate.of(2026, 12, 27).atTime(20, 30).atZone(SANTO_DOMINGO_ZONE).toInstant().toEpochMilli()
        fun at(now: Long, chosen: Long = 0) = EndAlerts.next(listOf(plan), now) { chosen }
        assertEquals(10, at(end - 60 * minute)?.lead)
        assertEquals(end - 10 * minute, at(end - 60 * minute)?.at)
        assertEquals(5, at(end - 10 * minute)?.lead)
        assertNull(at(end - 5 * minute))
        assertEquals("the end chosen on the watch wins", end - 25 * minute, at(end - 60 * minute, end - 15 * minute)?.at)
    }
}
