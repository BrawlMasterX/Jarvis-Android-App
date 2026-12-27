package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.SecureRandom

/**
 * Tool <random:int>: Generiert eine sichere Zufallszahl zwischen Start- und Endwert (inklusiv),
 * analog zu Python random.randint(start, end), unter Verwendung von SecureRandom (kryptografisch sicher, wie Python secrets).
 */
class RandomIntTool : Tool {

    companion object {
        private const val TAG = "RandomIntTool"
    }

    private val secureRandom = SecureRandom()

    override val tag: String = "random:int"
    /** Sicherheitsstufe 0 — reine Berechnung/Zufallsgenerierung, keine externen Zugriffe. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.HARMLESS
    override val description: String =
        "Generiert eine zufällige Ganzzahl (Zufallszahl) zwischen einem Start- und Endwert (inklusiv), genau wie Python random.randint(start, end). Verwendung: <random:int>{\"text\":\"1, 10\"}</random:int> oder <random:int>{\"start\":1,\"end\":10}</random:int>."

    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Start- und Endwert, z.B. '1, 10' oder '10 bis 100'",
        ),
        "start" to mapOf("type" to "integer", "description" to "Startwert (Minimum, inklusiv)"),
        "end" to mapOf("type" to "integer", "description" to "Endwert (Maximum, inklusiv)"),
    )

    override val promptRules: String = """
        ZUFALLSZAHL GENERIEREN (<random:int>):
        - Wenn der Nutzer eine Zufallszahl zwischen zwei Zahlen benötigt (z.B. "Würfle von 1 bis 6", "Zufallszahl zwischen 10 und 50", "Wähle eine Zahl von 1 bis 100"), rufe <random:int> auf.
        - Syntax genau wie Python random.randint(start, end):
          * Als Text: <random:int>{"text":"1, 6"}</random:int> oder <random:int>{"text":"1 bis 100"}</random:int>
          * Als JSON-Felder: <random:int>{"start":1,"end":10}</random:int>
        - Start- und Endwert sind beide INKLUSIVE.
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        Log.d(TAG, "RandomIntTool.execute aufgerufen mit args=$args")

        return withContext(Dispatchers.Default) {
            try {
                var start: Int? = null
                var end: Int? = null

                // 1. Prüfe explizite JSON-Schlüssel (start, end, min, max)
                if (args.has("start")) {
                    val isValidValue = (args.optInt("start", Int.MIN_VALUE) != Int.MIN_VALUE) || !args.isNull("start")
                    if (isValidValue) {
                        start = args.optInt("start")
                    }
                }
                if ((args.has("min")) && (start == null)) {
                    val minVal = args.optInt("min", Int.MIN_VALUE)
                    if (minVal != Int.MIN_VALUE) {
                        start = minVal
                    }
                }
                if (args.has("end")) {
                    val isValidValue = (args.optInt("end", Int.MIN_VALUE) != Int.MIN_VALUE) || !args.isNull("end")
                    if (isValidValue) {
                        end = args.optInt("end")
                    }
                }
                if ((args.has("max")) && (end == null)) {
                    val maxVal = args.optInt("max", Int.MIN_VALUE)
                    if (maxVal != Int.MIN_VALUE) {
                        end = maxVal
                    }
                }

                // 2. Falls nicht direkt gefunden, extrahiere via ToolArgs oder parse aus String
                if ((start == null) || (end == null)) {
                    val rawText = ToolArgs.extractValue(args)?.trim().orEmpty()
                    if (rawText.isNotEmpty()) {
                        val regex = Regex("-?\\d+")
                        val matches = regex.findAll(rawText).map { it.value.toInt() }.toList()
                        if (matches.size >= 2) {
                            start = matches[0]
                            end = matches[1]
                        } else if (matches.size == 1) {
                            start = 0
                            end = matches[0]
                        }
                    }
                }

                if ((start == null) || (end == null)) {
                    return@withContext "FEHLER bei <random:int>: Es wurden keine gültigen Start- und Endzahlen übergeben. Beispiel: <random:int>{\"text\":\"1, 10\"}</random:int> oder <random:int>{\"start\":1,\"end\":10}</random:int>."
                }

                val minVal = minOf(start, end)
                val maxVal = maxOf(start, end)

                // Verwende SecureRandom (kryptografisch sicher, analog zu Python secrets)
                val rangeSize = (maxVal.toLong() - minVal.toLong() + 1)
                val result: Int = if (rangeSize <= 0) {
                    minVal
                } else if (rangeSize <= Int.MAX_VALUE) {
                    minVal + secureRandom.nextInt(rangeSize.toInt())
                } else {
                    (minVal + (secureRandom.nextDouble() * rangeSize).toLong()).toInt()
                }

                "Zufallszahl (randint($minVal, $maxVal)): $result"
            } catch (e: Exception) {
                Log.e(TAG, "Fehler bei Zufallsgenerierung", e)
                "FEHLER bei <random:int>: ${e.message ?: "Unbekannter Fehler"}"
            }
        }
    }
}
