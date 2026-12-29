package com.petitmatin.app.reminder

import com.petitmatin.app.data.local.RoutineEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPolicyTest {

    private fun routine(
        id: Long,
        reminderEnabled: Boolean,
        hour: Int = 7,
        minute: Int = 30,
        daysMask: Int = 31,
    ) = RoutineEntity(
        id = id,
        name = "Routine $id",
        emoji = "☀️",
        reminderEnabled = reminderEnabled,
        reminderHour = hour,
        reminderMinute = minute,
        reminderDaysMask = daysMask,
    )

    @Test
    fun classifiesIntentActionsIncludingLegacyNullAction() {
        assertEquals(ReminderIntentKind.TRIGGER_REGULAR, ReminderPolicy.classifyIntentAction(null))
        assertEquals(
            ReminderIntentKind.TRIGGER_REGULAR,
            ReminderPolicy.classifyIntentAction(ReminderPolicy.ACTION_TRIGGER_REMINDER),
        )
        assertEquals(
            ReminderIntentKind.TRIGGER_SNOOZE,
            ReminderPolicy.classifyIntentAction(ReminderPolicy.ACTION_TRIGGER_SNOOZE),
        )
        assertEquals(
            ReminderIntentKind.SNOOZE_REQUEST,
            ReminderPolicy.classifyIntentAction(ReminderPolicy.ACTION_SNOOZE_REMINDER),
        )
        assertEquals(
            ReminderIntentKind.UNKNOWN,
            ReminderPolicy.classifyIntentAction("com.example.UNRELATED"),
        )
    }

    @Test
    fun snoozeRequestDismissesNotificationAndSchedulesOneShotSnoozeWithoutTouchingRegularSchedule() {
        val decision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.SNOOZE_REQUEST,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = false,
        )

        assertTrue(decision.dismissCurrentNotification)
        assertTrue(decision.scheduleSnoozeAlarm)
        assertFalse(decision.rescheduleRegularAlarm)
        assertFalse(decision.showNotification)
        assertFalse(decision.cancelRoutineAlarms)
    }

    @Test
    fun snoozeRequestDoesNotScheduleWhenVacationModeIsActiveOrRoutineDisabled() {
        val pausedDecision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.SNOOZE_REQUEST,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = true,
        )
        assertTrue(pausedDecision.dismissCurrentNotification)
        assertFalse(pausedDecision.scheduleSnoozeAlarm)

        val disabledDecision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.SNOOZE_REQUEST,
            routineExists = true,
            routineReminderEnabled = false,
            remindersPaused = false,
        )
        assertTrue(disabledDecision.dismissCurrentNotification)
        assertFalse(disabledDecision.scheduleSnoozeAlarm)

        val deletedDecision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.SNOOZE_REQUEST,
            routineExists = false,
            routineReminderEnabled = false,
            remindersPaused = false,
        )
        assertTrue(deletedDecision.dismissCurrentNotification)
        assertFalse(deletedDecision.scheduleSnoozeAlarm)
    }

    @Test
    fun snoozeTriggerShowsSnoozedNotificationWithoutModifyingRegularSchedule() {
        val decision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.TRIGGER_SNOOZE,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = false,
        )

        assertTrue(decision.showNotification)
        assertTrue(decision.notificationIsSnoozed)
        assertFalse(decision.rescheduleRegularAlarm)
        assertFalse(decision.scheduleSnoozeAlarm)
        assertFalse(decision.cancelRoutineAlarms)
    }

    @Test
    fun regularTriggerShowsNotificationAndReschedulesWhenActiveAndNotPaused() {
        val decision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.TRIGGER_REGULAR,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = false,
        )

        assertTrue(decision.showNotification)
        assertFalse(decision.notificationIsSnoozed)
        assertTrue(decision.rescheduleRegularAlarm)
        assertFalse(decision.cancelRoutineAlarms)
    }

    @Test
    fun vacationModeSuppressesBothRegularAndSnoozeTriggers() {
        val regularDecision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.TRIGGER_REGULAR,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = true,
        )
        assertFalse(regularDecision.showNotification)
        assertFalse(regularDecision.rescheduleRegularAlarm)
        assertTrue(regularDecision.cancelRoutineAlarms)

        val snoozeDecision = ReminderPolicy.decideOnReceive(
            kind = ReminderIntentKind.TRIGGER_SNOOZE,
            routineExists = true,
            routineReminderEnabled = true,
            remindersPaused = true,
        )
        assertFalse(snoozeDecision.showNotification)
        assertFalse(snoozeDecision.rescheduleRegularAlarm)
        assertTrue(snoozeDecision.cancelRoutineAlarms)
    }

    @Test
    fun syncPlanCancelsAllWhenPausedAndReschedulesOnlyEnabledWhenResumed() {
        val routines = listOf(
            routine(id = 1L, reminderEnabled = true, hour = 7, minute = 0),
            routine(id = 2L, reminderEnabled = false, hour = 12, minute = 30),
            routine(id = 3L, reminderEnabled = true, hour = 21, minute = 15),
        )

        val pausedPlan = ReminderPolicy.computeSyncPlan(routines, remindersPaused = true)
        assertTrue(pausedPlan.toSchedule.isEmpty())
        assertEquals(listOf(1L, 2L, 3L), pausedPlan.toCancelIds)

        val resumedPlan = ReminderPolicy.computeSyncPlan(routines, remindersPaused = false)
        assertEquals(listOf(1L, 3L), resumedPlan.toSchedule.map { it.id })
        assertEquals(listOf(2L), resumedPlan.toCancelIds)
        // Original schedules are untouched
        assertEquals(7, resumedPlan.toSchedule[0].reminderHour)
        assertEquals(21, resumedPlan.toSchedule[1].reminderHour)
    }

    @Test
    fun shouldScheduleRoutineRespectsBothRoutineFlagAndVacationMode() {
        val enabled = routine(id = 1L, reminderEnabled = true)
        val disabled = routine(id = 2L, reminderEnabled = false)

        assertTrue(ReminderPolicy.shouldScheduleRoutine(enabled, remindersPaused = false))
        assertFalse(ReminderPolicy.shouldScheduleRoutine(enabled, remindersPaused = true))
        assertFalse(ReminderPolicy.shouldScheduleRoutine(disabled, remindersPaused = false))
        assertFalse(ReminderPolicy.shouldScheduleRoutine(disabled, remindersPaused = true))
    }
}
