package com.patrickreynolds.ntfywatch

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Alarm-type buzzes, because Galaxy watches don't buzz for an app's own notifications.
 * Alarm buzzes come through Do Not Disturb, so this checks that itself first.
 */
object Buzz {
    private val NEW_MESSAGE = longArrayOf(0, 400, 200, 400)
    private const val PLAY_ONCE = -1

    fun newMessage(context: Context) {
        if (isDoNotDisturbOn(context)) return
        val vibrator = vibrator(context) ?: return
        val effect = VibrationEffect.createWaveform(NEW_MESSAGE, PLAY_ONCE)
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun isDoNotDisturbOn(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).currentInterruptionFilter >
            NotificationManager.INTERRUPTION_FILTER_ALL

    private fun vibrator(context: Context): Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Vibrator::class.java)
    }
}
