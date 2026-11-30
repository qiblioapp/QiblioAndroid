package com.qiblio.app.domain.qibla

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Great-circle direction and distance from a location to the Kaaba (Masjid al-Haram, Makkah). */
object QiblaCalculator {
    const val KAABA_LATITUDE = 21.4225241
    const val KAABA_LONGITUDE = 39.8261818
    private const val EARTH_RADIUS_KM = 6371.0088

    /** Initial bearing in degrees clockwise from true north (0..360). */
    fun bearing(latitude: Double, longitude: Double): Double {
        val phi1 = Math.toRadians(latitude)
        val phi2 = Math.toRadians(KAABA_LATITUDE)
        val deltaLambda = Math.toRadians(KAABA_LONGITUDE - longitude)
        val y = sin(deltaLambda)
        val x = cos(phi1) * tan(phi2) - sin(phi1) * cos(deltaLambda)
        val degrees = Math.toDegrees(atan2(y, x))
        return normalize(degrees)
    }

    /** Haversine distance to the Kaaba in kilometres. */
    fun distanceKm(latitude: Double, longitude: Double): Double {
        val phi1 = Math.toRadians(latitude)
        val phi2 = Math.toRadians(KAABA_LATITUDE)
        val dPhi = Math.toRadians(KAABA_LATITUDE - latitude)
        val dLambda = Math.toRadians(KAABA_LONGITUDE - longitude)
        val a = sin(dPhi / 2) * sin(dPhi / 2) + cos(phi1) * cos(phi2) * sin(dLambda / 2) * sin(dLambda / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    /** Signed smallest difference target - current in degrees (-180..180]. */
    fun signedDelta(current: Double, target: Double): Double {
        var d = normalize(target) - normalize(current)
        if (d > 180) d -= 360
        if (d <= -180) d += 360
        return d
    }

    fun normalize(degrees: Double): Double {
        val r = degrees % 360.0
        return if (r < 0) r + 360.0 else r
    }

    /** Eight-wind compass label index (0 = N, 1 = NE, ... 7 = NW). */
    fun compassPointIndex(degrees: Double): Int = (((normalize(degrees) + 22.5) / 45.0).toInt()) % 8
}
