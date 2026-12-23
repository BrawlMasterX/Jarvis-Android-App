package com.example.jarvis.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Typ eines Anhangs an einer Chat-Nachricht (Foto vs. Datei).
 */
enum class AttachmentType {
    PHOTO,
    FILE
}

/**
 * Quelle eines Anhangs — wird vom "+"-BottomSheet im Chat-Input gewählt
 * und von der Activity gematcht (Picker / Kamera / Document-Open).
 */
enum class AttachmentSource {
    /** Galerie / Foto auswählen (PickMultipleVisualMedia). */
    GALLERY,
    /** Kamera aufnehmen (TakePicturePreview). */
    CAMERA,
    /** Datei auswählen (OpenMultipleDocuments). */
    FILE
}

/**
 * Ein Anhang (Foto oder Datei), der einer [com.example.jarvis.ChatMessage] zugeordnet ist.
 *
 * Die eigentlichen Bytes liegen IMMER im internen Storage unter
 * `filesDir/attachments/<sessionId>/<fileName>` — das Attachment selbst
 * speichert nur Metadaten (und optional einen gekürzten Text-Extrakt für
 * nicht-binäre Dateien). Dadurch bleibt die Session-JSON klein und Bilder
 * können bei Bedarf (z.B. durch das [com.example.jarvis.tools.ReadAttachmentTool])
 * erneut abgerufen werden.
 */
data class Attachment(
    val id: String = UUID.randomUUID().toString(),
    val type: AttachmentType,
    /** Dateiname RELATIV zu filesDir/attachments/<sessionId>/ (z.B. "uuid.jpg"). */
    val fileName: String,
    /** Ursprünglicher Dateiname des Nutzers (für Anzeige + Prompt-Kontext). */
    val originalName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    /** Nur für Fotos: Breite/Höhe nach Kompression. */
    val width: Int? = null,
    val height: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /**
     * Gekürzter Text-Extrakt (nur bei lesbaren Textdateien, max. ~2000 Zeichen).
     * Wird als Prompt-Kontext-inline verwendet; der volle Inhalt bleibt am Disk.
     */
    val extractedText: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", if (type == AttachmentType.PHOTO) "photo" else "file")
        put("fileName", fileName)
        put("originalName", originalName)
        put("mimeType", mimeType ?: JSONObject.NULL)
        put("sizeBytes", sizeBytes)
        put("width", width ?: JSONObject.NULL)
        put("height", height ?: JSONObject.NULL)
        put("createdAt", createdAt)
        put("extractedText", extractedText ?: JSONObject.NULL)
    }

    companion object {
        fun fromJson(json: JSONObject): Attachment = Attachment(
            id = json.optString("id", UUID.randomUUID().toString()),
            type = if (json.optString("type") == "photo") AttachmentType.PHOTO else AttachmentType.FILE,
            fileName = json.optString("fileName", ""),
            originalName = json.optString("originalName", json.optString("fileName", "")),
            mimeType = json.optString("mimeType", "").ifBlank { null },
            sizeBytes = json.optLong("sizeBytes", 0L),
            width = json.optInt("width", 0).takeIf { it > 0 },
            height = json.optInt("height", 0).takeIf { it > 0 },
            createdAt = json.optLong("createdAt", System.currentTimeMillis()),
            extractedText = json.optString("extractedText", "").ifBlank { null }
        )

        fun toJsonArray(attachments: List<Attachment>): JSONArray =
            JSONArray().apply { attachments.forEach { put(it.toJson()) } }

        fun fromJsonArray(array: JSONArray?): List<Attachment> {
            if (array == null) return emptyList()
            return (0 until array.length()).mapNotNull { i ->
                runCatching { fromJson(array.getJSONObject(i)) }.getOrNull()
            }
        }
    }
}