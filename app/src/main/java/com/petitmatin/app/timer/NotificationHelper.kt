package com.petitmatin.app.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.petitmatin.app.MainActivity
import com.petitmatin.app.R
import com.petitmatin.app.reminder.ReminderPolicy
import com.petitmatin.app.reminder.ReminderReceiver
import com.petitmatin.app.reminder.ReminderTimeCalculator
import com.petitmatin.app.util.TimeFormatters

object NotificationHelper {
    const val CHANNEL_TIMER = "petit_matin_timer"
    const val CHANNEL_STEP_DONE = "petit_matin_step_done"
    const val CHANNEL_REMINDER = "petit_matin_reminder"

    const val TIMER_NOTIFICATION_ID = 1001
    const val STEP_DONE_NOTIFICATION_ID = 1002
    const val REMINDER_NOTIFICATION_BASE_ID = 2000
    private const val REMINDER_SNOOZE_ACTION_BASE_ID = 5000

    const val EXTRA_OPEN_TIMER = "extra_open_timer"
    const val EXTRA_START_ROUTINE_ID = "extra_start_routine_id"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            "Routine en cours",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Affiche le chronomètre de ta routine en arrière-plan"
            setShowBadge(false)
        }

        val stepDoneChannel = NotificationChannel(
            CHANNEL_STEP_DONE,
            "Fin d'étape",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Prévient doucement quand une étape est terminée"
            setSound(null, null) // Sound is handled cleanly by ChimePlayer
            enableVibration(false)
        }

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDER,
            "Rappels de routine",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Rappels programmés pour démarrer tes routines"
        }

        manager.createNotificationChannel(timerChannel)
        manager.createNotificationChannel(stepDoneChannel)
        manager.createNotificationChannel(reminderChannel)
    }

    fun buildTimerNotification(context: Context, state: TimerSessionState): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TIMER, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val step = state.currentStep
        val stepTitle = if (step != null) "${step.emoji} ${step.title}" else state.routineName
        val endTime = TimeFormatters.formatEstimatedEndTime(
            nowMillis = System.currentTimeMillis(),
            remainingSeconds = state.totalRemainingRoutineSeconds,
        )

        val contentText = when (state.status) {
            StepStatus.WAITING_NEXT -> "Terminé ! Touche « Suivant » • Fin estimée $endTime"
            StepStatus.PAUSED -> "En pause (${TimeFormatters.formatCountdown(state.remainingSeconds)}) • Fin estimée $endTime"
            else -> "${TimeFormatters.formatCountdown(state.remainingSeconds)} restantes • Fin estimée $endTime"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle(stepTitle)
            .setContentText(contentText)
            .setSubText("${state.routineEmoji} ${state.routineName} • ${state.currentIndex + 1}/${state.steps.size}")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (state.status == StepStatus.RUNNING || state.status == StepStatus.PAUSED) {
            val toggleIntent = Intent(context, RoutineTimerService::class.java).apply {
                action = RoutineTimerService.ACTION_TOGGLE_PAUSE
            }
            val togglePending = PendingIntent.getService(
                context,
                1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val label = if (state.status == StepStatus.PAUSED) "Reprendre" else "Pause"
            builder.addAction(0, label, togglePending)
        }

        val nextIntent = Intent(context, RoutineTimerService::class.java).apply {
            action = RoutineTimerService.ACTION_NEXT_STEP
        }
        val nextPending = PendingIntent.getService(
            context,
            2,
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val nextLabel = if (state.nextStep == null) "Terminer" else "Suivant"
        builder.addAction(0, nextLabel, nextPending)

        return builder.build()
    }

    fun showStepFinishedAlert(context: Context, state: TimerSessionState) {
        ensureChannels(context)
        val step = state.currentStep ?: return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TIMER, true)
        }
        val openPending = PendingIntent.getActivity(
            context,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val nextText = state.nextStep?.let { "À suivre : ${it.emoji} ${it.title}" }
            ?: "C'était la dernière étape ✨"

        val notification = NotificationCompat.Builder(context, CHANNEL_STEP_DONE)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle("${step.emoji} ${step.title} — terminé")
            .setContentText(nextText)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(STEP_DONE_NOTIFICATION_ID, notification)
    }

    fun cancelStepFinishedAlert(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(STEP_DONE_NOTIFICATION_ID)
    }

    fun showMorningReminder(
        context: Context,
        routineId: Long,
        routineName: String,
        routineEmoji: String,
        isSnoozed: Boolean = false,
    ) {
        ensureChannels(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_START_ROUTINE_ID, routineId)
        }
        val pending = PendingIntent.getActivity(
            context,
            (REMINDER_NOTIFICATION_BASE_ID + routineId.toInt()),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderPolicy.ACTION_SNOOZE_REMINDER
            putExtra(ReminderReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_NAME, routineName)
            putExtra(ReminderReceiver.EXTRA_ROUTINE_EMOJI, routineEmoji)
            putExtra(ReminderReceiver.EXTRA_SNOOZE_MINUTES, ReminderTimeCalculator.DEFAULT_SNOOZE_MINUTES)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            (REMINDER_SNOOZE_ACTION_BASE_ID + routineId.toInt()),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isSnoozed) {
            "$routineEmoji Rappel reporté : « $routineName »"
        } else {
            "$routineEmoji C'est l'heure de « $routineName »"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_stat_sun)
            .setContentTitle(title)
            .setContentText("Touche pour démarrer ta routine en douceur.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .addAction(0, "Dans 15 min", snoozePending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(REMINDER_NOTIFICATION_BASE_ID + routineId.toInt(), notification)
    }

    fun cancelMorningReminder(context: Context, routineId: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(REMINDER_NOTIFICATION_BASE_ID + routineId.toInt())
    }
}
