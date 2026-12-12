package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.Currency
import com.example.domain.rules.AgendaGapCalculator
import com.example.domain.rules.AgendaGapOffers
import com.example.domain.rules.AgendaGapSnapshot
import com.example.domain.rules.AgendaGapText
import com.example.domain.rules.CrmContact
import com.example.domain.rules.CrmContactChannel
import com.example.domain.rules.CrmMessageBuilder
import com.example.domain.rules.CrmProfile
import com.example.domain.rules.CrmAccountType
import com.example.domain.rules.GapOfferReason
import com.example.domain.rules.HotelCrmCalculator
import com.example.domain.rules.HotelSeasonCalculator
import com.example.domain.rules.SeasonLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class AgendaGapsTest {

    // Wednesday. Weekends ahead: Nov 27-29, Dec 4-6, 11-13, 18-20, 25-27, Jan 1-3, 8-10, 15-17.
    private val today = LocalDate.of(2026, 11, 25)
    private var seq = 0

    private fun gig(date: LocalDate, venue: String = "Lopesan", amount: Int = 7_000, client: String = "FJ") = Activity(
        id = "a${++seq}",
        ownerId = "o",
        supplierName = client,
        title = client,
        eventDate = date,
        venueName = venue,
        amount = BigDecimal(amount),
        currency = Currency.DOP,
    )

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    /** Enough agenda for the alerts: gigs spread around today but none on the weekends we test. */
    private fun busyWeekdays() = listOf(gig(today.minusDays(5)), gig(today.minusDays(20)), gig(today.plusDays(8)))

    @Test
    fun anEmptyAgendaHasEveryWeekendFreeButIsNotEnoughToAlert() {
        val r = AgendaGapCalculator.build(emptyList(), today)
        assertEquals(8, r.weekends.size)
        assertEquals(24, r.totalFreeDays)
        assertEquals(8, r.fullyFreeWeekends)
        assertFalse(r.hasEnoughAgenda)
        assertNull(AgendaGapCalculator.alert(emptyList(), today))
        assertNull(AgendaGapCalculator.snapshot(emptyList(), today))
    }

    @Test
    fun weekendsRunFromFridayToSundayAndAreOrderedSoonestFirst() {
        val r = AgendaGapCalculator.build(busyWeekdays(), today)
        assertEquals(d(2026, 11, 27), r.weekends.first().friday)
        assertEquals(d(2026, 11, 27), r.weekends.first().start)
        assertEquals(d(2026, 11, 29), r.weekends.first().end)
        assertEquals(r.weekends.map { it.friday }.sorted(), r.weekends.map { it.friday })
        assertTrue(r.weekends.all { w -> w.days.all { it.date.dayOfWeek.value >= 5 } })
        assertEquals(d(2027, 1, 20), r.horizonEnd)
    }

    @Test
    fun aBookedDayIsNotFreeAndAFullyBookedWeekendIsLeftOut() {
        val acts = busyWeekdays() + gig(d(2026, 12, 5)) + listOf(d(2026, 12, 11), d(2026, 12, 12), d(2026, 12, 13)).map { gig(it) }
        val r = AgendaGapCalculator.build(acts, today)

        val dec4 = r.weekends.first { it.friday == d(2026, 12, 4) }
        assertEquals(listOf(d(2026, 12, 4), d(2026, 12, 6)), dec4.freeDays)
        assertEquals(1, dec4.bookedDays.size)
        assertFalse(dec4.isFullyFree)

        assertTrue(r.weekends.none { it.friday == d(2026, 12, 11) })
        assertEquals(7, r.weekends.size)
        assertEquals(1, r.weekends.first { it.friday == d(2026, 11, 27) }.freeDays.count { it == d(2026, 11, 28) })
    }

    @Test
    fun aWeekendInProgressOnlyCountsTheDaysThatAreStillAhead() {
        val saturday = d(2026, 11, 28)
        val r = AgendaGapCalculator.build(busyWeekdays(), saturday)
        val first = r.weekends.first()
        assertEquals(d(2026, 11, 27), first.friday)
        assertEquals(saturday, first.start)
        assertEquals(listOf(d(2026, 11, 28), d(2026, 11, 29)), first.freeDays)
    }

    @Test
    fun seasonLevelAndReferenceValueComeFromTheSeasonReport() {
        val history = mutableListOf<Activity>()
        var cursor = YearMonth.of(2025, 1)
        while (!cursor.isAfter(YearMonth.of(2026, 10))) {
            val amount = when (cursor.monthValue) { 12, 1, 2, 3 -> 60_000; 11, 4 -> 30_000; else -> 10_000 }
            history += gig(cursor.atDay(10), venue = "Base Hotel", amount = amount)
            cursor = cursor.plusMonths(1)
        }
        val report = HotelSeasonCalculator.build(history, today, Currency.DOP)
        val r = AgendaGapCalculator.build(history, today, seasonReport = report)

        assertEquals(0, BigDecimal(30_000).compareTo(r.averagePerGig))
        val december = r.weekends.first { it.friday == d(2026, 12, 4) }
        assertEquals(SeasonLevel.ALTA, december.level)
        assertEquals(0, BigDecimal(90_000).compareTo(december.referenceValue))
        assertEquals(SeasonLevel.MEDIA, r.weekends.first { it.friday == d(2026, 11, 27) }.level)
    }

    @Test
    fun withoutHistoryThereIsNoSeasonLevelNorReferenceValue() {
        val r = AgendaGapCalculator.build(busyWeekdays(), today, seasonReport = HotelSeasonCalculator.build(busyWeekdays(), today))
        assertTrue(r.weekends.all { it.level == null })
    }

    @Test
    fun alertCoversTheNextFourWeeksOnly() {
        val alert = AgendaGapCalculator.alert(busyWeekdays(), today)!!
        assertEquals(4, alert.weekends.size)
        assertEquals(d(2026, 11, 27), alert.weekends.first().friday)
    }

    @Test
    fun snapshotRoundTripsAndOnlyNotifiesWithFreshData() {
        val snap = AgendaGapCalculator.snapshot(busyWeekdays(), today)!!
        assertEquals(6, snap.freeWeekends)
        assertEquals(d(2026, 11, 27), snap.firstWeekendStart)
        assertEquals(snap, AgendaGapSnapshot.decode(snap.encode()))

        assertTrue(snap.shouldNotify(today))
        assertTrue(snap.shouldNotify(today.plusDays(8)))
        assertFalse(snap.shouldNotify(today.plusDays(9)))
        assertFalse(snap.shouldNotify(today.minusDays(1)))
        assertFalse(snap.copy(freeWeekends = 0).shouldNotify(today))
    }

    @Test
    fun badSnapshotTextDecodesToNull() {
        assertNull(AgendaGapSnapshot.decode(null))
        assertNull(AgendaGapSnapshot.decode(""))
        assertNull(AgendaGapSnapshot.decode("hola|1|2|3"))
        assertNull(AgendaGapSnapshot.decode("2026-11-25|1"))
        assertNotNull(AgendaGapSnapshot.decode("2026-11-25|2|5|"))
    }

    // ---- hotels to offer ----

    private fun suggestionsFor(acts: List<Activity>, weekendFriday: LocalDate, profiles: List<CrmProfile> = emptyList(), contacts: List<CrmContact> = emptyList()): List<com.example.domain.rules.GapHotelSuggestion> {
        val accounts = HotelCrmCalculator.buildAccounts(acts, emptyList(), emptyList(), profiles, contacts, today)
        val report = HotelSeasonCalculator.build(acts, today, Currency.DOP)
        val gaps = AgendaGapCalculator.build(acts, today, seasonReport = report)
        val weekend = gaps.weekends.first { it.friday == weekendFriday }
        return AgendaGapOffers.suggestHotels(weekend, accounts, report, acts, today)
    }

    private fun offerHistory(): List<Activity> {
        val list = mutableListOf<Activity>()
        var cursor = YearMonth.of(2025, 1)
        while (!cursor.isAfter(YearMonth.of(2026, 10))) {
            list += gig(cursor.atDay(10), venue = "Base Hotel", amount = if (cursor.monthValue in listOf(12, 1, 2, 3)) 60_000 else 10_000)
            cursor = cursor.plusMonths(1)
        }
        return list
    }

    @Test
    fun hotelsThatWorkedThatMonthComeFirstThenDormantThenActive() {
        val acts = offerHistory() + listOf(
            gig(d(2025, 12, 12), venue = "Catalonia", amount = 90_000),
            gig(d(2026, 6, 10), venue = "Hotel Rico", amount = 50_000),
        )
        val s = suggestionsFor(acts, d(2026, 12, 4))
        assertEquals(listOf("Catalonia", "Base Hotel", "Hotel Rico"), s.map { it.account.displayName })
        assertEquals(GapOfferReason.WORKED_THAT_MONTH, s[0].reason)
        assertEquals(0, BigDecimal(90_000).compareTo(s[0].amount))
        assertEquals(GapOfferReason.WORKED_THAT_MONTH, s[1].reason)
        assertEquals(GapOfferReason.DORMANT, s[2].reason)
        assertNull(s[2].amount)
    }

    @Test
    fun aHotelAlreadyHostingYouThatWeekendIsNotSuggested() {
        val acts = offerHistory() + listOf(gig(d(2025, 12, 12), venue = "Catalonia", amount = 90_000), gig(d(2026, 12, 5), venue = "Catalonia"))
        val s = suggestionsFor(acts, d(2026, 12, 4))
        assertTrue(s.none { it.account.displayName == "Catalonia" })
    }

    @Test
    fun recentlyContactedOrScheduledHotelsAreNotNagged() {
        val acts = offerHistory() + gig(d(2025, 12, 12), venue = "Catalonia", amount = 90_000)
        val profile = CrmProfile("HOTEL:catalonia", CrmAccountType.HOTEL, "Catalonia", createdAtMillis = 1)
        val contact = CrmContact("c1", "HOTEL:catalonia", today.minusDays(3), CrmContactChannel.WHATSAPP, createdAtMillis = 1)
        assertTrue(suggestionsFor(acts, d(2026, 12, 4), listOf(profile), listOf(contact)).none { it.account.displayName == "Catalonia" })

        val scheduled = profile.copy(nextContactDate = today.plusDays(6))
        assertTrue(suggestionsFor(acts, d(2026, 12, 4), listOf(scheduled)).none { it.account.displayName == "Catalonia" })
    }

    @Test
    fun suggestionsRespectTheLimit() {
        val acts = offerHistory() + listOf("A", "B", "C", "D").map { gig(d(2025, 12, 12), venue = "Hotel $it", amount = 20_000) }
        val accounts = HotelCrmCalculator.buildAccounts(acts, emptyList(), emptyList(), emptyList(), emptyList(), today)
        val report = HotelSeasonCalculator.build(acts, today, Currency.DOP)
        val weekend = AgendaGapCalculator.build(acts, today, seasonReport = report).weekends.first { it.friday == d(2026, 12, 4) }
        assertEquals(2, AgendaGapOffers.suggestHotels(weekend, accounts, report, acts, today, limit = 2).size)
        assertEquals(3, AgendaGapOffers.suggestHotels(weekend, accounts, report, acts, today).size)
    }

    // ---- text and messages ----

    @Test
    fun freeDaysAreDescribedInSpanish() {
        assertEquals("el fin de semana del 4 al 6 de diciembre", AgendaGapText.describeFreeDays(listOf(d(2026, 12, 4), d(2026, 12, 5), d(2026, 12, 6)), true))
        assertEquals("el sábado 5 de diciembre", AgendaGapText.describeFreeDays(listOf(d(2026, 12, 5)), false))
        assertEquals("el viernes 4 y el domingo 6 de diciembre", AgendaGapText.describeFreeDays(listOf(d(2026, 12, 4), d(2026, 12, 6)), false))
        assertEquals(
            "el viernes 30 de octubre, el sábado 31 de octubre y el domingo 1 de noviembre",
            AgendaGapText.describeFreeDays(listOf(d(2026, 10, 30), d(2026, 10, 31), d(2026, 11, 1)), true),
        )
    }

    @Test
    fun theWhatsAppOfferNamesTheDatesAndTheHotel() {
        val acts = offerHistory() + gig(d(2025, 12, 12), venue = "Catalonia", amount = 90_000)
        val accounts = HotelCrmCalculator.buildAccounts(acts, listOf(), listOf(), listOf(), listOf(), today)
        val report = HotelSeasonCalculator.build(acts, today, Currency.DOP)
        val weekend = AgendaGapCalculator.build(acts, today, seasonReport = report).weekends.first { it.friday == d(2026, 12, 4) }
        val hotel = accounts.first { it.displayName == "Catalonia" }
        val msg = CrmMessageBuilder.buildGapOffer(hotel, weekend)
        assertTrue(msg.startsWith("Hola Catalonia,"))
        assertTrue(msg.contains("Tengo disponible el fin de semana del 4 al 6 de diciembre"))
        assertTrue(msg.contains("actividad en Catalonia en la que pueda"))

        val client = accounts.first { it.displayName == "FJ" }
        val clientMsg = CrmMessageBuilder.buildGapOffer(client, weekend)
        assertTrue(clientMsg.startsWith("Hola FJ,"))
        assertTrue(clientMsg.contains("actividad en la que pueda"))
        assertFalse(clientMsg.contains("Catalonia"))
    }
}
