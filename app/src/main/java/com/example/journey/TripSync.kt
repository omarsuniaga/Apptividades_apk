package com.example.journey

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppContainer
import com.example.data.local.SessionDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** What the server stores about a trip. Epoch milliseconds, 0 when not marked. */
data class TripMarks(
    val activityId: String,
    val start: Long,
    val end: Long,
    val showEnd: Long,
    val marked: Long,
)

/** Sends this phone's marks and brings the ones made on the watch. The newest mark wins. */
object TripSync {
    private const val WORK_NAME = "trip_sync"
    private val mutex = Mutex()

    /** Returns false when something is still waiting to be sent. */
    suspend fun run(context: Context): Boolean = mutex.withLock {
        val app = context.applicationContext
        val owner = SessionDataStore(app).currentUserId() ?: return@withLock true
        val repository = AppContainer.getInstance(app).tripRepository
        var complete = true
        for (marks in JourneyStore.unsent(app, owner)) {
            if (repository.save(owner, marks).isSuccess) {
                JourneyStore.sent(app, owner, marks.activityId, marks.marked)
            } else {
                complete = false
            }
        }
        val remote = repository.recent(owner).getOrElse { return@withLock false }
        var changed = false
        for (marks in remote) {
            if (JourneyStore.merge(app, owner, marks)) changed = true
        }
        if (changed) EndAlerts.schedule(app)
        GigTimingSync.run(app, owner, repository) && complete
    }

    /** For alarm receivers: waits a little for the watch's marks, never long enough to delay the notice. */
    suspend fun runBriefly(context: Context) {
        val job = CoroutineScope(Dispatchers.IO).launch { runCatching { run(context) } }
        withTimeoutOrNull(4_000L) { job.join() }
    }

    fun request(context: Context) {
        val work = OneTimeWorkRequestBuilder<TripSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, work)
        }
    }
}

class TripSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result =
        if (TripSync.run(applicationContext) || runAttemptCount >= 5) Result.success() else Result.retry()
}
