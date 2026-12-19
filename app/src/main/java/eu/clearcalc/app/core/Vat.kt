package eu.clearcalc.app.core

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

enum class VatMode { ADD, REMOVE }

/** [total] is gross after [VatMode.ADD] and net after [VatMode.REMOVE]; both values have two decimals. */
data class VatResult(val total: BigDecimal, val tax: BigDecimal)

fun applyVat(amount: BigDecimal, ratePercent: BigDecimal, mode: VatMode): VatResult {
    val factor = BigDecimal.ONE + ratePercent.movePointLeft(2)
    return when (mode) {
        VatMode.ADD -> {
            val gross = amount.multiply(factor)
            VatResult(gross.toCents(), (gross - amount).toCents())
        }
        VatMode.REMOVE -> {
            val net = amount.divide(factor, MathContext.DECIMAL128).toCents()
            VatResult(net, (amount.toCents() - net))
        }
    }
}

private fun BigDecimal.toCents(): BigDecimal = setScale(2, RoundingMode.HALF_UP)

private val RATE = Regex("""\d{1,3}([.,]\d{1,2})?""")

/** A VAT rate from 0 to 100 with at most two decimals, or null. */
fun parseRate(text: String): BigDecimal? {
    val trimmed = text.trim()
    if (!RATE.matches(trimmed)) return null
    val rate = BigDecimal(trimmed.replace(',', '.'))
    if (rate > BigDecimal(100)) return null
    return BigDecimal(rate.stripTrailingZeros().toPlainString())
}
