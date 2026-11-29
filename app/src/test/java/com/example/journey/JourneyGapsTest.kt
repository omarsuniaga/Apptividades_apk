package com.example.journey

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.alarms.NotificationHelper
import com.example.domain.model.Activity
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.LabSettings
import com.example.domain.rules.LiveStageCalculator
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JourneyGapsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val context: Context = app
    private val day = LocalDate.of(2026, 11, 28)
    private val gig = Activity(id = "one", ownerId = "artist", title = "Concierto", eventDate = day,
        eventTime = LocalTime.of(18, 0), venueName = "Hotel", amount = BigDecimal.ZERO)
    private val settings = LabSettings(homeLatitude = 18.601, homeLongitude = -68.401)
    private val tracked = CachedActivityRoute("one", 18.601, -68.401, 18.7, -68.45, travelMinutes = 50,
        trackedDriveMinutes = 30, trackedWalkMinutes = 5, trackedSetupMinutes = 40, trackedMarginMinutes = 10)

    private fun saveWidget(timings: Map<String, ActivityTimelineOverride> = emptyMap()) =
        WidgetAgenda.save(context, listOf(gig), settings, mapOf("one" to tracked), timings,
            emptyMap(), day, { it }, { it })

    private fun card(now: LocalDateTime, learned: Int?, timings: Map<String, ActivityTimelineOverride> = emptyMap()) =
        requireNotNull(LiveStageCalculator.selectFeaturedTodayActivity(now, day, listOf(gig), settings,
            routes = mapOf("one" to tracked), timings = timings, learnedMinutes = { learned })).snapshot

    private fun learn(minutes: Int) {
        val route = JourneyStore.route(gig, settings, tracked)
        JourneyStore.mark(context, "artist", "old", route, false, 1000)
        JourneyStore.mark(context, "artist", "old", "", true, 1000 + minutes * 60000L)
    }

    @Test fun widgetAndCardUseTheSameSavedRouteTimes() {
        saveWidget()
        val widget = requireNotNull(WidgetAgenda.frame(context, day.atTime(12, 0))?.live)
        val expected = card(day.atTime(12, 0), null)
        assertEquals(expected.timeline.leaveAt, widget.timeline.leaveAt)
        assertEquals(30, widget.timeline.config.travelMinutes)
    }

    @Test fun learnedMeanReplacesASavedDriveTimeInCardAndWidget() {
        learn(44)
        saveWidget()
        val widget = requireNotNull(WidgetAgenda.frame(context, day.atTime(12, 0))?.live)
        assertEquals(44, card(day.atTime(12, 0), 44).timeline.config.travelMinutes)
        assertEquals(44, widget.timeline.config.travelMinutes)
    }

    @Test fun driveTimeAdjustedForThatDayWinsOverTheLearnedMean() {
        learn(44)
        val timings = mapOf("one" to ActivityTimelineOverride(activityId = "one", travelMinutes = 25))
        saveWidget(timings)
        val widget = requireNotNull(WidgetAgenda.frame(context, day.atTime(12, 0))?.live)
        assertEquals(25, card(day.atTime(12, 0), 44, timings).timeline.config.travelMinutes)
        assertEquals(25, widget.timeline.config.travelMinutes)
    }

    @Test fun beforeLeavingTheStatusSaysWhenAndHowLong() {
        val now = day.atTime(12, 0)
        val live = card(now, null)
        val leave = live.timeline.leaveAt
        val status = TripActions.status(live, com.example.domain.rules.JourneyReading(), leave.minusMinutes(65))
        assertTrue(status, status.startsWith("Sal a las ") && status.endsWith(" · faltan 1 h 5 min"))
        assertTrue(TripActions.status(live, com.example.domain.rules.JourneyReading(), leave.minusMinutes(12))
            .endsWith(" · faltan 12 min"))
    }

    @Test fun arrivalRemovesTripNoticesAlreadyShown() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.postLateNotification(context, "one", "Hotel", null, null, "18:30")
        NotificationHelper.postLateNotification(context, "two", "Otro", null, null, "20:30")
        val manager = shadowOf(context.getSystemService(NotificationManager::class.java))
        assertEquals(2, manager.allNotifications.size)
        JourneyStore.mark(context, "artist", "one", "", true, 5000)
        assertEquals(1, manager.allNotifications.size)
    }

    @Test fun gpsFixNextToThePlannedOriginKeepsTheHistoryKeyUsedForLookups() {
        val planned = JourneyStore.route(18.6049, -68.401, "hotel")
        JourneyStore.mark(context, "artist", "near", planned, false, 1000)
        // About 20 m away, but on the other side of the rounding boundary.
        JourneyStore.position(context, "artist", "near", "hotel", 18.6051, -68.401, 9000.0, false, 2000)
        JourneyStore.mark(context, "artist", "near", "", true, 1000 + 30 * 60000L)
        assertEquals(30, JourneyStore.mean(context, "artist", planned))
    }

    @Test fun departingFromSomewhereElseKeepsASeparateHistory() {
        val planned = JourneyStore.route(18.60, -68.40, "hotel")
        JourneyStore.mark(context, "artist", "far", planned, false, 1000)
        JourneyStore.position(context, "artist", "far", "hotel", 18.80, -68.60, 9000.0, false, 2000)
        JourneyStore.mark(context, "artist", "far", "", true, 1000 + 30 * 60000L)
        assertEquals(null, JourneyStore.mean(context, "artist", planned))
        assertEquals(30, JourneyStore.mean(context, "artist", JourneyStore.route(18.80, -68.60, "hotel")))
    }
}
