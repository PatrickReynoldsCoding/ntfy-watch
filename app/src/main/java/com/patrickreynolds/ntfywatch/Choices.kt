package com.patrickreynolds.ntfywatch

object Choices {
    val CHECK_EVERY = listOf(15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 720)
    val CAFFEINE_EVERY = listOf(1, 2, 3, 5, 10)
    val CAFFEINE_FOR = listOf(15, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720)
    const val DEFAULT_CHECK_EVERY = 15
    const val DEFAULT_CAFFEINE_EVERY = 1
    const val DEFAULT_CAFFEINE_FOR = 120
    private const val MINUTES_PER_HOUR = 60
    private const val MS_PER_MINUTE = 60_000L

    fun minutesLabel(minutes: Int): String {
        val hours = minutes / MINUTES_PER_HOUR
        val rest = minutes % MINUTES_PER_HOUR
        return when {
            hours == 0 -> "$rest min"
            rest == 0 -> "$hours h"
            else -> "$hours h $rest min"
        }
    }

    fun caffeineUntilMs(nowMs: Long, forMinutes: Int): Long = nowMs + forMinutes * MS_PER_MINUTE

    fun isCaffeineOn(untilMs: Long, nowMs: Long) = untilMs > nowMs

    fun nextWaitMs(everyMinutes: Int, untilMs: Long, nowMs: Long): Long =
        minOf(everyMinutes * MS_PER_MINUTE, untilMs - nowMs).coerceAtLeast(0)
}
