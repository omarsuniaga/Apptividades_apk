package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.Activity
import com.example.domain.model.Currency
import com.example.domain.rules.AgendaGapCalculator
import com.example.domain.rules.AgendaGapOffers
import com.example.domain.rules.AgendaGapReport
import com.example.domain.rules.CrmAccount
import com.example.domain.rules.GapHotelSuggestion
import com.example.domain.rules.HotelCrmCalculator
import com.example.domain.rules.HotelSeasonCalculator
import com.example.domain.rules.WeekendGap
import com.example.ui.components.AgendaGapAlertCard
import com.example.ui.screens.AgendaGapsScreen
import com.example.ui.theme.ApptividadesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AgendaGapsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 25)
    private var seq = 0

    private fun gig(date: LocalDate, venue: String = "Lopesan", amount: Int = 7_000) = Activity(
        id = "a${++seq}",
        ownerId = "o",
        supplierName = "FJ",
        title = "FJ",
        eventDate = date,
        venueName = venue,
        amount = BigDecimal(amount),
        currency = Currency.DOP,
    )

    /** Monthly gigs Jan 2025..Oct 2026 (winter high) + Catalonia in Dec 2025 + a booked Saturday Dec 5. */
    private fun agenda(): List<Activity> {
        val list = mutableListOf<Activity>()
        var cursor = YearMonth.of(2025, 1)
        while (!cursor.isAfter(YearMonth.of(2026, 10))) {
            list += gig(cursor.atDay(10), "Base Hotel", if (cursor.monthValue in listOf(12, 1, 2, 3)) 60_000 else 10_000)
            cursor = cursor.plusMonths(1)
        }
        list += gig(LocalDate.of(2025, 12, 12), "Catalonia", 90_000)
        list += gig(LocalDate.of(2026, 12, 5), "Lopesan")
        return list
    }

    private class Calls {
        var whatsapp: Pair<String, WeekendGap>? = null
        var contacted: Pair<String, WeekendGap>? = null
        var crm = false
        var back = false
    }

    private fun show(activities: List<Activity>): Pair<Calls, AgendaGapReport> {
        val calls = Calls()
        val season = HotelSeasonCalculator.build(activities, today, Currency.DOP)
        val report = AgendaGapCalculator.build(activities, today, seasonReport = season)
        val accounts: List<CrmAccount> = HotelCrmCalculator.buildAccounts(activities, emptyList(), emptyList(), emptyList(), emptyList(), today)
        val suggestions: Map<LocalDate, List<GapHotelSuggestion>> = report.weekends.associate {
            it.friday to AgendaGapOffers.suggestHotels(it, accounts, season, activities, today)
        }
        composeTestRule.setContent {
            ApptividadesTheme {
                AgendaGapsScreen(
                    report = report,
                    suggestions = suggestions,
                    onBack = { calls.back = true },
                    onSendWhatsApp = { a, w -> calls.whatsapp = a.accountKey to w },
                    onMarkContacted = { a, w -> calls.contacted = a.accountKey to w },
                    onOpenCrm = { calls.crm = true },
                )
            }
        }
        return calls to report
    }

    private fun scrollTo(tag: String) {
        composeTestRule.onNodeWithTag("gaps_list").performScrollToNode(hasTestTag(tag))
    }

    @Test
    fun `summary counts weekends and free days`() {
        val (_, report) = show(agenda())
        composeTestRule.onNodeWithTag("gaps_summary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gaps_summary_weekends").assertTextContains("${report.weekends.size} fines de semana", substring = true)
        composeTestRule.onNodeWithTag("gaps_summary_days").assertTextContains("${report.totalFreeDays} días libres", substring = true)
        composeTestRule.onNodeWithTag("gaps_summary_reference").assertIsDisplayed()
    }

    @Test
    fun `a weekend shows which days are free and which are booked`() {
        show(agenda())
        scrollTo("gaps_weekend_2026-12-04")
        composeTestRule.onNodeWithTag("gaps_weekend_2026-12-04").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gaps_day_2026-12-04").performScrollTo().assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Libre") and hasAnyAncestor(hasTestTag("gaps_day_2026-12-04")),
            useUnmergedTree = true,
        ).assertExists()
        composeTestRule.onNode(
            hasText("Lopesan") and hasAnyAncestor(hasTestTag("gaps_day_2026-12-05")),
            useUnmergedTree = true,
        ).assertExists()
        composeTestRule.onNodeWithTag("gaps_level_2026-12-04").performScrollTo().assertIsDisplayed()
        composeTestRule.onNode(
            hasText("Temporada alta") and hasAnyAncestor(hasTestTag("gaps_level_2026-12-04")),
            useUnmergedTree = true,
        ).assertExists()
    }

    @Test
    fun `the reference value and the hotel that worked that month are shown`() {
        val (_, report) = show(agenda())
        scrollTo("gaps_weekend_2026-12-04")
        composeTestRule.onNodeWithTag("gaps_reference_2026-12-04").performScrollTo().assertIsDisplayed()
        val cat = report.weekends.first { it.friday == LocalDate.of(2026, 12, 4) }
        assertTrue(cat.freeDays.isNotEmpty())
        composeTestRule.onNodeWithTag("gaps_reason_2026-12-04_HOTEL:catalonia").performScrollTo()
            .assertTextContains("Diciembre", substring = true)
    }

    @Test
    fun `whatsapp and mark contacted pass the hotel and the weekend`() {
        val (calls, _) = show(agenda())
        scrollTo("gaps_weekend_2026-12-04")
        composeTestRule.onNodeWithTag("gaps_whatsapp_2026-12-04_HOTEL:catalonia").performScrollTo().performClick()
        assertEquals("HOTEL:catalonia", calls.whatsapp!!.first)
        assertEquals(LocalDate.of(2026, 12, 4), calls.whatsapp!!.second.friday)

        composeTestRule.onNodeWithTag("gaps_contacted_2026-12-04_HOTEL:catalonia").performScrollTo().performClick()
        assertEquals("HOTEL:catalonia", calls.contacted!!.first)
    }

    @Test
    fun `a hotel already booked that weekend is not offered it`() {
        show(agenda())
        scrollTo("gaps_weekend_2026-12-04")
        composeTestRule.onNodeWithTag("gaps_hotel_2026-12-04_HOTEL:lopesan").assertDoesNotExist()
    }

    @Test
    fun `an empty agenda shows the note and says there are no hotels to suggest`() {
        show(emptyList())
        composeTestRule.onNodeWithTag("gaps_not_enough_agenda").assertIsDisplayed()
        scrollTo("gaps_weekend_2026-11-27")
        composeTestRule.onNodeWithTag("gaps_no_hotels_2026-11-27").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `open crm and back buttons work`() {
        val (calls, _) = show(agenda())
        composeTestRule.onNodeWithTag("gaps_back").performClick()
        assertTrue(calls.back)
        scrollTo("gaps_open_crm")
        composeTestRule.onNodeWithTag("gaps_open_crm").performScrollTo().performClick()
        assertTrue(calls.crm)
    }

    @Test
    fun `inicio alert card names the first free weekend and opens the screen`() {
        val report = AgendaGapCalculator.alert(agenda(), today)!!
        var opened = false
        composeTestRule.setContent {
            ApptividadesTheme { AgendaGapAlertCard(report = report, onOpen = { opened = true }) }
        }
        composeTestRule.onNodeWithTag("inicio_gap_alert").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inicio_gap_alert_body").assertTextContains("viernes 27 de noviembre", substring = true)
        composeTestRule.onNodeWithTag("inicio_gap_alert_cta").performClick()
        assertTrue(opened)
    }
}
