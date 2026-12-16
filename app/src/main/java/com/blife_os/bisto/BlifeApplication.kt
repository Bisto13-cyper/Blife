package com.blife_os.bisto

import android.app.Application
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.data.repository.HabitRepository
import com.blife_os.bisto.data.repository.NotesRepository
import com.blife_os.bisto.data.vault.VaultRepository
import com.blife_os.bisto.data.repository.SearchRepository
import com.blife_os.bisto.data.repository.TaskRepository
import com.blife_os.bisto.notifications.Notifications
import com.blife_os.bisto.work.ReminderScheduler

/**
 * Manual dependency container. Small enough that a DI framework would be noise;
 * everything the screens need hangs off here.
 */
class BlifeApplication : Application() {

    val database: BlifeDatabase by lazy { BlifeDatabase.get(this) }
    val taskRepository: TaskRepository by lazy { TaskRepository(database) }
    val searchRepository: SearchRepository by lazy { SearchRepository(database) }
    val habitRepository: HabitRepository by lazy { HabitRepository(database) }
    val vaultRepository: VaultRepository by lazy { VaultRepository(database) }
    val notesRepository: NotesRepository by lazy { NotesRepository(database) }

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        ReminderScheduler.scheduleDailyMaintenance(this)
        ReminderScheduler.scheduleReminderSweep(this)
    }
}
