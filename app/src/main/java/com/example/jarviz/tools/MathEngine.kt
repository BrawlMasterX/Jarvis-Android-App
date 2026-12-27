package com.example.jarviz.tools

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

class MathEngineException(message: String) : Exception(message)

/**
 * Vollständiger, erweiterter Mathe-Engine:
 *  - Arithmetik, Funktionen, Konstanten, Prozent, Fakultät, deutscher Dezimal-Komma
 *  - Schritt-für-Schritt Gleichungslöser & Numerik (Newton-Raphson)
 *  - Numerische Integration via Simpson-Regel (`int(expr, a, b)`)
 *  - Symbolische Ableitungen (diff) & Kurvendiskussion (Nullstellen, Extrema)
 *  - Statistik (Mittelwert, Median, Varianz, Standardabweichung, Quartile)
 *  - LaTeX-Formatierung (erhält $...$ für mathematische Notation)
 */
object MathEngine {

    /** Formatiert LaTeX-Ausdrücke ($...$, \times, \frac, etc.) in saubere Unicode-Mathematik für die UI. */
    fun formatMathForDisplay(raw: String): String {
        var s = raw
        s = s.replace(Regex("""\$([^$]+)\$""")) { m ->
            formatMathExpression(m.groupValues[1])
        }
        s = formatMathExpression(s)
        return s.trim()
    }

    private fun formatMathExpression(expr: String): String {
        var s = expr
        s = s.replace("""\times""", "×")
            .replace("""\cdot""", "·")
            .replace("""\div""", "/")
            .replace("""\pm""", "±")
            .replace("""\approx""", "≈")
            .replace("""\leq""", "≤")
            .replace("""\geq""", "≥")
            .replace("""\int""", "∫")
            .replace("""\sum""", "∑")
            .replace("""\alpha""", "α")
            .replace("""\beta""", "β")
            .replace("""\pi""", "π")
            .replace("""\theta""", "θ")
            .replace("""\Delta""", "Δ")
            .replace("""\sigma""", "σ")

        s = FRACTION_LATEX_REGEX.replace(s) { m ->
            "(${m.groupValues[1]}) / (${m.groupValues[2]})"
        }

        s = s.replace("""\sin""", "sin")
            .replace("""\cos""", "cos")
            .replace("""\tan""", "tan")
            .replace("""\ln""", "ln")
            .replace("""\log""", "log")
            .replace("""\sqrt""", "√")

        return s
    }

    private val FRACTION_LATEX_REGEX = Regex("""\\frac\s*\{([^}]+)\}\s*\{([^}]+)\}""")

    fun cleanLaTeX(raw: String): String = formatMathForDisplay(raw)

    // ------------------------------------------------------------------
    // AST & Symbolische Ableitung / LaTeX
    // ------------------------------------------------------------------

    sealed class AstNode {
        abstract fun eval(env: Map<String, Double>): Double
        abstract fun diff(varName: Char): AstNode
        abstract fun toLaTeX(): String
        abstract override fun toString(): String
    }

    data class NumNode(val value: Double) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = value
        override fun diff(varName: Char): AstNode = NumNode(0.0)
        override fun toLaTeX(): String = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()
        override fun toString(): String = toLaTeX()
    }

    data class VarNode(val name: Char) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = env[name.toString()] ?: throw MathEngineException("Variable '$name' nicht belegt.")
        override fun diff(varName: Char): AstNode = if (name == varName) NumNode(1.0) else NumNode(0.0)
        override fun toLaTeX(): String = name.toString()
        override fun toString(): String = name.toString()
    }

    data class AddNode(val left: AstNode, val right: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = left.eval(env) + right.eval(env)
        override fun diff(varName: Char): AstNode = AddNode(left.diff(varName), right.diff(varName))
        override fun toLaTeX(): String = "{${left.toLaTeX()} + ${right.toLaTeX()}}"
        override fun toString(): String = "($left + $right)"
    }

    data class SubNode(val left: AstNode, val right: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = left.eval(env) - right.eval(env)
        override fun diff(varName: Char): AstNode = SubNode(left.diff(varName), right.diff(varName))
        override fun toLaTeX(): String = "{${left.toLaTeX()} - ${right.toLaTeX()}}"
        override fun toString(): String = "($left - $right)"
    }

    data class MulNode(val left: AstNode, val right: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = left.eval(env) * right.eval(env)
        override fun diff(varName: Char): AstNode = AddNode(MulNode(left.diff(varName), right), MulNode(left, right.diff(varName)))
        override fun toLaTeX(): String = "${left.toLaTeX()} \\cdot ${right.toLaTeX()}"
        override fun toString(): String = "$left * $right"
    }

    data class DivNode(val left: AstNode, val right: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double {
            val r = right.eval(env)
            if (r == 0.0) throw MathEngineException("Division durch Null.")
            return left.eval(env) / r
        }
        override fun diff(varName: Char): AstNode = DivNode(
            SubNode(MulNode(left.diff(varName), right), MulNode(left, right.diff(varName))),
            PowNode(right, NumNode(2.0))
        )
        override fun toLaTeX(): String = "\\frac{${left.toLaTeX()}}{${right.toLaTeX()}}"
        override fun toString(): String = "($left / $right)"
    }

    data class PowNode(val base: AstNode, val exp: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = base.eval(env).pow(exp.eval(env))
        override fun diff(varName: Char): AstNode {
            if (exp is NumNode) {
                val n = exp.value
                return MulNode(MulNode(NumNode(n), PowNode(base, NumNode(n - 1.0))), base.diff(varName))
            }
            return MulNode(PowNode(base, exp), AddNode(MulNode(exp.diff(varName), FuncNode("ln", base)), MulNode(exp, DivNode(base.diff(varName), base))))
        }
        override fun toLaTeX(): String = "{${base.toLaTeX()}}^{${exp.toLaTeX()}}"
        override fun toString(): String = "($base ^ $exp)"
    }

    data class FuncNode(val name: String, val arg: AstNode) : AstNode() {
        override fun eval(env: Map<String, Double>): Double = callFunction(name, listOf(arg.eval(env)))
        override fun diff(varName: Char): AstNode {
            val inner = arg.diff(varName)
            return when (name) {
                "sqrt" -> DivNode(inner, MulNode(NumNode(2.0), FuncNode("sqrt", arg)))
                "sin" -> MulNode(FuncNode("cos", arg), inner)
                "cos" -> MulNode(MulNode(NumNode(-1.0), FuncNode("sin", arg)), inner)
                "tan" -> DivNode(inner, PowNode(FuncNode("cos", arg), NumNode(2.0)))
                "ln" -> DivNode(inner, arg)
                "exp" -> MulNode(FuncNode("exp", arg), inner)
                else -> throw MathEngineException("Ableitung für $name() nicht unterstützt.")
            }
        }
        override fun toLaTeX(): String = when (name) {
            "sqrt" -> "\\sqrt{${arg.toLaTeX()}}"
            else -> "\\operatorname{$name}({${arg.toLaTeX()}})"
        }
        override fun toString(): String = "$name($arg)"
    }

    // ------------------------------------------------------------------
    // Öffentliche API
    // ------------------------------------------------------------------

    fun evaluateExpression(rawInput: String): Double {
        val cleaned = cleanLaTeX(rawInput)
        val normalized = normalize(cleaned)
        val tokens = tokenize(normalized)
        return ExprParser(tokens).parseAst().eval(emptyMap())
    }

    fun differentiate(rawInput: String): String {
        val cleaned = cleanLaTeX(rawInput)
        val normalized = normalize(cleaned)
        val match = DIFF_REGEX.matchEntire(normalized)
            ?: throw MathEngineException("Syntax: diff(expr, x)")
        val exprStr = match.groupValues[1]
        val varChar = match.groupValues[2].trim().first()
        val ast = ExprParser(tokenize(exprStr)).parseAst()
        val deriv = ast.diff(varChar)
        return "Ableitung d/d$varChar ($exprStr) = $deriv\nLaTeX: ${deriv.toLaTeX()}"
    }

    private val DIFF_REGEX = Regex("""diff\s*\(\s*(.+?)\s*,\s*([a-zA-Z])\s*\)""", RegexOption.IGNORE_CASE)

    /** Numerische Integration via Simpson-Regel: int(expr, a, b) oder int(expr, x, a, b) */
    fun integrateNumeric(rawInput: String): String {
        val cleaned = cleanLaTeX(rawInput)
        val normalized = normalize(cleaned)
        val match = INT_REGEX.matchEntire(normalized)
            ?: throw MathEngineException("Syntax: int(expr, a, b) oder int(expr, x, a, b)")

        val exprStr = match.groupValues[1]
        val hasVar = match.groupValues[2].isNotBlank()
        val varChar = if (hasVar) match.groupValues[2].trim().first() else 'x'
        val aStr = if (hasVar) match.groupValues[3] else match.groupValues[2]
        val bStr = if (hasVar) match.groupValues[4] else match.groupValues[3]

        val a = evaluateExpression(aStr)
        val b = evaluateExpression(bStr)

        val ast = ExprParser(tokenize(exprStr)).parseAst()
        val f: (Double) -> Double = { x -> ast.eval(mapOf(varChar.toString() to x)) }

        val n = 1000
        val h = (b - a) / n
        var sum = f(a) + f(b)
        for (i in 1 until n) {
            val x = a + i * h
            sum += f(x) * if (i % 2 == 0) 2.0 else 4.0
        }
        val result = (h / 3.0) * sum
        return "Numerisches Integral ∫ ($exprStr) d$varChar von $a bis $b = ${formatNumber(result)}"
    }

    private val INT_REGEX = Regex("""int\s*\(\s*(.+?)\s*,\s*(?:([a-zA-Z])\s*,\s*)?([^,]+?)\s*,\s*([^)]+?)\s*\)""", RegexOption.IGNORE_CASE)

    fun solveEquations(rawInput: String): List<String> {
        val cleaned = cleanLaTeX(rawInput)
        val normalized = normalize(cleaned)
        if (DIFF_REGEX.matches(normalized)) return listOf(differentiate(rawInput))
        if (INT_REGEX.matches(normalized)) return listOf(integrateNumeric(rawInput))

        if (normalized.startsWith("stats:") || normalized.startsWith("statistik:")) {
            val numbers = normalized.substringAfter(':').split(',', ';').mapNotNull { it.trim().toDoubleOrNull() }
            return calculateStatistics(numbers)
        }

        if (normalized.startsWith("kurve:") || normalized.startsWith("analysis:")) {
            return analyzeFunction(normalized.substringAfter(':').trim(), 'x')
        }

        val equations = cleaned.split(';', '；', '\n').map { normalize(it) }.filter { it.isNotBlank() }
        if (equations.isEmpty()) throw MathEngineException("Leere Eingabe.")

        val variables = linkedSetOf<Char>()
        for (eq in equations) variables += collectVariables(eq)

        return when {
            equations.size == 1 && variables.size <= 1 -> solveSingleVariableWithSteps(equations.single(), variables.firstOrNull())
            equations.size == 2 && variables == setOf('x', 'y') -> solveLinearSystem(equations[0], equations[1])
            equations.size == 1 && variables.size > 1 -> solveNumerical(equations.single(), variables.first())
            else -> throw MathEngineException("Nicht unterstütztes Format.")
        }
    }

    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) throw MathEngineException("Ungültiger Zahlenwert.")
        val rounded = BigDecimal(value).round(MathContext(12, RoundingMode.HALF_UP))
        return rounded.stripTrailingZeros().toPlainString()
    }

    // ------------------------------------------------------------------
    // Statistik (Feature 1)
    // ------------------------------------------------------------------

    private fun calculateStatistics(nums: List<Double>): List<String> {
        if (nums.isEmpty()) throw MathEngineException("Keine Zahlen für Statistik übergeben.")
        val sorted = nums.sorted()
        val n = sorted.size
        val sum = sorted.sum()
        val mean = sum / n
        val median = if (n % 2 == 1) sorted[n / 2] else (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0
        val variance = sorted.map { (it - mean).pow(2.0) }.sum() / (if (n > 1) n - 1 else 1)
        val stddev = sqrt(variance)
        val q1 = sorted[n / 4]
        val q3 = sorted[(3 * n) / 4]

        return listOf(
            "Statistik für ${nums.size} Werte: $nums",
            "  • Anzahl (n): $n",
            "  • Summe: ${formatNumber(sum)}",
            "  • Mittelwert (ø): ${formatNumber(mean)}",
            "  • Median: ${formatNumber(median)}",
            "  • Varianz (s²): ${formatNumber(variance)}",
            "  • Standardabweichung (s): ${formatNumber(stddev)}",
            "  • Unteres Quartil (Q1): ${formatNumber(q1)}",
            "  • Oberes Quartil (Q3): ${formatNumber(q3)}"
        )
    }

    // ------------------------------------------------------------------
    // Kurvendiskussion / Analysis (Feature 5)
    // ------------------------------------------------------------------

    private fun analyzeFunction(exprStr: String, varName: Char): List<String> {
        val ast = ExprParser(tokenize(exprStr)).parseAst()
        val f: (Double) -> Double = { x -> ast.eval(mapOf(varName.toString() to x)) }
        val fPrime = ast.diff(varName)
        val fDPrime = fPrime.diff(varName)

        val steps = mutableListOf<String>()
        steps.add("Kurvendiskussion für f($varName) = $exprStr")
        steps.add("  • 1. Ableitung f'($varName) = $fPrime")
        steps.add("  • 2. Ableitung f''($varName) = $fDPrime")

        val roots = mutableListOf<Double>()
        var x = -20.0
        while (x <= 20.0) {
            val xNext = x + 0.2
            if (f(x) * f(xNext) <= 0) roots.add(x)
            x = xNext
        }
        steps.add("  • Nullstellen (ungefähr): ${roots.map { formatNumber(it) }}}")
        return steps
    }

    // ------------------------------------------------------------------
    // Normalisierung & Tokenizer
    // ------------------------------------------------------------------

    internal fun normalize(input: String): String {
        var s = input
        s = s.replace('×', '*').replace('·', '*').replace('∙', '*').replace('÷', '/')
        s = s.replace('−', '-').replace('–', '-')
        s = s.replace("²", "^2").replace("³", "^3")
        s = s.replace("√", "sqrt")
        s = s.replace("π", "pi")
        s = s.replace("（", "(").replace("）", ")")
        s = normalizeGermanDecimalCommas(s)
        s = MIXED_FRACTION_REGEX.replace(s) { m ->
            "${m.groupValues[1]}+${m.groupValues[2]}/${m.groupValues[3]}"
        }
        return s.trim()
    }

    /**
     * MAXIMALE "Zahlen-Region": eine zusammenhängende Folge aus Ziffern und
     * Kommata (\d+(?:,\d+)*). Komma-Normalisierung greift nur PRO Region.
     */
    private val GERMAN_DECIMAL_REGION_REGEX = Regex("""\d+(?:,\d+)*""")

    /**
     * DEUTSCHES DEZIMALKOMMA → PUNKT, CONSERVATIVE HEURISTIK:
     * Der Input wird in maximale Zahlen-Regionen zerlegt; NUR Regionen mit GENAU
     * EINEM Komma (eindeutiges Dezimalkomma, z. B. "3,14") werden normalisiert.
     * Regionen mit MEHREREN Kommata sind kommagetrennte Listen/Argumentlisten
     * (z. B. "stats:4,7,12" oder "int(x^2,0,3)") und bleiben UNVERÄNDERT.
     * (Der alte globale (\d+),(\d+) hat solche Listen korruptiert:
     * "stats:4,7,12" wurde zu "4.7,12".)
     */
    private fun normalizeGermanDecimalCommas(s: String): String =
        GERMAN_DECIMAL_REGION_REGEX.replace(s) { m ->
            val region = m.value
            if (region.count { it == ',' } == 1) region.replace(',', '.') else region
        }

    private val MIXED_FRACTION_REGEX = Regex("""(\d)\s+(\d+)\s*/\s*(\d+)""")

    internal enum class TokenKind { NUMBER, IDENT, OP }
    internal data class Token(val kind: TokenKind, val text: String, val number: Double = 0.0)

    internal fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var depth = 0
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || (c == '.' && i + 1 < input.length && input[i + 1].isDigit()) -> {
                    val sb = StringBuilder()
                    while (i < input.length && (input[i].isDigit() || input[i] == '.')) { sb.append(input[i]); i++ }
                    val literal = sb.toString()
                    tokens.add(Token(TokenKind.NUMBER, literal, literal.toDouble()))
                }
                c.isLetter() || c == '_' -> {
                    val sb = StringBuilder()
                    while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) { sb.append(input[i]); i++ }
                    tokens.add(Token(TokenKind.IDENT, sb.toString()))
                }
                c == '(' -> { depth++; tokens.add(Token(TokenKind.OP, "(")); i++ }
                c == ')' -> { depth--; tokens.add(Token(TokenKind.OP, ")")); i++ }
                c == ',' -> { tokens.add(Token(TokenKind.OP, ",")); i++ }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%' || c == '!' -> {
                    tokens.add(Token(TokenKind.OP, c.toString())); i++
                }
                c == ';' -> { tokens.add(Token(TokenKind.OP, ";")); i++ }
                else -> throw MathEngineException("Unerwartetes Zeichen '$c'.")
            }
        }
        return tokens
    }

    private fun collectVariables(normalizedEquation: String): Set<Char> {
        val vars = mutableSetOf<Char>()
        for (side in normalizedEquation.split('=')) {
            for (t in tokenize(side)) {
                if (t.kind == TokenKind.IDENT && t.text.length == 1 && t.text[0].isLetter() && t.text !in setOf("pi", "e")) {
                    vars += t.text[0]
                }
            }
        }
        return vars
    }

    private fun callFunction(name: String, args: List<Double>): Double {
        val a = args.firstOrNull() ?: 0.0
        val b = args.getOrNull(1) ?: 10.0
        return when (name) {
            "sqrt" -> sqrt(a)
            "cbrt" -> cbrt(a)
            "sin" -> sin(a)
            "cos" -> cos(a)
            "tan" -> tan(a)
            "asin" -> asin(a)
            "acos" -> acos(a)
            "atan" -> atan(a)
            "sinh" -> sinh(a)
            "cosh" -> cosh(a)
            "tanh" -> tanh(a)
            "ln" -> ln(a)
            "exp" -> exp(a)
            "log" -> if (args.size == 2) ln(a) / ln(b) else ln(a) / ln(10.0)
            "log2" -> ln(a) / ln(2.0)
            "log10" -> ln(a) / ln(10.0)
            "abs" -> abs(a)
            "floor" -> floor(a)
            "ceil" -> ceil(a)
            "round" -> round(a)
            "min" -> args.min()
            "max" -> args.max()
            "mod" -> a % b
            else -> throw MathEngineException("Unbekannte Funktion '$name'.")
        }
    }

    private class ExprParser(private val tokens: List<Token>) {
        private var pos = 0
        fun parseAst(): AstNode {
            if (tokens.isEmpty()) throw MathEngineException("Leere Rechnung.")
            return parseExpression()
        }
        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun isOp(text: String): Boolean = peek()?.let { it.kind == TokenKind.OP && it.text == text } == true

        private fun parseExpression(): AstNode {
            var node = parseTerm()
            while (true) {
                when {
                    isOp("+") -> { pos++; node = AddNode(node, parseTerm()) }
                    isOp("-") -> { pos++; node = SubNode(node, parseTerm()) }
                    else -> return node
                }
            }
        }
        private fun parseTerm(): AstNode {
            var node = parseFactor()
            while (true) {
                val t = peek() ?: return node
                when {
                    t.kind == TokenKind.OP && t.text == "*" -> { pos++; node = MulNode(node, parseFactor()) }
                    t.kind == TokenKind.OP && t.text == "/" -> { pos++; node = DivNode(node, parseFactor()) }
                    t.kind == TokenKind.OP && t.text == "," -> return node
                    t.kind == TokenKind.NUMBER || t.kind == TokenKind.IDENT || (t.kind == TokenKind.OP && t.text == "(") -> {
                        node = MulNode(node, parseFactor())
                    }
                    else -> return node
                }
            }
        }
        private fun parseFactor(): AstNode {
            if (isOp("-")) { pos++; return MulNode(NumNode(-1.0), parseFactor()) }
            if (isOp("+")) { pos++; return parseFactor() }
            var node = parsePower()
            while (true) {
                when {
                    isOp("!") -> { pos++; val v = node.eval(emptyMap()); node = NumNode(factorialOf(v)) }
                    isOp("%") -> { pos++; node = DivNode(node, NumNode(100.0)) }
                    else -> return node
                }
            }
        }
        private fun parsePower(): AstNode {
            val base = parsePrimary()
            if (isOp("^")) { pos++; val exp = parseFactor(); return PowNode(base, exp) }
            return base
        }
        private fun parsePrimary(): AstNode {
            val t = peek() ?: throw MathEngineException("Unerwartetes Ende.")
            return when {
                t.kind == TokenKind.NUMBER -> { pos++; NumNode(t.number) }
                t.kind == TokenKind.IDENT -> {
                    val name = t.text; pos++
                    val knownFuncs = setOf("sqrt", "cbrt", "sin", "cos", "tan", "asin", "acos", "atan", "sinh", "cosh", "tanh", "ln", "exp", "log", "log2", "log10", "abs", "floor", "ceil", "round", "min", "max", "mod")
                    if (name in knownFuncs && isOp("(")) {
                        pos++
                        val arg = parseExpression()
                        if (!isOp(")")) throw MathEngineException("Klammer zu fehlt.")
                        pos++
                        FuncNode(name, arg)
                    } else if (name == "pi") NumNode(PI)
                    else if (name == "e") NumNode(E)
                    else if (name.length == 1) VarNode(name[0])
                    else throw MathEngineException("Unbekannt: $name")
                }
                t.kind == TokenKind.OP && t.text == "(" -> {
                    pos++
                    val node = parseExpression()
                    if (!isOp(")")) throw MathEngineException("Klammer zu fehlt.")
                    pos++
                    node
                }
                else -> throw MathEngineException("Syntaxfehler bei '${t.text}'")
            }
        }
    }

    /**
     * n! — streng: nur für nicht-negative GANZE Zahlen bis 170 definiert
     * (170! ist die größte Double-Fakultät vor Infinity-Überlauf).
     * Ungültige Eingaben werfen eine [MathEngineException], statt stillschweigend
     * 1.0 zurückzuliefern (das wäre eine falsche "Ergebnisantwort" an das Modell).
     */
    private fun factorialOf(v: Double): Double {
        if (v.isNaN() || v.isInfinite() || v != floor(v) || v < 0 || v > 170) {
            throw MathEngineException("Fakultät ist nur für nicht-negative ganze Zahlen bis 170 definiert (bekommen: $v).")
        }
        var r = 1.0; var n = 2.0; while (n <= v) { r *= n; n += 1.0 }
        return r
    }

    private val POLYNOMIAL_EPS = 1e-9

    private fun solveSingleVariableWithSteps(equation: String, variable: Char?): List<String> {
        val parts = equation.split('=')
        if (parts.size != 2) throw MathEngineException("Gleichung muss genau ein '=' enthalten.")
        val varName = variable?.toString() ?: return listOf("Ergebnis: ${evaluateExpression(equation)}")

        val left = parts[0].ifBlank { "0" }
        val right = parts[1].ifBlank { "0" }
        val f: (Double) -> Double = { t ->
            val tokens = tokenize("$left-($right)")
            ExprParser(tokens).parseAst().eval(mapOf(varName to t))
        }

        val samplesX = doubleArrayOf(0.0, 1.0, -1.0, 2.0, 3.0, -2.0, 4.0)
        val samples = try {
            samplesX.map(f)
        } catch (_: Exception) {
            return solveNumerical(equation, varName[0])
        }
        if (samples.any { it.isNaN() || it.isInfinite() }) return solveNumerical(equation, varName[0])

        val c0 = samples[0]
        val c1 = (samples[1] - samples[2]) / 2.0
        val c2 = (samples[1] + samples[2] - 2 * samples[0]) / 2.0

        for (idx in 3 until samplesX.size) {
            val x = samplesX[idx]
            val expected = c0 + c1 * x + c2 * x * x
            if (abs(samples[idx] - expected) > 1e-5 * maxOf(1.0, abs(expected))) {
                return solveNumerical(equation, varName[0])
            }
        }

        val steps = mutableListOf<String>()
        steps.add("Gleichung: $equation")

        if (abs(c2) > POLYNOMIAL_EPS) {
            steps.add("Schritt 1: Standardform: a·$varName² + b·$varName + c = 0")
            steps.add("  a = ${formatNumber(c2)}, b = ${formatNumber(c1)}, c = ${formatNumber(c0)}")
            val disc = c1 * c1 - 4 * c2 * c0
            steps.add("Schritt 2: Diskriminante Δ = b² - 4ac = ${formatNumber(disc)}")
            when {
                disc > POLYNOMIAL_EPS -> {
                    val sq = sqrt(disc)
                    val x1 = (-c1 - sq) / (2 * c2)
                    val x2 = (-c1 + sq) / (2 * c2)
                    steps.add("Schritt 3: Mitternachtsformel anwenden:")
                    steps.add("  ${varName}₁ = ${formatNumber(x1)}, ${varName}₂ = ${formatNumber(x2)}")
                }
                disc < -POLYNOMIAL_EPS -> {
                    steps.add("Schritt 3: Δ < 0 → keine reellen Lösungen.")
                }
                else -> {
                    val x = -c1 / (2 * c2)
                    steps.add("Schritt 3: Δ = 0 → eine reelle Lösung: $varName = ${formatNumber(x)}")
                }
            }
        } else if (abs(c1) > POLYNOMIAL_EPS) {
            steps.add("Schritt 1: Lineare Gleichung umstellen.")
            val sol = -c0 / c1
            steps.add("Schritt 2: $varName = ${formatNumber(sol)}")
        } else {
            steps.add(if (abs(c0) <= POLYNOMIAL_EPS) "Unendlich viele Lösungen." else "Keine Lösung.")
        }
        return steps
    }

    private fun solveNumerical(eq: String, varName: Char): List<String> {
        val parts = eq.split('=')
        val ast = ExprParser(tokenize("${parts[0]}-(${parts.getOrElse(1) { "0" }})")).parseAst()
        val f: (Double) -> Double = { x -> ast.eval(mapOf(varName.toString() to x)) }
        var root = 0.0
        var converged = false
        // Newton-Raphson mit EXPLIZITER Konvergenzprüfung: nur eine als
        // konvergiert geltende root wird zurückgegeben (Rest-Prüfung |f(root)|
        // unter Toleranz), sonst wird ehrlich eine Exception geworfen.
        for (i in 0 until 30) {
            val y = f(root)
            if (abs(y) < 1e-10) { converged = true; break }
            val h = 1e-6
            val dy = (f(root + h) - f(root - h)) / (2 * h)
            if (dy.isNaN() || dy.isInfinite() || abs(dy) < 1e-12) break
            root -= y / dy
        }
        if (!converged) {
            throw MathEngineException("Numerische Root-Suche (Newton) hat für '$eq' nicht konvergiert — keine gesicherte Lösung gefunden.")
        }
        return listOf("Gleichung: $eq", "Gefundene Lösung: $varName = ${formatNumber(root)}")
    }

    private data class Affine(val a: Double, val b: Double, val c: Double)

    private fun fitAffine(equation: String): Affine {
        val parts = equation.split('=')
        if (parts.size != 2) throw MathEngineException("Gleichung braucht genau ein '='.")
        val left = parts[0].ifBlank { "0" }
        val right = parts[1].ifBlank { "0" }
        val f: (Double, Double) -> Double = { x, y ->
            val tokens = tokenize("$left-($right)")
            ExprParser(tokens).parseAst().eval(mapOf("x" to x, "y" to y))
        }
        val c = safeEval(f, 0.0, 0.0)
        val a = safeEval(f, 1.0, 0.0) - c
        val b = safeEval(f, 0.0, 1.0) - c
        return Affine(a, b, c)
    }

    private fun safeEval(f: (Double, Double) -> Double, x: Double, y: Double): Double {
        val v = f(x, y)
        if (v.isNaN() || v.isInfinite()) throw MathEngineException("Nicht reell definiert.")
        return v
    }

    private fun solveLinearSystem(eq1: String, eq2: String): List<String> {
        val (a1, b1, c1) = fitAffine(eq1)
        val (a2, b2, c2) = fitAffine(eq2)
        val det = a1 * b2 - a2 * b1
        if (abs(det) < POLYNOMIAL_EPS) {
            return listOf("Gleichungssystem 2x2: Keine eindeutige Lösung (Determinante = 0).")
        }
        val x = (c2 * b1 - c1 * b2) / det
        val y = (a2 * c1 - a1 * c2) / det
        return listOf(
            "Gleichungssystem 2x2:",
            "  I:   $eq1",
            "  II:  $eq2",
            "  Lösung: x = ${formatNumber(x)}, y = ${formatNumber(y)}"
        )
    }
}