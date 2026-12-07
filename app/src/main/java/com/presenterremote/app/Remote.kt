package com.presenterremote.app

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** User preferences, backed by SharedPreferences and observable by Compose. */
class Settings(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** 0 = follow system, 1 = dark, 2 = light */
    var theme by mutableIntStateOf(p.getInt("theme", 0)); private set
    var sensitivity by mutableFloatStateOf(p.getFloat("sensitivity", 1f)); private set
    var pptLaser by mutableStateOf(p.getBoolean("pptLaser", false)); private set
    var swapVolume by mutableStateOf(p.getBoolean("swapVolume", false)); private set
    /** Talk length in minutes; 0 = no alerts */
    var talkMinutes by mutableIntStateOf(p.getInt("talkMinutes", 0)); private set

    fun updateTheme(v: Int) { theme = v; p.edit().putInt("theme", v).apply() }
    fun updateSensitivity(v: Float) { sensitivity = v; p.edit().putFloat("sensitivity", v).apply() }
    fun updatePptLaser(v: Boolean) { pptLaser = v; p.edit().putBoolean("pptLaser", v).apply() }
    fun updateSwapVolume(v: Boolean) { swapVolume = v; p.edit().putBoolean("swapVolume", v).apply() }
    fun updateTalkMinutes(v: Int) { talkMinutes = v; p.edit().putInt("talkMinutes", v).apply() }
}

class Haptics(ctx: Context) {
    private val vib = ctx.getSystemService(Vibrator::class.java)
    fun tick() = vib?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
    fun soft() = vib?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
    fun error() = vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 40, 60, 40), -1))
    fun alert() = vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 120, 120), -1))
    fun finish() = vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400), -1))
}

/** Every action the UI and volume keys can trigger. */
class Remote(
    val hid: HidController,
    private val laser: Laser,
    val settings: Settings,
    val haptics: Haptics,
) {
    var slide by mutableIntStateOf(1)
    var laserOn by mutableStateOf(false); private set
    var blacked by mutableStateOf(false); private set

    val laserAvailable get() = laser.available

    private fun send(key: Int, mod: Int = 0): Boolean {
        val ok = hid.tap(key, mod)
        if (ok) haptics.tick() else haptics.error()
        return ok
    }

    fun next() { if (send(HidController.KEY_RIGHT)) slide++ }
    fun back() { if (send(HidController.KEY_LEFT) && slide > 1) slide-- }
    fun startShow() { if (send(HidController.KEY_F5)) { slide = 1; blacked = false } }
    fun black() { if (send(HidController.KEY_B)) blacked = !blacked }

    fun laser(on: Boolean) {
        if (on == laserOn || !laser.available) return
        if (on && !hid.isConnected) { haptics.error(); return }
        laserOn = on
        // PowerPoint toggles its red laser dot with Ctrl+L, so send it on press and on release.
        if (settings.pptLaser) hid.tap(HidController.KEY_L, HidController.MOD_CTRL)
        if (on) {
            laser.sensitivity = settings.sensitivity
            laser.start()
            haptics.soft()
        } else {
            laser.stop()
        }
    }
}
