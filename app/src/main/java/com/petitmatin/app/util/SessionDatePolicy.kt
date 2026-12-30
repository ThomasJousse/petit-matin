package com.petitmatin.app.util

import com.petitmatin.app.data.local.RoutineMoment
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Pure business logic for resolving the logical day ("completedDate") of a routine session.
 *
 * Between midnight (00:00) and 04:59 (matching [SunTimesCalculator.MORNING_CUTOFF_HOUR]),
 * Cocon still considers the user to be in the evening of the previous day:
 * - An [RoutineMoment.EVENING] routine completed during this late-night window automatically
 *   counts for yesterday's evening so tonight's upcoming evening routine stays fresh.
 * - [RoutineMoment.MORNING], [RoutineMoment.DAY], and [RoutineMoment.ANYTIME] routines default
 *   to the current calendar date, while still allowing a 1-tap switch to yesterday evening
 *   during the late-night window.
 */
object SessionDatePolicy {
    const val LATE_NIGHT_CUTOFF_HOUR = SunTimesCalculator.MORNING_CUTOFF_HOUR

    fun isLateNightWindow(time: LocalTime): Boolean = time.hour < LATE_NIGHT_CUTOFF_HOUR

    fun isLateNightWindow(dateTime: LocalDateTime = LocalDateTime.now()): Boolean =
        isLateNightWindow(dateTime.toLocalTime())

    /**
     * Returns the default logical date for recording a routine completed at [now].
     */
    fun defaultCompletionDate(
        moment: RoutineMoment,
        now: LocalDateTime = LocalDateTime.now(),
    ): LocalDate {
        val calendarDate = now.toLocalDate()
        return if (moment == RoutineMoment.EVENING && isLateNightWindow(now.toLocalTime())) {
            calendarDate.minusDays(1)
        } else {
            calendarDate
        }
    }

    /**
     * Returns the logical date used on the Home screen to check whether a routine
     * has already been completed for its active day/evening cycle.
     */
    fun activeDateForHomeStatus(
        moment: RoutineMoment,
        now: LocalDateTime = LocalDateTime.now(),
    ): LocalDate = defaultCompletionDate(moment, now)

    /**
     * Returns true if [routineId] has at least one completion log recorded for its active cycle.
     */
    fun isCompletedForActiveCycle(
        routineId: Long,
        moment: RoutineMoment,
        completedDatesByRoutineId: Map<Long, Set<String>>,
        now: LocalDateTime = LocalDateTime.now(),
    ): Boolean {
        val targetDateKey = activeDateForHomeStatus(moment, now)
            .format(DateTimeFormatter.ISO_LOCAL_DATE)
        return targetDateKey in completedDatesByRoutineId[routineId].orEmpty()
    }

    /**
     * Returns true when [targetDate] is valid for a completion log (today or in the past).
     */
    fun isValidCompletionDate(
        targetDate: LocalDate,
        today: LocalDate = LocalDate.now(),
    ): Boolean = !targetDate.isAfter(today)
}
