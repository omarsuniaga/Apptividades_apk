package com.example.journey

import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.location.*
import android.os.*
import com.example.R

class TripLocationService : Service(), LocationListener {
    companion object {
        var trackingId: String? = null
            private set
    }
    private val manager by lazy { requireNotNull(getSystemService(LocationManager::class.java)) }
    private var owner = ""
    private var destination = ""
    private var lat = 0.0
    private var lon = 0.0
    private val timer = Handler(Looper.getMainLooper())
    private val arrival = ArrivalDetector()

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getStringExtra("id") ?: return START_NOT_STICKY
        owner = intent.getStringExtra("owner").orEmpty()
        trackingId = id
        destination = intent.getStringExtra("destination").orEmpty()
        lat = intent.getDoubleExtra("lat", 0.0)
        lon = intent.getDoubleExtra("lon", 0.0)
        arrival.reset()
        val channel = "trip_location"
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(channel, "Trayecto en curso", NotificationManager.IMPORTANCE_LOW))
        val notice = Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_notif_alarm)
            .setContentTitle("Apptividades · en camino").setContentText("Seguimiento hasta tu llegada")
            .setOngoing(true).build()
        try {
            startForeground(42017, notice)
            if (JourneyStore.read(this, owner, id).let { it.start == 0L || it.end > 0 }) {
                stopSelf(startId)
                return START_NOT_STICKY
            }
            manager.removeUpdates(this)
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 15000L, 0f, this)
        } catch (_: SecurityException) { stopSelf() }
        catch (_: IllegalArgumentException) { stopSelf() }
        catch (_: IllegalStateException) { stopSelf() }
        timer.removeCallbacksAndMessages(null)
        timer.postDelayed({ stopSelf() }, 6 * 3600000L)
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        val id = trackingId ?: return
        if (!location.hasAccuracy() || location.accuracy > 65 ||
            SystemClock.elapsedRealtime() - location.elapsedRealtimeNanos / 1000000 !in 0..60000L) {
            arrival.reset()
            return
        }
        val now = System.currentTimeMillis()
        val meters = FloatArray(1)
        Location.distanceBetween(location.latitude, location.longitude, lat, lon, meters)
        val near = meters[0] + location.accuracy <= 65
        JourneyStore.position(this, owner, id, destination, location.latitude, location.longitude,
            meters[0].toDouble(), near, now)
        if (arrival.confirmed(near, location.elapsedRealtimeNanos / 1000000)) {
            TripActions.mark(this, owner, id, "", destination, lat, lon, true)
        }
    }

    override fun onDestroy() {
        timer.removeCallbacksAndMessages(null)
        try { manager.removeUpdates(this) } catch (_: SecurityException) { /* Permission revoked mid-trip. */ }
        trackingId = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null
    @Deprecated("Legacy callback") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
}

/** Require a continuous minute of accurate nearby fixes, including when the phone is stationary. */
internal class ArrivalDetector {
    private var since: Long? = null
    private var previous: Long? = null
    fun reset() {
        since = null
        previous = null
    }
    fun confirmed(near: Boolean, elapsed: Long): Boolean {
        if (!near) {
            reset()
            return false
        }
        val last = previous
        if (last == null || elapsed - last !in 0..45000L) since = elapsed
        previous = elapsed
        return elapsed - (since ?: elapsed) >= 60000
    }
}
