package com.patrickreynolds.ntfywatch

object Choices {
    val CHECK_EVERY = listOf(15, 30, 60, 120)
    val CAFFEINE_EVERY = listOf(1, 2, 5)
    val CAFFEINE_FOR = listOf(30, 60, 120, 240)
    const val DEFAULT_CHECK_EVERY = 15
    const val DEFAULT_CAFFEINE_EVERY = 1
    const val DEFAULT_CAFFEINE_FOR = 120
    private const val MINUTES_PER_HOUR = 60
    private const val MS_PER_MINUTE = 60_000L

    fun next(choices: List<Int>, current: Int): Int =
        choices[(choices.indexOf(current) + 1) % choices.size]

    fun minutesLabel(minutes: Int): String =
        if (minutes >= MINUTES_PER_HOUR && minutes % MINUTES_PER_HOUR == 0) "${minutes / MINUTES_PER_HOUR} h"
        else "$minutes min"

    fun caffeineUntilMs(nowMs: Long, forMinutes: Int): Long = nowMs + forMinutes * MS_PER_MINUTE

    fun isCaffeineOn(untilMs: Long, nowMs: Long) = untilMs > nowMs

    fun nextWaitMs(everyMinutes: Int, untilMs: Long, nowMs: Long): Long =
        minOf(everyMinutes * MS_PER_MINUTE, untilMs - nowMs).coerceAtLeast(0)
}
