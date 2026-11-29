package com.example.domain

import com.example.domain.model.Activity
import com.example.domain.model.Currency
import com.example.domain.model.Venue
import com.example.domain.rules.GigAvailability
import com.example.domain.rules.GigReplyBuilder
import com.example.domain.rules.GigRequest
import com.example.domain.rules.GigRequestParser
import com.example.domain.rules.GigRequestStatus
import com.example.domain.rules.GigVenueMatcher
import com.example.domain.rules.durationMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime

class GigRequestsTest {

    private val received = LocalDate.of(2026, 11, 26)

    private fun parse(json: String) = GigRequestParser.parse(json, received, "FJ").getOrThrow()

    private fun request(
        date: LocalDate? = LocalDate.of(2026, 12, 2),
        start: String? = "19:00",
        end: String? = "20:30",
        venue: String = "Sanctuary",
        amount: String? = "6000",
        status: GigRequestStatus = GigRequestStatus.CONSULTA,
    ) = GigRequest(
        id = "r1",
        supplierName = "FJ",
        date = date,
        startTime = start?.let(LocalTime::parse),
        endTime = end?.let(LocalTime::parse),
        venueName = venue,
        amount = amount?.let(::BigDecimal),
        currency = Currency.DOP,
        status = status,
        doubts = emptyList(),
        receivedOn = received,
    )

    @Test
    fun `reads every request from a fenced answer and keeps the times and outcome`() {
        val requests = parse(
            """
            Aquí está:
            ```json
            {"solicitudes": [
              {"fecha": "2026-12-02", "hora_inicio": "19:00", "hora_fin": "20:30", "lugar": "Sanctuary",
               "pago": null, "moneda": null, "estado": "confirmada", "tipo": null, "dudas": []},
              {"fecha": "2027-03-14", "hora_inicio": "20:00", "hora_fin": "20:45", "lugar": "Villa Ejemplo",
               "pago": "25,000", "moneda": "DOP", "estado": "tentativa", "tipo": "privado",
               "dudas": ["No dice si las 8:00 son de la mañana o de la noche."]}
            ]}
            ```
            """.trimIndent(),
        )

        assertEquals(2, requests.size)
        val first = requests[0]
        assertEquals(LocalDate.of(2026, 12, 2), first.date)
        assertEquals(90, first.durationMinutes)
        assertEquals(GigRequestStatus.CONFIRMADA, first.status)
        assertNull(first.amount)
        assertTrue(first.doubts.any { it.contains("pago") })

        val second = requests[1]
        assertEquals(BigDecimal("25000"), second.amount)
        assertEquals(GigRequestStatus.TENTATIVA, second.status)
        assertEquals(45, second.durationMinutes)
        assertTrue(second.doubts.any { it.contains("mañana o de la noche") })
    }

    @Test
    fun `the code adds the doubts the model missed`() {
        val requests = parse(
            """{"solicitudes": [{"fecha": "2026-11-20", "hora_inicio": null, "hora_fin": null,
                "lugar": "", "pago": 7000, "moneda": "DOP", "estado": "consulta", "dudas": []}]}""",
        )

        val doubts = requests.single().doubts.joinToString(" ")
        assertTrue(doubts.contains("ya pasó"))
        assertTrue(doubts.contains("hora"))
        assertTrue(doubts.contains("lugar"))
    }

    @Test
    fun `unknown outcomes are treated as a question and an answer without JSON fails`() {
        val request = parse(
            """{"solicitudes": [{"fecha": "2026-12-02", "hora_inicio": "19:00", "lugar": "Hyatt",
                "pago": 6000, "estado": "quizas"}]}""",
        ).single()

        assertEquals(GigRequestStatus.CONSULTA, request.status)
        assertTrue(GigRequestParser.parse("No encontré nada", received, "FJ").isFailure)
    }

    @Test
    fun `an end before the start has no duration and is reported`() {
        val request = parse(
            """{"solicitudes": [{"fecha": "2026-12-02", "hora_inicio": "20:00", "hora_fin": "19:00",
                "lugar": "Hyatt", "pago": 6000, "estado": "consulta"}]}""",
        ).single()

        assertNull(request.durationMinutes)
        assertTrue(request.doubts.any { it.contains("hora de fin") })
    }

    @Test
    fun `the conversation is sent as data with the date it arrived`() {
        val content = GigRequestParser.userContent("Mañana en Hyatt?", "FJ", received)

        assertTrue(content.contains("2026-11-26"))
        assertTrue(content.contains("jueves"))
        assertTrue(content.contains("<conversacion>\nMañana en Hyatt?\n</conversacion>"))
    }

    @Test
    fun `a clash declines without saying where the artist is playing`() {
        val reply = GigReplyBuilder.suggest(request(), GigAvailability.Clash("Club Med"))

        assertTrue(reply.contains("no podré"))
        assertFalse(reply.contains("Club Med"))
    }

    @Test
    fun `a free and complete request is accepted with its details`() {
        val reply = GigReplyBuilder.suggest(request(), GigAvailability.Free)

        assertTrue(reply.contains("cuenta conmigo"))
        assertTrue(reply.contains("2 de diciembre"))
        assertTrue(reply.contains("Sanctuary"))
    }

    @Test
    fun `missing data is asked for instead of assumed`() {
        val reply = GigReplyBuilder.suggest(request(amount = null, end = null), GigAvailability.Free)

        assertTrue(reply.contains("pago"))
        assertTrue(reply.contains("hora de terminar"))
    }

    @Test
    fun `being late is explained with the missing minutes`() {
        val reply = GigReplyBuilder.suggest(request(), GigAvailability.Late("Iberostar", 20))

        assertTrue(reply.contains("20 minutos"))
        assertFalse(reply.contains("Iberostar"))
    }

    @Test
    fun `a confirmation is thanked and a rejection stays a rejection`() {
        assertTrue(
            GigReplyBuilder.suggest(request(status = GigRequestStatus.CONFIRMADA), GigAvailability.Free)
                .contains("gracias"),
        )
        assertTrue(
            GigReplyBuilder.suggest(request(status = GigRequestStatus.RECHAZADA), GigAvailability.Free)
                .contains("no podré"),
        )
    }

    @Test
    fun `short hotel names find the saved venue and several matches are flagged`() {
        val sanctuary = Venue(id = "v1", name = "Sanctuary Cap Cana", latitude = 18.4, longitude = -68.4)
        val clubMed = Venue(id = "v2", name = "Club Med Punta Cana", latitude = 18.5, longitude = -68.3)
        val clubMedPool = Venue(id = "v3", name = "Club Med Punta Cana Tiara", latitude = 18.5, longitude = -68.3)

        assertEquals(sanctuary, GigVenueMatcher.match("Sanctuary", listOf(sanctuary, clubMed)).venue)
        val ambiguous = GigVenueMatcher.match("club med", listOf(clubMed, clubMedPool))
        assertTrue(ambiguous.isAmbiguous)
        assertEquals(clubMed, ambiguous.venue)
        assertNull(GigVenueMatcher.match("Hyatt", listOf(sanctuary)).venue)
    }

    @Test
    fun `availability comes from the agenda`() {
        val busy = Activity(
            id = "a1",
            ownerId = "o",
            title = "Club Med",
            eventDate = LocalDate.of(2026, 12, 2),
            eventTime = LocalTime.of(19, 30),
            venueName = "Club Med",
            amount = BigDecimal.ONE,
        )

        assertEquals(GigAvailability.Clash("Club Med"), GigAvailability.of(busy, 0, hasDateAndTime = true))
        assertEquals(GigAvailability.Late("Hyatt", 15), GigAvailability.of(null, 15, true, "Hyatt"))
        assertEquals(GigAvailability.Free, GigAvailability.of(null, 0, true))
        assertEquals(GigAvailability.Unknown, GigAvailability.of(null, 0, false))
    }
}
