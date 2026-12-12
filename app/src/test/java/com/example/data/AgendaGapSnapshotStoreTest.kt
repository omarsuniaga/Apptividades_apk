package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionDataStore
import com.example.domain.rules.AgendaGapSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AgendaGapSnapshotStoreTest {

    private val snapshot = AgendaGapSnapshot(
        computedOn = LocalDate.of(2026, 11, 25),
        freeWeekends = 5,
        freeDays = 11,
        firstWeekendStart = LocalDate.of(2026, 11, 27),
    )

    @Test
    fun snapshotIsSavedLoadedAndCleared() = runBlocking {
        val store = SessionDataStore(ApplicationProvider.getApplicationContext<Context>())
        store.saveAgendaGapSnapshot(null)
        assertNull(store.loadAgendaGapSnapshot())

        store.saveAgendaGapSnapshot(snapshot)
        assertEquals(snapshot, store.loadAgendaGapSnapshot())

        store.saveAgendaGapSnapshot(null)
        assertNull(store.loadAgendaGapSnapshot())
    }

    @Test
    fun signingOutForgetsTheSnapshot() = runBlocking {
        val store = SessionDataStore(ApplicationProvider.getApplicationContext<Context>())
        store.saveAgendaGapSnapshot(snapshot)
        store.clearSession()
        assertNull(store.loadAgendaGapSnapshot())
    }
}
