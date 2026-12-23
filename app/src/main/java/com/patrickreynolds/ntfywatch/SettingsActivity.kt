package com.patrickreynolds.ntfywatch

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.AuthorizationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.RadioButton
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
    private var picking by mutableStateOf<Picker?>(null)
    private var driveStatus by mutableStateOf("")
    private val signIn = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            syncWith(DriveTopics.resultFromIntent(this, result.data))
        } else {
            driveStatus = "Sign-in cancelled"
        }
    }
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

    private fun driveSummary(): String {
        val last = saved.lastDriveSyncMs
        return if (last == 0L) "Not synced yet" else "Last " + Ntfy.timeLabel(last / 1000, System.currentTimeMillis() / 1000, ZoneId.systemDefault())
    }

    private fun currentMinutes(picker: Picker) = when (picker) {
        Picker.CHECK_EVERY -> checkEvery
        Picker.CAFFEINE_EVERY -> caffeineEvery
        Picker.CAFFEINE_FOR -> caffeineFor
    }

    private fun pick(picker: Picker, minutes: Int) {
        when (picker) {
            Picker.CHECK_EVERY -> {
                saved.checkEveryMinutes = minutes
                Checker.schedule(this)
            }
            Picker.CAFFEINE_EVERY -> {
                saved.caffeineEveryMinutes = minutes
                Caffeine.scheduleNext(this)
            }
            Picker.CAFFEINE_FOR -> saved.caffeineForMinutes = minutes
        }
        picking = null
    }

    private fun startDriveSync() {
        driveStatus = "Syncing..."
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { DriveTopics.authorize(this@SettingsActivity) }
                .onSuccess { syncWith(it) }
                .onFailure { driveStatus = "Failed: ${it.message}" }
        }
    }

    private fun syncWith(authorization: AuthorizationResult) {
        val pendingIntent = authorization.pendingIntent
        if (authorization.hasResolution() && pendingIntent != null) {
            runOnUiThread { signIn.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build()) }
            return
        }
        val token = authorization.accessToken
        if (token == null) {
            driveStatus = "Google gave no access"
            return
        }
        lifecycleScope.launch(Dispatchers.IO) {
            driveStatus = runCatching { DriveTopics.sync(this@SettingsActivity, token) }
                .fold({ "Synced: +${it.added} -${it.removed}" }, { "Failed: ${it.message}" })
        }
    }

    private fun switchCaffeine(on: Boolean) {
        if (on) Caffeine.start(this) else Caffeine.stop(this)
    }

    @Composable
    private fun Screen() {
        val picker = picking
        if (picker == null) {
            SettingsList()
        } else {
            BackHandler { picking = null }
            key(picker) { PickerList(picker) }
        }
    }

    @Composable
    private fun PickerList(picker: Picker) {
        val current = currentMinutes(picker)
        val listState = rememberScalingLazyListState(
            initialCenterItemIndex = picker.choices.indexOf(current).coerceAtLeast(0) + 1,
        )
        Scaffold(
            timeText = { TimeText() },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) },
        ) {
            ScalingLazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                item { ListHeader { Text(picker.title) } }
                items(picker.choices) { minutes ->
                    ToggleChip(
                        checked = minutes == current,
                        onCheckedChange = { pick(picker, minutes) },
                        label = { Text(Choices.minutesLabel(minutes)) },
                        toggleControl = { RadioButton(selected = minutes == current) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    @Composable
    private fun SettingsList() {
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
                item { SettingChip(Picker.CHECK_EVERY, "Check every") }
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
                item { SettingChip(Picker.CAFFEINE_EVERY, "Check every") }
                item { SettingChip(Picker.CAFFEINE_FOR, "For") }
                item { ListHeader { Text("Google Drive") } }
                item {
                    Chip(
                        label = { Text("Sync topics") },
                        secondaryLabel = { Text(driveStatus.ifEmpty { driveSummary() }) },
                        onClick = ::startDriveSync,
                        colors = ChipDefaults.secondaryChipColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    @Composable
    private fun SettingChip(picker: Picker, label: String) {
        Chip(
            label = { Text(label) },
            secondaryLabel = { Text(Choices.minutesLabel(currentMinutes(picker))) },
            onClick = { picking = picker },
            colors = ChipDefaults.secondaryChipColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    private enum class Picker(val title: String, val choices: List<Int>) {
        CHECK_EVERY("Check every", Choices.CHECK_EVERY),
        CAFFEINE_EVERY("Caffeine: check every", Choices.CAFFEINE_EVERY),
        CAFFEINE_FOR("Caffeine for", Choices.CAFFEINE_FOR),
    }
}
