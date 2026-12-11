package com.skoni.agentdeckpro

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId(prefix: String): String = "$prefix-${UUID.randomUUID()}"
fun nowMs(): Long = System.currentTimeMillis()

enum class ProxyMode { GLOBAL, NONE, MANUAL }

data class ProxyConfigData(
    val enabled: Boolean = false,
    val host: String = "",
    val port: Int = 8080
) {
    val isValid: Boolean get() = enabled && host.isNotBlank() && port in 1..65535
    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("host", host)
        .put("port", port)

    companion object {
        fun fromJson(obj: JSONObject?): ProxyConfigData {
            if (obj == null) return ProxyConfigData()
            return ProxyConfigData(
                enabled = obj.optBoolean("enabled", false),
                host = obj.optString("host", ""),
                port = obj.optInt("port", 8080)
            )
        }
    }
}

data class AccountSlot(
    val id: String = newId("slot"),
    val name: String,
    val url: String = "https://muse.ai",
    val division: String = "Umum",
    val proxyMode: ProxyMode = ProxyMode.GLOBAL,
    val proxy: ProxyConfigData = ProxyConfigData(),
    val createdAt: Long = nowMs(),
    val lastOpenedAt: Long = 0L,
    val openCount: Int = 0
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("url", url)
        .put("division", division)
        .put("proxyMode", proxyMode.name)
        .put("proxy", proxy.toJson())
        .put("createdAt", createdAt)
        .put("lastOpenedAt", lastOpenedAt)
        .put("openCount", openCount)

    companion object {
        fun fromJson(obj: JSONObject): AccountSlot = AccountSlot(
            id = obj.optString("id", newId("slot")),
            name = obj.optString("name", "Slot"),
            url = obj.optString("url", "https://muse.ai"),
            division = obj.optString("division", "Umum"),
            proxyMode = runCatching {
                ProxyMode.valueOf(obj.optString("proxyMode", ProxyMode.GLOBAL.name))
            }.getOrDefault(ProxyMode.GLOBAL),
            proxy = ProxyConfigData.fromJson(obj.optJSONObject("proxy")),
            createdAt = obj.optLong("createdAt", nowMs()),
            lastOpenedAt = obj.optLong("lastOpenedAt", 0L),
            openCount = obj.optInt("openCount", 0)
        )
    }
}

data class TeamRoom(
    val id: String = newId("room"),
    val name: String,
    val division: String = "Umum",
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("division", division).put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): TeamRoom = TeamRoom(
            id = obj.optString("id", newId("room")),
            name = obj.optString("name", "Ruangan"),
            division = obj.optString("division", "Umum"),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

data class TeamMessage(
    val id: String = newId("msg"),
    val roomId: String,
    val author: String,
    val body: String,
    val mentions: List<String> = emptyList(),
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("roomId", roomId)
        .put("author", author)
        .put("body", body)
        .put("mentions", JSONArray(mentions))
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): TeamMessage = TeamMessage(
            id = obj.optString("id", newId("msg")),
            roomId = obj.optString("roomId", ""),
            author = obj.optString("author", "Koordinator"),
            body = obj.optString("body", ""),
            mentions = obj.optJSONArray("mentions").toStringList(),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

data class Poll(
    val id: String = newId("poll"),
    val roomId: String,
    val question: String,
    val options: List<String>,
    val votes: Map<String, Int> = emptyMap(),
    val votedOption: String? = null,
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject {
        val votesJson = JSONObject()
        votes.forEach { (key, value) -> votesJson.put(key, value) }
        return JSONObject()
            .put("id", id)
            .put("roomId", roomId)
            .put("question", question)
            .put("options", JSONArray(options))
            .put("votes", votesJson)
            .put("votedOption", votedOption ?: JSONObject.NULL)
            .put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(obj: JSONObject): Poll {
            val votesObj = obj.optJSONObject("votes")
            val votes = mutableMapOf<String, Int>()
            votesObj?.keys()?.forEach { key -> votes[key] = votesObj.optInt(key, 0) }
            return Poll(
                id = obj.optString("id", newId("poll")),
                roomId = obj.optString("roomId", ""),
                question = obj.optString("question", ""),
                options = obj.optJSONArray("options").toStringList(),
                votes = votes,
                votedOption = if (obj.isNull("votedOption")) null else obj.optString("votedOption").ifBlank { null },
                createdAt = obj.optLong("createdAt", nowMs())
            )
        }
    }
}

enum class ApprovalStatus { PENDING, APPROVED, REJECTED }

data class ApprovalRequest(
    val id: String = newId("approval"),
    val title: String,
    val detail: String,
    val requester: String,
    val status: ApprovalStatus = ApprovalStatus.PENDING,
    val createdAt: Long = nowMs(),
    val decidedAt: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("detail", detail)
        .put("requester", requester).put("status", status.name)
        .put("createdAt", createdAt).put("decidedAt", decidedAt)

    companion object {
        fun fromJson(obj: JSONObject): ApprovalRequest = ApprovalRequest(
            id = obj.optString("id", newId("approval")),
            title = obj.optString("title", ""),
            detail = obj.optString("detail", ""),
            requester = obj.optString("requester", "Koordinator"),
            status = runCatching {
                ApprovalStatus.valueOf(obj.optString("status", ApprovalStatus.PENDING.name))
            }.getOrDefault(ApprovalStatus.PENDING),
            createdAt = obj.optLong("createdAt", nowMs()),
            decidedAt = obj.optLong("decidedAt", 0L)
        )
    }
}

data class ContentItem(
    val id: String = newId("content"),
    val title: String,
    val body: String,
    val tags: String = "",
    val status: String = "Draft",
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("title", title).put("body", body)
        .put("tags", tags).put("status", status).put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): ContentItem = ContentItem(
            id = obj.optString("id", newId("content")),
            title = obj.optString("title", ""),
            body = obj.optString("body", ""),
            tags = obj.optString("tags", ""),
            status = obj.optString("status", "Draft"),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

data class SkillItem(
    val id: String = newId("skill"),
    val name: String,
    val description: String,
    val instructions: String,
    val version: String = "1.0.0",
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("description", description)
        .put("instructions", instructions).put("version", version)
        .put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): SkillItem = SkillItem(
            id = obj.optString("id", newId("skill")),
            name = obj.optString("name", "Skill"),
            description = obj.optString("description", ""),
            instructions = obj.optString("instructions", ""),
            version = obj.optString("version", "1.0.0"),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

enum class BroadcastStatus { QUEUED, COPIED, OPENED }

data class BroadcastItem(
    val id: String = newId("broadcast"),
    val message: String,
    val targetSlotIds: List<String>,
    val status: BroadcastStatus = BroadcastStatus.QUEUED,
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("message", message)
        .put("targetSlotIds", JSONArray(targetSlotIds))
        .put("status", status.name).put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): BroadcastItem = BroadcastItem(
            id = obj.optString("id", newId("broadcast")),
            message = obj.optString("message", ""),
            targetSlotIds = obj.optJSONArray("targetSlotIds").toStringList(),
            status = runCatching {
                BroadcastStatus.valueOf(obj.optString("status", BroadcastStatus.QUEUED.name))
            }.getOrDefault(BroadcastStatus.QUEUED),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

data class ActivityEvent(
    val id: String = newId("event"),
    val type: String,
    val detail: String,
    val createdAt: Long = nowMs()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("type", type).put("detail", detail).put("createdAt", createdAt)

    companion object {
        fun fromJson(obj: JSONObject): ActivityEvent = ActivityEvent(
            id = obj.optString("id", newId("event")),
            type = obj.optString("type", "aktivitas"),
            detail = obj.optString("detail", ""),
            createdAt = obj.optLong("createdAt", nowMs())
        )
    }
}

data class AppState(
    val slots: List<AccountSlot> = listOf(AccountSlot(name = "Slot 1", division = "Koordinator")),
    val rooms: List<TeamRoom> = listOf(TeamRoom(name = "Ruang Utama", division = "Umum")),
    val messages: List<TeamMessage> = emptyList(),
    val polls: List<Poll> = emptyList(),
    val approvals: List<ApprovalRequest> = emptyList(),
    val contents: List<ContentItem> = emptyList(),
    val skills: List<SkillItem> = emptyList(),
    val broadcasts: List<BroadcastItem> = emptyList(),
    val events: List<ActivityEvent> = emptyList(),
    val globalProxy: ProxyConfigData = ProxyConfigData(),
    val updateRepo: String = ""
) {
    fun withEvent(type: String, detail: String): AppState =
        copy(events = (listOf(ActivityEvent(type = type, detail = detail)) + events).take(300))

    fun toJson(): JSONObject = JSONObject()
        .put("slots", JSONArray(slots.map { it.toJson() }))
        .put("rooms", JSONArray(rooms.map { it.toJson() }))
        .put("messages", JSONArray(messages.map { it.toJson() }))
        .put("polls", JSONArray(polls.map { it.toJson() }))
        .put("approvals", JSONArray(approvals.map { it.toJson() }))
        .put("contents", JSONArray(contents.map { it.toJson() }))
        .put("skills", JSONArray(skills.map { it.toJson() }))
        .put("broadcasts", JSONArray(broadcasts.map { it.toJson() }))
        .put("events", JSONArray(events.map { it.toJson() }))
        .put("globalProxy", globalProxy.toJson())
        .put("updateRepo", updateRepo)

    companion object {
        fun fromJson(obj: JSONObject): AppState = AppState(
            slots = obj.optJSONArray("slots").toObjectList { AccountSlot.fromJson(it) }
                .ifEmpty { listOf(AccountSlot(name = "Slot 1", division = "Koordinator")) },
            rooms = obj.optJSONArray("rooms").toObjectList { TeamRoom.fromJson(it) }
                .ifEmpty { listOf(TeamRoom(name = "Ruang Utama", division = "Umum")) },
            messages = obj.optJSONArray("messages").toObjectList { TeamMessage.fromJson(it) },
            polls = obj.optJSONArray("polls").toObjectList { Poll.fromJson(it) },
            approvals = obj.optJSONArray("approvals").toObjectList { ApprovalRequest.fromJson(it) },
            contents = obj.optJSONArray("contents").toObjectList { ContentItem.fromJson(it) },
            skills = obj.optJSONArray("skills").toObjectList { SkillItem.fromJson(it) },
            broadcasts = obj.optJSONArray("broadcasts").toObjectList { BroadcastItem.fromJson(it) },
            events = obj.optJSONArray("events").toObjectList { ActivityEvent.fromJson(it) },
            globalProxy = ProxyConfigData.fromJson(obj.optJSONObject("globalProxy")),
            updateRepo = obj.optString("updateRepo", "")
        )
    }
}

fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { index -> optString(index, "") }.filter { it.isNotBlank() }
}

fun <T> JSONArray?.toObjectList(mapper: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    val result = mutableListOf<T>()
    for (index in 0 until length()) {
        optJSONObject(index)?.let { result += mapper(it) }
    }
    return result
}

fun extractMentions(body: String, knownNames: List<String>): List<String> {
    val found = mutableListOf<String>()
    knownNames.forEach { name ->
        val token = "@" + name.replace(" ", "")
        if (body.contains(token, ignoreCase = true)) found += name
    }
    Regex("""@([A-Za-z0-9_.-]+)""").findAll(body).forEach { match ->
        val value = match.groupValues[1]
        if (found.none { it.replace(" ", "").equals(value, ignoreCase = true) }) found += value
    }
    return found.distinct()
}
