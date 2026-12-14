package com.patrickreynolds.ntfywatch

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Reads and writes the topic list that the better-nfty phone app also keeps, in the hidden app folder of Google Drive. */
object DriveTopics {
    const val FILE_NAME = "better-nfty-topics.json"
    private const val SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private const val FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
    private const val TIMEOUT_MS = 15_000

    /** Blocks. Needs a screen from the user the first time (see [AuthorizationResult.hasResolution]). */
    fun authorize(context: Context): AuthorizationResult {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()
        return Tasks.await(Identity.getAuthorizationClient(context).authorize(request))
    }

    /** For background use: syncs only if the user signed in before, and never shows a screen. Returns null when it did nothing. */
    fun syncIfSignedIn(context: Context): Result<SyncOutcome>? {
        if (Saved(context).lastDriveSyncMs == 0L) return null
        return runCatching {
            val authorization = authorize(context)
            val token = authorization.accessToken
            if (authorization.hasResolution() || token == null) return null
            sync(context, token)
        }
    }

    fun resultFromIntent(context: Context, data: Intent?): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    /** Blocks. Merges this watch's topics with Drive and returns the topics to keep, or throws. */
    fun sync(context: Context, token: String): SyncOutcome {
        val saved = Saved(context)
        val now = System.currentTimeMillis()
        val remote = read(token)
        val remoteForThisServer = remote?.copy(topics = remote.topics.filter { it.baseUrl == Ntfy.SERVER })
        val otherServers = remote?.topics.orEmpty().filter { it.baseUrl != Ntfy.SERVER }
        val local = saved.inbox.topics.map { SyncedTopic(Ntfy.SERVER, it, null, now) }
        val plan = TopicSyncPlanner.plan(local, saved.syncedTopics, remoteForThisServer, now)
        write(token, plan.file.copy(topics = plan.file.topics + otherServers))
        saved.inbox = applyToInbox(saved.inbox, plan)
        saved.syncedTopics = plan.liveKeys
        saved.lastDriveSyncMs = now
        return SyncOutcome(plan.addLocally.size, plan.removeLocally.size)
    }

    private fun applyToInbox(inbox: Inbox, plan: SyncPlan): Inbox {
        val added = plan.addLocally.map { it.topic }.filter { Ntfy.isValidTopic(it) }.fold(inbox) { acc, topic -> acc.add(topic) }
        return plan.removeLocally.fold(added) { acc, key -> acc.remove(key.topic) }
    }

    fun toJson(file: TopicListFile): String = JSONObject()
        .put("magic", file.magic)
        .put("version", file.version)
        .put("updatedAt", file.updatedAt)
        .put("topics", JSONArray(file.topics.map { topicToJson(it) }))
        .toString()

    fun fromJson(json: String): TopicListFile? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (root.optString("magic") != TopicListFile.FILE_MAGIC) return null
        val topics = root.optJSONArray("topics") ?: JSONArray()
        return TopicListFile(
            version = root.optInt("version", TopicListFile.FILE_VERSION),
            updatedAt = root.optLong("updatedAt"),
            topics = (0 until topics.length()).map { topicFromJson(topics.getJSONObject(it)) },
        )
    }

    private fun topicToJson(topic: SyncedTopic) = JSONObject()
        .put("baseUrl", topic.baseUrl)
        .put("topic", topic.topic)
        .put("displayName", topic.displayName ?: JSONObject.NULL)
        .put("updatedAt", topic.updatedAt)
        .put("deleted", topic.deleted)

    private fun topicFromJson(json: JSONObject) = SyncedTopic(
        baseUrl = json.getString("baseUrl"),
        topic = json.getString("topic"),
        displayName = if (json.isNull("displayName")) null else json.getString("displayName"),
        updatedAt = json.getLong("updatedAt"),
        deleted = json.optBoolean("deleted", false),
    )

    private fun read(token: String): TopicListFile? {
        val fileId = findFileId(token) ?: return null
        return fromJson(request(token, "$FILES_URL/$fileId?alt=media", "GET", null, null))
    }

    private fun write(token: String, file: TopicListFile) {
        val json = toJson(file)
        val fileId = findFileId(token)
        if (fileId == null) create(token, json) else request(token, "$UPLOAD_URL/$fileId?uploadType=media", "PATCH", json, "application/json")
    }

    private fun findFileId(token: String): String? {
        val query = URLEncoder.encode("name = '$FILE_NAME'", "UTF-8")
        val body = request(token, "$FILES_URL?spaces=appDataFolder&q=$query&fields=files(id)", "GET", null, null)
        val files = JSONObject(body).optJSONArray("files") ?: return null
        return if (files.length() == 0) null else files.getJSONObject(0).getString("id")
    }

    private fun create(token: String, json: String) {
        val boundary = "better-nfty-boundary"
        val metadata = JSONObject().put("name", FILE_NAME).put("parents", JSONArray(listOf("appDataFolder"))).toString()
        val body = "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$metadata\r\n" +
            "--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$json\r\n--$boundary--"
        request(token, "$UPLOAD_URL?uploadType=multipart", "POST", body, "multipart/related; boundary=$boundary")
    }

    /** HttpURLConnection has no PATCH, so PATCH goes as POST with Google's method-override header. */
    private fun request(token: String, url: String, method: String, body: String?, contentType: String?): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Authorization", "Bearer $token")
        try {
            connection.requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") connection.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("Google Drive said $code")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}

data class SyncOutcome(val added: Int, val removed: Int)
