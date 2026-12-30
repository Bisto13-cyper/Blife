package com.blife_os.bisto.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.core.IdeaWorkflows
import com.blife_os.bisto.core.model.TaskStatus
import com.blife_os.bisto.data.repository.IdeaRepository
import com.blife_os.bisto.data.repository.toLike
import com.blife_os.bisto.notifications.Notifications

/**
 * Two jobs in one worker: a one-shot reminder for a single task or idea, and a 15 minute
 * sweep that catches anything whose one-shot work was lost to a reboot. WorkManager
 * itself survives reboot; the sweep is the belt to that braces, and every candidate is
 * re-checked against the stored row, so stale work for a deleted/completed item is a
 * no-op instead of a wrong notification.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BlifeApplication ?: return Result.success()
        val repository = app.taskRepository
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        val ideaId = inputData.getLong(KEY_IDEA_ID, -1L)
        val now = System.currentTimeMillis()

        if (ideaId > 0L) {
            fireIdea(app, ideaId, now)
            return Result.success()
        }

        val candidates = if (taskId > 0L) {
            listOfNotNull(repository.task(taskId))
        } else {
            repository.dueReminders(now, now + 15 * 60_000L)
        }

        candidates
            .filter { it.reminderAt != null && !it.reminderFired && it.status == TaskStatus.TODO }
            .forEach { task ->
                Notifications.showTaskReminder(applicationContext, task.id, task.title)
                repository.markReminderFired(task.id)
            }

        if (taskId <= 0L) {
            // Sweep: ideas due by now (past-due included, so a reboot delivers late
            // rather than never). The one-shot work is the on-time path.
            val ideaRepository = IdeaRepository(app.database) {
                app.preferences.protectedFilePaths()
            }
            ideaRepository.dueReminders(now)
                .filter { IdeaWorkflows.reminderDecision(it.toLike()) is
                    IdeaWorkflows.ReminderDecision.Schedule }
                .forEach { idea ->
                    Notifications.showIdeaReminder(applicationContext, idea.id, idea.title)
                    ideaRepository.markReminderFired(idea.id)
                }
        }

        return Result.success()
    }

    private suspend fun fireIdea(app: BlifeApplication, ideaId: Long, now: Long) {
        val ideaRepository = IdeaRepository(app.database) {
                app.preferences.protectedFilePaths()
            }
        val idea = ideaRepository.byId(ideaId) ?: return
        val decision = IdeaWorkflows.reminderDecision(idea.toLike())
        if (decision !is IdeaWorkflows.ReminderDecision.Schedule) return
        // Work that somehow ran early waits for the sweep/one-shot at the real moment.
        if (decision.atMillis > now + EARLY_TOLERANCE_MS) {
            ReminderScheduler.enqueueIdeaReminder(applicationContext, ideaId, decision.atMillis)
            return
        }
        Notifications.showIdeaReminder(applicationContext, idea.id, idea.title)
        ideaRepository.markReminderFired(idea.id)
    }

    companion object {
        const val KEY_TASK_ID = "taskId"
        const val KEY_IDEA_ID = "ideaId"
        private const val EARLY_TOLERANCE_MS = 60_000L
    }
}
