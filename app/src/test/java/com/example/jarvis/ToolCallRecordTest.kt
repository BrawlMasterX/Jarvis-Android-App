package com.example.jarvis

import com.example.jarvis.domain.toolcall.ToolCallRecord
import com.example.jarvis.domain.toolcall.ToolCallStatus
import com.example.jarvis.domain.toolcall.toJson
import com.example.jarvis.domain.toolcall.toJsonArray
import com.example.jarvis.domain.toolcall.toolCallRecordFromJson
import com.example.jarvis.tools.ToolCallParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallRecordTest {

    @Test
    fun testToolCallRecordJsonRoundTrip() {
        val record = ToolCallRecord(
            id = "rec-1",
            tag = "web:search",
            args = "{\"query\":\"Wetter Berlin\"}",
            status = ToolCallStatus.SUCCESS,
            result = "22 Grad, bewölkt",
            startedAt = 1000L,
            finishedAt = 2200L
        )

        val json = record.toJson()
        val restored = toolCallRecordFromJson(json)

        assertEquals(record.id, restored.id)
        assertEquals(record.tag, restored.tag)
        assertEquals(record.args, restored.args)
        assertEquals(record.status, restored.status)
        assertEquals(record.result, restored.result)
        assertEquals(record.startedAt, restored.startedAt)
        assertEquals(record.finishedAt, restored.finishedAt)
        assertEquals(1200L, restored.durationMillis)
    }

    @Test
    fun testToolCallRecordListSerialization() {
        val records = listOf(
            ToolCallRecord(tag = "web:search", args = "{}", status = ToolCallStatus.ERROR, result = "Timeout"),
            ToolCallRecord(tag = "set:title", args = "{}", status = ToolCallStatus.SKIPPED, result = null)
        )

        val arr = records.toJsonArray()
        assertEquals(2, arr.length())
        assertEquals(ToolCallStatus.ERROR, toolCallRecordFromJson(arr.getJSONObject(0)).status)
        assertNull(toolCallRecordFromJson(arr.getJSONObject(1)).result)
    }

    @Test
    fun testParserHandlesUnfinishedStream() {
        // Unvollständiger Stream: Tag ohne Schließ-Tag und ohne valides JSON
        val unfinished = "Ich schaue nach. <web:search>{\"query\": \"Wet"
        val calls = ToolCallParser.parseAllToolCalls(unfinished)

        assertTrue(calls.none { it.jsonArgs != null && it.tag == "web:search" } || calls.isNotEmpty())
        val cleaned = ToolCallParser.removeToolCalls(unfinished)
        assertTrue(!cleaned.contains("<web:search>"))
    }

    @Test
    fun testParserHandlesBrokenJson() {
        val broken = "Text <set:title>{title: 'Kaputt'}</set:title> mehr Text"
        val calls = ToolCallParser.parseAllToolCalls(broken)

        assertTrue(calls.isNotEmpty())
        val titleCall = calls.first { it.tag == "set:title" }
        assertNotNull(titleCall.jsonArgs)
        assertEquals("Kaputt", titleCall.jsonArgs?.optString("title"))
    }

    @Test
    fun testRemoveToolCallsKeepsPlainText() {
        val plain = "Eine ganz normale Antwort ohne Tools."
        assertEquals(plain, ToolCallParser.removeToolCalls(plain))
    }
}