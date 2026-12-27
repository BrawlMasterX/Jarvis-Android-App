package com.example.jarvis.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GetTimeTool : Tool {

    private val TAG = "GetTimeTool"

    override val tag: String = "get:time"
    /** Sicherheitsstufe 0 — reine Systemabfrage, keine externen Zugriffe. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.HARMLESS
    override val description: String = "Liefert die aktuelle Systemzeit und das Datum des Handys. Die Sekunden sind meist unnötig"
    override val parameters: Map<String, Any> = emptyMap()

    /** Tool-eigene Prompt-Regeln — vom ToolPromptBuilder generisch eingesammelt. */
    override val promptRules: String = """
        AKTUELLE ZEIT / DATUM (<get:time>):
        - Bei Fragen nach der aktuellen Uhrzeit oder dem aktuellen Datum rufe <get:time> auf — errate die Zeit NIEMALS selbst.
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        Log.d(TAG, "$TAG.execute aufgerufen")

        return withContext(Dispatchers.IO) {
            try {
                val formatter = SimpleDateFormat("EEEE, dd.MM.yyyy HH:mm:ss", Locale.getDefault())
                formatter.format(Date())
            } catch (e: Exception) {
                val err = "Fehler bei '$tag': ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }
    }
}
