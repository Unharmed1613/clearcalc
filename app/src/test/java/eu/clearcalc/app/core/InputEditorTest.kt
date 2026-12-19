package eu.clearcalc.app.core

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

    @Test fun pasting() {
        val german = NumberSymbols(',', '.')
        assertEquals("1234.5", sanitizePaste("1.234,5 €", german))
        assertEquals("1234.5", sanitizePaste("1,234.5", NumberSymbols('.', ',')))
        assertEquals("2×3-1÷4", sanitizePaste("2*3 − 1 / 4", german))
        assertEquals("", sanitizePaste("hello", german))
        // A point that cannot separate thousands is a decimal point.
        assertEquals("1234.5", sanitizePaste("1234.5", german))
        assertEquals("1234567", sanitizePaste("1.234.567", german))
        assertEquals("1234.5", sanitizePaste("1 234,5", NumberSymbols(',', ' ')))
    }
}
