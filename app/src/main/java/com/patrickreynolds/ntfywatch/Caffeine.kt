package com.patrickreynolds.ntfywatch

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Checks every few minutes for a while. Nothing runs in between: an exact alarm wakes the app for
 * each check. A foreground service would work too, but Android makes those show a notification.
 */
object Caffeine {
    /** The notification of versions before 0.4.0. */
    private const val OLD_CHANNEL = "caffeine"

    fun start(context: Context) {
        val saved = Saved(context)
        saved.caffeineUntilMs = Choices.caffeineUntilMs(System.currentTimeMillis(), saved.caffeineForMinutes)
        context.sendBroadcast(Intent(context, CaffeineReceiver::class.java))  // the first check, now
    }

    fun stop(context: Context) {
        Saved(context).caffeineUntilMs = 0
        scheduleNext(context)
    }

    /** Sets the alarm for the next check, or none once the time is up. Safe to repeat. */
    fun scheduleNext(context: Context) {
        context.getSystemService(NotificationManager::class.java).deleteNotificationChannel(OLD_CHANNEL)
        val saved = Saved(context)
        val nowMs = System.currentTimeMillis()
        val alarms = context.getSystemService(AlarmManager::class.java)
        if (!Choices.isCaffeineOn(saved.caffeineUntilMs, nowMs)) {
            if (saved.caffeineUntilMs != 0L) saved.caffeineUntilMs = 0
            alarms.cancel(nextCheck(context))
            return
        }
        val waitMs = Choices.nextWaitMs(saved.caffeineEveryMinutes, saved.caffeineUntilMs, nowMs)
        alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nowMs + waitMs, nextCheck(context))
    }

    private fun nextCheck(context: Context) = PendingIntent.getBroadcast(
        context, 1, Intent(context, CaffeineReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

class CaffeineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The next alarm first, so caffeine carries on even if Android stops the app during this check.
        Caffeine.scheduleNext(context)
        val pending = goAsync()
        scope.launch {
            try {
                val check = launch { Checker.check(context) }
                withTimeoutOrNull(MAX_CHECK_MS) { check.join() }
                delay(Buzz.NEW_MESSAGE.sum())  // a buzz stops if Android stops the app
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        /** Android gives a receiver 60 s. */
        const val MAX_CHECK_MS = 45_000L
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }
}
