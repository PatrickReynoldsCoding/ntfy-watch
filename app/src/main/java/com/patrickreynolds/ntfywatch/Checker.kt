package com.patrickreynolds.ntfywatch

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

object Checker {
    private const val TIMEOUT_MS = 15_000
    private const val WORK_NAME = "check"
    private const val CHANNEL = "messages"
    private val oneAtATime = Mutex()

    fun schedule(context: Context) {
        val everyMinutes = Saved(context).checkEveryMinutes.toLong()
        val request = PeriodicWorkRequestBuilder<CheckWorker>(everyMinutes, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    suspend fun check(context: Context): Result<Unit> = oneAtATime.withLock {
        withContext(Dispatchers.IO) {
            val saved = Saved(context)
            val before = saved.inbox
            val results = before.topics.associateWith { topic ->
                runCatching { Ntfy.parse(download(Ntfy.pollUrl(topic, before.newestIds[topic]))) }
            }
            var inbox = saved.inbox
            val toNotify = mutableListOf<Message>()
            for ((topic, result) in results) {
                val (next, fresh) = inbox.receive(topic, result.getOrNull() ?: continue)
                inbox = next
                toNotify += fresh
            }
            saved.inbox = inbox
            toNotify.forEach { notify(context, it) }
            results.values.firstOrNull { it.isFailure }?.map {} ?: Result.success(Unit)
        }
    }

    private fun download(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        try {
            val code = connection.responseCode
            check(code == HttpURLConnection.HTTP_OK) { "ntfy answered $code" }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun notify(context: Context, message: Message) {
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Messages", NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(message.title.ifBlank { message.topic })
            .setContentText(message.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(message.id.hashCode(), notification)
    }
}

class CheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        withContext(Dispatchers.IO) { DriveTopics.syncIfSignedIn(applicationContext) }
        return if (Checker.check(applicationContext).isSuccess) Result.success() else Result.retry()
    }
}
