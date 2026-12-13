package com.patrickreynolds.ntfywatch

import android.content.Context
import android.content.SharedPreferences

class Saved(context: Context) {
    private val prefs = context.getSharedPreferences("ntfy", Context.MODE_PRIVATE)

    val topic: String? get() = prefs.getString(TOPIC, null)
    val messages: List<Message> get() = Ntfy.fromJson(prefs.getString(MESSAGES, null))
    val hasCheckedOnce: Boolean get() = prefs.getBoolean(CHECKED_ONCE, false)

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

    fun changeTopic(topic: String) {
        prefs.edit().remove(MESSAGES).remove(CHECKED_ONCE).putString(TOPIC, topic).apply()
    }

    fun saveCheck(messages: List<Message>) {
        prefs.edit()
            .putString(MESSAGES, Ntfy.toJson(messages))
            .putBoolean(CHECKED_ONCE, true)
            .apply()
    }

    fun listen(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun stopListening(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    private companion object {
        const val TOPIC = "topic"
        const val MESSAGES = "messages"
        const val CHECKED_ONCE = "checked_once"
        const val CHECK_EVERY = "check_every_minutes"
        const val CAFFEINE_EVERY = "caffeine_every_minutes"
        const val CAFFEINE_FOR = "caffeine_for_minutes"
        const val CAFFEINE_UNTIL = "caffeine_until_ms"
    }
}
