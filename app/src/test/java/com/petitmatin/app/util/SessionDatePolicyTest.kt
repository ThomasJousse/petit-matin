package com.petitmatin.app.util

import com.petitmatin.app.data.local.RoutineMoment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class SessionDatePolicyTest {

    @Test
    fun detectsLateNightWindowBoundariesAroundFiveAm() {
        assertTrue(SessionDatePolicy.isLateNightWindow(LocalTime.of(0, 0)))
        assertTrue(SessionDatePolicy.isLateNightWindow(LocalTime.of(0, 30)))
        assertTrue(SessionDatePolicy.isLateNightWindow(LocalTime.of(4, 59)))

        assertFalse(SessionDatePolicy.isLateNightWindow(LocalTime.of(5, 0)))
        assertFalse(SessionDatePolicy.isLateNightWindow(LocalTime.of(12, 0)))
        assertFalse(SessionDatePolicy.isLateNightWindow(LocalTime.of(23, 59)))
    }

    @Test
    fun eveningRoutineAfterMidnightDefaultsToYesterdayUntilFiveAm() {
        val dec29 = LocalDate.of(2026, 12, 29)
        val dec30 = LocalDate.of(2026, 12, 30)

        assertEquals(
            dec29,
            SessionDatePolicy.defaultCompletionDate(
                moment = RoutineMoment.EVENING,
                now = LocalDateTime.of(dec30, LocalTime.of(0, 0)),
            ),
        )
        assertEquals(
            dec29,
            SessionDatePolicy.defaultCompletionDate(
                moment = RoutineMoment.EVENING,
                now = LocalDateTime.of(dec30, LocalTime.of(0, 30)),
            ),
        )
        assertEquals(
            dec29,
            SessionDatePolicy.defaultCompletionDate(
                moment = RoutineMoment.EVENING,
                now = LocalDateTime.of(dec30, LocalTime.of(4, 59)),
            ),
        )
        assertEquals(
            dec30,
            SessionDatePolicy.defaultCompletionDate(
                moment = RoutineMoment.EVENING,
                now = LocalDateTime.of(dec30, LocalTime.of(5, 0)),
            ),
        )
        assertEquals(
            dec30,
            SessionDatePolicy.defaultCompletionDate(
                moment = RoutineMoment.EVENING,
                now = LocalDateTime.of(dec30, LocalTime.of(22, 15)),
            ),
        )
    }

    @Test
    fun morningDayAndAnytimeRoutinesStayOnCalendarDateEvenBeforeFiveAm() {
        val dec30 = LocalDate.of(2026, 12, 30)
        val lateNight = LocalDateTime.of(dec30, LocalTime.of(0, 30))
        val earlyMorning = LocalDateTime.of(dec30, LocalTime.of(4, 30))

        assertEquals(dec30, SessionDatePolicy.defaultCompletionDate(RoutineMoment.MORNING, earlyMorning))
        assertEquals(dec30, SessionDatePolicy.defaultCompletionDate(RoutineMoment.DAY, lateNight))
        assertEquals(dec30, SessionDatePolicy.defaultCompletionDate(RoutineMoment.ANYTIME, lateNight))
    }

    @Test
    fun homeCompletionBadgeShowsDuringLateNightThenClearsAtFiveAmForNextEvening() {
        val dec30 = LocalDate.of(2026, 12, 30)
        val eveningRoutineId = 2L
        val morningRoutineId = 1L
        val logsByRoutine = mapOf(
            eveningRoutineId to setOf("2026-12-29"),
            morningRoutineId to setOf("2026-12-29"),
        )

        // At 00:45 right after finishing evening routine -> still shown as done for this evening
        assertTrue(
            SessionDatePolicy.isCompletedForActiveCycle(
                routineId = eveningRoutineId,
                moment = RoutineMoment.EVENING,
                completedDatesByRoutineId = logsByRoutine,
                now = LocalDateTime.of(dec30, LocalTime.of(0, 45)),
            ),
        )

        // At 05:00 and at 21:00 on Dec 30 -> cleared so tonight's evening routine is fresh!
        assertFalse(
            SessionDatePolicy.isCompletedForActiveCycle(
                routineId = eveningRoutineId,
                moment = RoutineMoment.EVENING,
                completedDatesByRoutineId = logsByRoutine,
                now = LocalDateTime.of(dec30, LocalTime.of(5, 0)),
            ),
        )
        assertFalse(
            SessionDatePolicy.isCompletedForActiveCycle(
                routineId = eveningRoutineId,
                moment = RoutineMoment.EVENING,
                completedDatesByRoutineId = logsByRoutine,
                now = LocalDateTime.of(dec30, LocalTime.of(21, 0)),
            ),
        )

        // Early morning routine at 04:30 on Dec 30 does NOT carry over Dec 29's completion
        assertFalse(
            SessionDatePolicy.isCompletedForActiveCycle(
                routineId = morningRoutineId,
                moment = RoutineMoment.MORNING,
                completedDatesByRoutineId = logsByRoutine,
                now = LocalDateTime.of(dec30, LocalTime.of(4, 30)),
            ),
        )
    }

    @Test
    fun rejectsFutureDatesForCompletionLogs() {
        val today = LocalDate.of(2026, 12, 30)
        assertTrue(SessionDatePolicy.isValidCompletionDate(today, today))
        assertTrue(SessionDatePolicy.isValidCompletionDate(today.minusDays(1), today))
        assertTrue(SessionDatePolicy.isValidCompletionDate(today.minusDays(30), today))
        assertFalse(SessionDatePolicy.isValidCompletionDate(today.plusDays(1), today))
    }
}
