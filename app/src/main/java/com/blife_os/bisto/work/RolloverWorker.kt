package com.blife_os.bisto.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.blife_os.bisto.BlifeApplication
import java.time.LocalDate

/** End-of-day maintenance: materialise recurring tasks, then roll unfinished ones forward. */
class RolloverWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BlifeApplication ?: return Result.success()
        return try {
            app.taskRepository.runDailyMaintenance(LocalDate.now())
            Result.success()
        } catch (error: Exception) {
            Result.retry()
        }
    }
}
