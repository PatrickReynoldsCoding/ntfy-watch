package com.patrickreynolds.ntfywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChoicesTest {
    @Test
    fun minutesLabelUsesHoursForWholeHours() {
        assertEquals("1 min", Choices.minutesLabel(1))
        assertEquals("30 min", Choices.minutesLabel(30))
        assertEquals("1 h", Choices.minutesLabel(60))
        assertEquals("1 h 30 min", Choices.minutesLabel(90))
        assertEquals("2 h", Choices.minutesLabel(120))
        assertEquals("12 h", Choices.minutesLabel(720))
    }

    @Test
    fun defaultsAreAmongTheChoices() {
        assertTrue(Choices.DEFAULT_CHECK_EVERY in Choices.CHECK_EVERY)
        assertTrue(Choices.DEFAULT_CAFFEINE_EVERY in Choices.CAFFEINE_EVERY)
        assertTrue(Choices.DEFAULT_CAFFEINE_FOR in Choices.CAFFEINE_FOR)
    }

    @Test
    fun caffeineRunsForChosenTime() {
        val until = Choices.caffeineUntilMs(nowMs = 1_000, forMinutes = 120)

        assertEquals(1_000 + 2 * 60 * 60_000L, until)
        assertTrue(Choices.isCaffeineOn(until, nowMs = until - 1))
        assertFalse(Choices.isCaffeineOn(until, nowMs = until))
    }

    @Test
    fun nextWaitStopsAtCaffeineEnd() {
        assertEquals(60_000L, Choices.nextWaitMs(everyMinutes = 1, untilMs = 1_000_000, nowMs = 0))
        assertEquals(10_000L, Choices.nextWaitMs(everyMinutes = 1, untilMs = 20_000, nowMs = 10_000))
        assertEquals(0L, Choices.nextWaitMs(everyMinutes = 1, untilMs = 0, nowMs = 10_000))
    }
}
