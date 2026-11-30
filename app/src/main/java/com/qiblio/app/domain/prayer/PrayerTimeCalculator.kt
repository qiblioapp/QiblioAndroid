package com.qiblio.app.domain.prayer

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Astronomical prayer time calculator (fully offline).
 *
 * The solar model follows the well known algorithm used by PrayTimes.org
 * (Hamid Zarrabi-Zadeh), based on the U.S. Naval Observatory approximation of the
 * sun position. Results are produced as instants and converted to the requested
 * [ZoneId], so daylight saving time transitions are handled by java.time.
 */
class PrayerTimeCalculator {

    fun calculate(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zone: ZoneId,
        params: PrayerParams,
        isRamadan: Boolean = false,
    ): PrayerTimes? {
        require(latitude in -90.0..90.0) { "latitude out of range" }
        require(longitude in -180.0..180.0) { "longitude out of range" }

        val computation = Computation(date, latitude, longitude, params)
        val raw = computation.computeTimes(isRamadan) ?: return null

        val method = params.method
        val total = method.adjustments + params.userAdjustments
        val baseUtc = date.atStartOfDay(ZoneOffset.UTC)

        fun toZoned(hoursUtc: Double, prayer: Prayer): ZonedDateTime {
            val exactSeconds = hoursUtc * 3600.0 + method.roundingBiasSeconds[prayer]
            val minutes = (exactSeconds / 60.0).roundToLong() + total[prayer]
            return baseUtc.plusMinutes(minutes).withZoneSameInstant(zone)
        }

        return PrayerTimes(
            date = date,
            zone = zone,
            fajr = toZoned(raw.fajr, Prayer.FAJR),
            sunrise = toZoned(raw.sunrise, Prayer.SUNRISE),
            dhuhr = toZoned(raw.dhuhr, Prayer.DHUHR),
            asr = toZoned(raw.asr, Prayer.ASR),
            maghrib = toZoned(raw.maghrib, Prayer.MAGHRIB),
            isha = toZoned(raw.isha, Prayer.ISHA),
        )
    }

    /** Times in hours (UTC) relative to 00:00 UTC of the requested date. */
    private data class RawTimes(
        val fajr: Double,
        val sunrise: Double,
        val dhuhr: Double,
        val asr: Double,
        val maghrib: Double,
        val isha: Double,
    )

    private class Computation(
        date: LocalDate,
        private val lat: Double,
        private val lng: Double,
        private val params: PrayerParams,
    ) {
        private val jDate: Double = julian(date.year, date.monthValue, date.dayOfMonth) - lng / (15.0 * 24.0)

        /** Sun position at 00:00 UTC of the date, used by methods with [CalculationMethod.dailySolarPosition]. */
        private val dailySun: SunPosition by lazy { sunPosition(julian(date.year, date.monthValue, date.dayOfMonth)) }

        /** Sun position for a local solar time in hours. */
        private fun sun(time: Double): SunPosition =
            if (params.method.dailySolarPosition) dailySun else sunPosition(jDate + time / 24.0)

        fun computeTimes(isRamadan: Boolean): RawTimes? {
            val method = params.method
            val riseSetAngle = 0.833 + 0.0347 * sqrt(params.elevationMeters.coerceAtLeast(0.0))

            // Initial guesses (local solar hours), refined iteratively.
            var fajr = 5.0
            var sunrise = 6.0
            var dhuhr = 12.0
            var asr = 13.0
            var sunset = 18.0
            var maghrib = 18.0
            var isha = 18.0

            repeat(ITERATIONS) {
                fajr = sunAngleTime(method.fajrAngle, fajr, ccw = true)
                sunrise = sunAngleTime(riseSetAngle, sunrise, ccw = true)
                dhuhr = midDay(dhuhr)
                asr = asrTime(params.asrMethod.shadowFactor, asr)
                sunset = sunAngleTime(riseSetAngle, sunset, ccw = false)
                maghrib = if (method.maghribAngle > 0.0) {
                    sunAngleTime(method.maghribAngle, maghrib, ccw = false)
                } else {
                    sunset
                }
                isha = if (method.usesIshaInterval) {
                    sunset
                } else {
                    sunAngleTime(method.ishaAngle, isha, ccw = false)
                }
                // Keep guesses valid for the next iteration even if a value is undefined.
                if (fajr.isNaN()) fajr = 5.0
                if (isha.isNaN()) isha = 18.0
                if (maghrib.isNaN()) maghrib = 18.0
            }

            // Recompute once more to keep NaN information (undefined twilight) for high latitude handling.
            val fajrFinal = sunAngleTime(method.fajrAngle, fajr, ccw = true)
            val ishaFinal = if (method.usesIshaInterval) Double.NaN else sunAngleTime(method.ishaAngle, isha, ccw = false)
            val maghribFinal = if (method.maghribAngle > 0.0) sunAngleTime(method.maghribAngle, maghrib, ccw = false) else sunset

            if (sunrise.isNaN() || sunset.isNaN() || dhuhr.isNaN() || asr.isNaN()) return null

            // Convert local solar hours to UTC hours.
            val shift = -lng / 15.0
            var fajrUtc = fajrFinal + shift
            val sunriseUtc = sunrise + shift
            val dhuhrUtc = dhuhr + shift
            val asrUtc = asr + shift
            val sunsetUtc = sunset + shift
            var maghribUtc = maghribFinal + shift
            var ishaUtc = ishaFinal + shift

            val night = fixHour(sunriseUtc - sunsetUtc)
            val rule = params.highLatitudeRule

            fajrUtc = adjustHighLatitude(fajrUtc, sunriseUtc, method.fajrAngle, night, ccw = true, rule)
            if (method.maghribAngle > 0.0) {
                maghribUtc = adjustHighLatitude(maghribUtc, sunsetUtc, method.maghribAngle, night, ccw = false, rule)
            }
            if (method.usesIshaInterval) {
                val minutes = if (isRamadan && method.ramadanIshaIntervalMinutes > 0) {
                    method.ramadanIshaIntervalMinutes
                } else {
                    method.ishaIntervalMinutes
                }
                ishaUtc = maghribUtc + minutes / 60.0
            } else {
                ishaUtc = adjustHighLatitude(ishaUtc, sunsetUtc, method.ishaAngle, night, ccw = false, rule)
            }

            if (fajrUtc.isNaN() || ishaUtc.isNaN() || maghribUtc.isNaN()) return null

            return RawTimes(
                fajr = fajrUtc,
                sunrise = sunriseUtc,
                dhuhr = dhuhrUtc,
                asr = asrUtc,
                maghrib = maghribUtc,
                isha = ishaUtc,
            )
        }

        private fun adjustHighLatitude(
            time: Double,
            base: Double,
            angle: Double,
            night: Double,
            ccw: Boolean,
            rule: HighLatitudeRule,
        ): Double {
            if (rule == HighLatitudeRule.NONE) return time
            val portion = when (rule) {
                HighLatitudeRule.ANGLE_BASED -> angle / 60.0
                HighLatitudeRule.SEVENTH_OF_NIGHT -> 1.0 / 7.0
                HighLatitudeRule.MIDDLE_OF_NIGHT -> 0.5
                HighLatitudeRule.NONE -> 0.0
            } * night
            val diff = if (ccw) fixHour(base - time) else fixHour(time - base)
            return if (time.isNaN() || diff > portion) {
                base + if (ccw) -portion else portion
            } else {
                time
            }
        }

        private fun midDay(time: Double): Double {
            val eqt = sun(time).equation
            return fixHour(12.0 - eqt)
        }

        private fun sunAngleTime(angle: Double, time: Double, ccw: Boolean): Double {
            val decl = sun(time).declination
            val noon = midDay(time)
            val cosT = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            if (cosT.isNaN() || cosT < -1.0 || cosT > 1.0) return Double.NaN
            val t = darccos(cosT) / 15.0
            return noon + if (ccw) -t else t
        }

        private fun asrTime(factor: Int, time: Double): Double {
            val decl = sun(time).declination
            val angle = -darccot(factor + dtan(abs(lat - decl)))
            return sunAngleTime(angle, time, ccw = false)
        }
    }

    private data class SunPosition(val declination: Double, val equation: Double)

    companion object {
        private const val ITERATIONS = 2

        private fun julian(year: Int, month: Int, day: Int): Double {
            var y = year
            var m = month
            if (m <= 2) {
                y -= 1
                m += 12
            }
            val a = floor(y / 100.0)
            val b = 2 - a + floor(a / 4.0)
            return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
        }

        private fun sunPosition(jd: Double): SunPosition {
            val d = jd - 2451545.0
            val g = fixAngle(357.529 + 0.98560028 * d)
            val q = fixAngle(280.459 + 0.98564736 * d)
            val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
            val e = 23.439 - 0.00000036 * d
            val ra = darctan2(dcos(e) * dsin(l), dcos(l)) / 15.0
            val eqt = q / 15.0 - fixHour(ra)
            val decl = darcsin(dsin(e) * dsin(l))
            return SunPosition(declination = decl, equation = eqt)
        }

        private fun dsin(d: Double) = sin(Math.toRadians(d))
        private fun dcos(d: Double) = cos(Math.toRadians(d))
        private fun dtan(d: Double) = tan(Math.toRadians(d))
        private fun darcsin(x: Double) = Math.toDegrees(asin(x))
        private fun darccos(x: Double) = Math.toDegrees(acos(x))
        private fun darctan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
        private fun darccot(x: Double) = Math.toDegrees(atan(1.0 / x))

        private fun fixAngle(a: Double) = fix(a, 360.0)
        private fun fixHour(h: Double) = fix(h, 24.0)
        private fun fix(a: Double, b: Double): Double {
            if (a.isNaN()) return a
            val r = a - b * floor(a / b)
            return if (r < 0) r + b else r
        }
    }
}
