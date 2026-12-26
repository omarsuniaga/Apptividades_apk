package com.example.journey

import android.content.Context
import com.example.domain.model.*
import com.example.domain.rules.*
import com.example.widget.NextGigWidgetSnapshot
import com.example.widget.NextGigWidgetStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Persist the inputs so a launcher refresh can advance the clock after the app exits. */
internal data class GigPlan(
    val id: String, val owner: String, val date: String, val time: String?, val venue: String,
    val supplier: String, val title: String, val description: String?, val route: String, val destination: String,
    val lat: Double?, val lon: Double?, val travel: Int?, val timing: ActivityTimelineOverride,
    val departure: String = "",
) {
    fun activity() = Activity(id = id, ownerId = owner, title = title, venueName = venue,
        supplierName = supplier, description = description, amount = BigDecimal.ZERO,
        eventDate = LocalDate.parse(date), eventTime = time?.let(LocalTime::parse))
}

internal data class WidgetFrame(val plan: GigPlan, val snapshot: NextGigWidgetSnapshot,
                                val live: LiveStageSnapshot?, val trip: JourneyReading)

internal object WidgetAgenda {
    private val adapter = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        .adapter<List<GigPlan>>(Types.newParameterizedType(List::class.java, GigPlan::class.java))
    private fun prefs(c: Context) = c.getSharedPreferences("widget_agenda_v1", Context.MODE_PRIVATE)
    fun clear(c: Context) {
        prefs(c).edit().clear().apply()
        EndAlerts.schedule(c)
    }
    fun savedPlans(c: Context): List<GigPlan> = prefs(c).getString("plans", null)?.let { adapter.fromJson(it) }.orEmpty()

    fun save(c: Context, activities: List<Activity>, settings: LabSettings,
             routes: Map<String, CachedActivityRoute>, timings: Map<String, ActivityTimelineOverride>,
             departures: Map<String, ScheduledDeparture>, today: LocalDate, venue: (String) -> String, supplier: (String) -> String) {
        val plans = activities.filter { it.eventDate >= today }.map { a ->
            val day = timings[a.id]
            val route = routes[a.id]
            // Saved route times apply as on the live card. The drive time travels apart in [GigPlan.travel],
            // so a learned mean can still replace it.
            val t = route.timingOverride(day)?.copy(travelMinutes = day?.travelMinutes) ?: ActivityTimelineOverride()
            val effective = t.copy(prepMinutes = t.prepMinutes ?: settings.prepMinutes,
                travelBufferMinutes = t.travelBufferMinutes ?: settings.travelBufferMinutes,
                setupMinutes = t.setupMinutes ?: settings.setupMinutes, eventMinutes = t.eventMinutes ?: settings.eventMinutes,
                preStartMarginMinutes = t.preStartMarginMinutes ?: settings.preStartMarginMinutes,
                teardownMinutes = t.teardownMinutes ?: settings.teardownMinutes,
                internalTransferInMinutes = t.internalTransferInMinutes ?: settings.internalTransferInMinutes,
                internalTransferOutMinutes = t.internalTransferOutMinutes ?: settings.internalTransferOutMinutes)
            GigPlan(a.id, a.ownerId, a.eventDate.toString(), a.eventTime?.toString(), venue(a.venueName).ifBlank { a.venueName },
                supplier(a.supplierName).ifBlank { a.supplierName }, a.title, a.description, JourneyStore.route(a, settings, route),
                JourneyStore.destination(a), a.latitude, a.longitude, route?.effectiveDriveMinutes, effective,
                NextGigWidgetStore.snapshotFor(a, today, departures[a.id]).departureLabel)
        }
        prefs(c).edit().putString("plans", adapter.toJson(plans)).apply()
        EndAlerts.schedule(c)
    }

    fun frame(c: Context, now: LocalDateTime): WidgetFrame? {
        val plans = savedPlans(c)
            .filter { LocalDate.parse(it.date) >= now.toLocalDate() }
        val byId = plans.associateBy { it.id }
        val activities = plans.map { it.activity() }
        val live = LiveStageCalculator.selectFeaturedTodayActivity(now, now.toLocalDate(), activities, LabSettings(),
            timings = plans.associate { it.id to it.timing },
            reading = { JourneyStore.read(c, it.ownerId, it.id) },
            learnedMinutes = { val p = byId.getValue(it.id); JourneyStore.mean(c, p.owner, p.route) ?: p.travel })
        val a = live?.activity ?: activities.filter { it.eventDate > now.toLocalDate() || it.eventTime == null }
            .minWithOrNull(compareBy<Activity> { it.eventDate }.thenBy { it.eventTime ?: LocalTime.MAX }) ?: return null
        val p = byId.getValue(a.id)
        val snapshot = NextGigWidgetStore.snapshotFor(a, now.toLocalDate(), null)
        return WidgetFrame(p, snapshot.copy(departureLabel = p.departure),
            live?.snapshot, JourneyStore.read(c, p.owner, p.id))
    }
    fun initialized(c: Context) = prefs(c).contains("plans")
}
