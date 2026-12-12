package com.example.journey

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JourneyStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @Test fun routeMeanCountsEachCompletedTripOnce() {
        val start = 10000L
        for ((i, duration) in listOf(38, 42, 34).withIndex()) {
            val id = "gig-$i"
            assertTrue(JourneyStore.mark(context, "artist", id, "home-hotel", false, start))
            assertFalse(JourneyStore.mark(context, "artist", id, "other", false, start + 1))
            assertTrue(JourneyStore.mark(context, "artist", id, "", true, start + duration * 60000L))
            assertFalse(JourneyStore.mark(context, "artist", id, "", true, start + duration * 60000L + 1))
            assertEquals(listOf(38, 40, 38)[i], JourneyStore.mean(context, "artist", "home-hotel"))
        }
        assertNull(JourneyStore.mean(context, "artist", "hotel-home"))
        assertNull(JourneyStore.mean(context, "other", "home-hotel"))
    }
    @Test fun arrivalWithoutDepartureNeverCreatesASample() {
        assertTrue(JourneyStore.mark(context, "artist", "message", "home-hotel", true))
        assertNull(JourneyStore.mean(context, "artist", "home-hotel"))
        assertTrue(JourneyStore.read(context, "artist", "message").end > 0)
    }
}
