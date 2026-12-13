package com.patrickreynolds.ntfywatch

import android.Manifest
import android.app.RemoteInput
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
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
import androidx.wear.input.RemoteInputIntentHelper
import androidx.wear.input.wearableExtender
import kotlinx.coroutines.launch
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private var topic by mutableStateOf<String?>(null)
    private var messages by mutableStateOf(emptyList<Message>())
    private var status by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Checker.schedule(this)
        setContent { MaterialTheme { Screen() } }
    }

    override fun onResume() {
        super.onResume()
        showSaved()
        checkNow()
    }

    private fun showSaved() {
        val saved = Saved(this)
        topic = saved.topic
        messages = saved.messages
    }

    private fun checkNow() {
        if (topic == null) return
        status = "Checking…"
        lifecycleScope.launch {
            val result = Checker.check(this@MainActivity)
            showSaved()
            status = if (result.isSuccess) "Checked ${nowLabel()}" else "Couldn't reach ntfy"
        }
    }

    private fun useTopic(typed: String?) {
        val newTopic = typed?.trim().orEmpty()
        if (newTopic.isEmpty() || newTopic == topic) return
        if (!Ntfy.isValidTopic(newTopic)) {
            status = "Topic: letters, digits, - and _ only"
            return
        }
        Saved(this).changeTopic(newTopic)
        showSaved()
        checkNow()
    }

    private fun nowLabel(): String {
        val now = System.currentTimeMillis() / 1000
        return Ntfy.timeLabel(now, now, ZoneId.systemDefault())
    }

    @Composable
    private fun Screen() {
        val askTopic = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val answers = result.data?.let { RemoteInput.getResultsFromIntent(it) }
            useTopic(answers?.getCharSequence(TOPIC_INPUT)?.toString())
        }
        val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        val listState = rememberScalingLazyListState()
        val now = System.currentTimeMillis() / 1000
        val zone = ZoneId.systemDefault()

        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item { ListHeader { Text("ntfy") } }
                item {
                    Chip(
                        label = { Text(topic ?: "Set topic") },
                        secondaryLabel = { Text(if (topic == null) "Type or say it" else "Tap to change") },
                        onClick = {
                            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            askTopic.launch(topicInputIntent())
                        },
                        colors = ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (topic != null) {
                    item { CompactChip(label = { Text("Refresh") }, onClick = ::checkNow) }
                }
                if (status.isNotEmpty()) {
                    item { Text(status, style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center) }
                }
                if (topic != null && messages.isEmpty()) {
                    item { Text("No messages yet", textAlign = TextAlign.Center) }
                }
                items(messages, key = { it.id }) { message ->
                    TitleCard(
                        onClick = {},
                        title = { Text(message.title.ifBlank { "Message" }) },
                        time = { Text(Ntfy.timeLabel(message.time, now, zone)) },
                    ) {
                        Text(message.text)
                    }
                }
            }
        }
    }

    private fun topicInputIntent() = RemoteInputIntentHelper.createActionRemoteInputIntent().also {
        val input = RemoteInput.Builder(TOPIC_INPUT)
            .setLabel("ntfy topic")
            .wearableExtender {
                setEmojisAllowed(false)
                setInputActionType(EditorInfo.IME_ACTION_DONE)
            }
            .build()
        RemoteInputIntentHelper.putRemoteInputsExtra(it, listOf(input))
    }

    private companion object {
        const val TOPIC_INPUT = "topic"
    }
}
