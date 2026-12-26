package com.example.journey

import android.content.Context
import com.example.data.local.SessionDataStore
import com.example.data.port.TripRepository
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.LabSettings
import com.example.domain.model.hasSetBreaks
import com.example.domain.model.performanceMinutes
import com.example.domain.rules.TrackedRoute
import com.example.domain.rules.TrackedRoutes
import kotlin.math.ceil

/** A walk from the car to the stage, measured by the watch. Epoch milliseconds. */
data class MeasuredWalk(val venue: String, val start: Long, val end: Long)

/** Gives the watch the real length of each gig, and "Mi ruta" the walks the watch measured. */
internal object GigTimingSync {
    private const val NOT_SET = -1
    private const val RECENT_WALKS = 5

    private fun prefs(c: Context) = c.getSharedPreferences("gig_timing_v1", Context.MODE_PRIVATE)

    /** Returns false when something is still waiting. */
    suspend fun run(app: Context, owner: String, repository: TripRepository): Boolean {
        val store = SessionDataStore(app)
        val sent = sendLengths(app, owner, store, repository)
        val walks = repository.walks(owner).getOrElse { return false }
        applyWalks(app, owner, store, walks)
        return sent
    }

    private suspend fun sendLengths(
        app: Context, owner: String, store: SessionDataStore, repository: TripRepository,
    ): Boolean {
        val timings = store.loadActivityTimings()
        var complete = true
        for (plan in WidgetAgenda.savedPlans(app).filter { it.owner == owner }) {
            val wanted = showMinutes(timings[plan.id], plan.timing.eventMinutes) ?: NOT_SET
            val key = "minutes:$owner:${plan.id}"
            if (prefs(app).getInt(key, NOT_SET) == wanted) continue
            if (repository.saveShowMinutes(owner, plan.id, wanted.takeIf { it != NOT_SET }).isSuccess) {
                prefs(app).edit().putInt(key, wanted).apply()
            } else {
                complete = false
            }
        }
        return complete
    }

    /** Playing time plus intermissions, only for a gig with its own times. */
    fun showMinutes(day: ActivityTimelineOverride?, usualMinutes: Int?): Int? {
        if (day == null || (day.eventMinutes == null && !day.hasSetBreaks)) return null
        val minutes = day.eventMinutes ?: usualMinutes ?: return null
        return day.copy(eventMinutes = minutes).performanceMinutes(LabSettings())
    }

    private suspend fun applyWalks(app: Context, owner: String, store: SessionDataStore, walks: List<MeasuredWalk>) {
        for ((venueKey, venueWalks) in walks.groupBy { TrackedRoutes.venueKey(it.venue) }) {
            // Each walk is applied once, so minutes typed by hand later are respected
            val key = "walk:$owner:$venueKey"
            val latest = venueWalks.maxOf { it.end }
            if (latest <= prefs(app).getLong(key, 0L)) continue
            val defaults = store.loadDeparturePrefs()
            val route = withWalk(
                TrackedRoutes.find(store.loadTrackedRoutes(), venueWalks.first().venue), venueKey, typicalMinutes(venueWalks),
                defaults.setupMinutes, defaults.travelBufferMinutes + defaults.preStartMarginMinutes,
            )
            store.saveTrackedRoute(route.venueKey, route)
            prefs(app).edit().putLong(key, latest).apply()
        }
    }

    /** The middle value of the last five walks, as the watch does: one odd day does not change it. */
    fun typicalMinutes(walks: List<MeasuredWalk>): Int {
        val recent = walks.sortedByDescending { it.end }.take(RECENT_WALKS).map { it.end - it.start }.sorted()
        return ceil(recent[recent.size / 2] / 60_000.0).toInt()
    }

    /**
     * Changes only the walk. A saved route has a single margin that replaces the travel and the
     * before-start ones, so a new route carries both and the other times stay as they were.
     */
    fun withWalk(existing: TrackedRoute?, venueKey: String, walk: Int, setup: Int, margin: Int): TrackedRoute =
        existing?.copy(walkMinutes = walk) ?: TrackedRoute(venueKey, walk, setup, margin)
}
