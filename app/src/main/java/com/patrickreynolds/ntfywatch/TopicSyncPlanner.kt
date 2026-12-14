package com.patrickreynolds.ntfywatch

import java.util.concurrent.TimeUnit

data class TopicKey(val baseUrl: String, val topic: String)

data class SyncedTopic(
    val baseUrl: String,
    val topic: String,
    val displayName: String?,
    val updatedAt: Long,
    val deleted: Boolean = false
) {
    val key get() = TopicKey(baseUrl, topic)
}

data class TopicListFile(
    val magic: String = FILE_MAGIC,
    val version: Int = FILE_VERSION,
    val updatedAt: Long,
    val topics: List<SyncedTopic>
) {
    companion object {
        const val FILE_MAGIC = "better-nfty-topics"
        const val FILE_VERSION = 1
    }
}

data class SyncPlan(
    val addLocally: List<SyncedTopic>,
    val removeLocally: List<TopicKey>,
    val file: TopicListFile
) {
    val liveKeys: Set<TopicKey> get() = file.topics.filter { !it.deleted }.map { it.key }.toSet()
}

/**
 * Three-way merge of the topic list on this device, the list at the last sync, and the list in Drive.
 * The list at the last sync tells a topic added elsewhere apart from a topic deleted here.
 * Same rules as the phone app: a copy of TopicSyncPlanner.kt in
 * https://github.com/PatrickReynoldsCoding/better-nfty (see its README, "Drive sync"). Keep the two in step.
 */
object TopicSyncPlanner {
    val TOMBSTONE_KEEP_MILLIS = TimeUnit.DAYS.toMillis(90) // see the better-nfty README, "Drive sync"

    fun plan(local: List<SyncedTopic>, lastSynced: Set<TopicKey>, remote: TopicListFile?, now: Long): SyncPlan {
        val localByKey = local.associateBy { it.key }
        val remoteByKey = remote?.topics.orEmpty().associateBy { it.key }
        val addLocally = mutableListOf<SyncedTopic>()
        val removeLocally = mutableListOf<TopicKey>()
        val merged = mutableListOf<SyncedTopic>()

        (localByKey.keys + remoteByKey.keys + lastSynced).forEach { key ->
            val here = localByKey[key]
            val there = remoteByKey[key]
            val syncedBefore = key in lastSynced
            when {
                here != null && there != null && !there.deleted -> merged += there
                here != null && there != null && syncedBefore -> {
                    removeLocally += key
                    merged += there
                }
                here != null -> merged += here.copy(updatedAt = now, deleted = false)
                there != null && !there.deleted && syncedBefore -> merged += tombstone(there, now)
                there != null && !there.deleted -> {
                    addLocally += there
                    merged += there
                }
                there != null -> merged += there
                syncedBefore -> merged += SyncedTopic(key.baseUrl, key.topic, null, now, deleted = true)
            }
        }
        val kept = merged.filter { !it.deleted || now - it.updatedAt < TOMBSTONE_KEEP_MILLIS }
        return SyncPlan(addLocally, removeLocally, TopicListFile(updatedAt = now, topics = kept.sortedBy { "${it.baseUrl}/${it.topic}" }))
    }

    private fun tombstone(topic: SyncedTopic, now: Long) = topic.copy(updatedAt = now, deleted = true)
}
