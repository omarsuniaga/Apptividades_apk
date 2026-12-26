package com.example.journey

import android.content.Context
import com.example.domain.model.Activity
import com.example.domain.model.ActivityTimelineOverride
import com.example.domain.model.LabSettings
import com.example.domain.model.SANTO_DOMINGO_ZONE
import com.example.domain.model.performanceMinutes
import com.example.domain.rules.HealthGig
import java.time.Duration
import java.time.Instant

object HealthGigs {
    private const val DAYS = 30L
    private const val MAX_GIGS = 30

    /** Gigs of the last 30 days that already ended, newest first. The end chosen on the watch wins. */
    fun recent(
        context: Context,
        activities: List<Activity>,
        timings: Map<String, ActivityTimelineOverride>,
        settings: LabSettings,
        now: Instant = Instant.now(),
    ): List<HealthGig> = activities.mapNotNull { activity ->
        val time = activity.eventTime ?: return@mapNotNull null
        val start = activity.eventDate.atTime(time).atZone(SANTO_DOMINGO_ZONE).toInstant()
        val planned = start.plusSeconds(timings[activity.id].performanceMinutes(settings) * 60L)
        val chosen = JourneyStore.showEnd(context, activity.ownerId, activity.id)
        val end = if (chosen > start.toEpochMilli()) Instant.ofEpochMilli(chosen) else planned
        if (end > now || start < now - Duration.ofDays(DAYS)) return@mapNotNull null
        HealthGig(activity.id, activity.venueName, activity.eventDate, time, start, end)
    }.sortedByDescending { it.start }.take(MAX_GIGS)
}
