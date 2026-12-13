package com.patrickreynolds.ntfywatch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.ZoneId

class CaffeineService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var runningUntilMs = 0L

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val saved = Saved(this)
        if (intent?.action == ACTION_STOP) saved.caffeineUntilMs = 0
        val untilMs = saved.caffeineUntilMs
        if (!Choices.isCaffeineOn(untilMs, System.currentTimeMillis())) {
            stopEverything()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(untilMs),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        if (loop?.isActive == true && untilMs == runningUntilMs) return START_STICKY
        runningUntilMs = untilMs
        stayAwakeUntil(untilMs)
        loop?.cancel()
        loop = scope.launch { checkUntil(untilMs) }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private suspend fun checkUntil(untilMs: Long) {
        while (Choices.isCaffeineOn(untilMs, System.currentTimeMillis())) {
            Checker.check(this)
            val everyMinutes = Saved(this).caffeineEveryMinutes
            delay(Choices.nextWaitMs(everyMinutes, untilMs, System.currentTimeMillis()))
        }
        Saved(this).caffeineUntilMs = 0
        stopEverything()
    }

    private fun stayAwakeUntil(untilMs: Long) {
        releaseWakeLock()
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ntfywatch:caffeine").apply {
            acquire(untilMs - System.currentTimeMillis())
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun stopEverything() {
        loop?.cancel()
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(untilMs: Long): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Caffeine mode", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, CaffeineService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val untilLabel = Ntfy.timeLabel(untilMs / 1000, System.currentTimeMillis() / 1000, ZoneId.systemDefault())
        val everyLabel = Choices.minutesLabel(Saved(this).caffeineEveryMinutes)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Caffeine until $untilLabel")
            .setContentText("Checking every $everyLabel")
            .setOngoing(true)
            .addAction(0, "Stop", stop)
            .build()
    }

    companion object {
        private const val ACTION_STOP = "stop"
        private const val CHANNEL = "caffeine"
        private const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            val saved = Saved(context)
            saved.caffeineUntilMs = Choices.caffeineUntilMs(System.currentTimeMillis(), saved.caffeineForMinutes)
            ContextCompat.startForegroundService(context, Intent(context, CaffeineService::class.java))
        }

        fun resumeIfOn(context: Context) {
            if (!Choices.isCaffeineOn(Saved(context).caffeineUntilMs, System.currentTimeMillis())) return
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, CaffeineService::class.java))
            }
        }

        fun stop(context: Context) {
            Saved(context).caffeineUntilMs = 0
            context.stopService(Intent(context, CaffeineService::class.java))
        }
    }
}
