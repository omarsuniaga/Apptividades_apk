package com.example.domain.rules

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class PulseSample(val at: Instant, val bpm: Int)

data class TimeSpan(val start: Instant, val end: Instant)

/** A finished gig whose health readings can be looked up. */
data class HealthGig(
    val activityId: String,
    val venue: String,
    val date: LocalDate,
    val time: LocalTime,
    val start: Instant,
    val end: Instant,
)

data class PulseSummary(
    val average: Int,
    val max: Int,
    /** Average of the hour before the gig, or null without enough readings. */
    val before: Int?,
    /** Minutes after the end until the pulse was back near [before]. */
    val recoveryMinutes: Int?,
)

data class GigHealth(
    val gig: HealthGig,
    val pulse: PulseSummary?,
    val steps: Long?,
    val sleepMinutes: Int?,
) {
    val hasData: Boolean get() = pulse != null || steps != null || sleepMinutes != null
}

data class VenueEffort(val venue: String, val averagePulse: Int, val gigs: Int)

/** Readings come from a watch that may measure only every few minutes, so few samples give no result. */
object GigHealthCalculator {
    val BEFORE: Duration = Duration.ofMinutes(60)
    val AFTER: Duration = Duration.ofMinutes(120)
    private const val MIN_SAMPLES = 3
    private const val RECOVERED_MARGIN = 5
    private val VALID_BPM = 30..230

    fun pulse(samples: List<PulseSample>, gig: HealthGig): PulseSummary? {
        val valid = samples.filter { it.bpm in VALID_BPM }.sortedBy { it.at }
        val during = valid.filter { it.at >= gig.start && it.at <= gig.end }
        if (during.size < MIN_SAMPLES) return null
        val before = valid.filter { it.at >= gig.start - BEFORE && it.at < gig.start }
            .takeIf { it.size >= MIN_SAMPLES }?.let(::average)
        val recovered = before?.let { base ->
            valid.firstOrNull { it.at > gig.end && it.at <= gig.end + AFTER && it.bpm <= base + RECOVERED_MARGIN }
        }
        return PulseSummary(
            average = average(during),
            max = during.maxOf { it.bpm },
            before = before,
            recoveryMinutes = recovered?.let { Duration.between(gig.end, it.at).toMinutes().toInt() },
        )
    }

    private fun average(samples: List<PulseSample>): Int = Math.round(samples.map { it.bpm }.average()).toInt()

    /** Time asleep. Two apps may write the same night, so overlapping sessions count once. */
    fun sleepMinutes(sessions: List<TimeSpan>, awake: List<TimeSpan>): Int? {
        if (sessions.isEmpty()) return null
        val inBed = merge(sessions)
        val awakeTime = merge(awake).sumOf { pause -> inBed.sumOf { overlapSeconds(it, pause) } }
        val total = inBed.sumOf { Duration.between(it.start, it.end).seconds }
        return ((total - awakeTime) / 60).toInt().takeIf { it > 0 }
    }

    private fun overlapSeconds(a: TimeSpan, b: TimeSpan): Long =
        Duration.between(maxOf(a.start, b.start), minOf(a.end, b.end)).seconds.coerceAtLeast(0)

    private fun merge(spans: List<TimeSpan>): List<TimeSpan> {
        val merged = mutableListOf<TimeSpan>()
        for (span in spans.filter { it.end > it.start }.sortedBy { it.start }) {
            val last = merged.lastOrNull()
            if (last != null && span.start <= last.end) {
                merged[merged.lastIndex] = TimeSpan(last.start, maxOf(last.end, span.end))
            } else {
                merged += span
            }
        }
        return merged
    }

    /** Venues by average pulse, highest first. One venue alone has nothing to be compared with. */
    fun effortByVenue(items: List<GigHealth>): List<VenueEffort> =
        items.filter { it.pulse != null }
            .groupBy { NameNormalizer.normalizeKey(it.gig.venue) }.values
            .map { group ->
                VenueEffort(group.first().gig.venue, Math.round(group.map { it.pulse!!.average }.average()).toInt(), group.size)
            }
            .sortedByDescending { it.averagePulse }
            .takeIf { it.size >= 2 }.orEmpty()
}
