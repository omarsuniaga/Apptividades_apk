package com.example.journey

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.*
import com.example.domain.rules.LiveStagePhase
import java.math.BigDecimal
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetAgendaTest {
    private val c: Context = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2026, 11, 28)
    private val gig = Activity(id = "one", ownerId = "artist", title = "Concierto", eventDate = day,
        eventTime = LocalTime.of(18, 0), venueName = "Hotel", amount = BigDecimal.ZERO)

    private fun save() = WidgetAgenda.save(c, listOf(gig), LabSettings(eventMinutes = 90), emptyMap(),
        emptyMap(), emptyMap(), day, { it }, { it })

    @Test fun widgetAdvancesToShowWithoutOpeningApp() {
        save()
        val frame = requireNotNull(WidgetAgenda.frame(c, day.atTime(18,45)))
        assertEquals(LiveStagePhase.ON_STAGE, frame.live?.phase)
        assertEquals("Show · termina en 45 min", TripActions.status(requireNotNull(frame.live), frame.trip))
        WidgetAgenda.clear(c)
        assertNull(WidgetAgenda.frame(c, day.atTime(18,46)))
    }
    @Test fun widgetReadsConfirmedDepartureAndArrivalFromSameStore() {
        save()
        val time = day.atTime(16,0)
        val epoch = time.atZone(SANTO_DOMINGO_ZONE).toInstant().toEpochMilli()
        JourneyStore.mark(c, "artist", "one", "route", false, epoch)
        assertEquals(LiveStagePhase.IN_TRANSIT, WidgetAgenda.frame(c, time.plusMinutes(30))?.live?.phase)
        JourneyStore.mark(c, "artist", "one", "", true, epoch + 38 * 60000L)
        assertEquals(LiveStagePhase.ON_SITE_SETUP, WidgetAgenda.frame(c, time.plusMinutes(38))?.live?.phase)
        assertEquals(38, JourneyStore.mean(c, "artist", "route"))
    }
}
