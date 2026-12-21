package eu.clearsum.app

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import eu.clearsum.app.core.NumberSymbols
import eu.clearsum.app.ui.CalculatorScreen
import eu.clearsum.app.ui.handleHardwareKey
import eu.clearsum.app.ui.theme.ClearSumTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CalculatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ClearSumTheme { CalculatorScreen(viewModel) } }
    }

    /** Hardware keys that no view has used, for example while a finished result is shown without an input field. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val decimal = NumberSymbols.of(resources.configuration.locales[0]).decimal
        val used = handleHardwareKey(
            event, decimal, handleBackspace = true,
            onKey = { key -> viewModel.update { press(key) } }, onEquals = viewModel::finish,
        )
        return used || super.onKeyDown(keyCode, event)
    }
}
