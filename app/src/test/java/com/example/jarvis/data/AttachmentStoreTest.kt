package com.example.jarvis.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AttachmentStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `isBinaryFile detects known binary extensions`() {
        val fileJpg = tempFolder.newFile("photo.jpg")
        val filePng = tempFolder.newFile("image.png")
        val fileZip = tempFolder.newFile("archive.zip")
        val fileExe = tempFolder.newFile("setup.exe")

        assertTrue(AttachmentStore.isBinaryFile(fileJpg))
        assertTrue(AttachmentStore.isBinaryFile(filePng))
        assertTrue(AttachmentStore.isBinaryFile(fileZip))
        assertTrue(AttachmentStore.isBinaryFile(fileExe))
    }

    @Test
    fun `isBinaryFile detects text files correctly`() {
        val fileTxt = tempFolder.newFile("notes.txt").apply { writeText("Hallo Welt! Dies ist ein Text.") }
        val filePy = tempFolder.newFile("script.py").apply { writeText("print('Hello World')") }
        val fileJson = tempFolder.newFile("data.json").apply { writeText("{\"key\": \"value\"}") }

        assertFalse(AttachmentStore.isBinaryFile(fileTxt))
        assertFalse(AttachmentStore.isBinaryFile(filePy))
        assertFalse(AttachmentStore.isBinaryFile(fileJson))
    }

    @Test
    fun `isBinaryFile detects binary content with null bytes`() {
        val binaryFile = tempFolder.newFile("unknown.dat").apply {
            writeBytes(byteArrayOf(0x48, 0x65, 0x6C, 0x6C, 0x6F, 0x00, 0x57, 0x6F, 0x72, 0x6C, 0x64))
        }

        assertTrue(AttachmentStore.isBinaryFile(binaryFile))
    }

    @Test
    fun `readTextFromFile returns null for binary files`() {
        val zipFile = tempFolder.newFile("archive.zip").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x0A, 0x00, 0x00, 0x00))
        }

        val text = AttachmentStore.readTextFromFile(zipFile)
        assertNull(text)
    }

    @Test
    fun `readTextFromFile returns content for text files`() {
        val txtFile = tempFolder.newFile("info.txt").apply {
            writeText("Das ist ein Test-Text.")
        }

        val text = AttachmentStore.readTextFromFile(txtFile)
        assertEquals("Das ist ein Test-Text.", text)
    }
}
