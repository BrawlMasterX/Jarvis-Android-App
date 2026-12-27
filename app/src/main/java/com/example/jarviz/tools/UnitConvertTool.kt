package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Erweitertes Tool <unit:convert>: Konvertiert physikalische Größen, Einheiten,
 * Gewicht, Länge, Volumen, Temperatur, Zeit, Datenmenge und Geschwindigkeit.
 */
class UnitConvertTool : Tool {

    private val TAG = "UnitConvertTool"

    override val tag: String = "unit:convert"
    /** Sicherheitsstufe 0 — reine Umrechnung, keine externen Zugriffe. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.HARMLESS
    override val description: String =
        "Konvertiert Einheiten: Länge (m, km, mi, ft, in), Gewicht/Masse (kg, g, mg, lb, oz, pfund, unze), Volumen (l, ml, gal), Temperatur (c, f, k), Geschwindigkeit (km/h, m/s, mph) und Speicher (MB, GB, etc.). Beispiel: '5 lb in kg' oder '2 l in ml'."
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Umrechnungsanfrage, z.B. '5 lb in kg', '2 l in ml' oder '100 km/h in mph'"
        )
    )

    override val promptRules: String = """
        EINHEITEN & GRÖSSEN UMRECHNEN (<unit:convert>):
        - Wenn der Nutzer Einheiten umrechnen möchte, rufe <unit:convert> auf.
        - Unterstützte Einheiten & Aliase:
          * Länge: mm, cm, m, km, inch, in, zoll, ft, foot, fuß, yd, yard, mi, meile, meilen
          * Masse/Gewicht: mg, g, kg, t, tonne, oz, unze, unzen, lb, lbs, pfund, pfund
          * Volumen: ml, l, liter, m3, gal, gallone
          * Zeit: s, sekunde, min, minute, h, stunde, d, tag
          * Daten: b, kb, mb, gb, tb
          * Geschwindigkeit: km/h, m/s, mph
          * Temperatur: c, celsius, f, fahrenheit, k, kelvin
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val query = ToolArgs.extractValue(args)?.trim().orEmpty()
        Log.d(TAG, "UnitConvertTool.execute mit query='$query'")

        if (query.isBlank()) {
            return ToolArgs.invalidArgsFeedback(tag)
        }

        return withContext(Dispatchers.Default) {
            try {
                convert(query)
            } catch (e: Exception) {
                "FEHLER bei <unit:convert>: ${e.message ?: "Ungültiges Format"} (Beispiel: '5 lb in kg')"
            }
        }
    }

    private fun convert(query: String): String {
        val normalized = query.lowercase()
            .replace(" zu ", " in ")
            .replace(" nach ", " in ")
            .replace("=", " in ")
        val parts = normalized.split(" in ")
        if (parts.size != 2) {
            throw IllegalArgumentException("Format erwartet: '[Zahl] [Quelleinheit] in [Zieleinheit]', z.B. '5 lb in kg'.")
        }

        val leftPart = parts[0].trim()
        val targetUnit = parts[1].trim()

        val leftTokens = leftPart.split(Regex("\\s+"))
        if (leftTokens.size != 2) {
            throw IllegalArgumentException("Linke Seite muss Zahl und Einheit sein, z.B. '5 lb'.")
        }

        val value = leftTokens[0].toDoubleOrNull()
            ?: throw IllegalArgumentException("Ungültige Zahl: '${leftTokens[0]}'")
        val sourceUnit = leftTokens[1]

        val result = performConversion(value, sourceUnit, targetUnit)
        return "Umrechnung: $query → $result $targetUnit"
    }

    private fun performConversion(value: Double, src: String, dst: String): String {
        // 1. Länge -> Meter
        val m = when (src) {
            "mm", "millimeter" -> value / 1000.0
            "cm", "zentimeter" -> value / 100.0
            "m", "meter" -> value
            "km", "kilometer" -> value * 1000.0
            "in", "inch", "zoll" -> value * 0.0254
            "ft", "foot", "fuss", "fuß" -> value * 0.3048
            "yd", "yard" -> value * 0.9144
            "mi", "meile", "meilen" -> value * 1609.344
            else -> null
        }
        if (m != null) {
            val res = when (dst) {
                "mm", "millimeter" -> m * 1000.0
                "cm", "zentimeter" -> m * 100.0
                "m", "meter" -> m
                "km", "kilometer" -> m / 1000.0
                "in", "inch", "zoll" -> m / 0.0254
                "ft", "foot", "fuss", "fuß" -> m / 0.3048
                "yd", "yard" -> m / 0.9144
                "mi", "meile", "meilen" -> m / 1609.344
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Länge")
            }
            return format(res)
        }

        // 2. Masse / Gewicht -> Gramm
        val g = when (src) {
            "mg", "milligramm" -> value / 1000.0
            "g", "gramm" -> value
            "kg", "kilogramm" -> value * 1000.0
            "t", "tonne", "tonnen" -> value * 1_000_000.0
            "oz", "unze", "unzen" -> value * 28.349523125
            "lb", "lbs", "pfund" -> value * 453.59237
            else -> null
        }
        if (g != null) {
            val res = when (dst) {
                "mg", "milligramm" -> g * 1000.0
                "g", "gramm" -> g
                "kg", "kilogramm" -> g / 1000.0
                "t", "tonne", "tonnen" -> g / 1_000_000.0
                "oz", "unze", "unzen" -> g / 28.349523125
                "lb", "lbs", "pfund" -> g / 453.59237
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Gewicht")
            }
            return format(res)
        }

        // 3. Volumen -> Liter
        val l = when (src) {
            "ml", "milliliter" -> value / 1000.0
            "l", "liter" -> value
            "m3", "kubikmeter" -> value * 1000.0
            "gal", "gallone", "gallonen" -> value * 3.785411784
            else -> null
        }
        if (l != null) {
            val res = when (dst) {
                "ml", "milliliter" -> l * 1000.0
                "l", "liter" -> l
                "m3", "kubikmeter" -> l / 1000.0
                "gal", "gallone", "gallonen" -> l / 3.785411784
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Volumen")
            }
            return format(res)
        }

        // 4. Temperatur (inkl. K→F/F→K über Celsius als Zwischenschritt)
        if (src in setOf("c", "celsius") && dst in setOf("f", "fahrenheit")) return format(value * 9.0 / 5.0 + 32.0)
        if (src in setOf("f", "fahrenheit") && dst in setOf("c", "celsius")) return format((value - 32.0) * 5.0 / 9.0)
        if (src in setOf("c", "celsius") && dst in setOf("k", "kelvin")) return format(value + 273.15)
        if (src in setOf("k", "kelvin") && dst in setOf("c", "celsius")) return format(value - 273.15)
        // K ↔ F: 0 K = -273.15 °F; Steigung F/K = 9/5.
        if (src in setOf("k", "kelvin") && dst in setOf("f", "fahrenheit")) return format((value - 273.15) * 9.0 / 5.0 + 32.0)
        if (src in setOf("f", "fahrenheit") && dst in setOf("k", "kelvin")) return format((value - 32.0) * 5.0 / 9.0 + 273.15)

        // 5. Geschwindigkeit -> m/s
        val ms = when (src) {
            "m/s" -> value
            "km/h" -> value / 3.6
            "mph" -> value * 0.44704
            else -> null
        }
        if (ms != null) {
            val res = when (dst) {
                "m/s" -> ms
                "km/h" -> ms * 3.6
                "mph" -> ms / 0.44704
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Geschwindigkeit")
            }
            return format(res)
        }

        // 6. Zeit -> Sekunden (einfache Faktormatrix, SI-Basis sekunde)
        val sec = when (src) {
            "s", "sek", "sekunde", "sekunden", "sec", "second", "seconds" -> value
            "min", "minute", "minuten" -> value * 60.0
            "h", "stunde", "stunden", "hour", "hours" -> value * 3600.0
            "d", "tag", "tage", "day", "days" -> value * 86400.0
            else -> null
        }
        if (sec != null) {
            val res = when (dst) {
                "s", "sek", "sekunde", "sekunden", "sec", "second", "seconds" -> sec
                "min", "minute", "minuten" -> sec / 60.0
                "h", "stunde", "stunden", "hour", "hours" -> sec / 3600.0
                "d", "tag", "tage", "day", "days" -> sec / 86400.0
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Zeit")
            }
            return format(res)
        }

        // 7. Datenmenge -> Bytes (binär, 1024-basiert, wie im promptRules versprochen)
        val bytes = when (src) {
            "b", "byte", "bytes" -> value
            "kb", "kbyte", "kilobyte" -> value * 1024.0
            "mb", "mbyte", "megabyte" -> value * 1024.0 * 1024.0
            "gb", "gbyte", "gigabyte" -> value * 1024.0 * 1024.0 * 1024.0
            "tb", "tbyte", "terabyte" -> value * 1024.0 * 1024.0 * 1024.0 * 1024.0
            else -> null
        }
        if (bytes != null) {
            val res = when (dst) {
                "b", "byte", "bytes" -> bytes
                "kb", "kbyte", "kilobyte" -> bytes / 1024.0
                "mb", "mbyte", "megabyte" -> bytes / (1024.0 * 1024.0)
                "gb", "gbyte", "gigabyte" -> bytes / (1024.0 * 1024.0 * 1024.0)
                "tb", "tbyte", "terabyte" -> bytes / (1024.0 * 1024.0 * 1024.0 * 1024.0)
                else -> throw IllegalArgumentException("Unbekannte Zieleinheit '$dst' für Datenmenge")
            }
            return format(res)
        }

        throw IllegalArgumentException("Inkompatible oder unbekannte Einheiten: '$src' nach '$dst'")
    }

    private fun format(v: Double): String {
        val rounded = BigDecimal(v).round(MathContext(8, RoundingMode.HALF_UP))
        return rounded.stripTrailingZeros().toPlainString()
    }
}