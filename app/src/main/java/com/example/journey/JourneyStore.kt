package com.example.journey

import android.content.Context
import com.example.alarms.NotificationHelper
import com.example.domain.model.Activity
import com.example.domain.model.CachedActivityRoute
import com.example.domain.model.LabSettings
import com.example.domain.rules.JourneyReading
import com.example.widget.NextGigWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Route samples are local to the account. The route is captured once, on departure. */
object JourneyStore {
    val completed = MutableStateFlow<Pair<String, String>?>(null)
    val revision = MutableStateFlow(0L)

    private fun prefs(context: Context, owner: String) =
        context.getSharedPreferences("journeys_v1_$owner", Context.MODE_PRIVATE)

    @Synchronized
    fun clear(c: Context, owner: String) {
        prefs(c, owner).edit().clear().apply()
        revision.value += 1
    }

    fun route(activity: Activity, settings: LabSettings, cached: CachedActivityRoute?): String {
        val lat = cached?.originLat ?: settings.homeLatitude ?: return ""
        val lon = cached?.originLng ?: settings.homeLongitude ?: return ""
        return route(lat, lon, destination(activity))
    }

    fun destination(a: Activity): String = a.venueId?.takeIf { it.isNotBlank() }
        ?: listOf(a.venueName.trim().lowercase(), a.city.orEmpty().trim().lowercase()).joinToString("|")

    fun route(lat: Double, lon: Double, destination: String): String =
        "${(lat * 100).roundToInt()},${(lon * 100).roundToInt()}:$destination"

    /**
     * Origins are rounded to a grid, so a fix a few metres from the planned origin can fall in the
     * next cell. Neighbouring cells count as the planned origin, which is the key used for lookups.
     */
    private fun sameOrigin(planned: String, actual: String): Boolean {
        fun cell(key: String) = key.substringBefore(':').split(',').mapNotNull(String::toIntOrNull)
        val a = cell(planned)
        val b = cell(actual)
        return a.size == 2 && b.size == 2 && a.zip(b).all { (x, y) -> abs(x - y) <= 1 }
    }

    fun mean(context: Context, owner: String, route: String): Int? {
        val sample = prefs(context, owner).getString("sample:$route", null) ?: return null
        val totals = JSONObject(sample)
        return (totals.getLong("ms").toDouble() / totals.getInt("count") / 60000).roundToInt().coerceAtLeast(1)
    }

    fun read(context: Context, owner: String, id: String): JourneyReading {
        val data = prefs(context, owner).getString("trip:$id", null)?.let(::JSONObject) ?: return JourneyReading()
        return JourneyReading(data.optLong("start"), data.optLong("end"), data.optDouble("progress", -1.0),
            data.optLong("fix"), data.optBoolean("near"))
    }

    @Synchronized
    fun mark(context: Context, owner: String, id: String, route: String, arrive: Boolean,
             now: Long = System.currentTimeMillis()): Boolean {
        if (owner.isBlank() || id.isBlank()) return false
        val prefs = prefs(context, owner)
        val key = "trip:$id"
        val data = prefs.getString(key, null)?.let(::JSONObject) ?: JSONObject()
        val start = data.optLong("start")
        if (data.optLong("end") > 0 || (!arrive && start > 0)) return false
        val editor = prefs.edit()
        if (arrive) {
            data.put("end", now)
            val captured = data.optString("route")
            if (captured.isNotEmpty() && start in 1 until now) {
                val sampleKey = "sample:$captured"
                val sample = prefs.getString(sampleKey, null)?.let(::JSONObject) ?: JSONObject()
                sample.put("count", sample.optInt("count") + 1)
                sample.put("ms", sample.optLong("ms") + now - start)
                editor.putString(sampleKey, sample.toString())
            }
        } else {
            data.put("start", now).put("route", route)
        }
        editor.putString(key, data.toString()).apply()
        if (arrive) {
            NotificationHelper.cancelTripNotifications(context, id)
            completed.value = owner to id
        }
        changed(context)
        return true
    }

    @Synchronized
    fun position(context: Context, owner: String, id: String, destination: String, lat: Double, lon: Double,
                 remaining: Double, near: Boolean, now: Long) {
        val prefs = prefs(context, owner)
        val key = "trip:$id"
        val data = prefs.getString(key, null)?.let(::JSONObject) ?: return
        if (data.optLong("end") > 0) return
        if (!data.has("initialDistance")) {
            data.put("initialDistance", remaining)
            if (now - data.optLong("start") <= 120000) {
                val actual = route(lat, lon, destination)
                if (!sameOrigin(data.optString("route"), actual)) data.put("route", actual)
            }
        }
        val initial = data.getDouble("initialDistance")
        val progress = if (initial > 0) (1 - remaining / initial).coerceIn(0.0, 0.99) else 0.0
        data.put("progress", progress).put("near", near).put("fix", now)
        prefs.edit().putString(key, data.toString()).apply()
        changed(context)
    }

    private fun changed(context: Context) {
        revision.value += 1
        NextGigWidgetProvider.requestUpdateAll(context)
    }
}
