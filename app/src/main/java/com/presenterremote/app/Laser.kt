package com.presenterremote.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs

/**
 * Air-mouse: turns gyroscope rotation into relative mouse movement.
 * Hold the phone with its top edge pointing at the screen:
 * turning left/right (around the phone's z axis) moves the pointer sideways,
 * tilting up/down (around its x axis) moves it vertically.
 */
class Laser(ctx: Context, private val onMove: (Int, Int) -> Unit) : SensorEventListener {
    private val sm = ctx.getSystemService(SensorManager::class.java)
    private val gyro: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    val available get() = gyro != null
    var sensitivity = 1f

    private var lastTs = 0L
    private var accX = 0f
    private var accY = 0f

    fun start() {
        gyro ?: return
        lastTs = 0L; accX = 0f; accY = 0f
        sm.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() { sm?.unregisterListener(this) }

    override fun onSensorChanged(e: SensorEvent) {
        if (lastTs == 0L) { lastTs = e.timestamp; return }
        val dt = (e.timestamp - lastTs) / 1e9f
        lastTs = e.timestamp
        if (dt <= 0f || dt > 0.1f) return

        val yaw = e.values[2].deadzone()
        val pitch = e.values[0].deadzone()
        val k = COUNTS_PER_RADIAN * sensitivity
        accX += -yaw * dt * k
        accY += -pitch * dt * k

        val dx = accX.toInt().coerceIn(-127, 127)
        val dy = accY.toInt().coerceIn(-127, 127)
        if (dx != 0 || dy != 0) {
            accX -= dx; accY -= dy
            onMove(dx, dy)
        }
    }

    private fun Float.deadzone() = if (abs(this) < 0.03f) 0f else this

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private companion object {
        // ~35° of turn crosses a 1080p screen at sensitivity 1 (before OS pointer acceleration).
        const val COUNTS_PER_RADIAN = 1800f
    }
}
