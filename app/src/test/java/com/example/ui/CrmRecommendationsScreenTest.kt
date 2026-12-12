package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.Currency
import com.example.domain.rules.CrmAccount
import com.example.domain.rules.CrmAccountType
import com.example.domain.rules.CrmStage
import com.example.domain.rules.Recommendation
import com.example.domain.rules.RecommendationType
import com.example.ui.screens.CrmScreen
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
class CrmRecommendationsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val today = LocalDate.of(2026, 11, 25)

    private fun account(name: String, type: CrmAccountType = CrmAccountType.HOTEL) = CrmAccount(
        accountKey = "${type.name}:${name.lowercase()}",
        type = type,
        displayName = name,
        profile = null,
        stage = CrmStage.DORMIDO,
        gigCount = 4,
        upcomingGigCount = 0,
        lastGigDate = today.minusDays(150),
        nextGigDate = null,
        daysSinceLastGig = 150,
        revenueLast12Months = emptyMap(),
        openQuotes = 0,
        wonQuotes = 0,
        lostQuotes = 0,
        lastContactDate = null,
        nextContactDate = null,
        contactReason = null,
        contactPerson = "",
        phone = "809-555-1234",
        email = null,
        contacts = emptyList(),
    )

    private fun reco(
        a: CrmAccount,
        type: RecommendationType,
        priority: Int = 80,
        month: YearMonth? = null,
        amount: Int? = null,
        gap: Int? = null,
        days: Long? = null,
        percent: Int? = null,
        reference: String? = null,
    ) = Recommendation(
        id = "${type.name}:${a.accountKey}",
        type = type,
        accountKey = a.accountKey,
        accountName = a.displayName,
        accountType = a.type,
        priority = priority,
        currency = Currency.DOP,
        month = month,
        amount = amount?.let { BigDecimal(it) },
        gapAmount = gap?.let { BigDecimal(it) },
        daysSince = days,
        percent = percent,
        reference = reference,
    )

    private class Calls {
        var whatsapp: Pair<String, String>? = null
        var logged: String? = null
    }

    private fun show(accounts: List<CrmAccount>, recs: List<Recommendation>): Calls {
        val calls = Calls()
        composeTestRule.setContent {
            ApptividadesTheme {
                CrmScreen(
                    accounts = accounts,
                    today = today,
                    issuerName = "Omar",
                    recommendations = recs,
                    onBack = {},
                    onSendWhatsApp = { a, m -> calls.whatsapp = a.accountKey to m },
                    onLogContact = { a, _, _, _, _ -> calls.logged = a.accountKey },
                    onSaveDetails = { _, _, _, _, _, _ -> },
                    onSetNextContact = { _, _ -> },
                    onAddProspect = { _, _ -> },
                    onDeleteContact = {},
                    onDeleteAccountData = {},
                )
            }
        }
        return calls
    }

    private fun scrollToReco(id: String) {
        composeTestRule.onNodeWithTag("crm_list").performScrollToNode(hasTestTag("crm_reco_$id"))
    }

    @Test
    fun `offer recommendation explains the open month and the money at stake`() {
        val cat = account("Catalonia")
        val r = reco(cat, RecommendationType.OFFER_OPEN_DATE, month = YearMonth.of(2026, 12), amount = 60_000, gap = 40_000)
        show(listOf(cat), listOf(r))
        scrollToReco(r.id)
        composeTestRule.onNodeWithTag("crm_reco_${r.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crm_reco_reason_${r.id}").assertTextContains("Diciembre 2026", substring = true)
        composeTestRule.onNodeWithTag("crm_reco_reason_${r.id}").assertTextContains("40,000", substring = true)
        composeTestRule.onNodeWithTag("crm_reco_reason_${r.id}").assertTextContains("60,000", substring = true)
    }

    @Test
    fun `whatsapp from a recommendation sends the message written for that reason`() {
        val cat = account("Catalonia")
        val r = reco(cat, RecommendationType.OFFER_OPEN_DATE, month = YearMonth.of(2026, 12), amount = 60_000, gap = 40_000)
        val calls = show(listOf(cat), listOf(r))
        scrollToReco(r.id)
        composeTestRule.onNodeWithTag("crm_reco_whatsapp_${r.id}").performScrollTo().performClick()
        val (key, message) = calls.whatsapp!!
        assertEquals(cat.accountKey, key)
        assertTrue(message.contains("mi agenda de diciembre"))
        assertTrue(message.contains("tocar en Catalonia"))
    }

    @Test
    fun `quote recommendation names the quote and uses the quote message`() {
        val fj = account("FJ", CrmAccountType.CLIENTE)
        val r = reco(fj, RecommendationType.QUOTE_FOLLOW_UP, amount = 5_000, reference = "COT-20261120-01", days = 1)
        val calls = show(listOf(fj), listOf(r))
        scrollToReco(r.id)
        composeTestRule.onNodeWithTag("crm_reco_reason_${r.id}").assertTextContains("COT-20261120-01", substring = true)
        composeTestRule.onNodeWithTag("crm_reco_whatsapp_${r.id}").performScrollTo().performClick()
        assertTrue(calls.whatsapp!!.second.contains("COT-20261120-01"))
    }

    @Test
    fun `reconnect and recover reasons show days and money`() {
        val a = account("Hotel Rico")
        val b = account("Barceló")
        val reconnect = reco(a, RecommendationType.RECONNECT, priority = 85, amount = 100_000, days = 150)
        val recover = reco(b, RecommendationType.RECOVER_DROPPED, priority = 70, amount = 55_000, percent = -55)
        show(listOf(a, b), listOf(reconnect, recover))
        scrollToReco(reconnect.id)
        composeTestRule.onNodeWithTag("crm_reco_reason_${reconnect.id}").assertTextContains("150 días", substring = true)
        composeTestRule.onNodeWithTag("crm_reco_reason_${reconnect.id}").assertTextContains("100,000", substring = true)
        scrollToReco(recover.id)
        composeTestRule.onNodeWithTag("crm_reco_reason_${recover.id}").assertTextContains("55%", substring = true)
    }

    @Test
    fun `only three recommendations show until the user asks for more`() {
        val accounts = (1..5).map { account("Hotel $it") }
        val recs = accounts.mapIndexed { i, a -> reco(a, RecommendationType.RECONNECT, priority = 90 - i, days = 120L + i) }
        show(accounts, recs)
        scrollToReco(recs[2].id)
        composeTestRule.onNodeWithTag("crm_reco_${recs[2].id}").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("crm_reco_${recs[3].id}").assertDoesNotExist()

        composeTestRule.onNodeWithTag("crm_list").performScrollToNode(hasTestTag("crm_reco_toggle"))
        composeTestRule.onNodeWithTag("crm_reco_toggle").assertTextContains("2 más", substring = true)
        composeTestRule.onNodeWithTag("crm_reco_toggle").performScrollTo().performClick()
        scrollToReco(recs[4].id)
        composeTestRule.onNodeWithTag("crm_reco_${recs[4].id}").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `log button opens the contact dialog for the recommended account`() {
        val cat = account("Catalonia")
        val r = reco(cat, RecommendationType.RECONNECT, days = 150)
        val calls = show(listOf(cat), listOf(r))
        scrollToReco(r.id)
        composeTestRule.onNodeWithTag("crm_reco_log_${r.id}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("crm_log_channel_llamada").performClick()
        composeTestRule.onNodeWithTag("crm_log_confirm").performClick()
        assertEquals(cat.accountKey, calls.logged)
    }

    @Test
    fun `details button opens the account file`() {
        val cat = account("Catalonia")
        val r = reco(cat, RecommendationType.RECONNECT, days = 150)
        show(listOf(cat), listOf(r))
        scrollToReco(r.id)
        composeTestRule.onNodeWithTag("crm_reco_details_${r.id}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("crm_detail_dialog").assertIsDisplayed()
    }

    @Test
    fun `no recommendations says everything is up to date and no accounts hides the section`() {
        show(listOf(account("Catalonia")), emptyList())
        composeTestRule.onNodeWithTag("crm_reco_empty").assertIsDisplayed()
    }

    @Test
    fun `section is hidden while the crm has no accounts`() {
        show(emptyList(), emptyList())
        composeTestRule.onNodeWithTag("crm_reco_section").assertDoesNotExist()
    }

    @Test
    fun `recommendations for accounts that no longer exist are ignored`() {
        val cat = account("Catalonia")
        val ghost = account("Fantasma")
        val r = reco(ghost, RecommendationType.RECONNECT, days = 150)
        show(listOf(cat), listOf(r))
        composeTestRule.onNodeWithTag("crm_reco_empty").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crm_reco_${r.id}").assertDoesNotExist()
    }
}
