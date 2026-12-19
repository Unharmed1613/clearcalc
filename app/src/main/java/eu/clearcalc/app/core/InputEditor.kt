package eu.clearcalc.app.core

enum class Key(val char: Char) {
    D0('0'), D1('1'), D2('2'), D3('3'), D4('4'), D5('5'), D6('6'), D7('7'), D8('8'), D9('9'),
    DECIMAL('.'), PLUS('+'), MINUS('-'), TIMES('×'), DIVIDE('÷'), PERCENT('%'), PARENS('('), BACKSPACE('<');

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
    val newBefore = when {
        key == Key.BACKSPACE -> before.dropLast(1)
        key.isDigit -> typeDigit(before, after, key.char)
        key == Key.DECIMAL -> typeDecimal(before, after)
        key.isOperator -> typeOperator(before, key.char)
        key == Key.PERCENT -> if (endsValue(before) && before.last() != '%') "$before%" else before
        else -> typeParens(before)
    }
    if (newBefore.length > before.length && newBefore.length + after.length > MAX_INPUT) return this
    return Input(newBefore + after, newBefore.length)
}

private fun endsValue(before: String) = before.isNotEmpty() && (before.last().isDigit() || before.last() in ".)%")

private fun numberBefore(before: String) = before.takeLastWhile { it.isDigit() || it == '.' || it == 'E' }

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
        '.' in number || 'E' in number -> before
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

private fun typeParens(before: String): String {
    val open = before.count { it == '(' } - before.count { it == ')' }
    return when {
        !endsValue(before) -> "$before("
        open > 0 -> "$before)"
        else -> "$before×("
    }
}

/** Turns pasted text such as "1.234,50 €" into an expression; anything unknown is dropped. */
fun sanitizePaste(text: String, symbols: NumberSymbols): String = buildString {
    text.forEachIndexed { i, c ->
        when (c) {
            symbols.decimal -> append('.')
            symbols.grouping -> {
                // "1.234" groups thousands, "1234.5" from another app does not.
                val digits = text.drop(i + 1).takeWhile { it.isDigit() }.length
                if (c in ".," && digits != 3) append('.')
            }
            in '0'..'9', '+', '-', '×', '÷', '%', '(', ')' -> append(c)
            '−', '–' -> append('-')
            '*', '·' -> append('×')
            '/', ':' -> append('÷')
        }
    }
}.take(MAX_INPUT)
