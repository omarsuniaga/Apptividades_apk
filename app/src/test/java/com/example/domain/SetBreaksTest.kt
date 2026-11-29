package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.LabSettings
import com.example.domain.model.breakTotalMinutes
import com.example.domain.model.performanceMinutes
import com.example.domain.model.setBreaksOnly
import com.example.domain.rules.ChainDecision
import com.example.domain.rules.EventChainPlanner
import com.example.domain.rules.EventTimelineCalculator
import com.example.domain.rules.ScheduleConflictChecker
import com.example.domain.rules.TimelineStepKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class SetBreaksTest {

    private val day = LocalDate.of(2026, 12, 5)
    private val settings = LabSettings(
        eventMinutes = 90,
        setupMinutes = 15,
        teardownMinutes = 15,
        internalTransferOutMinutes = 0,
        preStartMarginMinutes = 0,
    )
    private val twoSets = ActivityTimelineOverride(activityId = "a", setCount = 2, setBreakMinutes = 30)

    private fun activity(id: String, time: String) = Activity(
        id = id,
        ownerId = "o",
        title = id,
        eventDate = day,
        eventTime = LocalTime.parse(time),
        venueName = "Hotel $id",
        amount = BigDecimal.ONE,
        latitude = 18.6,
        longitude = -68.4,
    )

    @Test
    fun `two sets of 45 with 30 of break last 120 minutes on stage`() {
        val timeline = EventTimelineCalculator.calculate(day, LocalTime.of(19, 0), settings, override = twoSets)

        assertEquals(90, timeline.config.eventMinutes)
        assertEquals(30, timeline.config.breakTotalMinutes)
        assertEquals(LocalDateTime.of(day, LocalTime.of(21, 0)), timeline.eventEndAt)
        assertEquals(LocalDateTime.of(day, LocalTime.of(21, 15)), timeline.freeAt)
        val event = timeline.steps.first { it.kind == TimelineStepKind.EVENT }
        assertEquals(120, event.durationMinutes)
        assertEquals(30, event.breakMinutes)
    }

    @Test
    fun `there is one break between each pair of sets`() {
        assertEquals(40, twoSets.copy(setCount = 3, setBreakMinutes = 20).breakTotalMinutes)
        assertEquals(130, twoSets.copy(setCount = 3, setBreakMinutes = 20).performanceMinutes(settings))
    }

    @Test
    fun `without the switch nothing changes`() {
        val none: ActivityTimelineOverride? = null

        assertEquals(0, none.breakTotalMinutes)
        assertEquals(90, none.performanceMinutes(settings))
        assertEquals(0, twoSets.copy(setCount = 1).breakTotalMinutes)
        assertEquals(0, twoSets.copy(setBreakMinutes = null).breakTotalMinutes)
    }

    @Test
    fun `breaks alone count as an adjustment and survive resetting the other times`() {
        assertTrue(twoSets.hasAnyOverride)

        val kept = twoSets.copy(setupMinutes = 40).setBreaksOnly()

        assertEquals(twoSets, kept)
        assertNull(ActivityTimelineOverride(activityId = "a", setupMinutes = 40).setBreaksOnly())
    }

    @Test
    fun `the break delays being free, which decides the chain to the next gig`() {
        val first = activity("a", "16:00")
        // Without breaks free at 17:45; with them at 18:15.
        val next = activity("b", "19:00")
        val decision = EventChainPlanner.plan(
            next,
            listOf(first, next),
            settings,
            mapOf("a" to twoSets),
            travelMinutesFromPrevious = 20,
        ) as ChainDecision.Chained

        assertEquals(LocalDateTime.of(day, LocalTime.of(18, 15)), decision.freeAt)
    }

    @Test
    fun `a gig that fits without breaks clashes once they are counted`() {
        val booked = activity("a", "18:00")
        fun clash(overrides: ActivityTimelineOverride?) = ScheduleConflictChecker.findConflict(
            candidateDate = day,
            candidateTime = LocalTime.of(20, 15),
            existingActivities = listOf(booked),
            settings = settings,
            activityEventMinutesProvider = { overrides.performanceMinutes(settings) },
        )

        assertNull(clash(null))
        assertNotNull(clash(twoSets))
    }
}
