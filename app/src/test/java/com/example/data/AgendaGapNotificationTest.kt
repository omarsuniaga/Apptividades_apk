package com.example.data

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.alarms.NotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AgendaGapNotificationTest {

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val manager get() = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Test
    fun weeklyNotificationNamesTheCountAndTheFirstWeekend() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.postAgendaGapNotification(app, freeWeekends = 3, firstWeekendLabel = "viernes 27 de noviembre")

        val posted = shadowOf(manager).allNotifications
        assertEquals(1, posted.size)
        val n = posted.single()
        assertEquals("Huecos en tu agenda", n.extras.getString(Notification.EXTRA_TITLE))
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(text.contains("3 fines de semana"))
        assertTrue(text.contains("viernes 27 de noviembre"))
        assertEquals(NotificationHelper.CHANNEL_AGENDA_GAPS, n.channelId)
    }

    @Test
    fun singularWeekendUsesTheSingularForm() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.postAgendaGapNotification(app, freeWeekends = 1, firstWeekendLabel = "sábado 28 de noviembre")
        val text = shadowOf(manager).allNotifications.single().extras.getCharSequence(Notification.EXTRA_TEXT).toString()
        assertTrue(text.contains("1 fin de semana con huecos"))
        assertTrue(text.contains("Ofrécelo"))
    }

    @Test
    fun theAgendaGapsChannelExistsSoItCanBeMutedOnItsOwn() {
        NotificationHelper.ensureChannels(app)
        val channel = manager.getNotificationChannel(NotificationHelper.CHANNEL_AGENDA_GAPS)
        assertNotNull(channel)
        assertEquals("Huecos en la agenda", channel.name.toString())
    }

    @Test
    fun nothingIsPostedWithoutNotificationPermission() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationHelper.postAgendaGapNotification(app, freeWeekends = 2, firstWeekendLabel = "viernes 4 de diciembre")
        assertTrue(shadowOf(manager).allNotifications.isEmpty())
    }
}
