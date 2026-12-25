package eu.clearsum.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.clearsum.app.CalculatorState
import eu.clearsum.app.CalculatorViewModel
import eu.clearsum.app.R
import eu.clearsum.app.core.Key
import eu.clearsum.app.core.NumberSymbols
import eu.clearsum.app.core.formatExpression
import eu.clearsum.app.core.sanitizePaste
import eu.clearsum.app.ui.theme.LocalClearColors

private enum class Dialog { CLEAR_HISTORY, VAT_RATE }

@Composable
fun CalculatorScreen(viewModel: CalculatorViewModel, onInfo: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val rate by viewModel.vatRate.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val symbols = remember(locale) { NumberSymbols.of(locale) }
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<Dialog?>(null) }
    // The state only knows the cursor; a marked range lives here until the input changes.
    var selection by remember(state.input) { mutableStateOf(TextRange(state.input.cursor)) }

    fun deleteSelection(): Boolean {
        if (selection.collapsed || state.completed != null) return false
        val range = selection
        viewModel.update { replace(range.min, range.max, "") }
        return true
    }

    fun pressKey(key: Key) {
        if (!(deleteSelection() && key == Key.BACKSPACE)) viewModel.update { press(key) }
    }

    val display = @Composable { modifier: Modifier ->
        Column(modifier) {
            // The finished calculation is on the display already, so it is not repeated right above it.
            val newest = history.firstOrNull()
            val repeated = newest != null && newest.copy(id = 0) == state.completed?.entry
            Row(Modifier.align(Alignment.End)) {
                InfoButton(onInfo)
                Menu(onSelect = { dialog = it }, hasHistory = history.isNotEmpty())
            }
            LeftToRight {
                History(
                    if (repeated) history.drop(1) else history, symbols,
                    onRecall = { entry -> viewModel.update { recall(entry) } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Display(
                    state, selection, symbols,
                    onSelect = { range ->
                        if (range.collapsed) viewModel.update { moveCursor(range.end) }
                        selection = range
                    },
                    onEdit = { old, new -> viewModel.update { applyEdit(old, new, symbols) } },
                    onKey = ::pressKey,
                    onEquals = viewModel::finish,
                    onEditAgain = { viewModel.update { completed?.let { recall(it.entry) } ?: this } },
                    onCopy = { copy(context, it) },
                )
            }
        }
    }
    val keypad = @Composable { modifier: Modifier ->
        LeftToRight {
            Keypad(
                decimal = symbols.decimal,
                vatRate = rate?.let { formatExpression(it.toPlainString(), symbols) },
                onKey = ::pressKey,
                onClear = { viewModel.update { CalculatorState() } },
                onEquals = viewModel::finish,
                onVat = viewModel::vat,
                onChangeRate = { dialog = Dialog.VAT_RATE },
                modifier = modifier,
            )
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(LocalClearColors.current.page).safeDrawingPadding()) {
        if (maxWidth > maxHeight) {
            Row(Modifier.fillMaxSize()) {
                display(Modifier.weight(1f).fillMaxHeight())
                keypad(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            // Slightly wide keys; on short screens they get flatter.
            val keyHeight = maxWidth / 4 * 0.87f
            val keypadHeight = min(keyHeight * (5 + VAT_ROW), maxHeight * 0.62f)
            Column(Modifier.fillMaxSize()) {
                display(Modifier.weight(1f).fillMaxWidth())
                keypad(Modifier.fillMaxWidth().height(keypadHeight))
            }
        }
    }

    when (dialog) {
        Dialog.CLEAR_HISTORY -> ClearHistoryDialog(viewModel::clearHistory) { dialog = null }
        Dialog.VAT_RATE -> rate?.let { VatRateDialog(it, symbols, viewModel::setVatRate) { dialog = null } }
        null -> Unit
    }
}

/** Calculations and keys run from left to right in every language, also in Arabic. */
@Composable
private fun LeftToRight(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

/** Pasting, cutting and deleting with a hardware keyboard change the text directly. */
private fun CalculatorState.applyEdit(old: TextFieldValue, new: TextFieldValue, symbols: NumberSymbols): CalculatorState {
    val start = old.selection.min
    val end = old.selection.max
    val kept = old.text.length - (end - start)
    if (new.text.length < kept) {
        // Backspace, Delete or a whole word: the range is what differs between the two texts.
        val prefix = old.text.commonPrefixWith(new.text).length.coerceAtMost(new.selection.min)
        return replace(prefix, prefix + old.text.length - new.text.length, "")
    }
    val inserted = new.text.substring(start, start + new.text.length - kept)
    return replace(start, end, sanitizePaste(inserted, symbols))
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(text, text))
    // Android 13 and newer show their own confirmation.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun InfoButton(onClick: () -> Unit) {
    IconButton(onClick) {
        Image(
            painterResource(R.drawable.info_page_info), stringResource(R.string.info_page_title),
            colorFilter = ColorFilter.tint(LocalClearColors.current.heading),
        )
    }
}

@Composable
private fun Menu(onSelect: (Dialog) -> Unit, hasHistory: Boolean, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val colors = LocalClearColors.current
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Image(
                painterResource(R.drawable.ic_more), stringResource(R.string.menu),
                colorFilter = ColorFilter.tint(colors.heading),
            )
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_clear)) }, enabled = hasHistory,
                onClick = { open = false; onSelect(Dialog.CLEAR_HISTORY) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.vat_rate)) },
                onClick = { open = false; onSelect(Dialog.VAT_RATE) },
            )
        }
    }
}
