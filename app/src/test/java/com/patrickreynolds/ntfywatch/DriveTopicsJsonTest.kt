package com.patrickreynolds.ntfywatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DriveTopicsJsonTest {
    @Test
    fun `a file written by the watch is read back the same`() {
        val file = TopicListFile(
            updatedAt = 5L,
            topics = listOf(
                SyncedTopic("https://ntfy.sh", "alpha", null, 3L),
                SyncedTopic("https://example.org", "beta", "Beta", 4L, deleted = true),
            ),
        )

        assertEquals(file, DriveTopics.fromJson(DriveTopics.toJson(file)))
    }

    @Test
    fun `a file written by the phone app is read`() {
        val phoneJson = """{"magic":"better-nfty-topics","version":1,"updatedAt":7,
            "topics":[{"baseUrl":"https://ntfy.sh","topic":"alpha","updatedAt":7,"deleted":false}]}"""

        val file = DriveTopics.fromJson(phoneJson)!!

        assertEquals(listOf(SyncedTopic("https://ntfy.sh", "alpha", null, 7L)), file.topics)
    }

    @Test
    fun `some other file is ignored`() {
        assertNull(DriveTopics.fromJson("""{"magic":"something-else","topics":[]}"""))
    }
}
