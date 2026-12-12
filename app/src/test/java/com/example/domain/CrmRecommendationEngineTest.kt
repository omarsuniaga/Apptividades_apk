package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.Currency
import com.example.domain.rules.CrmAccount
import com.example.domain.rules.CrmAccountType
import com.example.domain.rules.CrmContact
import com.example.domain.rules.CrmContactChannel
import com.example.domain.rules.CrmMessageBuilder
import com.example.domain.rules.CrmProfile
import com.example.domain.rules.CrmRecommendationEngine
import com.example.domain.rules.EventQuote
import com.example.domain.rules.HotelCrmCalculator
import com.example.domain.rules.HotelSeasonCalculator
import com.example.domain.rules.QuoteLineItem
import com.example.domain.rules.QuoteStatus
import com.example.domain.rules.Recommendation
import com.example.domain.rules.RecommendationType
import com.example.domain.rules.SavedQuote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class CrmRecommendationEngineTest {

    private val today = LocalDate.of(2026, 11, 25)
    private var seq = 0

    private fun ym(y: Int, m: Int) = YearMonth.of(y, m)

    private fun gig(venue: String, ym: YearMonth, amount: Int, client: String = "FJ") = Activity(
        id = "a${++seq}",
        ownerId = "o",
        supplierName = client,
        title = client,
        eventDate = ym.atDay(10),
        venueName = venue,
        amount = BigDecimal(amount),
        currency = Currency.DOP,
    )

    /** Jan 2025..Oct 2026 shaped like Punta Cana (winter high, summer low) at a hotel nobody else matters at. */
    private fun seasonalHistory(venue: String = "Base Hotel"): List<Activity> {
        val list = mutableListOf<Activity>()
        var cursor = ym(2025, 1)
        while (!cursor.isAfter(ym(2026, 10))) {
            val amount = when (cursor.monthValue) {
                12, 1, 2, 3 -> 60_000
                11, 4 -> 30_000
                else -> 10_000
            }
            list += gig(venue, cursor, amount)
            cursor = cursor.plusMonths(1)
        }
        return list
    }

    private fun quote(id: String, client: String, status: QuoteStatus, followUp: LocalDate?) = SavedQuote(
        id = id,
        quote = EventQuote(
            quoteNumber = "COT-$id",
            clientName = client,
            eventTitle = "Boda",
            eventDate = null,
            eventTime = null,
            venueName = "",
            issueDate = today,
            validUntilDate = today.plusDays(15),
            currency = Currency.DOP,
            items = listOf(QuoteLineItem("1", "Show", unitPrice = BigDecimal(5000))),
            issuerName = "Omar",
        ),
        status = status,
        createdAtMillis = 1,
        followUpDate = followUp,
    )

    private fun profile(key: String, name: String, type: CrmAccountType = CrmAccountType.HOTEL, next: LocalDate? = null, prospect: Boolean = false) =
        CrmProfile(key, type, name, nextContactDate = next, isProspect = prospect, createdAtMillis = 1)

    private fun contact(key: String, daysAgo: Long) = CrmContact("c$key$daysAgo", key, today.minusDays(daysAgo), CrmContactChannel.WHATSAPP, createdAtMillis = 1)

    private fun recs(
        activities: List<Activity>,
        quotes: List<SavedQuote> = emptyList(),
        profiles: List<CrmProfile> = emptyList(),
        contacts: List<CrmContact> = emptyList(),
        limit: Int = 20,
    ): List<Recommendation> {
        val accounts = HotelCrmCalculator.buildAccounts(activities, emptyList(), quotes, profiles, contacts, today)
        val report = HotelSeasonCalculator.build(activities, today, Currency.DOP)
        return CrmRecommendationEngine.build(accounts, report, activities, quotes, today, limit)
    }

    private fun List<Recommendation>.of(name: String) = firstOrNull { it.accountName == name }

    @Test
    fun noDataGivesNoRecommendations() {
        assertTrue(recs(emptyList()).isEmpty())
    }

    @Test
    fun hotelThatWorkedAnEmptyMonthLastYearIsOfferedThatDateOnlyOnce() {
        val acts = seasonalHistory() + listOf(gig("Catalonia", ym(2025, 12), 60_000), gig("Catalonia", ym(2026, 1), 60_000))
        val list = recs(acts)
        val cat = list.filter { it.accountName == "Catalonia" }
        assertEquals(1, cat.size)
        val r = cat.single()
        assertEquals(RecommendationType.OFFER_OPEN_DATE, r.type)
        assertTrue(r.month == ym(2026, 12) || r.month == ym(2027, 1))
        assertEquals(0, BigDecimal(60_000).compareTo(r.amount))
        assertNotNull(r.gapAmount)
        assertTrue(r.priority in 60..98)
    }

    @Test
    fun hotelAlreadyBookedInThatMonthIsNotOfferedIt() {
        val acts = seasonalHistory() + listOf(gig("Riu", ym(2025, 12), 20_000), gig("Riu", ym(2026, 12), 20_000))
        val riu = recs(acts).of("Riu")
        assertTrue(riu == null || riu.type != RecommendationType.OFFER_OPEN_DATE)
    }

    @Test
    fun recentlyContactedOrScheduledAccountsAreLeftAlone() {
        val acts = seasonalHistory() + listOf(gig("Catalonia", ym(2025, 12), 60_000))
        val key = "HOTEL:catalonia"
        val contacted = recs(acts, profiles = listOf(profile(key, "Catalonia")), contacts = listOf(contact(key, 5)))
        assertNull(contacted.of("Catalonia"))

        val scheduledLater = recs(acts, profiles = listOf(profile(key, "Catalonia", next = today.plusDays(9))))
        assertNull(scheduledLater.of("Catalonia"))
    }

    @Test
    fun dueScheduledContactIsHighPriority() {
        val acts = listOf(gig("Lopesan", ym(2026, 9), 5_000))
        val list = recs(acts, profiles = listOf(profile("HOTEL:lopesan", "Lopesan", next = today.minusDays(3))))
        val r = list.of("Lopesan")!!
        assertEquals(RecommendationType.SCHEDULED_CONTACT, r.type)
        assertEquals(3L, r.daysSince)
        assertEquals(86, r.priority)
    }

    @Test
    fun quoteWhoseFollowUpArrivedIsRecommendedAndOthersAreNot() {
        val acts = listOf(gig("Lopesan", ym(2026, 9), 5_000, client = "FJ"), gig("Lopesan", ym(2026, 9), 5_000, client = "Crisbel"))
        val quotes = listOf(
            quote("due", "FJ", QuoteStatus.ENVIADA, today.minusDays(1)),
            quote("later", "Crisbel", QuoteStatus.ENVIADA, today.plusDays(4)),
        )
        val list = recs(acts, quotes)
        val fj = list.of("FJ")!!
        assertEquals(RecommendationType.QUOTE_FOLLOW_UP, fj.type)
        assertEquals("COT-due", fj.reference)
        assertEquals(0, BigDecimal(5000).compareTo(fj.amount))
        assertTrue(fj.priority >= 88)
        assertNull(list.firstOrNull { it.accountName == "Crisbel" && it.type == RecommendationType.QUOTE_FOLLOW_UP })
    }

    @Test
    fun dormantAccountsThatBroughtMoreMoneyComeFirst() {
        val acts = listOf(
            gig("Hotel Rico", ym(2026, 6), 100_000),
            gig("Hotel Modesto", ym(2026, 6), 10_000),
        )
        val list = recs(acts).filter { it.type == RecommendationType.RECONNECT && it.accountType == CrmAccountType.HOTEL }
        assertEquals(listOf("Rico", "Modesto"), list.map { it.accountName.removePrefix("Hotel ") })
        assertTrue(list[0].priority > list[1].priority)
        assertEquals(0, BigDecimal(100_000).compareTo(list[0].amount))
        assertTrue((list[0].daysSince ?: 0) > 90)
    }

    @Test
    fun hotelThatDroppedALotIsRecommendedForRecovery() {
        val acts = listOf(
            // August is outside the coming-months window, so no concrete date can be offered: only recovery applies
            gig("Catalonia", ym(2025, 8), 100_000),
            gig("Catalonia", ym(2026, 8), 40_000),
            gig("Catalonia", ym(2026, 10), 5_000),
        )
        val r = recs(acts).of("Catalonia")!!
        assertEquals(RecommendationType.RECOVER_DROPPED, r.type)
        assertEquals(-55, r.percent)
        assertEquals(0, BigDecimal(55_000).compareTo(r.amount))
    }

    @Test
    fun hotelThatOnlyWorksInHighSeasonIsOfferedLowSeasonDates() {
        val winterOnly = listOf(
            gig("Riu", ym(2025, 12), 20_000), gig("Riu", ym(2026, 1), 20_000), gig("Riu", ym(2026, 2), 20_000),
            // already booked in every coming month it worked last year, so only the low-season idea remains
            gig("Riu", ym(2026, 12), 20_000), gig("Riu", ym(2027, 1), 20_000), gig("Riu", ym(2027, 2), 20_000),
        )
        val r = recs(seasonalHistory() + winterOnly).of("Riu")!!
        assertEquals(RecommendationType.OFFER_LOW_SEASON, r.type)
        assertEquals(100, r.percent)
        assertEquals(50, r.priority)
    }

    @Test
    fun manualProspectNeverContactedIsSuggested() {
        val list = recs(emptyList(), profiles = listOf(profile("HOTEL:riupalace", "Riu Palace", prospect = true)))
        val r = list.single()
        assertEquals(RecommendationType.NEW_PROSPECT, r.type)
        assertEquals(55, r.priority)
    }

    @Test
    fun resultIsSortedByPriorityAndRespectsTheLimit() {
        val acts = seasonalHistory() + listOf(
            gig("Catalonia", ym(2025, 12), 60_000),
            gig("Hotel Rico", ym(2026, 6), 100_000),
        )
        val all = recs(acts, profiles = listOf(profile("HOTEL:riu", "Riu Palace", prospect = true)))
        assertTrue(all.size >= 3)
        assertEquals(all.sortedByDescending { it.priority }.map { it.priority }, all.map { it.priority })
        assertEquals(2, recs(acts, limit = 2).size)
    }

    @Test
    fun messagesMatchTheReasonForTheRecommendation() {
        val acts = seasonalHistory() + listOf(gig("Catalonia", ym(2025, 12), 60_000))
        val accounts = HotelCrmCalculator.buildAccounts(acts, emptyList(), emptyList(), emptyList(), emptyList(), today)
        val report = HotelSeasonCalculator.build(acts, today, Currency.DOP)
        val offer = CrmRecommendationEngine.build(accounts, report, acts, emptyList(), today).of("Catalonia")!!
        val account = accounts.first { it.accountKey == offer.accountKey }
        val msg = CrmMessageBuilder.buildForRecommendation(offer, account, "Omar")
        assertTrue(msg.startsWith("Hola Catalonia,"))
        assertTrue(msg.contains("mi agenda de"))
        assertTrue(msg.contains("tocar en Catalonia"))

        val quoteRec = offer.copy(type = RecommendationType.QUOTE_FOLLOW_UP, reference = "COT-20261125-01")
        assertTrue(CrmMessageBuilder.buildForRecommendation(quoteRec, account, "Omar").contains("COT-20261125-01"))

        val low = offer.copy(type = RecommendationType.OFFER_LOW_SEASON, month = ym(2026, 6))
        assertTrue(CrmMessageBuilder.buildForRecommendation(low, account, "Omar").contains("fuera de la temporada alta en junio"))

        val reconnect = offer.copy(type = RecommendationType.RECONNECT)
        assertEquals(CrmMessageBuilder.build(account, "Omar"), CrmMessageBuilder.buildForRecommendation(reconnect, account, "Omar"))
    }
}
