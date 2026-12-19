package eu.clearcalc.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.clearcalc.app.CalculatorState
import eu.clearcalc.app.R
import eu.clearcalc.app.core.Evaluation
import eu.clearcalc.app.core.NumberSymbols
import eu.clearcalc.app.core.VatMode
import eu.clearcalc.app.core.format
import eu.clearcalc.app.core.formatExpression
import eu.clearcalc.app.data.HistoryEntry
import eu.clearcalc.app.ui.theme.LocalClearColors
import kotlinx.coroutines.awaitCancellation

/** "250 + 19 % MwSt." or "(100 + 150) + 19 % MwSt." */
@Composable
private fun calculationText(entry: HistoryEntry, symbols: NumberSymbols): String {
    val expression = formatExpression(entry.expression, symbols)
    val rate = entry.vatRate ?: return expression
    val amount = if (' ' in expression) "($expression)" else expression
    val label = if (entry.vatMode == VatMode.REMOVE) R.string.vat_remove else R.string.vat_add
    return amount + " " + stringResource(label, formatExpression(rate, symbols))
}

@Composable
fun History(entries: List<HistoryEntry>, symbols: NumberSymbols, onRecall: (HistoryEntry) -> Unit, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(entries.firstOrNull()?.id) { listState.scrollToItem(0) }
    LazyColumn(modifier, state = listState, reverseLayout = true) {
        items(entries, key = { it.id }) { entry ->
            Text(
                "${calculationText(entry, symbols)} = ${formatExpression(entry.result, symbols)}",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.history_edit)) { onRecall(entry) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                color = LocalClearColors.current.body, fontSize = 17.sp, textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
fun Display(
    state: CalculatorState,
    selection: TextRange,
    symbols: NumberSymbols,
    onSelect: (TextRange) -> Unit,
    onEdit: (old: TextFieldValue, new: TextFieldValue) -> Unit,
    onEquals: () -> Unit,
    onEditAgain: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalClearColors.current
    val line = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    val done = state.completed
    Column(modifier) {
        if (done == null) {
            InputField(state, selection, symbols, onSelect, onEdit, onEquals, line)
        } else {
            Text(
                calculationText(done.entry, symbols),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.history_edit), onClick = onEditAgain)
                    .padding(horizontal = 20.dp),
                color = colors.body, fontSize = 24.sp, lineHeight = 32.sp, textAlign = TextAlign.End,
                maxLines = 1, overflow = TextOverflow.StartEllipsis,
            )
        }

        val error = when (state.error) {
            null -> null
            Evaluation.DivisionByZero -> R.string.error_division
            Evaluation.TooLarge -> R.string.error_too_large
            else -> R.string.error_incomplete
        }
        if (error != null) {
            Text(
                stringResource(error),
                modifier = line.heightIn(min = 60.dp).padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = colors.error, fontSize = 18.sp, textAlign = TextAlign.End,
            )
        } else {
            val text = (done?.entry?.result ?: state.preview)?.let { formatExpression(it, symbols) }.orEmpty()
            val copy = if (text.isEmpty()) {
                Modifier
            } else {
                Modifier.combinedClickable(
                    onLongClickLabel = stringResource(R.string.copy_result), onLongClick = { onCopy(text) }, onClick = {},
                )
            }
            BasicText(
                text,
                modifier = Modifier.fillMaxWidth().then(copy).padding(horizontal = 20.dp).heightIn(min = 60.dp)
                    .then(if (done != null) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                style = TextStyle(color = if (done != null) colors.heading else colors.mark, textAlign = TextAlign.End),
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(14.sp, if (done != null) 48.sp else 32.sp, 1.sp),
            )
        }
        Text(
            done?.tax?.let { stringResource(R.string.vat_amount, formatExpression(it, symbols)) }.orEmpty(),
            modifier = line.padding(bottom = 12.dp),
            color = colors.mark, fontSize = 16.sp, textAlign = TextAlign.End, maxLines = 1,
        )
    }
}

/** A text field with cursor, selection and pasting, but without the system keyboard. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun InputField(
    state: CalculatorState,
    selection: TextRange,
    symbols: NumberSymbols,
    onSelect: (TextRange) -> Unit,
    onEdit: (old: TextFieldValue, new: TextFieldValue) -> Unit,
    onEquals: () -> Unit,
    modifier: Modifier,
) {
    val colors = LocalClearColors.current
    val focus = remember { FocusRequester() }
    val value = TextFieldValue(state.input.text, selection)
    val description = stringResource(R.string.input)
    LaunchedEffect(Unit) { focus.requestFocus() }
    InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
        BasicTextField(
            value = value,
            onValueChange = { if (it.text == value.text) onSelect(it.selection) else onEdit(value, it) },
            modifier = modifier
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.isEquals() && event.type == KeyEventType.KeyDown) onEquals()
                    event.isEquals()
                }
                .semantics { contentDescription = description },
            singleLine = true,
            textStyle = TextStyle(color = colors.heading, fontSize = 36.sp, textAlign = TextAlign.End),
            cursorBrush = SolidColor(colors.mark),
            visualTransformation = { original ->
                val formatted = format(original.text, symbols)
                TransformedText(AnnotatedString(formatted.text), formatted.offsets.asMapping())
            },
        )
    }
}

private fun KeyEvent.isEquals() =
    key == Key.Enter || key == Key.NumPadEnter || (key == Key.Equals && !isShiftPressed)

private fun IntArray.asMapping() = object : OffsetMapping {
    override fun originalToTransformed(offset: Int) = this@asMapping[offset]
    override fun transformedToOriginal(offset: Int) = indexOfLast { it <= offset }.coerceAtLeast(0)
}
