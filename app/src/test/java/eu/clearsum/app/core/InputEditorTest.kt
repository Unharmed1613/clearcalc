package eu.clearsum.app.core

import org.junit.Assert.assertEquals
import org.junit.Test

class InputEditorTest {
    private fun type(start: String, vararg keys: Key, cursor: Int = start.length): String =
        keys.fold(Input(start, cursor)) { input, key -> input.press(key) }.text

    @Test fun operators() {
        assertEquals("5×", type("5+", Key.TIMES))
        assertEquals("5×-", type("5×", Key.MINUS))
        assertEquals("5+", type("5×-", Key.PLUS))
        assertEquals("", type("", Key.PLUS))
        assertEquals("-", type("", Key.MINUS))
        assertEquals("(-", type("(", Key.MINUS))
        assertEquals("(", type("(", Key.TIMES))
        assertEquals("", type("-", Key.PLUS))
        assertEquals("5-", type("5-", Key.MINUS))
    }

    @Test fun decimalPoint() {
        assertEquals("1.2", type("1.2", Key.DECIMAL))
        assertEquals("0.", type("", Key.DECIMAL))
        assertEquals("5+0.", type("5+", Key.DECIMAL))
        assertEquals("1.2", type("1.2", Key.DECIMAL, cursor = 0))
        assertEquals("1.2+3.", type("1.2+3", Key.DECIMAL))
    }

    @Test fun leadingZeroIsReplaced() {
        assertEquals("7", type("0", Key.D7))
        assertEquals("5+7", type("5+0", Key.D7))
        assertEquals("0.07", type("0.0", Key.D7))
        assertEquals("107", type("10", Key.D7))
        assertEquals("0", type("0", Key.D0))
    }

    @Test fun brackets() {
        assertEquals("(", type("", Key.PARENS))
        assertEquals("5+(", type("5+", Key.PARENS))
        assertEquals("(5)", type("(5", Key.PARENS))
        assertEquals("5×(", type("5", Key.PARENS))
        assertEquals("(5)×(", type("(5)", Key.PARENS))
        assertEquals("((", type("(", Key.PARENS))
    }

    @Test fun percentAndImpliedTimes() {
        assertEquals("5%", type("5", Key.PERCENT))
        assertEquals("5+", type("5+", Key.PERCENT))
        assertEquals("5%", type("5%", Key.PERCENT))
        assertEquals("5%×3", type("5%", Key.D3))
        assertEquals("(5)×3", type("(5)", Key.D3))
        assertEquals("(5)×0.", type("(5)", Key.DECIMAL))
    }

    @Test fun editingAtTheCursor() {
        assertEquals(Input("13", 1), Input("123", 2).press(Key.BACKSPACE))
        assertEquals(Input("123", 0), Input("123", 0).press(Key.BACKSPACE))
        assertEquals(Input("1923", 2), Input("123", 1).press(Key.D9))
    }

    @Test fun lengthIsLimited() {
        val long = "1".repeat(100)
        assertEquals(long, type(long, Key.D1))
        assertEquals("1".repeat(99), type(long, Key.BACKSPACE))
    }

    @Test fun typingInTheMiddleKeepsTheExpressionValid() {
        assertEquals(Input("2×(2+3)", 1), Input("(2+3)", 0).press(Key.D2))
        assertEquals(Input("(2+3)×4", 5), Input("(2+34", 4).press(Key.PARENS))
        assertEquals(Input("5×3", 2), Input("5+3", 1).press(Key.TIMES))
        assertEquals(Input("5%×3", 2), Input("53", 1).press(Key.PERCENT))
        assertEquals(Input("1E-12×2", 5), Input("1E-12×2", 5).press(Key.DECIMAL))
        assertEquals(Input("2(3", 1), Input("2×(3", 2).press(Key.BACKSPACE))
    }

    @Test fun bracketsFromAKeyboard() {
        assertEquals("(2×(", type("(2", Key.OPEN))
        assertEquals("(2)", type("(2", Key.CLOSE))
        assertEquals("2", type("2", Key.CLOSE))
    }

    @Test fun pasting() {
        val german = NumberSymbols(',', '.')
        val english = NumberSymbols('.', ',')
        fun check(symbols: NumberSymbols, vararg cases: Pair<String, String>) =
            cases.forEach { (text, expected) -> assertEquals(text, expected, sanitizePaste(text, symbols)) }
        check(
            german,
            "1.234,5 €" to "1234.5", "1.234" to "1234", "1.234.567" to "1234567", "0.125" to "0.125", "1234.567" to "1234.567",
            "1234.5" to "1234.5", "1,234" to "1.234", "1,5E20" to "1.5E20", "1,5E−20" to "1.5E-20", "1E12" to "1E12",
            "2*3 − 1 / 4" to "2×3-1÷4", "hello" to "", "1 234,5" to "1234.5", "Summe 5" to "5",
        )
        check(english, "1,234.5" to "1234.5", "1,234+1" to "1234+1", "1,234,567" to "1234567", "1.234" to "1.234", "1,5" to "1.5")
        check(english, "١٬٢٣٤٫٥" to "1234.5", "٢٥٠+١٩٪" to "250+19%", "१२.५" to "12.5")
        check(german, "١٢٫٣٤٥" to "12.345")
    }

    @Test fun copiedTextPastesBackUnchanged() {
        for (symbols in listOf(NumberSymbols(',', '.'), NumberSymbols('.', ','), NumberSymbols(',', '\u202F'), NumberSymbols('.', '’'))) {
            for (text in listOf("1234567.891", "1.5E20", "-1.5E-20", "1234.567+0.125×(2-3)÷4%", "1000", "0.001")) {
                assertEquals(text, sanitizePaste(formatExpression(text, symbols), symbols))
            }
        }
    }
}
