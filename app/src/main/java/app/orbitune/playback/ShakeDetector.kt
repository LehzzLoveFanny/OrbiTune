package app.orbitune.playback

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Lightweight accelerometer shake detector with gravity compensation and cooldown
 * so brisk shakes skip tracks without false-triggering during normal walking.
 */
class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var registered = false
    private val gravity = FloatArray(3)
    private var initializedGravity = false
    private var lastTriggerAtMs = 0L
    private var firstPeakAtMs = 0L

    fun start() {
        if (registered || accelerometer == null) return
        initializedGravity = false
        firstPeakAtMs = 0L
        registered = sensorManager?.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_UI,
        ) == true
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val alpha = 0.8f
        if (!initializedGravity) {
            gravity[0] = values[0]
            gravity[1] = values[1]
            gravity[2] = values[2]
            initializedGravity = true
            return
        }
        gravity[0] = alpha * gravity[0] + (1f - alpha) * values[0]
        gravity[1] = alpha * gravity[1] + (1f - alpha) * values[1]
        gravity[2] = alpha * gravity[2] + (1f - alpha) * values[2]

        val lx = values[0] - gravity[0]
        val ly = values[1] - gravity[1]
        val lz = values[2] - gravity[2]
        val linearAccel = sqrt((lx * lx + ly * ly + lz * lz).toDouble()).toFloat()

        if (linearAccel >= SHAKE_THRESHOLD_MPS2) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastTriggerAtMs < COOLDOWN_MS) return
            if (firstPeakAtMs == 0L || now - firstPeakAtMs > DOUBLE_SHAKE_WINDOW_MS) {
                firstPeakAtMs = now
            } else if (now - firstPeakAtMs >= MIN_PEAK_GAP_MS) {
                firstPeakAtMs = 0L
                lastTriggerAtMs = now
                onShake()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private companion object {
        const val SHAKE_THRESHOLD_MPS2 = 13.5f
        const val MIN_PEAK_GAP_MS = 110L
        const val DOUBLE_SHAKE_WINDOW_MS = 650L
        const val COOLDOWN_MS = 2_200L
    }
}
