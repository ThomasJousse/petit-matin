package com.petitmatin.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {
    private val endTimeFormatter = DateTimeFormatter.ofPattern("HH'h'mm", Locale.FRANCE)

    fun formatCountdown(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            String.format(Locale.FRANCE, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.FRANCE, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatDurationShort(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours} h ${minutes} min"
            hours > 0 -> "${hours} h"
            minutes > 0 && seconds > 0 -> "${minutes} min ${seconds} s"
            minutes > 0 -> "${minutes} min"
            else -> "${seconds} s"
        }
    }

    fun formatEstimatedEndTime(
        nowMillis: Long,
        remainingSeconds: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val endInstant = Instant.ofEpochMilli(nowMillis).plusSeconds(remainingSeconds.coerceAtLeast(0).toLong())
        return endInstant.atZone(zoneId).format(endTimeFormatter)
    }

    fun formatClockTime(hour: Int, minute: Int): String {
        return String.format(Locale.FRANCE, "%02dh%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
    }

    fun formatDaysMask(mask: Int): String {
        val labels = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
        return when (mask and 0b1111111) {
            0 -> "Aucun jour"
            0b1111111 -> "Tous les jours"
            0b0011111 -> "Lun – Ven"
            0b1100000 -> "Week-end"
            else -> labels.filterIndexed { index, _ -> (mask and (1 shl index)) != 0 }
                .joinToString(", ")
        }
    }
}
