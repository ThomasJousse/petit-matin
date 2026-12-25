package com.petitmatin.app.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Calcul astronomique hors-ligne (formule NOAA) de l'heure du coucher du soleil,
 * sans aucune permission GPS ni appel réseau.
 * Par défaut centré sur la France métropolitaine (48.8566° N, 2.3522° E).
 */
object SunTimesCalculator {
    private const val DEFAULT_LATITUDE = 48.8566
    private const val DEFAULT_LONGITUDE = 2.3522
    private const val SUNSET_ZENITH_DEG = 90.833
    private const val MORNING_CUTOFF_HOUR = 5

    fun sunsetLocalTime(
        date: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        latitude: Double = DEFAULT_LATITUDE,
        longitude: Double = DEFAULT_LONGITUDE,
    ): LocalTime {
        val dayOfYear = date.dayOfYear
        val gamma = (2.0 * Math.PI / 365.0) * (dayOfYear - 1)

        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )

        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val latRad = Math.toRadians(latitude)
        val zenithRad = Math.toRadians(SUNSET_ZENITH_DEG)
        val cosHa = ((cos(zenithRad) / (cos(latRad) * cos(decl))) - tan(latRad) * tan(decl))
            .coerceIn(-1.0, 1.0)
        val haDeg = Math.toDegrees(acos(cosHa))

        val sunsetUtcMinutes = 720.0 - 4.0 * (longitude - haDeg) - eqTime
        val offsetMinutes = zoneId.rules.getOffset(date.atTime(12, 0)).totalSeconds / 60.0
        val localTotalMinutes = ((sunsetUtcMinutes + offsetMinutes).roundToInt())
            .coerceIn(0, 23 * 60 + 59)

        return LocalTime.of(localTotalMinutes / 60, localTotalMinutes % 60)
    }

    /**
     * Retourne vrai après le coucher du soleil (jusqu'à 5h du matin) afin d'afficher
     * la Petite Lune le soir et la nuit, puis le Petit Soleil dès le matin.
     */
    fun isMoonTime(
        now: ZonedDateTime = ZonedDateTime.now(),
        latitude: Double = DEFAULT_LATITUDE,
        longitude: Double = DEFAULT_LONGITUDE,
    ): Boolean {
        val currentTime = now.toLocalTime()
        if (currentTime.hour < MORNING_CUTOFF_HOUR) return true
        val sunset = sunsetLocalTime(
            date = now.toLocalDate(),
            zoneId = now.zone,
            latitude = latitude,
            longitude = longitude,
        )
        return !currentTime.isBefore(sunset)
    }
}
