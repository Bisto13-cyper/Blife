package com.blife_os.bisto.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunrise and sunset on the device, from latitude and longitude, with the standard NOAA solar
 * approximation. No location permission and no network: both numbers are settings with Cairo's
 * values as the default, and the timezone comes from the phone.
 *
 * Good to a minute or two at mid latitudes. At the poles it returns null, because the sun does not
 * rise or set there and inventing a time would be a lie.
 */
object SunTimes {

    data class Times(val sunrise: LocalTime, val sunset: LocalTime)

    fun of(date: LocalDate, latitudeDegrees: Double, longitudeDegrees: Double, zone: ZoneId = ZoneId.systemDefault()): Times? {
        val latitude = Math.toRadians(latitudeDegrees)
        val dayOfYear = date.dayOfYear.toDouble()
        val gamma = 2 * Math.PI / 365.0 * (dayOfYear - 1)

        val eqTimeMinutes = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma)
            )

        val declination = 0.006918 -
            0.399912 * cos(gamma) + 0.070257 * sin(gamma) -
            0.006758 * cos(2 * gamma) + 0.000907 * sin(2 * gamma) -
            0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)

        val zenith = Math.toRadians(90.833)   // official sunrise: sun's upper limb, with refraction
        val cosHourAngle = (cos(zenith) / (cos(latitude) * cos(declination))) -
            tan(latitude) * tan(declination)
        if (cosHourAngle < -1.0 || cosHourAngle > 1.0) return null
        val hourAngleDegrees = Math.toDegrees(acos(cosHourAngle))

        val offsetMinutes = zone.rules.getOffset(date.atStartOfDay()).totalSeconds / 60.0

        fun toLocal(utcMinutes: Double): LocalTime {
            val local = ((utcMinutes + offsetMinutes) % 1440.0 + 1440.0) % 1440.0
            val whole = local.toInt()
            return LocalTime.of((whole / 60) % 24, whole % 60)
        }

        val sunriseUtc = 720.0 - 4.0 * (longitudeDegrees + hourAngleDegrees) - eqTimeMinutes
        val sunsetUtc = 720.0 - 4.0 * (longitudeDegrees - hourAngleDegrees) - eqTimeMinutes
        return Times(toLocal(sunriseUtc), toLocal(sunsetUtc))
    }

    /** Minute-of-day boundaries for the schedule: sunrise and sunset, with an optional lead. */
    fun slotStarts(
        date: LocalDate,
        latitudeDegrees: Double,
        longitudeDegrees: Double,
        zone: ZoneId,
        leadMinutes: Int = 0
    ): Pair<Int, Int>? {
        val times = of(date, latitudeDegrees, longitudeDegrees, zone) ?: return null
        val sunrise = (times.sunrise.toSecondOfDay() / 60 - leadMinutes).coerceIn(0, 1439)
        val sunset = (times.sunset.toSecondOfDay() / 60 + leadMinutes).coerceIn(0, 1439)
        return sunrise to sunset
    }
}
