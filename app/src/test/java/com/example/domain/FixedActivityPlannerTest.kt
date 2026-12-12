package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.ActivityType
import com.example.domain.rules.FixedActivityPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class FixedActivityPlannerTest {

    private fun gig(
        id: String,
        date: LocalDate,
        type: ActivityType = ActivityType.FIJO,
        seriesId: String? = null,
        time: LocalTime? = LocalTime.of(19, 0),
        supplier: String = "Crisbel",
        venue: String = "Hotel Paradisus",
    ) = Activity(
        id = id,
        ownerId = "owner",
        supplierName = supplier,
        title = "Gig",
        activityType = type,
        eventDate = date,
        eventTime = time,
        venueName = venue,
        amount = BigDecimal("6000"),
        seriesId = seriesId,
    )

    @Test
    fun remainingDatesStayInsideTheMonth() {
        // Tuesday 2026-12-08 -> 8, 15, 22, 29
        val dates = FixedActivityPlanner.remainingDatesInMonth(LocalDate.of(2026, 12, 8))
        assertEquals(
            listOf(8, 15, 22, 29).map { LocalDate.of(2026, 12, it) },
            dates,
        )
        assertEquals(3, FixedActivityPlanner.followingDatesInMonth(LocalDate.of(2026, 12, 8)).size)
    }

    @Test
    fun lastWeekOfMonthHasNoCopies() {
        assertTrue(FixedActivityPlanner.followingDatesInMonth(LocalDate.of(2026, 12, 29)).isEmpty())
    }

    @Test
    fun datesForMonthFindsEveryWeekday() {
        val fridaysJan = FixedActivityPlanner.datesForMonth(DayOfWeek.FRIDAY, YearMonth.of(2027, 1))
        assertEquals(listOf(1, 8, 15, 22, 29).map { LocalDate.of(2027, 1, it) }, fridaysJan)

        val fromMid = FixedActivityPlanner.datesForMonth(
            DayOfWeek.FRIDAY,
            YearMonth.of(2027, 1),
            fromDate = LocalDate.of(2027, 1, 10),
        )
        assertEquals(listOf(15, 22, 29).map { LocalDate.of(2027, 1, it) }, fromMid)
    }

    @Test
    fun promptsOncePerMonth() {
        val today = LocalDate.of(2027, 1, 2)
        assertTrue(FixedActivityPlanner.shouldPrompt(today, null))
        assertTrue(FixedActivityPlanner.shouldPrompt(today, YearMonth.of(2026, 12)))
        assertFalse(FixedActivityPlanner.shouldPrompt(today, YearMonth.of(2027, 1)))
    }

    @Test
    fun templatesGroupSeriesAndIgnoreEventuals() {
        val dec = listOf(
            gig("a1", LocalDate.of(2026, 12, 1), seriesId = "S1"),
            gig("a2", LocalDate.of(2026, 12, 8), seriesId = "S1"),
            gig("a3", LocalDate.of(2026, 12, 15), seriesId = "S1"),
            gig("b1", LocalDate.of(2026, 12, 4), venue = "Hotel Barceló", time = LocalTime.of(20, 30)),
            gig("e1", LocalDate.of(2026, 12, 12), type = ActivityType.EVENTUAL),
            gig("old", LocalDate.of(2026, 11, 3), seriesId = "S0"),
        )
        val templates = FixedActivityPlanner.templatesToRenew(dec, YearMonth.of(2027, 1))

        assertEquals(listOf("S1", "b1"), templates.map { it.key })
        val tuesday = templates.first()
        assertEquals("a3", tuesday.blueprint.id)
        assertEquals(DayOfWeek.TUESDAY, tuesday.dayOfWeek)
        assertEquals(listOf(5, 12, 19, 26).map { LocalDate.of(2027, 1, it) }, tuesday.targetDates)
    }

    @Test
    fun alreadyRenewedSeriesIsSkipped() {
        val activities = listOf(
            gig("a1", LocalDate.of(2026, 12, 29), seriesId = "S1"),
            gig("n1", LocalDate.of(2027, 1, 5), seriesId = "S2"),
        )
        assertTrue(FixedActivityPlanner.templatesToRenew(activities, YearMonth.of(2027, 1)).isEmpty())
    }

    @Test
    fun duplicatedSeriesRenewOnlyOnce() {
        val activities = listOf(
            gig("a1", LocalDate.of(2026, 12, 1), seriesId = "S1"),
            gig("b1", LocalDate.of(2026, 12, 1), seriesId = "S2"),
        )
        assertEquals(1, FixedActivityPlanner.templatesToRenew(activities, YearMonth.of(2027, 1)).size)
    }
}
