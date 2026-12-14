package com.patrickreynolds.ntfywatch

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

class Saved(context: Context) {
    private val prefs = context.getSharedPreferences("ntfy", Context.MODE_PRIVATE)

    var inbox: Inbox
        get() = Ntfy.inboxFromJson(prefs.getString(INBOX, null)) ?: Ntfy.inboxFromSingleTopic(
            prefs.getString(OLD_TOPIC, null),
            prefs.getString(OLD_MESSAGES, null),
            prefs.getBoolean(OLD_CHECKED_ONCE, false),
        )
        set(value) = prefs.edit()
            .putString(INBOX, Ntfy.inboxToJson(value))
            .remove(OLD_TOPIC).remove(OLD_MESSAGES).remove(OLD_CHECKED_ONCE)
            .apply()

    var checkEveryMinutes: Int
        get() = prefs.getInt(CHECK_EVERY, Choices.DEFAULT_CHECK_EVERY)
        set(value) = prefs.edit().putInt(CHECK_EVERY, value).apply()
    var caffeineEveryMinutes: Int
        get() = prefs.getInt(CAFFEINE_EVERY, Choices.DEFAULT_CAFFEINE_EVERY)
        set(value) = prefs.edit().putInt(CAFFEINE_EVERY, value).apply()
    var caffeineForMinutes: Int
        get() = prefs.getInt(CAFFEINE_FOR, Choices.DEFAULT_CAFFEINE_FOR)
        set(value) = prefs.edit().putInt(CAFFEINE_FOR, value).apply()
    var caffeineUntilMs: Long
        get() = prefs.getLong(CAFFEINE_UNTIL, 0)
        set(value) = prefs.edit().putLong(CAFFEINE_UNTIL, value).apply()

    /** Topics (all on ntfy.sh) the watch had at its last Drive sync. */
    var syncedTopics: Set<TopicKey>
        get() = prefs.getString(SYNCED_TOPICS, null)
            ?.let { JSONArray(it) }
            ?.let { json -> (0 until json.length()).map { TopicKey(Ntfy.SERVER, json.getString(it)) }.toSet() }
            ?: emptySet()
        set(value) = prefs.edit().putString(SYNCED_TOPICS, JSONArray(value.map { it.topic }).toString()).apply()
    var lastDriveSyncMs: Long
        get() = prefs.getLong(LAST_DRIVE_SYNC, 0)
        set(value) = prefs.edit().putLong(LAST_DRIVE_SYNC, value).apply()

    fun listen(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun stopListening(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    private companion object {
        const val INBOX = "inbox"
        const val OLD_TOPIC = "topic"
        const val OLD_MESSAGES = "messages"
        const val OLD_CHECKED_ONCE = "checked_once"
        const val CHECK_EVERY = "check_every_minutes"
        const val CAFFEINE_EVERY = "caffeine_every_minutes"
        const val CAFFEINE_FOR = "caffeine_for_minutes"
        const val CAFFEINE_UNTIL = "caffeine_until_ms"
        const val SYNCED_TOPICS = "drive_synced_topics"
        const val LAST_DRIVE_SYNC = "drive_last_sync_ms"
    }
}
