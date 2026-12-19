package eu.clearcalc.app

import eu.clearcalc.app.core.Carry
import eu.clearcalc.app.core.Evaluation
import eu.clearcalc.app.core.Fraction
import eu.clearcalc.app.core.Input
import eu.clearcalc.app.core.Key
import eu.clearcalc.app.core.MAX_INPUT
import eu.clearcalc.app.core.VatMode
import eu.clearcalc.app.core.applyVat
import eu.clearcalc.app.core.evaluate
import eu.clearcalc.app.core.press
import eu.clearcalc.app.core.toCanonical
import eu.clearcalc.app.data.HistoryEntry
import java.math.BigDecimal

/** A finished calculation on the display; [value] is exact, the entry's result is rounded. */
data class Completed(val entry: HistoryEntry, val value: Fraction, val tax: String?)

/** The new state, and the entry for the history if a calculation was finished. */
data class Step(val state: CalculatorState, val entry: HistoryEntry? = null)

data class CalculatorState(
    val input: Input = Input(),
    val carry: Carry? = null,
    val completed: Completed? = null,
    val error: Evaluation? = null,
) {
    /** The result shown while typing, only once there is something to work out. */
    val preview: String?
        get() = if (completed != null || !isCalculation(input.text)) {
            null
        } else {
            (evaluate(input.text, carry) as? Evaluation.Value)?.let { toCanonical(it.value) }
        }

    fun press(key: Key): CalculatorState {
        val done = completed
        return when {
            done == null || key == Key.BACKSPACE -> copy(input = input.press(key), completed = null, error = null)
            key.isOperator || key == Key.PERCENT -> continueFrom(done).press(key)
            else -> CalculatorState(Input().press(key))
        }
    }

    fun finish(): Step {
        if (completed != null || !isCalculation(input.text)) return Step(this)
        return when (val evaluation = evaluate(input.text, carry)) {
            is Evaluation.Value -> completeWith(entry(toCanonical(evaluation.value)), evaluation.value, tax = null)
            else -> Step(copy(error = evaluation))
        }
    }

    fun vat(mode: VatMode, rate: BigDecimal): Step {
        // On a finished calculation the key applies to its result.
        if (completed != null) return continueFrom(completed).vat(mode, rate)
        if (input.text.isEmpty()) return Step(this)
        val evaluation = evaluate(input.text, carry)
        if (evaluation !is Evaluation.Value) return Step(copy(error = evaluation))
        val (total, tax) = applyVat(evaluation.value, rate, mode)
        val entry = entry(moneyText(total)).copy(vatRate = rate.toPlainString(), vatMode = mode)
        return completeWith(entry, Fraction.of(total), moneyText(tax))
    }

    fun recall(entry: HistoryEntry): CalculatorState {
        val carry = if (entry.carryText != null && entry.carryValue != null) {
            Carry(entry.carryText, Fraction.parse(entry.carryValue))
        } else {
            null
        }
        return CalculatorState(Input(entry.expression), carry)
    }

    fun moveCursor(cursor: Int): CalculatorState = copy(input = input.copy(cursor = cursor.coerceIn(0, input.text.length)))

    /** Replaces a part of the input, used for pasting and for deleting a selection. */
    fun replace(start: Int, end: Int, replacement: String): CalculatorState {
        val text = input.text.take(start) + replacement + input.text.drop(end)
        if (text.length > MAX_INPUT) return this
        return copy(input = Input(text, start + replacement.length), error = null)
    }

    private fun continueFrom(done: Completed): CalculatorState {
        val result = done.entry.result
        return CalculatorState(Input(result), Carry(result.removePrefix("-"), done.value.abs()))
    }

    private fun entry(result: String): HistoryEntry {
        val open = input.text.count { it == '(' } - input.text.count { it == ')' }
        return HistoryEntry(
            expression = input.text + ")".repeat(open.coerceAtLeast(0)),
            result = result,
            carryText = carry?.text,
            carryValue = carry?.value?.toString(),
        )
    }

    private fun completeWith(entry: HistoryEntry, value: Fraction, tax: String?) =
        Step(CalculatorState(Input(entry.expression), carry, Completed(entry, value, tax)), entry)

    /** For process death and rotation; error messages are not kept. */
    fun save(): ArrayList<String?> = arrayListOf(
        input.text, input.cursor.toString(), carry?.text, carry?.value?.toString(),
        completed?.entry?.result, completed?.entry?.vatRate, completed?.entry?.vatMode?.name,
        completed?.value?.toString(), completed?.tax,
    )

    companion object {
        fun restore(saved: List<String?>?): CalculatorState {
            if (saved == null || saved.size != 9) return CalculatorState()
            val text = saved[0] ?: return CalculatorState()
            val carry = saved[2]?.let { Carry(it, Fraction.parse(saved[3]!!)) }
            val completed = saved[4]?.let { result ->
                val entry = HistoryEntry(
                    expression = text, result = result, vatRate = saved[5], vatMode = saved[6]?.let(VatMode::valueOf),
                    carryText = carry?.text, carryValue = carry?.value?.toString(),
                )
                Completed(entry, Fraction.parse(saved[7]!!), saved[8])
            }
            return CalculatorState(Input(text, saved[1]?.toIntOrNull() ?: text.length), carry, completed)
        }
    }
}

private val MONEY_LIMIT = BigDecimal("1E15")

/** Always two decimals, except for amounts too long to read. */
private fun moneyText(value: BigDecimal): String =
    if (value.abs() < MONEY_LIMIT) value.toPlainString() else toCanonical(Fraction.of(value))

/** True for "2+3" or "10%", false for a number on its own such as "-5". */
private fun isCalculation(text: String): Boolean =
    text.removePrefix("-").replace("E-", "E").any { it in "+-×÷%(" }
