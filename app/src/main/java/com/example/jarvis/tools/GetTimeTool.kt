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
    override val description: String = "Liefert die aktuelle Systemzeit und das Datum des Handys. Die Sekunden sind meist unnötig"
    override val parameters: Map<String, Any> = emptyMap()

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
