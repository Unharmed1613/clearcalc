package eu.clearcalc.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import eu.clearcalc.app.core.VatMode
import eu.clearcalc.app.data.HistoryDb
import eu.clearcalc.app.data.HistoryEntry
import eu.clearcalc.app.data.VatSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

class CalculatorViewModel(app: Application, private val saved: SavedStateHandle) : AndroidViewModel(app) {
    private val dao = HistoryDb.get(app).history()
    private val vatSettings = VatSettings(app)

    private val _state = MutableStateFlow(CalculatorState.restore(saved.get<ArrayList<String?>>(STATE)))
    val state: StateFlow<CalculatorState> = _state.asStateFlow()

    val history: StateFlow<List<HistoryEntry>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Null until loaded, so a quick tap never uses the wrong rate. */
    val vatRate: StateFlow<BigDecimal?> = vatSettings.rate.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun update(change: CalculatorState.() -> CalculatorState) {
        val state = _state.value.change()
        _state.value = state
        saved[STATE] = state.save()
    }

    fun finish() = accept(_state.value.finish())

    fun vat(mode: VatMode) {
        vatRate.value?.let { accept(_state.value.vat(mode, it)) }
    }

    fun setVatRate(rate: BigDecimal) {
        viewModelScope.launch { vatSettings.setRate(rate) }
    }

    fun clearHistory() {
        viewModelScope.launch { dao.clear() }
    }

    private fun accept(step: Step) {
        update { step.state }
        step.entry?.let { entry -> viewModelScope.launch { dao.add(entry) } }
    }

    private companion object {
        const val STATE = "state"
    }
}
