package eu.clearcalc.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import eu.clearcalc.app.core.parseRate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

private val Context.settings: DataStore<Preferences> by preferencesDataStore("settings")
private val VAT_RATE = stringPreferencesKey("vat_rate")

class VatSettings(private val context: Context) {
    val rate: Flow<BigDecimal> = context.settings.data.map { it[VAT_RATE]?.let(::parseRate) ?: DEFAULT }

    suspend fun setRate(rate: BigDecimal) {
        context.settings.edit { it[VAT_RATE] = rate.toPlainString() }
    }

    companion object {
        val DEFAULT = BigDecimal("19")
        val REDUCED = BigDecimal("7")
    }
}
