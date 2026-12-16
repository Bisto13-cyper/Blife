package com.blife_os.bisto.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.notifications.Notifications

/**
 * Two jobs in one worker: a one-shot reminder for a single task, and a 15 minute sweep that
 * catches anything whose one-shot work was lost to a reboot.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BlifeApplication ?: return Result.success()
        val repository = app.taskRepository
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)

        val candidates = if (taskId > 0L) {
            listOfNotNull(repository.task(taskId))
        } else {
            val now = System.currentTimeMillis()
            repository.dueReminders(now, now + 15 * 60_000L)
        }

        candidates
            .filter { it.reminderAt != null && !it.reminderFired && it.status == TaskStatus.TODO }
            .forEach { task ->
                Notifications.showTaskReminder(applicationContext, task.id, task.title)
                repository.markReminderFired(task.id)
            }

        return Result.success()
    }

    companion object {
        const val KEY_TASK_ID = "taskId"
    }
}
