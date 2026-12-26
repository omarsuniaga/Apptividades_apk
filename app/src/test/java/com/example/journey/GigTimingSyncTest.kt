package com.example.journey

import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.rules.TrackedRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GigTimingSyncTest {
    private val minute = 60_000L
    private fun walk(day: Int, minutes: Int) =
        MeasuredWalk("Hotel", day * 1440 * minute, (day * 1440L + minutes) * minute)

    @Test fun onlyGigsWithTheirOwnTimesAreShared() {
        assertNull(GigTimingSync.showMinutes(null, 90))
        assertNull(GigTimingSync.showMinutes(ActivityTimelineOverride("a", prepMinutes = 30), 90))
        assertEquals(60, GigTimingSync.showMinutes(ActivityTimelineOverride("a", eventMinutes = 60), 90))
        assertEquals("intermissions count", 105,
            GigTimingSync.showMinutes(ActivityTimelineOverride("a", setCount = 2, setBreakMinutes = 15), 90))
    }

    @Test fun oneOddWalkDoesNotChangeTheUsualTime() {
        assertEquals(8, GigTimingSync.typicalMinutes(listOf(walk(1, 7), walk(2, 30), walk(3, 8))))
        assertEquals("only the last five", 6,
            GigTimingSync.typicalMinutes(listOf(walk(1, 40), walk(2, 40)) + (3..7).map { walk(it, 6) }))
    }

    @Test fun onlyTheWalkChanges() {
        val saved = TrackedRoute("hotel", 15, 25, 10, mapOf("home" to 40))
        assertEquals(saved.copy(walkMinutes = 8), GigTimingSync.withWalk(saved, "hotel", 8, 20, 45))
        assertEquals(TrackedRoute("hotel", 8, 20, 45), GigTimingSync.withWalk(null, "hotel", 8, 20, 45))
    }
}
