package com.patrickreynolds.ntfywatch

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.TitleCard
import kotlinx.coroutines.launch
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private var topics by mutableStateOf(emptyList<String>())
    private var messages by mutableStateOf(emptyList<Message>())
    private var status by mutableStateOf("")
    private var caffeineUntilMs by mutableStateOf(0L)
    private var notificationsOn by mutableStateOf(true)
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { showSaved() }
    private val onSavedChange = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> showSaved() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Checker.schedule(this)
        setContent { MaterialTheme { Screen() } }
        if (savedInstanceState == null && !areNotificationsOn() && Build.VERSION.SDK_INT >= 33) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        showSaved()
        Saved(this).listen(onSavedChange)
        CaffeineService.resumeIfOn(this)
        checkNow()
    }

    override fun onPause() {
        Saved(this).stopListening(onSavedChange)
        super.onPause()
    }

    private fun showSaved() {
        val saved = Saved(this)
        topics = saved.inbox.topics
        messages = saved.inbox.messages
        caffeineUntilMs = saved.caffeineUntilMs
        notificationsOn = areNotificationsOn()
    }

    private fun areNotificationsOn() = NotificationManagerCompat.from(this).areNotificationsEnabled()

    private fun openNotificationSettings() {
        val settings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        runCatching { startActivity(settings) }
            .onFailure { status = "Open the watch's Settings, then Notifications" }
    }

    private fun checkNow() {
        if (topics.isEmpty()) return
        status = "Checking…"
        lifecycleScope.launch {
            val result = Checker.check(this@MainActivity)
            showSaved()
            status = if (result.isSuccess) "Checked ${nowLabel()}" else "Couldn't reach ntfy"
        }
    }

    private fun topicsLabel(): String = when (topics.size) {
        0 -> "Tap to add one"
        1 -> topics.single()
        else -> "${topics.size} topics"
    }

    private fun nowLabel(): String {
        val now = System.currentTimeMillis() / 1000
        return Ntfy.timeLabel(now, now, ZoneId.systemDefault())
    }

    @Composable
    private fun Screen() {
        val listState = rememberScalingLazyListState()
        val now = System.currentTimeMillis() / 1000
        val zone = ZoneId.systemDefault()

        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item { ListHeader { Text("ntfy") } }
                if (!notificationsOn) {
                    item {
                        Chip(
                            label = { Text("Notifications are off") },
                            secondaryLabel = { Text("No buzzes. Tap to fix") },
                            onClick = ::openNotificationSettings,
                            colors = ChipDefaults.chipColors(
                                backgroundColor = MaterialTheme.colors.error,
                                contentColor = MaterialTheme.colors.onError,
                                secondaryContentColor = MaterialTheme.colors.onError,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                item {
                    Chip(
                        label = { Text("Topics") },
                        secondaryLabel = { Text(topicsLabel()) },
                        onClick = { startActivity(Intent(this@MainActivity, TopicsActivity::class.java)) },
                        colors = ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(SPACE_BETWEEN_BUTTONS)) {
                        if (topics.isNotEmpty()) CompactChip(label = { Text("Refresh") }, onClick = ::checkNow)
                        CompactChip(
                            label = { Text("Settings") },
                            onClick = { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) },
                            colors = ChipDefaults.secondaryChipColors(),
                        )
                    }
                }
                if (Choices.isCaffeineOn(caffeineUntilMs, now * 1000)) {
                    item {
                        Text(
                            "Caffeine until ${Ntfy.timeLabel(caffeineUntilMs / 1000, now, zone)}",
                            style = MaterialTheme.typography.caption2,
                            color = MaterialTheme.colors.primary,
                        )
                    }
                }
                if (status.isNotEmpty()) {
                    item { Text(status, style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center) }
                }
                if (topics.isNotEmpty() && messages.isEmpty()) {
                    item { Text("No messages yet", textAlign = TextAlign.Center) }
                }
                items(messages, key = { it.id }) { message ->
                    TitleCard(
                        onClick = {},
                        title = { Text(message.title.ifBlank { message.topic }) },
                        time = { Text(Ntfy.timeLabel(message.time, now, zone)) },
                    ) {
                        Text(message.text)
                        if (topics.size > 1 && message.title.isNotBlank()) {
                            Text(message.topic, style = MaterialTheme.typography.caption3)
                        }
                    }
                }
            }
        }
    }

    private companion object {
        val SPACE_BETWEEN_BUTTONS = 6.dp
    }
}
