package com.patrickreynolds.ntfywatch

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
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
    private const val CHANNEL = "messages_buzzed_by_app"
    private const val OLD_CHANNEL = "messages"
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
            notifyAndBuzz(context, toNotify)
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

    private fun notifyAndBuzz(context: Context, messages: List<Message>) {
        if (messages.isEmpty() || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        createChannel(context)
        messages.forEach { notify(context, it) }
        // Buzz last: posting a notification can cut short a buzz that's already playing.
        Buzz.newMessage(context)
    }

    /** Silent, because [Buzz] does the buzzing. A channel keeps its first settings, so this needed a new id. */
    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        )
    }

    @SuppressLint("MissingPermission")
    private fun notify(context: Context, message: Message) {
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
