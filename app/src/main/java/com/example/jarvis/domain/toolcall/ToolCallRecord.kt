package com.example.jarvis.domain.toolcall

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Ausführungsstatus eines Tool-Calls.
 */
enum class ToolCallStatus {
    RUNNING,
    SUCCESS,
    ERROR,
    SKIPPED
}

/**
 * Strukturiertes Datenmodell eines ausgeführten (oder fehlgeschlagenen) Tool-Calls.
 * Wird an die AI-Message angehängt, damit Tool-Nutzung in der History sichtbar
 * und persistent überlebt — anstatt nur als Text-Schnipsel im Flow zu existieren.
 */
data class ToolCallRecord(
    val id: String = UUID.randomUUID().toString(),
    val tag: String,
    val args: String,
    val status: ToolCallStatus,
    val result: String? = null,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
) {
    val durationMillis: Long?
        get() = finishedAt?.minus(startedAt)
}

// --- Serialisierung (für SessionManager / Persistenz) ---

fun ToolCallRecord.toJson(): JSONObject = JSONObject().apply {
    put("id", id)
    put("tag", tag)
    put("args", args)
    put("status", status.name)
    put("result", result ?: JSONObject.NULL)
    put("startedAt", startedAt)
    put("finishedAt", finishedAt ?: JSONObject.NULL)
}

fun toolCallRecordFromJson(json: JSONObject): ToolCallRecord = ToolCallRecord(
    id = json.optString("id", UUID.randomUUID().toString()),
    tag = json.optString("tag", ""),
    args = json.optString("args", ""),
    status = runCatching { ToolCallStatus.valueOf(json.optString("status", ToolCallStatus.SUCCESS.name)) }
        .getOrDefault(ToolCallStatus.SUCCESS),
    result = if (json.has("result") && !json.isNull("result")) json.optString("result") else null,
    startedAt = json.optLong("startedAt", 0L),
    finishedAt = if (json.has("finishedAt") && !json.isNull("finishedAt")) json.optLong("finishedAt") else null
)

fun List<ToolCallRecord>.toJsonArray(): JSONArray = JSONArray().also { arr ->
    for (record in this) arr.put(record.toJson())
}