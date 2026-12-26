package com.example.data.remote

import com.example.data.port.AuthRepository
import com.example.data.port.TripRepository
import com.example.data.remote.dto.MeasuredWalkDto
import com.example.data.remote.dto.ShowMinutesDto
import com.example.data.remote.dto.TripDto
import com.example.journey.MeasuredWalk
import com.example.journey.TripMarks
import com.squareup.moshi.Types
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit

class SupabaseTripRepository(
    private val httpClient: SupabaseHttpClient,
    private val authRepository: AuthRepository,
) : TripRepository {

    private val listType = Types.newParameterizedType(List::class.java, TripDto::class.java)
    private val listAdapter = httpClient.moshi.adapter<List<TripDto>>(listType)

    // A corrected mark is sent as null, so nulls must travel
    private val upsertAdapter = httpClient.moshi.adapter(TripDto::class.java).serializeNulls()

    private val showMinutesAdapter = httpClient.moshi.adapter(ShowMinutesDto::class.java).serializeNulls()
    private val walksAdapter = httpClient.moshi.adapter<List<MeasuredWalkDto>>(
        Types.newParameterizedType(List::class.java, MeasuredWalkDto::class.java),
    )

    override suspend fun save(ownerId: String, marks: TripMarks): Result<Unit> {
        val url = httpClient.baseUrl.newBuilder()
            .addPathSegments("rest/v1/lab_trips")
            .addQueryParameter("on_conflict", "activity_id")
            .build()
        val dto = TripDto(
            activityId = marks.activityId,
            ownerId = ownerId,
            departedAt = iso(marks.start),
            arrivedAt = iso(marks.end),
            showEndAt = iso(marks.showEnd),
            source = "phone",
            markedAt = Instant.ofEpochMilli(marks.marked).toString(),
        )
        return httpClient.executeAuthenticated(
            authRepository = authRepository,
            method = "POST",
            url = url,
            jsonBody = upsertAdapter.toJson(dto),
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        ).map { }
    }

    override suspend fun recent(ownerId: String): Result<List<TripMarks>> {
        val since = Instant.now().minus(100, ChronoUnit.DAYS)
        val url = httpClient.baseUrl.newBuilder()
            .addPathSegments("rest/v1/lab_trips")
            .addQueryParameter("select", "activity_id,owner_id,departed_at,arrived_at,show_end_at,source,marked_at")
            .addQueryParameter("owner_id", "eq.$ownerId")
            .addQueryParameter("marked_at", "gte.$since")
            .addQueryParameter("order", "marked_at.desc")
            .addQueryParameter("limit", "100")
            .build()
        return httpClient.executeAuthenticated(
            authRepository = authRepository,
            method = "GET",
            url = url,
        ).mapCatching { response ->
            listAdapter.fromJson(response.body).orEmpty().map { dto ->
                TripMarks(dto.activityId, millis(dto.departedAt), millis(dto.arrivedAt),
                    millis(dto.showEndAt), millis(dto.markedAt))
            }
        }
    }

    override suspend fun saveShowMinutes(ownerId: String, activityId: String, minutes: Int?): Result<Unit> {
        val url = httpClient.baseUrl.newBuilder()
            .addPathSegments("rest/v1/lab_gig_timings")
            .addQueryParameter("on_conflict", "activity_id")
            .build()
        return httpClient.executeAuthenticated(
            authRepository = authRepository,
            method = "POST",
            url = url,
            // Only this column travels, so the walk written by the watch is kept
            jsonBody = showMinutesAdapter.toJson(ShowMinutesDto(activityId, ownerId, minutes)),
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        ).map { }
    }

    override suspend fun walks(ownerId: String): Result<List<MeasuredWalk>> {
        val url = httpClient.baseUrl.newBuilder()
            .addPathSegments("rest/v1/lab_gig_timings")
            .addQueryParameter("select", "walk_started_at,walk_ended_at,lab_activities!inner(venue_name)")
            .addQueryParameter("owner_id", "eq.$ownerId")
            .addQueryParameter("walk_ended_at", "not.is.null")
            .addQueryParameter("order", "walk_ended_at.desc")
            .addQueryParameter("limit", "200")
            .build()
        return httpClient.executeAuthenticated(
            authRepository = authRepository,
            method = "GET",
            url = url,
        ).mapCatching { response ->
            walksAdapter.fromJson(response.body).orEmpty().map { dto ->
                MeasuredWalk(dto.activity.venueName, millis(dto.startedAt), millis(dto.endedAt))
            }
        }
    }

    private fun iso(millis: Long): String? = if (millis > 0) Instant.ofEpochMilli(millis).toString() else null

    private fun millis(value: String?): Long =
        value?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() } ?: 0L
}
