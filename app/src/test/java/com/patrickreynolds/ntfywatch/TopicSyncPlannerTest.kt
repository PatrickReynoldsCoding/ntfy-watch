package com.patrickreynolds.ntfywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicSyncPlannerTest {
    private val server = "https://ntfy.sh"
    private val now = 1_000_000L

    private fun topic(name: String, deleted: Boolean = false, updatedAt: Long = 1L) =
        SyncedTopic(server, name, null, updatedAt, deleted)

    private fun key(name: String) = TopicKey(server, name)
    private fun file(vararg topics: SyncedTopic) = TopicListFile(updatedAt = 1L, topics = topics.toList())

    @Test
    fun `first sync uploads every local topic and downloads nothing`() {
        val plan = TopicSyncPlanner.plan(listOf(topic("a"), topic("b")), emptySet(), null, now)

        assertTrue(plan.addLocally.isEmpty())
        assertTrue(plan.removeLocally.isEmpty())
        assertEquals(setOf(key("a"), key("b")), plan.liveKeys)
    }

    @Test
    fun `a topic only in Drive is added here`() {
        val plan = TopicSyncPlanner.plan(listOf(topic("a")), setOf(key("a")), file(topic("a"), topic("watch-added")), now)

        assertEquals(listOf(key("watch-added")), plan.addLocally.map { it.key })
        assertEquals(setOf(key("a"), key("watch-added")), plan.liveKeys)
    }

    @Test
    fun `a topic deleted here is deleted in Drive instead of coming back`() {
        val plan = TopicSyncPlanner.plan(emptyList(), setOf(key("a")), file(topic("a")), now)

        assertTrue(plan.addLocally.isEmpty())
        assertTrue(plan.liveKeys.isEmpty())
        assertTrue(plan.file.topics.single { it.key == key("a") }.deleted)
    }

    @Test
    fun `a topic deleted in Drive is deleted here`() {
        val plan = TopicSyncPlanner.plan(listOf(topic("a")), setOf(key("a")), file(topic("a", deleted = true)), now)

        assertEquals(listOf(key("a")), plan.removeLocally)
        assertTrue(plan.liveKeys.isEmpty())
    }

    @Test
    fun `a topic added here after another device deleted it stays`() {
        val plan = TopicSyncPlanner.plan(listOf(topic("a")), emptySet(), file(topic("a", deleted = true)), now)

        assertTrue(plan.removeLocally.isEmpty())
        assertEquals(setOf(key("a")), plan.liveKeys)
    }

    @Test
    fun `a topic known only from an old deletion is not added`() {
        val plan = TopicSyncPlanner.plan(emptyList(), emptySet(), file(topic("a", deleted = true)), now)

        assertTrue(plan.addLocally.isEmpty())
        assertTrue(plan.liveKeys.isEmpty())
    }

    @Test
    fun `deletions are forgotten after ninety days`() {
        val old = topic("a", deleted = true, updatedAt = now - TopicSyncPlanner.TOMBSTONE_KEEP_MILLIS - 1)
        val plan = TopicSyncPlanner.plan(emptyList(), emptySet(), file(old), now)

        assertNull(plan.file.topics.firstOrNull { it.key == key("a") })
    }

    @Test
    fun `syncing twice in a row changes nothing`() {
        val first = TopicSyncPlanner.plan(listOf(topic("a")), emptySet(), file(topic("b")), now)
        val second = TopicSyncPlanner.plan(listOf(topic("a"), topic("b")), first.liveKeys, first.file, now)

        assertTrue(second.addLocally.isEmpty())
        assertTrue(second.removeLocally.isEmpty())
        assertEquals(first.liveKeys, second.liveKeys)
    }
}
