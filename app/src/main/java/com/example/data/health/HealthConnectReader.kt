package com.example.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.domain.model.SANTO_DOMINGO_ZONE
import com.example.domain.rules.GigHealth
import com.example.domain.rules.GigHealthCalculator
import com.example.domain.rules.HealthGig
import com.example.domain.rules.PulseSample
import com.example.domain.rules.TimeSpan
import java.time.Duration
import java.time.Instant

/**
 * Reads pulse, steps and sleep from Health Connect, where Mi Fitness writes them.
 * Nothing is copied: readings live in memory while the screen is open. They must never be
 * sent to the server or to the AI analysis.
 */
class HealthConnectReader(context: Context) {
    enum class Availability { READY, UPDATE_NEEDED, NOT_SUPPORTED }

    private val app = context.applicationContext
    private val client by lazy { HealthConnectClient.getOrCreate(app) }

    fun availability(): Availability = when (HealthConnectClient.getSdkStatus(app)) {
        HealthConnectClient.SDK_AVAILABLE -> Availability.READY
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Availability.UPDATE_NEEDED
        else -> Availability.NOT_SUPPORTED
    }

    suspend fun grantedPermissions(): Set<String> =
        client.permissionController.getGrantedPermissions().intersect(PERMISSIONS)

    suspend fun read(gigs: List<HealthGig>, granted: Set<String>): List<GigHealth> = gigs.map { gig ->
        GigHealth(
            gig = gig,
            pulse = if (PULSE in granted) GigHealthCalculator.pulse(pulse(gig), gig) else null,
            steps = if (STEPS in granted) steps(gig) else null,
            sleepMinutes = if (SLEEP in granted) sleep(gig) else null,
        )
    }

    private suspend fun pulse(gig: HealthGig): List<PulseSample> {
        val range = TimeRangeFilter.between(
            gig.start - GigHealthCalculator.BEFORE,
            minOf(gig.end + GigHealthCalculator.AFTER, maxOf(Instant.now(), gig.start)),
        )
        val samples = mutableListOf<PulseSample>()
        var page: String? = null
        do {
            val response = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range, pageToken = page))
            response.records.forEach { record ->
                record.samples.forEach { samples += PulseSample(it.time, it.beatsPerMinute.toInt()) }
            }
            page = response.pageToken
        } while (!page.isNullOrEmpty())
        return samples
    }

    /** Steps of the whole day of the gig. */
    private suspend fun steps(gig: HealthGig): Long? {
        val day = gig.date.atStartOfDay(SANTO_DOMINGO_ZONE).toInstant()
        val end = minOf(gig.date.plusDays(1).atStartOfDay(SANTO_DOMINGO_ZONE).toInstant(), Instant.now())
        if (end <= day) return null
        val result = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(day, end)))
        return result[StepsRecord.COUNT_TOTAL]
    }

    /** Sleep in the 24 hours before the gig. */
    private suspend fun sleep(gig: HealthGig): Int? {
        val range = TimeRangeFilter.between(gig.start - Duration.ofHours(24), gig.start)
        val sessions = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records
            .filter { it.endTime <= gig.start }
        return GigHealthCalculator.sleepMinutes(
            sessions = sessions.map { TimeSpan(it.startTime, it.endTime) },
            awake = sessions.flatMap { it.stages }.filter { it.stage in AWAKE_STAGES }
                .map { TimeSpan(it.startTime, it.endTime) },
        )
    }

    companion object {
        private val PULSE = HealthPermission.getReadPermission(HeartRateRecord::class)
        private val STEPS = HealthPermission.getReadPermission(StepsRecord::class)
        private val SLEEP = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val PERMISSIONS: Set<String> = setOf(PULSE, STEPS, SLEEP)

        private val AWAKE_STAGES = setOf(
            SleepSessionRecord.STAGE_TYPE_AWAKE,
            SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
            SleepSessionRecord.STAGE_TYPE_OUT_OF_BED,
        )
    }
}
