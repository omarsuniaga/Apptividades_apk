package com.example.domain.rules

import com.example.domain.model.Activity
import com.example.domain.model.Currency
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** One calendar day of a weekend and what is already booked on it. */
data class AgendaDay(
    val date: LocalDate,
    val activities: List<Activity>,
) {
    val isFree: Boolean get() = activities.isEmpty()
}

/**
 * A Friday-to-Sunday weekend with at least one free day. [days] only holds the days that are still ahead
 * (a weekend already in progress starts today).
 */
data class WeekendGap(
    /** The Friday of that weekend (even when it is already past), used as its identity. */
    val friday: LocalDate,
    val days: List<AgendaDay>,
    /** Season level of the weekend's month; null while there is not enough history. */
    val level: SeasonLevel?,
    /** Average income per gig times the number of free days; null without income history. */
    val referenceValue: BigDecimal?,
) {
    val start: LocalDate get() = days.first().date
    val end: LocalDate get() = days.last().date
    val freeDays: List<LocalDate> get() = days.filter { it.isFree }.map { it.date }
    val bookedDays: List<AgendaDay> get() = days.filter { !it.isFree }
    val isFullyFree: Boolean get() = days.isNotEmpty() && days.all { it.isFree }
}

data class AgendaGapReport(
    val today: LocalDate,
    val horizonEnd: LocalDate,
    /** Weekends with at least one free day, soonest first. */
    val weekends: List<WeekendGap>,
    val totalFreeDays: Int,
    val fullyFreeWeekends: Int,
    val averagePerGig: BigDecimal?,
    val currency: Currency,
    /** False for an almost empty agenda, where every weekend would look like a gap. */
    val hasEnoughAgenda: Boolean,
)

/** Light summary kept in storage so the Monday notification can run without loading the agenda. */
data class AgendaGapSnapshot(
    val computedOn: LocalDate,
    val freeWeekends: Int,
    val freeDays: Int,
    val firstWeekendStart: LocalDate?,
) {
    fun encode(): String = "$computedOn|$freeWeekends|$freeDays|${firstWeekendStart ?: ""}"

    /** Only notify with fresh data: if the app was not opened for a while the picture may be outdated. */
    fun shouldNotify(today: LocalDate): Boolean =
        freeWeekends > 0 && ChronoUnit.DAYS.between(computedOn, today) in 0..MAX_AGE_DAYS

    companion object {
        const val MAX_AGE_DAYS = 8L

        fun decode(raw: String?): AgendaGapSnapshot? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 4) return null
            return runCatching {
                AgendaGapSnapshot(
                    computedOn = LocalDate.parse(parts[0]),
                    freeWeekends = parts[1].toInt(),
                    freeDays = parts[2].toInt(),
                    firstWeekendStart = parts[3].takeIf { it.isNotBlank() }?.let(LocalDate::parse),
                )
            }.getOrNull()
        }
    }
}

object AgendaGapCalculator {

    val WEEKEND_DAYS: Set<DayOfWeek> = setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
    const val DEFAULT_HORIZON_WEEKS = 8
    const val ALERT_HORIZON_WEEKS = 4
    const val SNAPSHOT_HORIZON_WEEKS = 6
    const val MIN_AGENDA_ACTIVITIES = 3
    private const val AGENDA_WINDOW_DAYS = 90L

    fun build(
        activities: List<Activity>,
        today: LocalDate,
        horizonWeeks: Int = DEFAULT_HORIZON_WEEKS,
        seasonReport: HotelSeasonReport? = null,
    ): AgendaGapReport {
        val horizonEnd = today.plusWeeks(horizonWeeks.toLong())
        val byDate = activities.groupBy { it.eventDate }

        val averagePerGig = seasonReport?.let { report ->
            val gigs = report.hotels.sumOf { it.gigCount }
            if (gigs <= 0) null else report.totalIncome.divide(BigDecimal(gigs), 0, RoundingMode.HALF_UP)
        }?.takeIf { it.signum() > 0 }

        val levelByMonthOfYear = if (seasonReport != null && seasonReport.hasSeasonHistory) {
            seasonReport.seasonProfile.associate { it.monthOfYear to it.level }
        } else {
            emptyMap()
        }

        val weekendDays = generateSequence(today) { it.plusDays(1) }
            .takeWhile { it.isBefore(horizonEnd) }
            .filter { it.dayOfWeek in WEEKEND_DAYS }
            .map { AgendaDay(it, byDate[it].orEmpty()) }
            .toList()

        val weekends = weekendDays
            .groupBy { fridayOf(it.date) }
            .map { (friday, days) ->
                val sorted = days.sortedBy { it.date }
                val free = sorted.count { it.isFree }
                val firstFree = sorted.firstOrNull { it.isFree }
                WeekendGap(
                    friday = friday,
                    days = sorted,
                    level = firstFree?.let { levelByMonthOfYear[it.date.monthValue] },
                    referenceValue = averagePerGig?.multiply(BigDecimal(free)),
                )
            }
            .filter { it.freeDays.isNotEmpty() }
            .sortedBy { it.friday }

        val windowStart = today.minusDays(AGENDA_WINDOW_DAYS)
        val windowEnd = today.plusDays(AGENDA_WINDOW_DAYS)
        val enough = activities.count { !it.eventDate.isBefore(windowStart) && !it.eventDate.isAfter(windowEnd) } >= MIN_AGENDA_ACTIVITIES

        return AgendaGapReport(
            today = today,
            horizonEnd = horizonEnd,
            weekends = weekends,
            totalFreeDays = weekends.sumOf { it.freeDays.size },
            fullyFreeWeekends = weekends.count { it.isFullyFree },
            averagePerGig = averagePerGig,
            currency = seasonReport?.currency ?: Currency.DOP,
            hasEnoughAgenda = enough,
        )
    }

    /** What Inicio shows: free weekends in the next few weeks, or null when there is nothing to say. */
    fun alert(activities: List<Activity>, today: LocalDate): AgendaGapReport? =
        build(activities, today, ALERT_HORIZON_WEEKS).takeIf { it.hasEnoughAgenda && it.weekends.isNotEmpty() }

    fun snapshot(activities: List<Activity>, today: LocalDate): AgendaGapSnapshot? {
        val report = build(activities, today, SNAPSHOT_HORIZON_WEEKS)
        if (!report.hasEnoughAgenda) return null
        return AgendaGapSnapshot(
            computedOn = today,
            freeWeekends = report.weekends.size,
            freeDays = report.totalFreeDays,
            firstWeekendStart = report.weekends.firstOrNull()?.start,
        )
    }

    fun fridayOf(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.minusDays(1)
        DayOfWeek.SUNDAY -> date.minusDays(2)
        else -> date
    }
}

enum class GapOfferReason {
    /** The hotel booked you in this calendar month last year. */
    WORKED_THAT_MONTH,

    /** Used to book you, nothing for a while. */
    DORMANT,

    /** Currently working with you. */
    ACTIVE,

    /** A prospect you want to win. */
    PROSPECT,

    /** Worked with you more than a year ago. */
    INACTIVE,
}

data class GapHotelSuggestion(
    val account: CrmAccount,
    val reason: GapOfferReason,
    /** What the hotel brought in that calendar month last year (WORKED_THAT_MONTH only). */
    val amount: BigDecimal?,
)

/** Picks the hotels worth offering a free weekend to. */
object AgendaGapOffers {

    const val DEFAULT_LIMIT = 3

    fun suggestHotels(
        weekend: WeekendGap,
        accounts: List<CrmAccount>,
        seasonReport: HotelSeasonReport,
        activities: List<Activity>,
        today: LocalDate,
        limit: Int = DEFAULT_LIMIT,
    ): List<GapHotelSuggestion> {
        val hotels = accounts.filter { it.type == CrmAccountType.HOTEL }
        val namedRows = seasonReport.hotels.filter { !it.isUnassigned }
        val resolution = NameNormalizer.buildVenueResolution(
            buildList {
                hotels.forEach { add(it.displayName) }
                namedRows.forEach { add(it.displayName) }
                activities.forEach { add(it.venueName) }
            },
        )
        val rowByKey = namedRows.associateBy { resolution.canonicalKey(it.displayName) }
        val weekendDates = weekend.days.map { it.date }.toSet()
        val monthIndex = seasonReport.months.indexOfFirst { it.monthValue == weekend.freeDays.first().monthValue }

        val hostingKeys = activities
            .filter { it.eventDate in weekendDates }
            .map { resolution.canonicalKey(it.venueName) }
            .toSet()

        return hotels
            .filter { account ->
                val recent = account.lastContactDate?.let { !it.isBefore(today.minusDays(CrmRecommendationEngine.RECENT_CONTACT_DAYS)) } == true
                val scheduledLater = account.nextContactDate?.isAfter(today) == true
                !recent && !scheduledLater
            }
            .mapNotNull { account ->
                val key = resolution.canonicalKey(account.displayName)
                if (key in hostingKeys) return@mapNotNull null
                val lastYear = rowByKey[key]?.takeIf { monthIndex >= 0 }?.monthlyIncome?.get(monthIndex)
                val (reason, score) = when {
                    lastYear != null && lastYear.signum() > 0 -> GapOfferReason.WORKED_THAT_MONTH to 1000.0 + lastYear.toDouble() / 1000.0
                    account.stage == CrmStage.DORMIDO -> GapOfferReason.DORMANT to 500.0 + (account.revenueLast12Months[seasonReport.currency]?.toDouble() ?: 0.0) / 1000.0
                    account.stage == CrmStage.ACTIVO -> GapOfferReason.ACTIVE to 300.0
                    account.stage == CrmStage.PROSPECTO && account.profile?.isProspect == true -> GapOfferReason.PROSPECT to 200.0
                    account.stage == CrmStage.INACTIVO -> GapOfferReason.INACTIVE to 100.0
                    else -> return@mapNotNull null
                }
                Triple(GapHotelSuggestion(account, reason, lastYear?.takeIf { reason == GapOfferReason.WORKED_THAT_MONTH }), score, account.displayName)
            }
            .sortedWith(compareByDescending<Triple<GapHotelSuggestion, Double, String>> { it.second }.thenBy { it.third.lowercase() })
            .take(limit)
            .map { it.first }
    }
}

/** Spanish text for the free days of a weekend, used in messages and in the UI. */
object AgendaGapText {
    private val SPANISH = Locale("es", "DO")

    fun weekdayName(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.FULL, SPANISH)

    fun monthName(month: java.time.Month): String = DominicanFormatter.formatMonthNameLower(month)

    /**
     * "el fin de semana del 19 al 21 de diciembre" for a full weekend, otherwise
     * "el sábado 20 de diciembre" / "el viernes 19 y el domingo 21 de diciembre".
     */
    fun describeFreeDays(days: List<LocalDate>, weekendIsFull: Boolean): String {
        val sorted = days.sorted()
        if (sorted.isEmpty()) return ""
        if (weekendIsFull && sorted.size >= 3 && YearMonth.from(sorted.first()) == YearMonth.from(sorted.last())) {
            return "el fin de semana del ${sorted.first().dayOfMonth} al ${sorted.last().dayOfMonth} de ${monthName(sorted.first().month)}"
        }
        val sameMonth = sorted.map { YearMonth.from(it) }.distinct().size == 1
        val parts = sorted.map { d ->
            "el ${weekdayName(d)} ${d.dayOfMonth}" + if (sameMonth) "" else " de ${monthName(d.month)}"
        }
        val joined = when (parts.size) {
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " y " + parts.last()
        }
        return joined + if (sameMonth) " de ${monthName(sorted.first().month)}" else ""
    }
}
