package com.qiblio.app.domain.qibla

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Detects an unsteady compass: keeps the last [window] raw headings and reports their circular
 * spread (circular standard deviation, in degrees). A hand-held phone that is held still shows a
 * spread of a few degrees; nearby metal, magnets or a moving phone push it well above 10°.
 */
class HeadingStability(private val window: Int = 25) {
    private val sines = ArrayDeque<Double>()
    private val cosines = ArrayDeque<Double>()

    fun add(headingDegrees: Double) {
        val r = Math.toRadians(headingDegrees)
        sines.addLast(sin(r))
        cosines.addLast(cos(r))
        while (sines.size > window) {
            sines.removeFirst()
            cosines.removeFirst()
        }
    }

    fun clear() {
        sines.clear()
        cosines.clear()
    }

    /** Circular standard deviation in degrees, or null until the window is full. */
    fun spreadDegrees(): Double? {
        if (sines.size < window) return null
        val s = sines.sum() / sines.size
        val c = cosines.sum() / cosines.size
        val r = sqrt(s * s + c * c).coerceIn(1e-12, 1.0)
        return Math.toDegrees(sqrt(-2.0 * ln(r)))
    }

    fun isUnstable(thresholdDegrees: Double = UNSTABLE_SPREAD_DEGREES): Boolean =
        spreadDegrees()?.let { it > thresholdDegrees } ?: false

    /** Mean of the stored headings in degrees (0..360), or null when empty. */
    fun meanDegrees(): Double? {
        if (sines.isEmpty()) return null
        return (Math.toDegrees(atan2(sines.sum(), cosines.sum())) + 360.0) % 360.0
    }

    companion object {
        const val UNSTABLE_SPREAD_DEGREES = 10.0
    }
}

/** Compares the measured magnetic field with the Earth's field expected at the location. */
object MagneticInterference {
    /** Relative deviation that is treated as interference (metal, magnets, electronics, car). */
    const val TOLERANCE = 0.30

    fun magnitude(x: Float, y: Float, z: Float): Double = sqrt((x * x + y * y + z * z).toDouble())

    /**
     * @param measuredMicroTesla magnitude of the magnetometer vector (µT)
     * @param expectedMicroTesla Earth field strength at the location (android GeomagneticField gives nT; divide by 1000)
     */
    fun isDisturbed(measuredMicroTesla: Double, expectedMicroTesla: Double): Boolean {
        if (expectedMicroTesla <= 0.0 || measuredMicroTesla.isNaN()) return false
        return abs(measuredMicroTesla - expectedMicroTesla) / expectedMicroTesla > TOLERANCE
    }
}
