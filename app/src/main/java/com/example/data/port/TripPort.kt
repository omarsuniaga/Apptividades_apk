package com.example.data.port

import com.example.journey.TripMarks

/** Trip marks shared with the watch. The server keeps the newest mark of each activity. */
interface TripRepository {
    suspend fun save(ownerId: String, marks: TripMarks): Result<Unit>
    suspend fun recent(ownerId: String): Result<List<TripMarks>>
}
