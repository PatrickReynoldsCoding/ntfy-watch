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
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.input.RemoteInputIntentHelper
import androidx.wear.input.wearableExtender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TopicsActivity : ComponentActivity() {
    private lateinit var saved: Saved
    private var topics by mutableStateOf(emptyList<String>())
    private var aboutToRemove by mutableStateOf<String?>(null)
    private var status by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saved = Saved(this)
        topics = saved.inbox.topics
        setContent { MaterialTheme { Screen() } }
    }

    private fun add(typed: String?) {
        val topic = typed?.trim().orEmpty()
        if (topic.isEmpty()) return
        if (!Ntfy.isValidTopic(topic)) {
            status = "Letters, digits, - and _ only"
            return
        }
        saved.inbox = saved.inbox.add(topic)
        topics = saved.inbox.topics
        status = ""
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { DriveTopics.syncIfSignedIn(this@TopicsActivity) }
            Checker.check(this@TopicsActivity)
        }
    }

    private fun tapTopic(topic: String) {
        if (aboutToRemove != topic) {
            aboutToRemove = topic
            return
        }
        saved.inbox = saved.inbox.remove(topic)
        topics = saved.inbox.topics
        aboutToRemove = null
        lifecycleScope.launch { withContext(Dispatchers.IO) { DriveTopics.syncIfSignedIn(this@TopicsActivity) } }
    }

    @Composable
    private fun Screen() {
        val askTopic = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val answers = result.data?.let { RemoteInput.getResultsFromIntent(it) }
            add(answers?.getCharSequence(TOPIC_INPUT)?.toString())
        }
        val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        val listState = rememberScalingLazyListState()

        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item { ListHeader { Text("Topics") } }
                items(topics, key = { it }) { topic ->
                    val removing = topic == aboutToRemove
                    Chip(
                        label = { Text(topic) },
                        secondaryLabel = { Text(if (removing) "Tap again to remove" else "Tap to remove") },
                        onClick = { tapTopic(topic) },
                        colors = if (removing) ChipDefaults.chipColors(backgroundColor = MaterialTheme.colors.error)
                        else ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Chip(
                        label = { Text("Add topic") },
                        secondaryLabel = { Text("Type or say it") },
                        onClick = {
                            aboutToRemove = null
                            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                            askTopic.launch(topicInputIntent())
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (status.isNotEmpty()) {
                    item { Text(status, style = MaterialTheme.typography.caption2, textAlign = TextAlign.Center) }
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
