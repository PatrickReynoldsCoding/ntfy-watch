package com.patrickreynolds.ntfywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class NtfyTest {
    private fun message(id: String, time: Long) = Message(id, time, "", "text $id")

    @Test
    fun parseKeepsOnlyMessages() {
        val body = """
            {"id":"a","time":100,"event":"open","topic":"t"}
            {"id":"b","time":200,"event":"message","topic":"t","title":"Hi","message":"Hello"}
            {"id":"c","time":300,"event":"keepalive","topic":"t"}
            not json
            {"id":"d","time":400,"event":"message","topic":"t","message":"No title"}
        """.trimIndent()

        assertEquals(
            listOf(Message("b", 200, "Hi", "Hello", "t"), Message("d", 400, "", "No title", "t")),
            Ntfy.parse(body),
        )
    }

    @Test
    fun unseenSkipsSavedIds() {
        val saved = listOf(message("a", 1))
        val fetched = listOf(message("a", 1), message("b", 2))

        assertEquals(listOf(message("b", 2)), Ntfy.unseen(saved, fetched))
    }

    @Test
    fun mergeIsNewestFirstWithoutRepeatsAndCapped() {
        val saved = (1..Ntfy.MESSAGES_KEPT).map { message("s$it", it.toLong()) }
        val fetched = listOf(message("s1", 1), message("new", 1000))

        val merged = Ntfy.merge(saved, fetched)

        assertEquals(Ntfy.MESSAGES_KEPT, merged.size)
        assertEquals("new", merged.first().id)
        assertEquals(merged.map { it.id }.distinct(), merged.map { it.id })
        assertFalse(merged.any { it.id == "s1" })
    }

    @Test
    fun pollUrlStartsTwelveHoursBackThenFromNewestSeen() {
        assertEquals("https://ntfy.sh/abc/json?poll=1&since=12h", Ntfy.pollUrl("abc", null))
        assertEquals("https://ntfy.sh/abc/json?poll=1&since=xyz", Ntfy.pollUrl("abc", "xyz"))
    }

    @Test
    fun topicAllowsOnlyLettersDigitsDashAndUnderscore() {
        assertTrue(Ntfy.isValidTopic("my_topic-42"))
        assertFalse(Ntfy.isValidTopic(""))
        assertFalse(Ntfy.isValidTopic("has space"))
        assertFalse(Ntfy.isValidTopic("a/b"))
        assertFalse(Ntfy.isValidTopic("x".repeat(65)))
    }

    @Test
    fun timeLabelShowsDayOnlyWhenNotToday() {
        val utc = ZoneId.of("UTC")
        val noon13Dec = 1797163200L

        assertEquals("12:00", Ntfy.timeLabel(noon13Dec, noon13Dec + 3600, utc))
        assertEquals("12 Dec 12:00", Ntfy.timeLabel(noon13Dec - 86400, noon13Dec, utc))
    }

    @Test
    fun jsonRoundTrip() {
        val messages = listOf(Message("a", 1, "T", "Body"), message("b", 2))

        assertEquals(messages, Ntfy.fromJson(Ntfy.toJson(messages)))
        assertEquals(emptyList<Message>(), Ntfy.fromJson(null))
        assertEquals(emptyList<Message>(), Ntfy.fromJson("broken"))
    }
}
