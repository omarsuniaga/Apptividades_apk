package com.example.domain

import com.example.domain.model.*
import com.example.domain.rules.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class RecordedJourneyTest {
    private val timeline = EventTimelineCalculator.calculate(LocalDate.of(2026,11,28), LocalTime.of(18,0),
        LabSettings(), routeTravelMinutes = 38)
    private val left = timeline.leaveAt
    private fun epoch(t: LocalDateTime) = t.atZone(SANTO_DOMINGO_ZONE).toInstant().toEpochMilli()

    @Test fun departureKeepsRunningEvenAfterThePlannedShowStart() {
        val live = LiveStageCalculator.evaluate(timeline.eventStartAt.plusMinutes(5), timeline, JourneyReading(epoch(left)))
        assertEquals(LiveStagePhase.IN_TRANSIT, live.phase)
        assertTrue(live.progressFraction < 0.5f)
    }

    @Test fun arrivalCompletesTravelEvenWhenEarly() {
        val now = left.plusMinutes(10)
        val live = LiveStageCalculator.evaluate(now, timeline, JourneyReading(epoch(left), epoch(now)))
        assertEquals(LiveStagePhase.ON_SITE_SETUP, live.phase)
        assertEquals(0.5f, live.progressFraction, 0.0001f)
    }

    @Test fun currentGpsUpdatesArrivalAndStaleGpsFallsBackToDuration() {
        val now = left.plusMinutes(15)
        val fix = JourneyReading(epoch(left), progress = 0.5, fix = epoch(now))
        val live = LiveStageCalculator.evaluate(now, timeline, fix)
        assertEquals(now.plusMinutes(15), live.nextMilestoneAt)
        assertEquals(0.375f, live.progressFraction, 0.0001f)
        assertEquals(left.plusMinutes(38), LiveStageCalculator.evaluate(now.plusMinutes(3), timeline, fix).nextMilestoneAt)
    }

    @Test fun confirmedArrivalShowsThePerformanceAtShowtime() {
        val during = timeline.eventEndAt.minusMinutes(12)
        val live = LiveStageCalculator.evaluate(during, timeline, JourneyReading(end = epoch(left)))
        assertEquals(LiveStagePhase.ON_STAGE, live.phase)
        assertEquals(12L, live.minutesToNextMilestone)
    }
}
