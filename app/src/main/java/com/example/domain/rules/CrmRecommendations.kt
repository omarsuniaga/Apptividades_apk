package com.example.domain.rules

import com.example.domain.model.Activity
import com.example.domain.model.Currency
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

enum class RecommendationType {
    /** A coming month is below what it usually brings and this hotel worked that month last year. */
    OFFER_OPEN_DATE,

    /** A sent quote whose follow-up date arrived. */
    QUOTE_FOLLOW_UP,

    /** A contact the user scheduled for today or earlier. */
    SCHEDULED_CONTACT,

    /** Used to book you, no gig lately and nobody has written to them in a while. */
    RECONNECT,

    /** A hotel whose income fell sharply against the previous 12 months. */
    RECOVER_DROPPED,

    /** A hotel that only books you in high season. */
    OFFER_LOW_SEASON,

    /** A hand-added prospect that was never contacted. */
    NEW_PROSPECT,
}

data class Recommendation(
    val id: String,
    val type: RecommendationType,
    val accountKey: String,
    val accountName: String,
    val accountType: CrmAccountType,
    /** 0..100, higher first. */
    val priority: Int,
    val currency: Currency,
    /** Coming month the suggestion is about (offer types). */
    val month: YearMonth? = null,
    /** Money at stake: last year's income that month, income in the last 12 months, or a quote amount. */
    val amount: BigDecimal? = null,
    /** How much the coming month is still missing to reach its usual level. */
    val gapAmount: BigDecimal? = null,
    val daysSince: Long? = null,
    val percent: Int? = null,
    /** Quote number for quote follow-ups. */
    val reference: String? = null,
)

/**
 * Turns the CRM, the season report and the quote funnel into a short, prioritised list of "who to contact
 * this week and why". Pure rules (no network, no AI key). Accounts contacted recently, or already with a
 * contact scheduled in the future, are not suggested again so the list does not nag.
 */
object CrmRecommendationEngine {

    const val DEFAULT_LIMIT = 8
    const val RECENT_CONTACT_DAYS = 14L
    const val DROPPED_THRESHOLD_PERCENT = 30

    fun build(
        accounts: List<CrmAccount>,
        seasonReport: HotelSeasonReport,
        activities: List<Activity>,
        quotes: List<SavedQuote>,
        today: LocalDate,
        limit: Int = DEFAULT_LIMIT,
    ): List<Recommendation> {
        val currency = seasonReport.currency
        val hotelAccounts = accounts.filter { it.type == CrmAccountType.HOTEL }
        val namedRows = seasonReport.hotels.filter { !it.isUnassigned }

        val venueNames = buildList {
            hotelAccounts.forEach { add(it.displayName) }
            namedRows.forEach { add(it.displayName) }
            activities.forEach { add(it.venueName) }
        }
        val venueResolution = NameNormalizer.buildVenueResolution(venueNames)
        val rowByKey = namedRows.associateBy { venueResolution.canonicalKey(it.displayName) }

        fun recentlyContacted(a: CrmAccount): Boolean =
            a.lastContactDate?.let { !it.isBefore(today.minusDays(RECENT_CONTACT_DAYS)) } == true

        fun hasFutureContact(a: CrmAccount): Boolean = a.nextContactDate?.isAfter(today) == true

        fun resting(a: CrmAccount): Boolean = recentlyContacted(a) || hasFutureContact(a)

        fun make(
            type: RecommendationType,
            account: CrmAccount,
            priority: Int,
            idSuffix: String = "",
            month: YearMonth? = null,
            amount: BigDecimal? = null,
            gapAmount: BigDecimal? = null,
            daysSince: Long? = null,
            percent: Int? = null,
            reference: String? = null,
        ) = Recommendation(
            id = "${type.name}:${account.accountKey}$idSuffix",
            type = type,
            accountKey = account.accountKey,
            accountName = account.displayName,
            accountType = account.type,
            priority = priority.coerceIn(0, 100),
            currency = currency,
            month = month,
            amount = amount,
            gapAmount = gapAmount,
            daysSince = daysSince,
            percent = percent,
            reference = reference,
        )

        val candidates = mutableListOf<Recommendation>()

        // 1) Scheduled contacts that are already due: the user's own commitment.
        accounts.filter { it.contactReason == CrmContactReason.SCHEDULED_DUE }.forEach { a ->
            val overdue = a.nextContactDate?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) }?.coerceAtLeast(0) ?: 0L
            candidates += make(
                RecommendationType.SCHEDULED_CONTACT,
                a,
                priority = 85 + (overdue.coerceAtMost(10) / 2).toInt(),
                daysSince = overdue,
            )
        }

        // 2) Quotes waiting for an answer whose follow-up date arrived.
        val clientsByKey = accounts.filter { it.type == CrmAccountType.CLIENTE }
            .associateBy { NameNormalizer.normalizeKey(it.displayName) }
        quotes.filter { QuoteFunnelCalculator.isFollowUpDue(it, today) }.forEach { q ->
            val account = clientsByKey[NameNormalizer.normalizeKey(q.quote.clientName)] ?: return@forEach
            val overdue = q.followUpDate?.let { java.time.temporal.ChronoUnit.DAYS.between(it, today) }?.coerceAtLeast(0) ?: 0L
            candidates += make(
                RecommendationType.QUOTE_FOLLOW_UP,
                account,
                priority = 88 + (overdue.coerceAtMost(6) / 2).toInt(),
                idSuffix = ":${q.id}",
                amount = q.amount,
                daysSince = overdue,
                reference = q.quote.quoteNumber,
            )
        }

        // 3) Offer open dates: coming months below their usual level x hotels that worked that month last year.
        seasonReport.upcoming.filter { it.gap.signum() > 0 && it.typicalIncome.signum() > 0 }.forEach { opp ->
            val idx = seasonReport.months.indexOfFirst { it.monthValue == opp.month.monthValue }
            if (idx < 0) return@forEach
            val gapShare = opp.gap.toDouble() / opp.typicalIncome.toDouble()
            val levelBonus = when (opp.level) {
                SeasonLevel.ALTA -> 10
                SeasonLevel.MEDIA -> 5
                SeasonLevel.BAJA -> 0
            }
            hotelAccounts.filter { !resting(it) }.forEach { account ->
                val key = venueResolution.canonicalKey(account.displayName)
                val row = rowByKey[key] ?: return@forEach
                val lastYear = row.monthlyIncome[idx]
                if (lastYear.signum() <= 0) return@forEach
                val alreadyBooked = activities.any {
                    YearMonth.from(it.eventDate) == opp.month && venueResolution.canonicalKey(it.venueName) == key
                }
                if (alreadyBooked) return@forEach
                val stakeShare = (lastYear.toDouble() / opp.typicalIncome.toDouble()).coerceAtMost(1.0)
                candidates += make(
                    RecommendationType.OFFER_OPEN_DATE,
                    account,
                    priority = (60 + gapShare.coerceAtMost(1.0) * 20 + levelBonus + stakeShare * 10).toInt().coerceAtMost(98),
                    idSuffix = ":${opp.month}",
                    month = opp.month,
                    amount = lastYear,
                    gapAmount = opp.gap,
                )
            }
        }

        // 4) Reconnect dormant accounts, the ones that used to bring more money first.
        val dormant = accounts.filter { it.contactReason == CrmContactReason.DORMANT_NOT_CONTACTED }
        val maxValue = dormant.maxOfOrNull { it.revenueLast12Months[currency] ?: BigDecimal.ZERO } ?: BigDecimal.ZERO
        dormant.forEach { a ->
            val value = a.revenueLast12Months[currency] ?: BigDecimal.ZERO
            val valueShare = if (maxValue.signum() > 0) value.toDouble() / maxValue.toDouble() else 0.0
            candidates += make(
                RecommendationType.RECONNECT,
                a,
                priority = (45 + valueShare * 30 + if (a.stage == CrmStage.DORMIDO) 10 else 0).toInt(),
                amount = value.takeIf { it.signum() > 0 },
                daysSince = a.daysSinceLastGig,
            )
        }

        // 5) Hotels that dropped a lot, and hotels that only book in high season.
        hotelAccounts.filter { !resting(it) }.forEach { account ->
            val row = rowByKey[venueResolution.canonicalKey(account.displayName)] ?: return@forEach
            val change = row.changePercent
            if (row.previousIncome.signum() > 0 && change != null && change <= -DROPPED_THRESHOLD_PERCENT) {
                candidates += make(
                    RecommendationType.RECOVER_DROPPED,
                    account,
                    priority = 60 + (-change / 5).coerceAtMost(20),
                    amount = row.previousIncome.subtract(row.totalIncome),
                    percent = change,
                )
            }
            if (row.onlyHighSeason) {
                val lowMonth = seasonReport.upcoming.firstOrNull { it.level == SeasonLevel.BAJA }?.month
                candidates += make(
                    RecommendationType.OFFER_LOW_SEASON,
                    account,
                    priority = 50,
                    month = lowMonth,
                    percent = row.highSeasonSharePercent,
                )
            }
        }

        // 6) Hand-added prospects that were never contacted.
        accounts.filter { it.contactReason == CrmContactReason.PROSPECT_NEVER_CONTACTED }.forEach { a ->
            candidates += make(RecommendationType.NEW_PROSPECT, a, priority = 55)
        }

        // One suggestion per account: the most important one.
        return candidates
            .groupBy { it.accountKey }
            .map { (_, list) -> list.maxWith(compareBy<Recommendation> { it.priority }.thenBy { it.type.ordinal }) }
            .sortedWith(compareByDescending<Recommendation> { it.priority }.thenBy { it.accountName.lowercase() })
            .take(limit)
    }
}
