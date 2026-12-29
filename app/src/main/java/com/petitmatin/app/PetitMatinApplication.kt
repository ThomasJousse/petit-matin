package com.petitmatin.app

import android.app.Application
import androidx.room.withTransaction
import com.petitmatin.app.backup.BackupManager
import com.petitmatin.app.data.local.PetitMatinDatabase
import com.petitmatin.app.data.preferences.UserPreferencesRepository
import com.petitmatin.app.data.repository.RoutineRepository
import com.petitmatin.app.feedback.FeedbackClient
import com.petitmatin.app.reminder.ReminderScheduler
import com.petitmatin.app.timer.ChimePlayer
import com.petitmatin.app.timer.NotificationHelper
import com.petitmatin.app.timer.RoutineTimerController
import com.petitmatin.app.update.AppUpdateManager

class PetitMatinApplication : Application() {
    lateinit var database: PetitMatinDatabase
        private set

    lateinit var preferencesRepository: UserPreferencesRepository
        private set

    lateinit var routineRepository: RoutineRepository
        private set

    lateinit var chimePlayer: ChimePlayer
        private set

    lateinit var reminderScheduler: ReminderScheduler
        private set

    lateinit var timerController: RoutineTimerController
        private set

    lateinit var appUpdateManager: AppUpdateManager
        private set

    lateinit var feedbackClient: FeedbackClient
        private set

    lateinit var backupManager: BackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        database = PetitMatinDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        routineRepository = RoutineRepository(
            routineDao = database.routineDao(),
            customActionDao = database.customActionDao(),
            completionDao = database.completionDao(),
            runInTransaction = { block -> database.withTransaction(block) },
        )
        chimePlayer = ChimePlayer(this)
        reminderScheduler = ReminderScheduler(this)
        timerController = RoutineTimerController(
            appContext = this,
            routineRepository = routineRepository,
            preferencesRepository = preferencesRepository,
            chimePlayer = chimePlayer,
        )
        appUpdateManager = AppUpdateManager(
            appContext = this,
            preferencesRepository = preferencesRepository,
        )
        feedbackClient = FeedbackClient()
        backupManager = BackupManager(
            appContext = this,
            routineRepository = routineRepository,
            preferencesRepository = preferencesRepository,
            reminderScheduler = reminderScheduler,
            timerController = timerController,
        )
    }
}
