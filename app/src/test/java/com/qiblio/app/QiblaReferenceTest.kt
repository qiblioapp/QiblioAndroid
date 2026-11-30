package com.qiblio.app

import com.qiblio.app.domain.qibla.HeadingStability
import com.qiblio.app.domain.qibla.MagneticInterference
import com.qiblio.app.domain.qibla.QiblaCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Qibla direction checked against an independent implementation (3-D unit-vector method, not the
 * atan2 formula used by the app) for cities on every continent, including the far north and south
 * and a place 340 km from the Kaaba. Kaaba: 21.4225241 N, 39.8261818 E.
 */
class QiblaReferenceTest {

    private val references = listOf(
        Triple("Istanbul", 41.0082 to 28.9784, 151.62 to 2405.0),
        Triple("Ankara", 39.9334 to 32.8597, 160.17 to 2162.0),
        Triple("Berlin", 52.52 to 13.405, 136.68 to 4130.0),
        Triple("Tokyo", 35.6762 to 139.6503, 293.00 to 9472.0),
        Triple("Sydney", -33.8688 to 151.2093, 277.50 to 13236.0),
        Triple("CapeTown", -33.9249 to 18.4241, 23.35 to 6558.0),
        Triple("LosAngeles", 34.0522 to -118.2437, 23.86 to 13424.0),
        Triple("Medina", 24.4672 to 39.6111, 176.24 to 339.0),
        Triple("Moscow", 55.7558 to 37.6173, 176.36 to 3822.0),
        Triple("RioDeJaneiro", -22.9068 to -43.1729, 67.61 to 10247.0),
        Triple("Reykjavik", 64.1466 to -21.9426, 106.12 to 6518.0),
        Triple("Wellington", -41.2865 to 174.7762, 256.39 to 15270.0),
    )

    @Test
    fun bearingAndDistanceMatchIndependentReference() {
        for ((name, position, expected) in references) {
            val (lat, lng) = position
            assertEquals("$name bearing", expected.first, QiblaCalculator.bearing(lat, lng), 0.05)
            // Distances differ only by the Earth radius convention (mean radius 6371 km): allow 0.5 %.
            assertEquals("$name distance", expected.second, QiblaCalculator.distanceKm(lat, lng), expected.second * 0.005)
        }
    }

    @Test
    fun kaabaCoordinatesAreTheMasjidAlHaram() {
        assertEquals(21.4225, QiblaCalculator.KAABA_LATITUDE, 0.0005)
        assertEquals(39.8262, QiblaCalculator.KAABA_LONGITUDE, 0.0005)
    }

    @Test
    fun steadyHeadingIsStableAndShakyHeadingIsNot() {
        val steady = HeadingStability(window = 20)
        assertNull("needs a full window", steady.spreadDegrees())
        repeat(20) { i -> steady.add(150.0 + (i % 3 - 1) * 1.5) }
        assertFalse(steady.isUnstable())
        assertTrue(steady.spreadDegrees()!! < 3.0)

        val shaky = HeadingStability(window = 20)
        repeat(20) { i -> shaky.add(if (i % 2 == 0) 120.0 else 175.0) }
        assertTrue(shaky.isUnstable())

        // Headings either side of north must not look like a 360° spread.
        val north = HeadingStability(window = 10)
        repeat(10) { i -> north.add(if (i % 2 == 0) 358.0 else 2.0) }
        assertFalse(north.isUnstable())
        assertEquals(0.0, (north.meanDegrees()!! + 180.0) % 360.0 - 180.0, 0.5)
    }

    @Test
    fun magneticInterferenceUsesThirtyPercentTolerance() {
        // Earth's field in Türkiye is about 47 µT.
        assertFalse(MagneticInterference.isDisturbed(45.0, 47.0))
        assertFalse(MagneticInterference.isDisturbed(58.0, 47.0))
        assertTrue(MagneticInterference.isDisturbed(75.0, 47.0))
        assertTrue(MagneticInterference.isDisturbed(20.0, 47.0))
        assertFalse("unknown expected field never warns", MagneticInterference.isDisturbed(200.0, 0.0))
        assertEquals(5.0, MagneticInterference.magnitude(3f, 4f, 0f), 1e-9)
    }
}
