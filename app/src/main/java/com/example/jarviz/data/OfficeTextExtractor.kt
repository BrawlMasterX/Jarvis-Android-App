package com.example.jarviz.data

import android.util.Log
import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.File

/**
 * Textextraktion aus modernen Office Open XML-Dokumenten (.docx, .pptx, .xlsx) via Apache POI.
 * Alte Binärformate (.doc, .xls, .ppt) werden bewusst nicht unterstützt und beim Import abgelehnt.
 */
object OfficeTextExtractor {

    private const val TAG = "OfficeTextExtractor"
    private const val MAX_TEXT_CHARS = 20_000

    private val SUPPORTED_EXTENSIONS = setOf("docx", "pptx", "xlsx")

    private val OFFICE_MIME_MARKERS = listOf(
        "wordprocessingml", "presentationml", "spreadsheetml",
        "vnd.openxmlformats-officedocument"
    )

    fun isSupported(fileName: String, mimeType: String? = null): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in SUPPORTED_EXTENSIONS) return true
        val mime = mimeType?.lowercase() ?: return false
        return OFFICE_MIME_MARKERS.any { mime.contains(it) }
    }

    /** True, wenn die Datei ein veraltetes Binärformat (.doc, .xls, .ppt) ist. */
    fun isLegacyBinary(fileName: String, mimeType: String? = null): Boolean {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext in setOf("doc", "xls", "ppt")) return true
        val mime = mimeType?.lowercase() ?: return false
        return mime.contains("msword") || mime.contains("vnd.ms-excel") || mime.contains("vnd.ms-powerpoint")
    }

    fun extract(file: File, mimeType: String? = null): String? {
        if (!file.exists()) return null
        val ext = file.name.substringAfterLast('.', "").lowercase()

        return try {
            val text = when (ext) {
                "docx" -> extractDocxOoxml(file)
                "pptx" -> extractPptxOoxml(file)
                "xlsx" -> extractXlsxOoxml(file)
                else -> extractFallbackByMime(file, mimeType)
            }
            val res = text?.trim().orEmpty()
            Log.d(TAG, "Office Extrakt (${file.name}): ${res.length} Zeichen")
            res.take(MAX_TEXT_CHARS).ifBlank { "[Office-Dokument ohne extrahierbaren Text]" }
        } catch (e: Exception) {
            Log.w(TAG, "Office-Extrakt fehlgeschlagen: ${file.name}", e)
            "[Office-Dokument (${file.name}): Inhalt konnte wegen Formatfehler nicht gelesen werden]"
        }
    }

    private fun extractDocxOoxml(file: File): String {
        return XWPFDocument(file.inputStream()).use { doc ->
            val sb = StringBuilder()
            doc.paragraphs.forEach { p ->
                val t = p.text
                if (!t.isNullOrBlank()) {
                    sb.append(t).append("\n")
                }
            }
            doc.tables.forEach { table ->
                table.rows.forEach { row ->
                    row.tableCells.forEach { cell ->
                        val ct = cell.text?.trim()
                        if (!ct.isNullOrEmpty()) {
                            sb.append(ct).append("\t")
                        }
                    }
                    sb.append("\n")
                }
            }
            sb.toString()
        }
    }

    private fun extractPptxOoxml(file: File): String {
        return XMLSlideShow(file.inputStream()).use { ppt ->
            val sb = StringBuilder()
            ppt.slides.forEachIndexed { index, slide ->
                if (sb.isNotEmpty()) sb.append("\n\n")
                sb.append("--- Folie ${index + 1} ---\n")
                slide.shapes.forEach { shape ->
                    if (shape is org.apache.poi.xslf.usermodel.XSLFTextShape) {
                        val st = shape.text
                        if (!st.isNullOrBlank()) {
                            sb.append(st).append("\n")
                        }
                    }
                }
            }
            sb.toString()
        }
    }

    private fun extractXlsxOoxml(file: File): String {
        return XSSFWorkbook(file.inputStream()).use { wb ->
            val sb = StringBuilder()
            for (i in 0 until wb.numberOfSheets) {
                val sheet = wb.getSheetAt(i)
                sb.append("--- Blatt: ${sheet.sheetName} ---\n")
                sheet.forEach { row ->
                    row.forEach { cell ->
                        val v = cell.toString().trim()
                        if (v.isNotEmpty()) {
                            sb.append(v).append("\t")
                        }
                    }
                    sb.append("\n")
                }
                sb.append("\n")
            }
            sb.toString()
        }
    }

    private fun extractFallbackByMime(file: File, mimeType: String?): String? {
        val m = mimeType?.lowercase().orEmpty()
        return when {
            m.contains("wordprocessingml") || m.contains("document") -> extractDocxOoxml(file)
            m.contains("presentationml") -> extractPptxOoxml(file)
            m.contains("spreadsheetml") -> extractXlsxOoxml(file)
            else -> null
        }
    }
}