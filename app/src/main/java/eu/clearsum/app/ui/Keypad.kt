package eu.clearsum.app.ui

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearsum.app.R
import eu.clearsum.app.core.Key
import eu.clearsum.app.core.VatMode
import eu.clearsum.app.ui.theme.LocalClearColors

/** Height of the VAT row compared with a row of keys. */
const val VAT_ROW = 0.62f

private enum class Look { DIGIT, OPERATOR, ACTION }

private class KeyCell(val label: String, val look: Look, @param:StringRes val spoken: Int?, val onClick: () -> Unit)

@Composable
fun Keypad(
    decimal: Char,
    vatRate: String?,
    onKey: (Key) -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onVat: (VatMode) -> Unit,
    onChangeRate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClearColors.current
    fun digit(key: Key) = KeyCell(key.char.toString(), Look.DIGIT, null) { onKey(key) }
    fun operator(label: String, key: Key, spoken: Int) = KeyCell(label, Look.OPERATOR, spoken) { onKey(key) }
    val rows = listOf(
        listOf(
            KeyCell("AC", Look.ACTION, R.string.key_clear, onClear),
            operator("( )", Key.PARENS, R.string.key_brackets),
            operator("%", Key.PERCENT, R.string.key_percent),
            operator("÷", Key.DIVIDE, R.string.key_divide),
        ),
        listOf(digit(Key.D7), digit(Key.D8), digit(Key.D9), operator("×", Key.TIMES, R.string.key_times)),
        listOf(digit(Key.D4), digit(Key.D5), digit(Key.D6), operator("−", Key.MINUS, R.string.key_minus)),
        listOf(digit(Key.D1), digit(Key.D2), digit(Key.D3), operator("+", Key.PLUS, R.string.key_plus)),
        listOf(
            digit(Key.D0),
            KeyCell(decimal.toString(), Look.DIGIT, R.string.key_decimal) { onKey(Key.DECIMAL) },
            KeyCell("⌫", Look.DIGIT, R.string.key_backspace) { onKey(Key.BACKSPACE) },
            KeyCell("=", Look.ACTION, R.string.key_equals, onEquals),
        ),
    )
    // The page color shows through the gaps as thin lines.
    Column(modifier.background(colors.page), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.weight(VAT_ROW).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            for (mode in VatMode.entries) {
                val add = mode == VatMode.ADD
                val label = vatRate?.let { stringResource(if (add) R.string.vat_add else R.string.vat_remove, it) }
                val spoken = vatRate?.let { stringResource(if (add) R.string.vat_add_spoken else R.string.vat_remove_spoken, it) }
                KeyButton(
                    label = label.orEmpty(), background = colors.soft, content = colors.heading, spoken = spoken,
                    maxFontSp = 18f, onClick = { onVat(mode) },
                    longClickLabel = stringResource(R.string.vat_change_rate), onLongClick = onChangeRate,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
        for (row in rows) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                for (cell in row) {
                    KeyButton(
                        label = cell.label,
                        background = when (cell.look) {
                            Look.DIGIT -> colors.raised
                            Look.OPERATOR -> colors.tint
                            Look.ACTION -> colors.action
                        },
                        content = if (cell.look == Look.ACTION) colors.onAction else colors.heading,
                        spoken = cell.spoken?.let { stringResource(it) },
                        maxFontSp = 32f, onClick = cell.onClick,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyButton(
    label: String,
    background: Color,
    content: Color,
    spoken: String?,
    maxFontSp: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    longClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    BoxWithConstraints(
        modifier
            .background(if (pressed) lerp(background, Color.Black, 0.25f) else background)
            .combinedClickable(
                interactionSource = interaction, indication = null, role = Role.Button,
                onLongClickLabel = longClickLabel, onLongClick = onLongClick,
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .then(if (spoken != null) Modifier.semantics { contentDescription = spoken } else Modifier)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Large system fonts grow the label only as far as the key has room.
        val fitting = with(LocalDensity.current) { (maxHeight * 0.55f).toSp().value }
        BasicText(
            label,
            modifier = if (spoken != null) Modifier.clearAndSetSemantics { } else Modifier,
            style = TextStyle(color = content, textDirection = TextDirection.Ltr),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(8.sp, fitting.coerceIn(9f, maxFontSp).sp, 0.5.sp),
        )
    }
}
