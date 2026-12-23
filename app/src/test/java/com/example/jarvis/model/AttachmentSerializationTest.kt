package com.example.jarvis.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Unit-Tests für die Anhang-Metadaten-Serialisierung (Session-Persistenz).
 */
class AttachmentSerializationTest {

    @Test
    fun `photo attachment survives json round trip`() {
        val attachment = Attachment(
            type = AttachmentType.PHOTO,
            fileName = "abc.jpg",
            originalName = "foto.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 123_456,
            width = 1280,
            height = 720
        )
        val restored = Attachment.fromJson(attachment.toJson())
        assertEquals(attachment, restored)
    }

    @Test
    fun `file attachment with extracted text survives round trip`() {
        val attachment = Attachment(
            type = AttachmentType.FILE,
            fileName = "uuid_notes.txt",
            originalName = "notes.txt",
            mimeType = "text/plain",
            sizeBytes = 42,
            extractedText = "Hallo Welt"
        )
        val restored = Attachment.fromJson(attachment.toJson())
        assertEquals(attachment, restored)
        assertEquals("Hallo Welt", restored.extractedText)
    }

    @Test
    fun `missing optional fields default to null`() {
        val json = org.json.JSONObject("""{"type":"file","fileName":"f","originalName":"f.txt","sizeBytes":1}""")
        val attachment = Attachment.fromJson(json)
        assertNull(attachment.mimeType)
        assertNull(attachment.width)
        assertNull(attachment.extractedText)
    }

    @Test
    fun `json array round trip preserves order and content`() {
        val attachments = listOf(
            Attachment(type = AttachmentType.PHOTO, fileName = "a.jpg", originalName = "a.jpg", mimeType = null, sizeBytes = 1),
            Attachment(type = AttachmentType.FILE, fileName = "b.txt", originalName = "b.txt", mimeType = "text/plain", sizeBytes = 2, extractedText = "x")
        )
        val restored = Attachment.fromJsonArray(Attachment.toJsonArray(attachments))
        assertEquals(attachments, restored)
    }

    @Test
    fun `null array yields empty list`() {
        assertEquals(0, Attachment.fromJsonArray(null).size)
    }
}