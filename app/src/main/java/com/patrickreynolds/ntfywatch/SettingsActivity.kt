package com.patrickreynolds.ntfywatch

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.ToggleChip
import java.time.ZoneId

class SettingsActivity : ComponentActivity() {
    private lateinit var saved: Saved
    private var checkEvery by mutableIntStateOf(0)
    private var caffeineEvery by mutableIntStateOf(0)
    private var caffeineFor by mutableIntStateOf(0)
    private var caffeineUntilMs by mutableLongStateOf(0)
    private val onSavedChange = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> showSaved() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        saved = Saved(this)
        setContent { MaterialTheme { Screen() } }
    }

    override fun onResume() {
        super.onResume()
        showSaved()
        saved.listen(onSavedChange)
    }

    override fun onPause() {
        saved.stopListening(onSavedChange)
        super.onPause()
    }

    private fun showSaved() {
        checkEvery = saved.checkEveryMinutes
        caffeineEvery = saved.caffeineEveryMinutes
        caffeineFor = saved.caffeineForMinutes
        caffeineUntilMs = saved.caffeineUntilMs
    }

    private fun changeCheckEvery() {
        saved.checkEveryMinutes = Choices.next(Choices.CHECK_EVERY, checkEvery)
        Checker.schedule(this)
    }

    private fun switchCaffeine(on: Boolean) {
        if (on) CaffeineService.start(this) else CaffeineService.stop(this)
    }

    @Composable
    private fun Screen() {
        val listState = rememberScalingLazyListState()
        val nowMs = System.currentTimeMillis()
        val caffeineOn = Choices.isCaffeineOn(caffeineUntilMs, nowMs)
        val caffeineLabel = if (caffeineOn) {
            "Until " + Ntfy.timeLabel(caffeineUntilMs / 1000, nowMs / 1000, ZoneId.systemDefault())
        } else {
            "Off"
        }

        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item { ListHeader { Text("Settings") } }
                item { SettingChip("Check every", Choices.minutesLabel(checkEvery), ::changeCheckEvery) }
                item { ListHeader { Text("Caffeine mode") } }
                item {
                    ToggleChip(
                        checked = caffeineOn,
                        onCheckedChange = ::switchCaffeine,
                        label = { Text("Caffeine") },
                        secondaryLabel = { Text(caffeineLabel) },
                        toggleControl = { Switch(checked = caffeineOn) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    SettingChip("Check every", Choices.minutesLabel(caffeineEvery)) {
                        saved.caffeineEveryMinutes = Choices.next(Choices.CAFFEINE_EVERY, caffeineEvery)
                    }
                }
                item {
                    SettingChip("For", Choices.minutesLabel(caffeineFor)) {
                        saved.caffeineForMinutes = Choices.next(Choices.CAFFEINE_FOR, caffeineFor)
                    }
                }
            }
        }
    }

    @Composable
    private fun SettingChip(label: String, value: String, onClick: () -> Unit) {
        Chip(
            label = { Text(label) },
            secondaryLabel = { Text(value) },
            onClick = onClick,
            colors = ChipDefaults.secondaryChipColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
