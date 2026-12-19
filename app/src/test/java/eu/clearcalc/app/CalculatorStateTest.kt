package eu.clearcalc.app

import eu.clearcalc.app.core.Evaluation
import eu.clearcalc.app.core.Key
import eu.clearcalc.app.core.VatMode
import eu.clearcalc.app.core.parseRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class CalculatorStateTest {
    private val rate = BigDecimal("19")

    private fun typed(text: String, start: CalculatorState = CalculatorState()): CalculatorState =
        text.fold(start) { state, c -> state.press(Key.entries.first { it.char == c }) }

    private fun CalculatorState.result() = completed?.entry?.result

    @Test fun digitAfterEqualsStartsAnew() {
        val done = typed("2+3").finish().state
        assertEquals("5", done.result())
        assertEquals("7", typed("7", done).input.text)
        assertNull(typed("7", done).completed)
    }

    @Test fun operatorAfterEqualsContinuesExactly() {
        val third = typed("1÷3").finish().state
        val step = typed("×3", third).finish()
        assertEquals("1", step.state.result())
        // Recalled from the history it must still give the same result.
        assertEquals("1", step.state.recall(step.entry!!).finish().state.result())
    }

    @Test fun vatWorksOutTheInputFirst() {
        val step = typed("100+150").vat(VatMode.ADD, rate)
        assertEquals("297.50", step.state.result())
        assertEquals("47.50", step.state.completed?.tax)
        assertEquals("100+150", step.entry?.expression)
        assertEquals("19", step.entry?.vatRate)
        val back = step.state.vat(VatMode.REMOVE, rate)
        assertEquals("250.00", back.state.result())
        assertEquals("297.50", back.entry?.expression)
    }

    @Test fun vatOnInvalidInputKeepsItAndAddsNothing() {
        for (text in listOf("", "5+", "5÷0")) {
            val before = typed(text)
            val step = before.vat(VatMode.ADD, rate)
            assertEquals(before.input, step.state.input)
            assertNull(step.entry)
            assertNull(step.state.completed)
        }
        assertEquals("-119.00", typed("-100").vat(VatMode.ADD, rate).state.result())
    }

    @Test fun errorsKeepTheInputAndDisappearOnTheNextKey() {
        val step = typed("5÷0").finish()
        assertEquals(Evaluation.DivisionByZero, step.state.error)
        assertEquals("5÷0", step.state.input.text)
        assertNull(step.entry)
        assertNull(typed("5", step.state).error)
    }

    @Test fun emptyInputAndPlainNumbersAreNoCalculation() {
        for (text in listOf("", "5")) {
            val step = typed(text).finish()
            assertNull(step.entry)
            assertNull(step.state.error)
            assertEquals(text, step.state.input.text)
        }
    }

    @Test fun equalsTwiceAddsOneEntry() {
        val step = typed("2+3").finish()
        assertNotNull(step.entry)
        assertNull(step.state.finish().entry)
    }

    @Test fun openBracketsAreClosed() {
        val entry = typed("2×(3+4").finish().entry
        assertEquals("2×(3+4)", entry?.expression)
        assertEquals("14", entry?.result)
    }

    @Test fun recallingAVatEntryBringsBackTheAmount() {
        val entry = typed("250").vat(VatMode.ADD, rate).entry!!
        assertEquals("250", CalculatorState().recall(entry).input.text)
    }

    @Test fun hugeAmountsStayReadable() {
        assertEquals("1.19E40", typed("9".repeat(40)).vat(VatMode.ADD, rate).state.result())
    }

    @Test fun survivesSavingAndRestoring() {
        val states = listOf(
            CalculatorState(),
            typed("12+3").moveCursor(1),
            typed("5÷0").finish().state,
            typed("1÷3").finish().state,
            typed("×3", typed("1÷3").finish().state),
            typed("250").vat(VatMode.ADD, rate).state,
        )
        for (state in states) assertEquals(state.copy(error = null), CalculatorState.restore(state.save()))
        assertEquals(CalculatorState(), CalculatorState.restore(null))
    }

    @Test fun replacingASelection() {
        val state = typed("123+4").replace(1, 3, "9")
        assertEquals("19+4", state.input.text)
        assertEquals(2, state.input.cursor)
    }

    @Test fun damagedPowerOfTenIsIncomplete() {
        assertNull(CalculatorState().replace(0, 0, ".E21+").preview)
        assertEquals(Evaluation.Incomplete, CalculatorState().replace(0, 0, ".E21+").finish().state.error)
    }

    @Test fun rates() {
        assertEquals("7.7", parseRate("7,70")?.toPlainString())
        assertEquals("20", parseRate(" 20 ")?.toPlainString())
        assertEquals("0", parseRate("0")?.toPlainString())
        for (bad in listOf("", "101", "-1", "1,234", "x", "1e1", ",")) assertNull(bad, parseRate(bad))
    }
}
