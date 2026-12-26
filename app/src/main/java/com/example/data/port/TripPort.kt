package com.example.data.port

import com.example.journey.MeasuredWalk
import com.example.journey.TripMarks

/** Trip marks shared with the watch. The server keeps the newest mark of each activity. */
interface TripRepository {
    suspend fun save(ownerId: String, marks: TripMarks): Result<Unit>
    suspend fun recent(ownerId: String): Result<List<TripMarks>>

    /** Real length of one gig for the watch. Null goes back to the general setting. */
    suspend fun saveShowMinutes(ownerId: String, activityId: String, minutes: Int?): Result<Unit>

    /** Walks from the car to the stage measured by the watch, newest first. */
    suspend fun walks(ownerId: String): Result<List<MeasuredWalk>>
}
