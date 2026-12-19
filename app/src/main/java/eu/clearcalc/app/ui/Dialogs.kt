package eu.clearcalc.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.clearcalc.app.R
import eu.clearcalc.app.core.NumberSymbols
import eu.clearcalc.app.core.formatExpression
import eu.clearcalc.app.core.parseRate
import eu.clearcalc.app.data.VatSettings
import java.math.BigDecimal

@Composable
fun ClearHistoryDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.history_clear_title)) },
    text = { Text(stringResource(R.string.history_clear_text)) },
    confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(stringResource(R.string.delete)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
fun VatRateDialog(current: BigDecimal, symbols: NumberSymbols, onSave: (BigDecimal) -> Unit, onDismiss: () -> Unit) {
    val presets = listOf(VatSettings.DEFAULT, VatSettings.REDUCED)
    val initialPreset = presets.indexOfFirst { it.compareTo(current) == 0 }
    var selected by rememberSaveable { mutableStateOf(initialPreset) }
    var custom by rememberSaveable {
        mutableStateOf(if (initialPreset < 0) current.toPlainString().replace('.', symbols.decimal) else "")
    }
    val rate = presets.getOrNull(selected) ?: parseRate(custom)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vat_rate)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                presets.forEachIndexed { index, preset ->
                    Choice(formatExpression("${preset.toPlainString()}%", symbols), selected == index) { selected = index }
                }
                Choice(stringResource(R.string.vat_rate_custom), selected < 0) { selected = -1 }
                if (selected < 0) {
                    OutlinedTextField(
                        value = custom,
                        onValueChange = { custom = it.take(6) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.vat_rate_percent)) },
                        supportingText = { Text(stringResource(R.string.vat_rate_hint)) },
                        isError = custom.isNotEmpty() && rate == null,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = rate != null, onClick = { rate?.let(onSave); onDismiss() }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 48.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected, onClick = null)
    Text(label, Modifier.padding(start = 12.dp))
}

@Composable
fun InfoDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = { Text(stringResource(R.string.info_text, version), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
