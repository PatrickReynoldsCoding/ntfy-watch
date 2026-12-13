package com.patrickreynolds.ntfywatch

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class Message(val id: String, val time: Long, val title: String, val text: String, val topic: String = "")

data class Inbox(
    val topics: List<String> = emptyList(),
    val messages: List<Message> = emptyList(),
    val newestIds: Map<String, String> = emptyMap(),
    val checkedTopics: Set<String> = emptySet(),
) {
    fun add(topic: String): Inbox = if (topic in topics) this else copy(topics = topics + topic)

    fun remove(topic: String): Inbox = copy(
        topics = topics - topic,
        messages = messages.filter { it.topic != topic },
        newestIds = newestIds - topic,
        checkedTopics = checkedTopics - topic,
    )

    fun receive(topic: String, fetched: List<Message>): Pair<Inbox, List<Message>> {
        if (topic !in topics) return this to emptyList()
        val fromTopic = fetched.map { it.copy(topic = topic) }
        val fresh = Ntfy.unseen(messages, fromTopic)
        val toNotify = if (topic in checkedTopics) fresh else emptyList()
        val newestId = fromTopic.lastOrNull()?.id
        val next = copy(
            messages = Ntfy.merge(messages, fromTopic),
            newestIds = if (newestId == null) newestIds else newestIds + (topic to newestId),
            checkedTopics = checkedTopics + topic,
        )
        return next to toNotify
    }
}

object Ntfy {
    const val SERVER = "https://ntfy.sh"
    const val MESSAGES_KEPT = 30
    private const val FIRST_LOOK_BACK = "12h"
    private val VALID_TOPIC = Regex("^[-_A-Za-z0-9]{1,64}$")
    private val TIME_TODAY = DateTimeFormatter.ofPattern("HH:mm")
    private val TIME_OTHER_DAY = DateTimeFormatter.ofPattern("d MMM HH:mm")

    fun isValidTopic(topic: String) = VALID_TOPIC.matches(topic)

    fun pollUrl(topic: String, newestSeenId: String?) =
        "$SERVER/$topic/json?poll=1&since=${newestSeenId ?: FIRST_LOOK_BACK}"

    fun parse(body: String): List<Message> = body.lineSequence()
        .filter { it.isNotBlank() }
        .mapNotNull { runCatching { JSONObject(it) }.getOrNull() }
        .filter { it.optString("event") == "message" && it.has("id") }
        .map(::messageFrom)
        .toList()

    fun unseen(saved: List<Message>, fetched: List<Message>): List<Message> {
        val savedIds = saved.map { it.id }.toSet()
        return fetched.filter { it.id !in savedIds }
    }

    fun merge(saved: List<Message>, fetched: List<Message>): List<Message> =
        (fetched + saved).distinctBy { it.id }.sortedByDescending { it.time }.take(MESSAGES_KEPT)

    fun timeLabel(time: Long, now: Long, zone: ZoneId): String {
        val sent = Instant.ofEpochSecond(time).atZone(zone)
        val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        val format = if (sent.toLocalDate() == today) TIME_TODAY else TIME_OTHER_DAY
        return sent.format(format)
    }

    fun toJson(messages: List<Message>): String = JSONArray(messages.map(::jsonFrom)).toString()

    fun fromJson(json: String?): List<Message> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).map { messageFrom(array.getJSONObject(it)) }
    }

    fun inboxToJson(inbox: Inbox): String = JSONObject()
        .put("topics", JSONArray(inbox.topics))
        .put("messages", JSONArray(toJson(inbox.messages)))
        .put("newestIds", JSONObject(inbox.newestIds))
        .put("checkedTopics", JSONArray(inbox.checkedTopics.toList()))
        .toString()

    fun inboxFromJson(json: String?): Inbox? {
        val root = json?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        val newestIds = root.optJSONObject("newestIds") ?: JSONObject()
        return Inbox(
            topics = strings(root.optJSONArray("topics")),
            messages = fromJson(root.optJSONArray("messages")?.toString()),
            newestIds = newestIds.keys().asSequence().associateWith { newestIds.getString(it) },
            checkedTopics = strings(root.optJSONArray("checkedTopics")).toSet(),
        )
    }

    fun inboxFromSingleTopic(topic: String?, messagesJson: String?, checkedOnce: Boolean): Inbox {
        if (topic == null) return Inbox()
        val messages = fromJson(messagesJson).map { it.copy(topic = topic) }
        return Inbox(
            topics = listOf(topic),
            messages = messages,
            newestIds = messages.firstOrNull()?.let { mapOf(topic to it.id) }.orEmpty(),
            checkedTopics = if (checkedOnce) setOf(topic) else emptySet(),
        )
    }

    private fun strings(array: JSONArray?): List<String> =
        if (array == null) emptyList() else (0 until array.length()).map { array.getString(it) }

    private fun messageFrom(json: JSONObject) = Message(
        id = json.getString("id"),
        time = json.optLong("time"),
        title = json.optString("title"),
        text = json.optString("message"),
        topic = json.optString("topic"),
    )

    private fun jsonFrom(message: Message) = JSONObject()
        .put("id", message.id)
        .put("time", message.time)
        .put("title", message.title)
        .put("message", message.text)
        .put("topic", message.topic)
}
