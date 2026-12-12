package com.example.domain.rules

import com.example.domain.model.Activity
import com.example.domain.model.ActivityType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * A fixed ("fija") activity from a previous month that can be renewed into a new month:
 * same weekday, same time, same supplier, venue and amount.
 */
data class FixedSeriesTemplate(
    /** seriesId when the fixed activity belongs to a series, otherwise the single activity id. */
    val key: String,
    /** Most recent occurrence in the source month; used as the blueprint for the copies. */
    val blueprint: Activity,
    val dayOfWeek: DayOfWeek,
    val eventTime: LocalTime?,
    /** Dates the series would take in the target month. */
    val targetDates: List<LocalDate>,
)

data class FixedRenewalPrompt(
    val targetMonth: YearMonth,
    val templates: List<FixedSeriesTemplate>,
)

/**
 * Rules for "actividades fijas":
 *  - a fixed activity repeats on the same weekday and time for the rest of its month;
 *  - at the start of each month the user is asked whether last month's fixed series continue.
 */
object FixedActivityPlanner {

    /** The given date plus every following same-weekday date inside the same month. */
    fun remainingDatesInMonth(start: LocalDate): List<LocalDate> {
        val month = YearMonth.from(start)
        return generateSequence(start) { it.plusWeeks(1) }
            .takeWhile { YearMonth.from(it) == month }
            .toList()
    }

    /** Same-weekday dates after [start] inside its month (the copies to create when converting). */
    fun followingDatesInMonth(start: LocalDate): List<LocalDate> = remainingDatesInMonth(start).drop(1)

    /** Every date in [month] that falls on [dayOfWeek], optionally only from [fromDate] onward. */
    fun datesForMonth(dayOfWeek: DayOfWeek, month: YearMonth, fromDate: LocalDate? = null): List<LocalDate> {
        val first = month.atDay(1).with(TemporalAdjusters.firstInMonth(dayOfWeek))
        return generateSequence(first) { it.plusWeeks(1) }
            .takeWhile { YearMonth.from(it) == month }
            .filter { fromDate == null || !it.isBefore(fromDate) }
            .toList()
    }

    /** True when the month of [today] has not been asked about yet. */
    fun shouldPrompt(today: LocalDate, lastPromptedMonth: YearMonth?): Boolean =
        lastPromptedMonth == null || YearMonth.from(today).isAfter(lastPromptedMonth)

    /**
     * Fixed series found in the month before [targetMonth] that do not yet exist in [targetMonth].
     * A series counts as already renewed when the target month has a fixed activity with the
     * same supplier, venue, weekday and time.
     */
    fun templatesToRenew(
        activities: List<Activity>,
        targetMonth: YearMonth,
    ): List<FixedSeriesTemplate> {
        val sourceMonth = targetMonth.minusMonths(1)
        val fixedInSource = activities.filter {
            it.activityType == ActivityType.FIJO && YearMonth.from(it.eventDate) == sourceMonth
        }
        if (fixedInSource.isEmpty()) return emptyList()

        val existingSignatures = activities
            .filter { it.activityType == ActivityType.FIJO && YearMonth.from(it.eventDate) == targetMonth }
            .map { signature(it) }
            .toSet()

        return fixedInSource
            .groupBy { it.seriesId?.takeIf { id -> id.isNotBlank() } ?: it.id }
            .map { (key, occurrences) ->
                val blueprint = occurrences.maxWith(compareBy<Activity> { it.eventDate }.thenBy { it.id })
                FixedSeriesTemplate(
                    key = key,
                    blueprint = blueprint,
                    dayOfWeek = blueprint.eventDate.dayOfWeek,
                    eventTime = blueprint.eventTime,
                    targetDates = datesForMonth(blueprint.eventDate.dayOfWeek, targetMonth),
                )
            }
            // Two series with identical signature (e.g. duplicated by mistake) renew only once.
            .distinctBy { signature(it.blueprint) }
            .filterNot { signature(it.blueprint) in existingSignatures }
            .sortedWith(compareBy<FixedSeriesTemplate> { it.dayOfWeek.value }.thenBy { it.eventTime ?: LocalTime.MIN })
    }

    private fun signature(activity: Activity): String = listOf(
        NameNormalizer.normalizeKey(activity.supplierName),
        NameNormalizer.normalizeKey(activity.venueName),
        activity.eventDate.dayOfWeek.name,
        activity.eventTime?.toString().orEmpty(),
    ).joinToString("|")
}
