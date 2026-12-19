package eu.clearcalc.app.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/*
 * Expressions are strings of 0-9 . + - × ÷ % ( ) and E for powers of ten ("1.5E-20").
 * The decimal point is always "."; NumberText.kt translates for display.
 */

/**
 * The exact value behind a rounded result that the user continues with. It replaces the first
 * number of the expression as long as that number still reads [text], so 1÷3 = ×3 gives 1.
 */
data class Carry(val text: String, val value: BigDecimal)

sealed interface Evaluation {
    data class Value(val value: BigDecimal) : Evaluation
    data object Incomplete : Evaluation
    data object DivisionByZero : Evaluation
    data object TooLarge : Evaluation
}

/** Open brackets at the end are closed silently. */
fun evaluate(expression: String, carry: Carry? = null): Evaluation = try {
    Evaluation.Value(Parser(expression, carry).parse())
} catch (_: IncompleteException) {
    Evaluation.Incomplete
} catch (_: DivisionByZeroException) {
    Evaluation.DivisionByZero
} catch (_: ArithmeticException) {
    Evaluation.TooLarge
}

private class IncompleteException : Exception()
private class DivisionByZeroException : Exception()

private val PRECISION = MathContext.DECIMAL128
private const val MAX_EXPONENT = 9999
private val HUNDRED = BigDecimal(100)

/** Number literals, shared with the display formatting. */
internal val NUMBER = Regex("""\d*\.?\d*(E-?\d*)?""")

private class Parser(private val text: String, private val carry: Carry?) {
    private var pos = 0
    private var firstNumber = true

    private class Term(val value: BigDecimal, val isPlainPercent: Boolean)

    fun parse(): BigDecimal {
        val value = sum()
        if (pos < text.length) throw IncompleteException()
        return value
    }

    private fun peek(): Char? = text.getOrNull(pos)

    private fun sum(): BigDecimal {
        var left = product().value
        while (true) {
            val sign = when (peek()) {
                '+' -> BigDecimal.ONE
                '-' -> BigDecimal.ONE.negate()
                else -> return left
            }
            pos++
            val right = product()
            // "250 + 19 %" means 19 % of 250, "100 + 10 % × 50" just multiplies.
            val amount = if (right.isPlainPercent) left.multiply(right.value, PRECISION) else right.value
            left = left.add(amount.multiply(sign), PRECISION).checked()
        }
    }

    private fun product(): Term {
        var left = factor()
        while (true) {
            val operator = peek()
            if (operator != '×' && operator != '÷') return left
            pos++
            val right = factor().value
            val value = if (operator == '×') {
                left.value.multiply(right, PRECISION)
            } else {
                if (right.signum() == 0) throw DivisionByZeroException()
                left.value.divide(right, PRECISION)
            }
            left = Term(value.checked(), isPlainPercent = false)
        }
    }

    private fun factor(): Term {
        if (peek() == '-') {
            pos++
            val inner = factor()
            return Term(inner.value.negate(), inner.isPlainPercent)
        }
        var value = if (peek() == '(') brackets() else number()
        var percent = false
        while (peek() == '%') {
            pos++
            value = value.divide(HUNDRED, PRECISION)
            percent = true
        }
        return Term(value, percent)
    }

    private fun brackets(): BigDecimal {
        pos++
        val value = sum()
        when (peek()) {
            ')' -> pos++
            null -> Unit
            else -> throw IncompleteException()
        }
        return value
    }

    private fun number(): BigDecimal {
        val literal = NUMBER.matchAt(text, pos)?.value.orEmpty()
        val exponent = literal.substringAfter('E', "0")
        if (literal.none { it.isDigit() } || literal.startsWith('E') || exponent.isEmpty() || exponent == "-") {
            throw IncompleteException()
        }
        pos += literal.length
        val isFirst = firstNumber
        firstNumber = false
        if (isFirst && carry != null && literal == carry.text) return carry.value
        if ((exponent.toIntOrNull() ?: Int.MAX_VALUE).let { it !in -MAX_EXPONENT..MAX_EXPONENT }) {
            throw ArithmeticException("exponent")
        }
        return BigDecimal(literal)
    }

    private fun BigDecimal.checked(): BigDecimal {
        if (signum() != 0 && abs(precision() - scale().toLong() - 1) > MAX_EXPONENT) throw ArithmeticException("range")
        return this
    }
}

private const val MAX_DIGITS = 12

/** At most 12 significant digits, no trailing zeros, powers of ten for very large and very small numbers. */
fun toCanonical(value: BigDecimal): String {
    if (value.signum() == 0) return "0"
    val rounded = value.round(MathContext(MAX_DIGITS, RoundingMode.HALF_UP)).stripTrailingZeros()
    val exponent = rounded.precision() - rounded.scale() - 1
    if (exponent in -9..<MAX_DIGITS) return rounded.toPlainString()
    val mantissa = rounded.movePointLeft(exponent).stripTrailingZeros().toPlainString()
    return "${mantissa}E$exponent"
}
