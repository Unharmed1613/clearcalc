package eu.clearsum.app.core

/** [PARENS] picks the bracket that fits; [OPEN] and [CLOSE] come from hardware keyboards. */
enum class Key(val char: Char) {
    D0('0'), D1('1'), D2('2'), D3('3'), D4('4'), D5('5'), D6('6'), D7('7'), D8('8'), D9('9'),
    DECIMAL('.'), PLUS('+'), MINUS('-'), TIMES('×'), DIVIDE('÷'), PERCENT('%'),
    OPEN('('), CLOSE(')'), PARENS('b'), BACKSPACE('<');

    val isDigit get() = char.isDigit()
    val isOperator get() = char in OPERATORS
}

/** The expression being typed and the cursor position in it. */
data class Input(val text: String = "", val cursor: Int = text.length)

const val MAX_INPUT = 100
private const val OPERATORS = "+-×÷"

/** Applies a key at the cursor; keys that make no sense there change nothing. */
fun Input.press(key: Key): Input {
    val before = text.take(cursor)
    val after = text.drop(cursor)
    if (key == Key.BACKSPACE) return Input(before.dropLast(1) + after, (cursor - 1).coerceAtLeast(0))
    val newBefore = when {
        key.isDigit -> typeDigit(before, after, key.char)
        key == Key.DECIMAL -> typeDecimal(before, after)
        key.isOperator -> typeOperator(before, key.char)
        key == Key.PERCENT -> if (endsValue(before) && before.last() != '%') "$before%" else before
        else -> typeBracket(before, key)
    }
    if (newBefore == before) return this
    val newAfter = joinAfter(newBefore, after)
    if (newBefore.length + newAfter.length > maxOf(MAX_INPUT, text.length)) return this
    return Input(newBefore + newAfter, newBefore.length)
}

/** Keeps the expression valid when typing in the middle of it. */
private fun joinAfter(before: String, after: String): String {
    val next = after.firstOrNull() ?: return after
    val last = before.lastOrNull() ?: return after
    return when {
        // "5|+3" and × gives "5×3".
        last in OPERATORS && next in OPERATORS -> after.drop(1)
        next == '(' && endsValue(before) -> "×$after"
        last in ")%" && (next.isDigit() || next == '.') -> "×$after"
        else -> after
    }
}

private fun endsValue(before: String) = before.isNotEmpty() && (before.last().isDigit() || before.last() in ".)%")

private val NUMBER_AT_END = Regex("""[\d.]*(E-?\d*)?$""")

private fun numberBefore(before: String) = NUMBER_AT_END.find(before)?.value.orEmpty()

private fun typeDigit(before: String, after: String, digit: Char): String {
    val afterNumber = after.firstOrNull()?.let { it.isDigit() || it == '.' } == true
    return when {
        before.endsWith(')') || before.endsWith('%') -> "$before×$digit"
        numberBefore(before) == "0" && !afterNumber -> before.dropLast(1) + digit
        else -> before + digit
    }
}

private fun typeDecimal(before: String, after: String): String {
    val number = numberBefore(before) + after.takeWhile { it.isDigit() || it == '.' || it == 'E' }
    return when {
        '.' in number || 'E' in numberBefore(before) -> before
        before.endsWith(')') || before.endsWith('%') -> "$before×0."
        before.lastOrNull()?.isDigit() == true -> "$before."
        else -> "${before}0."
    }
}

private fun typeOperator(before: String, operator: Char): String {
    if (endsValue(before)) return before + operator
    if (operator == '-') {
        val last = before.lastOrNull()
        return if (last == null || last in "(×÷") "$before-" else before.dropLastWhile { it in "+-" } + operator
    }
    // Replace the operators at the end, but leave nothing dangling at the start or after a bracket.
    val value = before.dropLastWhile { it in OPERATORS }
    return if (endsValue(value)) value + operator else value
}

private fun typeBracket(before: String, key: Key): String {
    val open = before.count { it == '(' } - before.count { it == ')' }
    return when {
        key != Key.OPEN && open > 0 && endsValue(before) -> "$before)"
        key == Key.CLOSE -> before
        endsValue(before) -> "$before×("
        else -> "$before("
    }
}

// A number with separators, then an optional power of ten. Spaces count only in front of a group of three digits.
private val PASTED_NUMBER =
    Regex("""([.,]?\d(?:[\d.,'’]|[ \u00A0\u202F](?=\d{3}(?!\d)))*)(?:[eE]([-−+]?)(\d{1,4})(?!\d))?""")
private val GROUPED = Regex("""[1-9]\d{0,2}(\D\d{3})+""")

/** Turns pasted text such as "1.234,50 €" into an expression; anything unknown is dropped. */
fun sanitizePaste(pasted: String, symbols: NumberSymbols): String {
    val text = toLatinDigits(pasted, symbols.decimal)
    val out = StringBuilder()
    var pos = 0
    while (pos < text.length) {
        val number = PASTED_NUMBER.matchAt(text, pos)
        if (number != null) {
            val (mantissa, sign, exponent) = number.destructured
            out.append(pastedNumber(mantissa, symbols.decimal))
            if (exponent.isNotEmpty()) out.append('E').append(if (sign == "-" || sign == "−") "-" else "").append(exponent)
            pos = number.range.last + 1
            continue
        }
        when (val c = text[pos]) {
            '+', '-', '×', '÷', '%', '(', ')' -> out.append(c)
            '−', '–' -> out.append('-')
            '*', '·' -> out.append('×')
            '/', ':' -> out.append('÷')
        }
        pos++
    }
    return out.toString().take(MAX_INPUT)
}

/** Decides which separators group thousands: "1.234" does on a German phone, "0.125" and "1234.5" can't. */
private fun pastedNumber(raw: String, decimal: Char): String {
    val number = raw.filter { it.isDigit() || it in ".," }
    val lastSeparator = number.lastOrNull { !it.isDigit() } ?: return number
    val other = if (lastSeparator == '.') ',' else '.'
    if (other in number) return number.replace(other.toString(), "").replace(lastSeparator, '.')
    val isDecimal = lastSeparator == decimal && number.count { it == lastSeparator } == 1
    return if (!isDecimal && GROUPED.matches(number)) number.filter { it.isDigit() } else number.replace(lastSeparator, '.')
}
