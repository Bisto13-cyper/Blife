package com.blife_os.bisto.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * WorkManager wiring. The daily maintenance worker is the same code path the app runs on open,
 * so a phone that was off for three days still ends up with today's tasks in the right place.
 */
object ReminderScheduler {

    private const val DAILY_WORK = "blife-daily-maintenance"
    private const val SWEEP_WORK = "blife-reminder-sweep"

    fun scheduleDailyMaintenance(context: Context) {
        val request = PeriodicWorkRequestBuilder<RolloverWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(minutesUntil(0, 10), TimeUnit.MINUTES)
            .setConstraints(Constraints.NONE)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(DAILY_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun scheduleReminderSweep(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.NONE)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(SWEEP_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun enqueueReminder(context: Context, taskId: Long, triggerAtMillis: Long) {
        val delay = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_TASK_ID to taskId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("blife-reminder-$taskId", ExistingWorkPolicy.REPLACE, request)
    }

    /** Idea reminders (Phase 3): same one-shot + sweep infra as tasks, own unique name. */
    fun enqueueIdeaReminder(context: Context, ideaId: Long, triggerAtMillis: Long) {
        val delay = (triggerAtMillis - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_IDEA_ID to ideaId))
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("blife-idea-reminder-$ideaId", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelIdeaReminder(context: Context, ideaId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("blife-idea-reminder-$ideaId")
    }

    /** Applies a core reminder decision so scheduling always matches the stored row. */
    fun applyIdeaDecision(
        context: Context,
        ideaId: Long,
        decision: com.blife_os.bisto.core.IdeaWorkflows.ReminderDecision
    ) {
        when (decision) {
            is com.blife_os.bisto.core.IdeaWorkflows.ReminderDecision.Schedule ->
                enqueueIdeaReminder(context, ideaId, decision.atMillis)
            com.blife_os.bisto.core.IdeaWorkflows.ReminderDecision.Cancel ->
                cancelIdeaReminder(context, ideaId)
        }
    }

    private fun minutesUntil(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(hour, minute)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return Duration.between(now, target).toMinutes().coerceAtLeast(1L)
    }
}
