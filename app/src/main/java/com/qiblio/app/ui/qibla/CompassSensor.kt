package com.qiblio.app.ui.qibla

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.qiblio.app.domain.qibla.HeadingStability
import com.qiblio.app.domain.qibla.MagneticInterference
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Device heading (degrees from TRUE north) using the rotation-vector sensor, falling back to
 * accelerometer + magnetometer. Magnetic declination is corrected with [GeomagneticField].
 */
class CompassSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    val isAvailable: Boolean = rotationSensor != null || (accelerometer != null && magnetometer != null)

    private val gravity = FloatArray(3)
    private val geomagnetic = FloatArray(3)
    private var hasGravity = false
    private var hasMagnetic = false
    private val rotationMatrix = FloatArray(9)
    private val remapped = FloatArray(9)
    private val orientation = FloatArray(3)
    private var smoothSin = 0.0
    private var smoothCos = 1.0
    private var initialized = false
    private var declination = 0f
    private var displayRotation = Surface.ROTATION_0

    /** Last reported magnetometer accuracy (SensorManager.SENSOR_STATUS_*). */
    var accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH
        private set

    var listener: ((CompassReading) -> Unit)? = null

    /** Magnetic declination (degrees, east positive) applied to turn magnetic north into true north. */
    val declinationDegrees: Float get() = declination

    private val stability = HeadingStability()
    private var expectedFieldMicroTesla = 0.0
    private var disturbedSamples = 0
    private var interference = false

    fun start(latitude: Double, longitude: Double, rotation: Int) {
        displayRotation = rotation
        val field = GeomagneticField(latitude.toFloat(), longitude.toFloat(), 0f, System.currentTimeMillis())
        declination = field.declination
        expectedFieldMicroTesla = field.fieldStrength / 1000.0
        initialized = false
        stability.clear()
        disturbedSamples = 0
        interference = false
        if (rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            // Registered only to learn the calibration status of the magnetometer.
            magnetometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        } else {
            accelerometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            magnetometer?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                publish()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                lowPass(event.values, gravity)
                hasGravity = true
                if (rotationSensor == null) computeFromRaw()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                accuracy = event.accuracy
                trackInterference(event.values)
                lowPass(event.values, geomagnetic)
                hasMagnetic = true
                if (rotationSensor == null) computeFromRaw()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) this.accuracy = accuracy
    }

    /** Interference is reported only after several consecutive disturbed samples, and cleared the same way. */
    private fun trackInterference(values: FloatArray) {
        val measured = MagneticInterference.magnitude(values[0], values[1], values[2])
        val disturbed = MagneticInterference.isDisturbed(measured, expectedFieldMicroTesla)
        disturbedSamples = if (disturbed) (disturbedSamples + 1).coerceAtMost(INTERFERENCE_SAMPLES) else (disturbedSamples - 1).coerceAtLeast(0)
        if (disturbedSamples >= INTERFERENCE_SAMPLES) interference = true
        if (disturbedSamples == 0) interference = false
    }

    private fun computeFromRaw() {
        if (!hasGravity || !hasMagnetic) return
        if (SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) publish()
    }

    private fun publish() {
        when (displayRotation) {
            Surface.ROTATION_90 -> SensorManager.remapCoordinateSystem(rotationMatrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, remapped)
            Surface.ROTATION_180 -> SensorManager.remapCoordinateSystem(rotationMatrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, remapped)
            Surface.ROTATION_270 -> SensorManager.remapCoordinateSystem(rotationMatrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, remapped)
            else -> rotationMatrix.copyInto(remapped)
        }
        SensorManager.getOrientation(remapped, orientation)
        val magneticHeading = Math.toDegrees(orientation[0].toDouble())
        val trueHeading = Math.toRadians(magneticHeading + declination)
        stability.add(Math.toDegrees(trueHeading))
        if (!initialized) {
            smoothSin = sin(trueHeading)
            smoothCos = cos(trueHeading)
            initialized = true
        } else {
            smoothSin = smoothSin * (1 - SMOOTHING) + sin(trueHeading) * SMOOTHING
            smoothCos = smoothCos * (1 - SMOOTHING) + cos(trueHeading) * SMOOTHING
        }
        val heading = (Math.toDegrees(atan2(smoothSin, smoothCos)) + 360.0) % 360.0
        listener?.invoke(CompassReading(heading.toFloat(), accuracy, stability.isUnstable(), interference))
    }

    private fun lowPass(input: FloatArray, output: FloatArray) {
        for (i in 0 until 3) output[i] = output[i] + LOW_PASS * (input[i] - output[i])
    }

    private companion object {
        const val SMOOTHING = 0.18
        const val LOW_PASS = 0.2f
        const val INTERFERENCE_SAMPLES = 8
    }
}

/** One compass update: smoothed true heading plus the quality signals shown to the user. */
data class CompassReading(
    val heading: Float,
    val accuracy: Int,
    /** Raw headings scatter more than [HeadingStability.UNSTABLE_SPREAD_DEGREES]. */
    val unstable: Boolean,
    /** The measured field strength differs from the Earth's field by more than 30 %. */
    val interference: Boolean,
)
