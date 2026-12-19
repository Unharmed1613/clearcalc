package eu.clearcalc.app.ui

import android.view.KeyEvent
import eu.clearcalc.app.core.Key

/**
 * Maps a hardware keyboard to the same actions as the keypad; returns true if the key was used.
 * Backspace is only handled when [handleBackspace] is set, because the input field deals with it itself.
 */
fun handleHardwareKey(
    event: KeyEvent,
    decimal: Char,
    handleBackspace: Boolean,
    onKey: (Key) -> Unit,
    onEquals: () -> Unit,
): Boolean {
    if (event.action != KeyEvent.ACTION_DOWN || event.isCtrlPressed || event.isMetaPressed) return false
    when (event.keyCode) {
        KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
            onEquals()
            return true
        }
        KeyEvent.KEYCODE_DEL -> {
            if (handleBackspace) onKey(Key.BACKSPACE)
            return handleBackspace
        }
    }
    val key = when (val c = event.unicodeChar.toChar()) {
        '=' -> {
            onEquals()
            return true
        }
        decimal, '.' -> Key.DECIMAL
        '*' -> Key.TIMES
        '/', ':' -> Key.DIVIDE
        in '0'..'9', '+', '-', '×', '÷', '%', '(', ')' -> Key.entries.first { it.char == c }
        else -> return false
    }
    onKey(key)
    return true
}
