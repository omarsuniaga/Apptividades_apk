package com.example.domain

import com.example.domain.rules.GigHealth
import com.example.domain.rules.GigHealthCalculator
import com.example.domain.rules.HealthGig
import com.example.domain.rules.PulseSample
import com.example.domain.rules.TimeSpan
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GigHealthTest {
    private val start = Instant.parse("2026-12-27T23:00:00Z")
    private fun at(minutes: Long) = start.plusSeconds(minutes * 60)
    private fun gig(venue: String = "Sanctuary") =
        HealthGig("a", venue, LocalDate.of(2026, 12, 27), LocalTime.of(19, 0), start, at(90))
    private fun span(from: Long, to: Long) = TimeSpan(at(from), at(to))

    @Test fun summarizesTheGigAndTheRecovery() {
        val samples = listOf(-50L to 70, -30L to 72, -10L to 74, 5L to 95, 40L to 110, 80L to 101, 95L to 98, 112L to 76, 130L to 70)
            .map { PulseSample(at(it.first), it.second) }
        val pulse = GigHealthCalculator.pulse(samples.shuffled(), gig())!!
        assertEquals(102, pulse.average)
        assertEquals(110, pulse.max)
        assertEquals(72, pulse.before)
        assertEquals(22, pulse.recoveryMinutes)
    }

    @Test fun fewOrImpossibleReadingsGiveNoResult() {
        assertNull(GigHealthCalculator.pulse(listOf(PulseSample(at(5), 90), PulseSample(at(9), 91), PulseSample(at(12), 0)), gig()))
        val pulse = GigHealthCalculator.pulse(listOf(5L, 9L, 12L).map { PulseSample(at(it), 90) }, gig())!!
        assertNull(pulse.before)
        assertNull(pulse.recoveryMinutes)
    }

    @Test fun theSameNightFromTwoAppsCountsOnce() {
        assertEquals(420, GigHealthCalculator.sleepMinutes(listOf(span(-900, -450), span(-890, -450)), listOf(span(-600, -570), span(-600, -580))))
        assertNull(GigHealthCalculator.sleepMinutes(emptyList(), emptyList()))
    }

    @Test fun comparesVenuesOnlyWhenThereAreSeveral() {
        fun health(venue: String, bpm: Int) = GigHealth(gig(venue),
            GigHealthCalculator.pulse(listOf(5L, 9L, 12L).map { PulseSample(at(it), bpm) }, gig(venue)), null, null)
        assertTrue(GigHealthCalculator.effortByVenue(listOf(health("A", 90), health("A", 95))).isEmpty())
        val ranking = GigHealthCalculator.effortByVenue(listOf(health("Uno", 90), health("Dos", 100), health("Dos", 110)))
        assertEquals(listOf("Dos" to 105, "Uno" to 90), ranking.map { it.venue to it.averagePulse })
    }
}
