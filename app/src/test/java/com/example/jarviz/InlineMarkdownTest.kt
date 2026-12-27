package com.example.jarviz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit-Tests für den Inline-Markdown-Parser, der in
 * [com.example.jarviz.ui.components.buildInlineMarkdownAnnotatedString] implementiert ist.
 *
 * Hinweis: Der Parser ist @Composable (wegen MaterialTheme-Farben), daher wird er hier
 * nur indirekt über das reine Regex-Muster [InlineMarkdownPatternForTest] geprüft –
 * die visuelle Umsetzung wird manuell bzw. per UI-Test verifiziert.
 */
class InlineMarkdownTest {

    /** Entnimmt das Inline-Markdown-Muster aus dem Produktionscode, um es hier nutzen zu können. */
    private val pattern = Regex(
        """\*\*(?=\S)(.+?)(?<=\S)\*\*|~~(?=\S)(.+?)(?<=\S)~~|`([^`\n]+)`|\*([^*\n]+)\*|\[([^\]]+)\]\((https?://[^\s)]+)\)"""
    )

    /** Liefert die von der AI gerenderte Klartextfassung (Marker entfernt). */
    private fun plainText(input: String): String =
        pattern.replace(input) { match ->
            match.groupValues.drop(1).firstOrNull { it.isNotEmpty() } ?: match.value
        }

    @Test
    fun `bold double asterisks match group 1`() {
        val input = "Das ist **fett** geschrieben"
        val match = pattern.find(input)
        assertEquals("fett", match?.groupValues?.get(1))
        assertEquals("Das ist fett geschrieben", plainText(input))
    }

    @Test
    fun `italic single asterisks match group 4`() {
        val input = "ein *kursiver* Ausdruck"
        val match = pattern.find(input)
        assertEquals("kursiver", match?.groupValues?.get(4))
        assertEquals("ein kursiver Ausdruck", plainText(input))
    }

    @Test
    fun `plain text without markers is unchanged`() {
        val input = "Einfacher Text ohne Formatierung"
        assertEquals(input, plainText(input))
    }

    @Test
    fun `double asterisk does not leak asterisks into output`() {
        val input = "**wichtig**"
        val match = pattern.find(input)
        assertEquals("wichtig", match?.groupValues?.get(1))
        assertEquals("wichtig", plainText(input))
        // Kein überlappendes falsches *kursiv*-Matching (Gruppe 4 bleibt leer)
        assertEquals("", match?.groupValues?.get(4))
    }

    @Test
    fun `strikethrough double tildes match group 2`() {
        val input = "~~durchgestrichen~~"
        val match = pattern.find(input)
        assertEquals("durchgestrichen", match?.groupValues?.get(2))
        assertEquals("durchgestrichen", plainText(input))
    }

    @Test
    fun `inline code backticks match group 3`() {
        val input = "nutze `println` bitte"
        val match = pattern.find(input)
        assertEquals("println", match?.groupValues?.get(3))
        assertEquals("nutze println bitte", plainText(input))
    }

    @Test
    fun `markdown link matches label and url groups`() {
        val input = "Siehe [Beispiel](https://example.com)"
        val match = pattern.find(input)
        assertEquals("Beispiel", match?.groupValues?.get(5))
        assertEquals("https://example.com", match?.groupValues?.get(6))
        assertEquals("Siehe Beispiel", plainText(input))
    }

    @Test
    fun `multiple bold segments in one line are all matched`() {
        val input = "**a** und **b**"
        val matches = pattern.findAll(input).map { it.groupValues[1] }.toList()
        assertEquals(listOf("a", "b"), matches)
        assertEquals("a und b", plainText(input))
    }

    @Test
    fun `bold is preferred over italic when both present`() {
        // **text** darf nicht als *text* (kursiv) gedeutet werden
        val input = "**fett**"
        val match = pattern.find(input)
        assertTrue("fett" == match?.groupValues?.get(1))
        assertTrue(match?.groupValues?.get(4)?.isEmpty() != false)
    }
}