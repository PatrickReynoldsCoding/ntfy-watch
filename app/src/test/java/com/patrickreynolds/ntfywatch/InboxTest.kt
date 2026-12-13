package com.patrickreynolds.ntfywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxTest {
    private fun message(id: String, time: Long, topic: String = "") = Message(id, time, "", "text $id", topic)

    @Test
    fun firstCheckOfATopicFillsTheListWithoutNotifying() {
        val inbox = Inbox().add("a")

        val (next, toNotify) = inbox.receive("a", listOf(message("1", 1), message("2", 2)))

        assertEquals(emptyList<Message>(), toNotify)
        assertEquals(listOf("2", "1"), next.messages.map { it.id })
        assertEquals("2", next.newestIds["a"])
        assertTrue("a" in next.checkedTopics)
    }

    @Test
    fun laterChecksNotifyOnlyNewMessagesAndTagTheirTopic() {
        val (checked, _) = Inbox().add("a").receive("a", listOf(message("1", 1)))

        val (next, toNotify) = checked.receive("a", listOf(message("1", 1), message("2", 2)))

        assertEquals(listOf(message("2", 2, "a")), toNotify)
        assertEquals("2", next.newestIds["a"])
    }

    @Test
    fun eachTopicHasItsOwnFirstCheck() {
        val (checkedA, _) = Inbox().add("a").receive("a", emptyList())
        val withB = checkedA.add("b")

        val (_, toNotify) = withB.receive("b", listOf(message("1", 1)))

        assertEquals(emptyList<Message>(), toNotify)
    }

    @Test
    fun checkWithNoMessagesKeepsNewestId() {
        val (checked, _) = Inbox().add("a").receive("a", listOf(message("1", 1)))

        val (next, _) = checked.receive("a", emptyList())

        assertEquals("1", next.newestIds["a"])
    }

    @Test
    fun receiveIgnoresRemovedTopic() {
        val inbox = Inbox().add("a")

        val (next, toNotify) = inbox.receive("gone", listOf(message("1", 1)))

        assertEquals(inbox, next)
        assertEquals(emptyList<Message>(), toNotify)
    }

    @Test
    fun addingTwiceKeepsOneCopy() {
        assertEquals(listOf("a"), Inbox().add("a").add("a").topics)
    }

    @Test
    fun removeDropsTheTopicAndItsMessages() {
        val (withA, _) = Inbox().add("a").receive("a", listOf(message("1", 1)))
        val (both, _) = withA.add("b").receive("b", listOf(message("2", 2)))

        val next = both.remove("a")

        assertEquals(listOf("b"), next.topics)
        assertEquals(listOf("2"), next.messages.map { it.id })
        assertEquals(setOf("b"), next.newestIds.keys)
        assertEquals(setOf("b"), next.checkedTopics)
    }

    @Test
    fun jsonRoundTrip() {
        val (withA, _) = Inbox().add("a").receive("a", listOf(message("1", 1)))
        val inbox = withA.add("b")

        assertEquals(inbox, Ntfy.inboxFromJson(Ntfy.inboxToJson(inbox)))
        assertEquals(null, Ntfy.inboxFromJson(null))
    }

    @Test
    fun singleTopicFromVersionTwoMovesOver() {
        val oldMessages = Ntfy.toJson(listOf(message("2", 2), message("1", 1)))

        val inbox = Ntfy.inboxFromSingleTopic("a", oldMessages, checkedOnce = true)

        assertEquals(listOf("a"), inbox.topics)
        assertEquals(listOf("a", "a"), inbox.messages.map { it.topic })
        assertEquals(mapOf("a" to "2"), inbox.newestIds)
        assertEquals(setOf("a"), inbox.checkedTopics)
        assertEquals(Inbox(), Ntfy.inboxFromSingleTopic(null, null, checkedOnce = false))
    }
}
