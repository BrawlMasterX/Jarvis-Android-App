package com.example.jarviz.tools

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Tool <math:solve>: Deterministischer Mathe-Engine mit Integralen, Ableitungen,
 * Statistik und robustem Fallback bei Textaufgaben / Fließtext.
 */
class MathSolveTool : Tool {

    private val TAG = "MathSolveTool"

    override val tag: String = "math:solve"
    /** Sicherheitsstufe 0 — reine Berechnung, keine externen Zugriffe. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.HARMLESS
    override val description: String =
        "Löst reine Rechnungen, Gleichungen, Statistik ('stats: ...'), Kurvenanalyse ('kurve: ...'), Ableitungen ('diff(expr, x)') und Integrale ('int(expr, a, b)'). WICHTIG: Nutze dieses Tool NUR für reine mathematische Ausdrücke. Bei Text- oder Wortaufgaben antworte bitte direkt in natürlicher Sprache OHNE Tool!"
    override val parameters: Map<String, Any> = mapOf(
        ToolArgs.CANONICAL_KEY to mapOf(
            "type" to "string",
            "description" to "Reine Rechenaufgabe, Gleichung, Statistik ('stats: ...'), Ableitung ('diff(...)') oder Integral ('int(...)')"
        )
    )

    override val promptRules: String = """
        MATHEMATIK (<math:solve>) & WORTAUFGABEN:
        - Nutze <math:solve> NUR für reine mathematische Ausdrücke, Gleichungen, Statistik-Befehle, Ableitungen oder Integrale.
        - WICHTIG BEI WORTAUFGABEN (z.B. "Wie hoch war der ursprüngliche Preis?"): Bei reinen Textaufgaben oder Fragen in natürlicher Sprache DARFST DU KEIN TOOL AUFRUFEN — antworte stattdessen direkt in Textform.
        - Syntax-Beispiele für das Tool:
          * Arithmetik: <math:solve>{"text":"17*23+144"}</math:solve>
          * Gleichung: <math:solve>{"text":"x^2 - 5x + 6 = 0"}</math:solve>
          * Ableitung: <math:solve>{"text":"diff(x^3 + 2*x, x)"}</math:solve>
          * Integral: <math:solve>{"text":"int(x^2, 0, 3)"}</math:solve>
          * Statistik: <math:solve>{"text":"stats: 4, 7, 12, 15, 22"}</math:solve>
        - Sollte das Tool melden, dass es sich um Fließtext handelt, antworte beim nächsten Mal direkt ohne Tool.
    """.trimIndent()

    override suspend fun execute(args: JSONObject, context: ToolContext): String {
        val input = ToolArgs.extractValue(args)?.trim().orEmpty()
        Log.d(TAG, "MathSolveTool.execute mit input='$input'")

        if (input.isEmpty()) {
            return "Hinweis für die KI: Die Eingabe für <math:solve> war leer. Bitte löse Textaufgaben direkt in natürlicher Sprache ohne Tool oder übergib eine gültige Rechnung."
        }

        // Wenn die Eingabe reiner Fließtext oder eine Wortaufgabe ist (keine Zahlen/Operatoren/Befehle),
        // gib eine freundliche Rückmeldung an die KI, damit sie ohne Tool antwortet.
        val hasMathIndicators = input.any { it.isDigit() || it in "+-*/^%=!(),;:" } ||
            input.startsWith("stats:", true) ||
            input.startsWith("statistik:", true) ||
            input.startsWith("diff(", true) ||
            input.startsWith("int(", true) ||
            input.startsWith("kurve:", true)

        if (!hasMathIndicators && input.length > 20) {
            return "Hinweis für die KI: '$input' ist eine Textaufgabe oder Fließtext. Dafür wird kein Tool benötigt — bitte beantworte die Frage direkt in natürlicher Sprache."
        }

        return withContext(Dispatchers.Default) {
            try {
                val lines = MathEngine.solveEquations(input)
                buildString {
                    appendLine("Eingabe: $input")
                    lines.forEach { appendLine(it) }
                }.trimEnd()
            } catch (e: MathEngineException) {
                Log.w(TAG, "MathEngineException für '$input': ${e.message}")
                "Hinweis für die KI: Konnte '$input' nicht als reinen Mathe-Ausdruck parsen (${e.message}). Bitte antworte direkt in natürlicher Sprache ohne Tool."
            } catch (e: Exception) {
                val err = "Hinweis für die KI: Ungültiger Ausdruck '$input'. Bitte antworte direkt ohne Tool."
                Log.e(TAG, err, e)
                err
            }
        }
    }
}