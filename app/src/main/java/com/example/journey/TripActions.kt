package com.example.journey

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.domain.model.SANTO_DOMINGO_ZONE
import com.example.domain.rules.*
import com.example.widget.NextGigWidgetProvider
import java.time.Duration
import java.time.LocalDateTime

object TripActions {
    fun mark(c: Context, owner: String, id: String, route: String, destination: String,
             lat: Double?, lon: Double?, arrive: Boolean) {
        if (!JourneyStore.mark(c, owner, id, route, arrive)) return
        TripSync.request(c)
        val service = Intent(c, TripLocationService::class.java)
        if (arrive) {
            if (TripLocationService.trackingId == id) c.stopService(service)
        } else {
            startTracking(c, owner, id, destination, lat, lon)
        }
    }

    fun hasPreciseLocation(c: Context): Boolean =
        c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Does nothing without a destination pin or location permission: manual timing keeps working. */
    fun startTracking(c: Context, owner: String, id: String, destination: String, lat: Double?, lon: Double?) {
        if (lat != null && lon != null && hasPreciseLocation(c)) {
            val service = Intent(c, TripLocationService::class.java)
            service.putExtra("owner", owner).putExtra("id", id).putExtra("destination", destination)
                .putExtra("lat", lat).putExtra("lon", lon)
            // Some launchers restrict even user-initiated foreground starts. Manual timing still works.
            try { c.startForegroundService(service) } catch (_: SecurityException) {}
            catch (_: IllegalStateException) {}
        }
    }

    /** Rounded up, so the countdown never reads zero while there is still time left. */
    private fun waitLabel(wait: Duration): String {
        val minutes = (wait.seconds.coerceAtLeast(0) + 59) / 60
        return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
    }

    fun status(s: LiveStageSnapshot, trip: JourneyReading, now: LocalDateTime = LocalDateTime.now(SANTO_DOMINGO_ZONE)): String {
        val time = s.nextMilestoneAt?.toLocalTime()?.let { DominicanFormatter.formatTime12h(it) }.orEmpty()
        return when (s.phase) {
            LiveStagePhase.UPCOMING_TODAY, LiveStagePhase.PREPARING ->
                "Sal a las ${DominicanFormatter.formatTime12h(s.timeline.leaveAt.toLocalTime())}" +
                    " · faltan ${waitLabel(Duration.between(now, s.timeline.leaveAt))}"
            LiveStagePhase.IN_TRANSIT -> when {
                trip.start == 0L -> "Hora de salir"
                trip.near && System.currentTimeMillis() - trip.fix in 0..120000L -> "Cerca del destino · confirma tu llegada"
                s.timeline.config.travelMinutes == null && trip.progress < 0.1 -> "En camino · tiempo por determinar"
                else -> "En camino · faltan ≈${s.minutesToNextMilestone} min"
            }
            LiveStagePhase.ON_SITE_SETUP -> if (trip.end > 0) "En el sitio · montaje" else "Montaje previsto"
            LiveStagePhase.ON_STAGE -> "Show · termina en ${s.minutesToNextMilestone} min"
            LiveStagePhase.WRAPPING_UP -> "Desmontaje · libre a las $time"
            LiveStagePhase.COMPLETED -> "Libre"
        }
    }
}

class TripWidgetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "refresh") {
            NextGigWidgetProvider.requestUpdateAll(context)
            return
        }
        val frame = WidgetAgenda.frame(context, LocalDateTime.now(SANTO_DOMINGO_ZONE)) ?: return
        val p = frame.plan
        if (p.owner != intent.getStringExtra("owner") || p.id != intent.getStringExtra("id") || frame.live == null) return
        val arrive = intent.action == "arrive"
        if ((!arrive && intent.action != "depart") || (arrive && frame.trip.start == 0L)) return
        TripActions.mark(context, p.owner, p.id, p.route, p.destination, p.lat, p.lon, arrive)
    }
}
