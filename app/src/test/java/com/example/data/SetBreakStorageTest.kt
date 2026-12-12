package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AesGcmTokenCipher
import com.example.data.local.SessionDataStore
import com.example.domain.model.ActivityTimelineOverride
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SetBreakStorageTest {

    @Test
    fun `intermissions are read back with the rest of the event times`() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val store = SessionDataStore(context, AesGcmTokenCipher(secretKeyProvider = { key }))
        val saved = ActivityTimelineOverride(activityId = "gig", eventMinutes = 90, setCount = 2, setBreakMinutes = 30)

        store.saveActivityTimingOverride("gig", saved)

        assertEquals(saved, store.loadActivityTimings()["gig"])
        store.saveActivityTimingOverride("gig", null)
    }
}
