package eu.clearcalc.app.core

import java.text.DecimalFormatSymbols
import java.util.Locale

data class NumberSymbols(val decimal: Char, val grouping: Char) {
    companion object {
        fun of(locale: Locale): NumberSymbols {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            return NumberSymbols(symbols.decimalSeparator, symbols.groupingSeparator)
        }
    }
}

/** An expression as shown on screen. [offsets] holds, for each cursor position in the expression, the one on screen. */
class FormattedExpression(val text: String, val offsets: IntArray)

fun formatExpression(expression: String, symbols: NumberSymbols): String = format(expression, symbols).text

fun format(expression: String, symbols: NumberSymbols): FormattedExpression {
    val out = StringBuilder()
    val offsets = IntArray(expression.length + 1)
    var pos = 0
    while (pos < expression.length) {
        val number = NUMBER.matchAt(expression, pos)?.value.orEmpty()
        if (number.isNotEmpty()) {
            val integerDigits = number.takeWhile { it.isDigit() }.length
            number.forEachIndexed { i, c ->
                val remaining = integerDigits - i
                if (i in 1..<integerDigits && remaining % 3 == 0) out.append(symbols.grouping)
                offsets[pos + i] = out.length
                out.append(if (c == '.') symbols.decimal else if (c == '-') '−' else c)
            }
            pos += number.length
            continue
        }
        val c = expression[pos]
        offsets[pos] = out.length
        val isSign = c == '-' && (pos == 0 || expression[pos - 1] in "+-×÷(")
        when {
            isSign -> out.append('−')
            c in "+-×÷" -> out.append(' ').append(if (c == '-') '−' else c).append(' ')
            c == '%' -> out.append(" %")
            else -> out.append(c)
        }
        pos++
    }
    offsets[expression.length] = out.length
    return FormattedExpression(out.toString(), offsets)
}
