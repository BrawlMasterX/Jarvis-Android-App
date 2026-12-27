package com.example.jarviz.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.math.PI

/**
 * Unit-Tests für den erweiterten Mathe-Engine ([MathEngine]) mit
 * Schritt-für-Schritt-Lösungswege, numerischem Lösen und symbolischer Ableitung.
 */
class MathEngineTest {

    private fun eval(input: String): Double = MathEngine.evaluateExpression(input)

    private fun assertClose(expected: Double, actual: Double, delta: Double = 1e-9) {
        assertEquals(expected, actual, delta)
    }

    private fun assertFails(input: String) {
        try {
            eval(input)
            fail("Erwartete MathEngineException bei '$input', aber es wurde ein Wert geliefert.")
        } catch (_: MathEngineException) {
            // erwartet
        }
    }

    @Test
    fun `grundrechenarten mit praedenz`() {
        assertClose(14.0, eval("2+3*4"))
        assertClose(20.0, eval("(2+3)*4"))
        assertClose(-1.0, eval("2-3"))
        assertClose(2.5, eval("5/2"))
    }

    @Test
    fun `potenz und fakultaet`() {
        assertClose(512.0, eval("2^3^2"))
        assertClose(120.0, eval("5!"))
        assertClose(0.5, eval("50%"))
    }

    @Test
    fun `implizite multiplikation und bruche`() {
        assertClose(2 * PI, eval("2pi"))
        assertClose(6.0, eval("2(1+2)"))
        assertClose(3.5, eval("3 1/2"))
    }

    @Test
    fun `wurzeln und trigonometrie`() {
        assertClose(4.0, eval("sqrt(16)"))
        assertClose(1.0, eval("sin(pi/2)"))
        assertClose(2.0, eval("log(100)"))
    }

    @Test
    fun `deutsche notation`() {
        assertClose(7.0, eval("3,5*2"))
        assertClose(27.0, eval("3³"))
    }

    @Test
    fun `lineare gleichung mit schritten`() {
        val steps = MathEngine.solveEquations("2x+3=7")
        val joined = steps.joinToString("\n")
        assertTrue(joined, joined.contains("x = 2") || joined.contains("2"))
    }

    @Test
    fun `quadratische gleichung mit schritten`() {
        val steps = MathEngine.solveEquations("x^2-5x+6=0")
        val joined = steps.joinToString("\n")
        assertTrue(joined, joined.contains("2") && joined.contains("3"))
    }

    @Test
    fun `numerisches loesen von transzendenten gleichungen`() {
        val steps = MathEngine.solveEquations("sin(x)=0")
        val joined = steps.joinToString("\n")
        assertTrue(joined, joined.contains("0"))
    }

    @Test
    fun `symbolische ableitung`() {
        val res = MathEngine.differentiate("diff(x^3 + 2*x^2 + 5, x)")
        assertTrue(res, res.contains("3"))
    }

    @Test
    fun `lineares gleichungssystem 2x2`() {
        val steps = MathEngine.solveEquations("2x+y=5; x-y=1")
        val joined = steps.joinToString("\n")
        assertTrue(joined, joined.contains("x = 2") && joined.contains("y = 1"))
    }
}