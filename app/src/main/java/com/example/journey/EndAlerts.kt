package com.example.journey

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.alarms.NotificationHelper
import com.example.domain.model.LabSettings
import com.example.domain.model.SANTO_DOMINGO_ZONE
import com.example.domain.model.performanceMinutes
import com.example.domain.rules.DominicanFormatter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Vibrates 10 and 5 minutes before a show ends, so the artist can choose the last song.
 * Never makes a sound: it fires while the artist is on stage.
 */
internal object EndAlerts {
    private const val CHANNEL = "apptividades_show_end"
    private const val REQUEST_CODE = 42018
    private const val NOTIFICATION_ID = 42018
    private val LEAD_MINUTES = listOf(10, 5)

    data class Alert(val at: Long, val lead: Int, val end: Long, val id: String, val venue: String)

    /** The end set on the watch wins over the planned duration. */
    fun endOf(plan: GigPlan, chosenEnd: Long): Long? {
        if (chosenEnd > 0) return chosenEnd
        val time = plan.time?.let(LocalTime::parse) ?: return null
        val minutes = plan.timing.performanceMinutes(LabSettings())
        return LocalDate.parse(plan.date).atTime(time).plusMinutes(minutes.toLong())
            .atZone(SANTO_DOMINGO_ZONE).toInstant().toEpochMilli()
    }

    fun next(plans: List<GigPlan>, now: Long, chosenEnd: (GigPlan) -> Long): Alert? =
        plans.flatMap { plan ->
            val end = endOf(plan, chosenEnd(plan)) ?: return@flatMap emptyList<Alert>()
            LEAD_MINUTES.map { lead -> Alert(end - lead * 60_000L, lead, end, plan.id, plan.venue) }
        }.filter { it.at > now }.minByOrNull { it.at }

    /** Keeps a single alarm, for the next alert. Each alert schedules the following one. */
    fun schedule(context: Context, now: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val manager = app.getSystemService(AlarmManager::class.java) ?: return
        val alert = next(WidgetAgenda.savedPlans(app), now) { JourneyStore.showEnd(app, it.owner, it.id) }
        val intent = Intent(app, EndAlertReceiver::class.java)
        if (alert != null) {
            intent.putExtra("id", alert.id).putExtra("lead", alert.lead)
                .putExtra("end", alert.end).putExtra("venue", alert.venue)
        }
        val pending = PendingIntent.getBroadcast(app, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (alert == null) {
            manager.cancel(pending)
            return
        }
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
        runCatching {
            if (exact) {
                // setExactAndAllowWhileIdle may hold back a second alarm for 9 minutes in Doze,
                // and these are 5 minutes apart. Alarm-clock alarms are never held back.
                manager.setAlarmClock(AlarmManager.AlarmClockInfo(alert.at, openApp(app)), pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alert.at, pending)
            }
        }
    }

    fun post(context: Context, lead: Int, end: Long, venue: String) {
        if (!NotificationHelper.hasNotificationPermission(context)) return
        val channel = NotificationChannel(CHANNEL, "Final del toque", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Vibra 10 y 5 minutos antes de terminar, sin sonido"
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500)
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        val endTime = Instant.ofEpochMilli(end).atZone(SANTO_DOMINGO_ZONE).toLocalTime()
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif_alarm)
            .setContentTitle("Faltan $lead minutos")
            .setContentText("$venue · termina ${DominicanFormatter.formatTime12h(endTime)}")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(lead * 60_000L)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, REQUEST_CODE,
        Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class EndAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra("id")
        val end = intent.getLongExtra("end", 0L)
        // The gig may have been deleted or its end changed since the alarm was set
        val plan = WidgetAgenda.savedPlans(context).firstOrNull { it.id == id }
        val valid = plan != null && EndAlerts.endOf(plan, JourneyStore.showEnd(context, plan.owner, plan.id)) == end
        if (valid && System.currentTimeMillis() < end) {
            EndAlerts.post(context, intent.getIntExtra("lead", 0), end, intent.getStringExtra("venue").orEmpty())
        }
        EndAlerts.schedule(context)
    }
}
