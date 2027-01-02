package com.blife_os.bisto

import android.app.Application
import com.blife_os.bisto.data.BlifeDatabase
import com.blife_os.bisto.core.ThemeResolution
import com.blife_os.bisto.data.prefs.Preferences
import kotlinx.coroutines.flow.MutableStateFlow
import com.blife_os.bisto.data.repository.HabitRepository
import com.blife_os.bisto.data.repository.IdeaRepository
import com.blife_os.bisto.data.repository.AchievementsRepository
import com.blife_os.bisto.data.repository.NotesRepository
import com.blife_os.bisto.data.repository.BackupRepository
import com.blife_os.bisto.data.repository.MoneyRepository
import com.blife_os.bisto.data.repository.SleepRepository
import com.blife_os.bisto.data.repository.TimeRepository
import com.blife_os.bisto.data.vault.VaultRepository
import com.blife_os.bisto.data.repository.SearchRepository
import com.blife_os.bisto.data.repository.MainRepository
import com.blife_os.bisto.data.repository.ClockRepository
import com.blife_os.bisto.data.repository.RoadmapRepository
import com.blife_os.bisto.data.repository.SideRepository
import com.blife_os.bisto.data.repository.TaskRepository
import com.blife_os.bisto.notifications.Notifications
import com.blife_os.bisto.work.ReminderScheduler
import kotlinx.coroutines.launch

/**
 * Manual dependency container. Small enough that a DI framework would be noise;
 * everything the screens need hangs off here.
 */
class BlifeApplication : Application() {

    val database: BlifeDatabase by lazy { BlifeDatabase.get(this) }
    val preferences: Preferences by lazy { Preferences(this) }

    /** Set from the settings screen while he is trying a slot on; never persisted. */
    val themePreview = MutableStateFlow<ThemeResolution?>(null)
    val taskRepository: TaskRepository by lazy { TaskRepository(database) }
    val searchRepository: SearchRepository by lazy {
        SearchRepository(database) { preferences.notesThemes.value }
    }
    val habitRepository: HabitRepository by lazy { HabitRepository(database) }
    val mainRepository: MainRepository by lazy {
        MainRepository(database, searchRepository)
    }
    val clockRepository: ClockRepository by lazy {
        ClockRepository(database, this)
    }
    val vaultRepository: VaultRepository by lazy { VaultRepository(database) }
    val notesRepository: NotesRepository by lazy {
        NotesRepository(database) { preferences.protectedFilePaths() }
    }
    val ideaRepository: IdeaRepository by lazy {
        IdeaRepository(database) { preferences.protectedFilePaths() }
    }
    val timeRepository: TimeRepository by lazy { TimeRepository(database) }
    val achievementsRepository: AchievementsRepository by lazy { AchievementsRepository(database) }
    val sleepRepository: SleepRepository by lazy { SleepRepository(database) }
    val moneyRepository: MoneyRepository by lazy { MoneyRepository(database) }
    val backupRepository: BackupRepository by lazy { BackupRepository(database, preferences, this) }
    val sideRepository: SideRepository by lazy { SideRepository(database) }
    val roadmapRepository: RoadmapRepository by lazy { RoadmapRepository(database) }
    val historyRepository: com.blife_os.bisto.data.history.HistoryRepository by lazy {
        com.blife_os.bisto.data.history.HistoryRepository(database, filesDir)
    }

    override fun onCreate() {
        super.onCreate()
        // Keep the last crash on disk before the process goes away.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            com.blife_os.bisto.core.CrashLog.write(this, error)
            previous?.uncaughtException(thread, error)
        }
        Notifications.ensureChannel(this)
        com.blife_os.bisto.clock.ClockNotifications.ensureChannels(this)
        // Clock (G11): re-arm alarms/timers from the database on
        // every app start — covers restore-then-restart and any
        // trigger the system dropped. Boot has its own receiver.
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.Dispatchers.IO
        ).launch {
            runCatching {
                com.blife_os.bisto.clock.ClockScheduler
                    .rescheduleAll(this@BlifeApplication)
            }
        }
        // External surfaces (G13): widgets/glance refresh and the
        // share-target/shortcut switches re-applied on every start,
        // so a restore or an update cannot leave them stale.
        com.blife_os.bisto.external.ExternalSurfacesManager.applyAll(this)
        ReminderScheduler.scheduleDailyMaintenance(this)
        ReminderScheduler.scheduleReminderSweep(this)
    }
}
