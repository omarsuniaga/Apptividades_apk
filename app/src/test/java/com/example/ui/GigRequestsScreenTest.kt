package com.example.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.model.Currency
import com.example.domain.model.Venue
import com.example.domain.rules.GigAvailability
import com.example.domain.rules.GigRequest
import com.example.domain.rules.GigRequestStatus
import com.example.ui.screens.GigAgendaEntry
import com.example.ui.screens.GigRequestsScreen
import com.example.ui.theme.ApptividadesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GigRequestsScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val venue = Venue(id = "v1", name = "Sanctuary Cap Cana", latitude = 18.4, longitude = -68.4)

    private val request = GigRequest(
        id = "r1",
        supplierName = "FJ",
        date = LocalDate.of(2026, 12, 2),
        startTime = LocalTime.of(19, 0),
        endTime = LocalTime.of(20, 30),
        venueName = "Sanctuary",
        amount = null,
        currency = Currency.DOP,
        status = GigRequestStatus.CONSULTA,
        doubts = emptyList(),
        receivedOn = LocalDate.of(2026, 11, 26),
    )

    private fun show(availability: GigAvailability, rate: BigDecimal?, onAdd: (GigAgendaEntry) -> Unit = {}) {
        rule.setContent {
            ApptividadesTheme {
                GigRequestsScreen(
                    drafts = listOf(request),
                    saved = emptyList(),
                    availability = mapOf("r1" to availability),
                    isAnalyzing = false,
                    error = null,
                    foundNothing = false,
                    hasGroqKey = false,
                    suppliers = listOf("FJ"),
                    venues = listOf(venue),
                    today = LocalDate.of(2026, 11, 26),
                    usualRate = { _, _ -> rate },
                    onBack = {},
                    onOpenSettings = {},
                    onAnalyze = { _, _, _ -> },
                    onUpdateDraft = {},
                    onDiscardDraft = {},
                    onSave = {},
                    onDelete = {},
                    onCheckSaved = {},
                    onAddToAgenda = onAdd,
                    onCopy = {},
                    onOpenWhatsApp = { _, _ -> },
                )
            }
        }
    }

    private fun scrollToAddButton() {
        rule.onNodeWithTag("gig_requests_list").performScrollToNode(hasTestTag("gig_request_add_r1"))
    }

    @Test
    fun `without a Groq key the conversation cannot be analyzed`() {
        show(GigAvailability.Free, rate = null)

        rule.onNodeWithTag("gig_requests_analyze").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `a free gig is added with the matched venue and the usual rate`() {
        var added: GigAgendaEntry? = null
        show(GigAvailability.Free, rate = BigDecimal("7000")) { added = it }

        scrollToAddButton()
        rule.onNodeWithTag("gig_request_add_r1").performScrollTo().assertIsEnabled().performClick()

        assertEquals(venue, added?.venue)
        assertEquals(BigDecimal("7000"), added?.amount)
    }

    @Test
    fun `a clash or a missing amount blocks adding to the agenda`() {
        show(GigAvailability.Clash("Otro hotel"), rate = BigDecimal("7000"))

        scrollToAddButton()
        rule.onNodeWithTag("gig_request_add_r1").assertIsNotEnabled()
    }

    @Test
    fun `without a known amount the gig cannot be added yet`() {
        show(GigAvailability.Free, rate = null)

        scrollToAddButton()
        rule.onNodeWithTag("gig_request_add_r1").assertIsNotEnabled()
    }
}
