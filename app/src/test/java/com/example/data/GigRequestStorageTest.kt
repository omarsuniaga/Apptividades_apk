package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AesGcmTokenCipher
import com.example.data.local.SessionDataStore
import com.example.domain.model.AuthSession
import com.example.domain.model.Currency
import com.example.domain.model.GigCategory
import com.example.domain.rules.GigRequest
import com.example.domain.rules.GigRequestStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GigRequestStorageTest {

    private lateinit var store: SessionDataStore

    private val request = GigRequest(
        id = "r1",
        supplierName = "FJ",
        date = LocalDate.of(2026, 12, 2),
        startTime = LocalTime.of(19, 0),
        endTime = LocalTime.of(20, 30),
        venueName = "Sanctuary",
        amount = BigDecimal("6000"),
        currency = Currency.DOP,
        status = GigRequestStatus.ACEPTADA,
        doubts = listOf("Falta el pago."),
        receivedOn = LocalDate.of(2026, 11, 26),
        category = GigCategory.COCTEL,
    )

    private suspend fun signIn(userId: String) {
        store.saveSession(AuthSession(userId, "user@example.test", "access", "refresh", 0L))
    }

    @Before
    fun clean() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        store = SessionDataStore(context, AesGcmTokenCipher(secretKeyProvider = { key }))
        for (user in listOf("gigs-one", "gigs-two")) {
            signIn(user)
            store.clearGigRequests()
        }
    }

    @Test
    fun `a request is kept with every field and updated in place`() = runBlocking {
        signIn("gigs-one")
        store.saveGigRequest(request)
        store.saveGigRequest(request.copy(status = GigRequestStatus.CONFIRMADA, addedToAgenda = true))

        val saved = store.observeGigRequests().first()

        assertEquals(listOf(request.copy(status = GigRequestStatus.CONFIRMADA, addedToAgenda = true)), saved)
    }

    @Test
    fun `requests belong to their account and can be deleted`() = runBlocking {
        signIn("gigs-one")
        store.saveGigRequest(request)
        signIn("gigs-two")
        assertTrue(store.observeGigRequests().first().isEmpty())

        signIn("gigs-one")
        store.deleteGigRequest("r1")
        assertTrue(store.observeGigRequests().first().isEmpty())
    }
}
