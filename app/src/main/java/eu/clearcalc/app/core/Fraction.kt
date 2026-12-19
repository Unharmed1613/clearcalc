package eu.clearcalc.app.core

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** An exact number, so 1÷3×3-1 is 0 and amounts round to the right cent. Always in lowest terms, [den] positive. */
@ConsistentCopyVisibility
data class Fraction private constructor(private val num: BigInteger, private val den: BigInteger) {
    val signum: Int get() = num.signum()

    operator fun plus(other: Fraction) = of(num * other.den + other.num * den, den * other.den)
    operator fun minus(other: Fraction) = this + -other
    operator fun times(other: Fraction) = of(num * other.num, den * other.den)
    operator fun unaryMinus() = Fraction(num.negate(), den)
    fun abs() = Fraction(num.abs(), den)

    /** [other] must not be 0. */
    operator fun div(other: Fraction) = of(num * other.den, den * other.num)

    fun round(context: MathContext): BigDecimal = BigDecimal(num).divide(BigDecimal(den), context)

    fun toCents(): BigDecimal = BigDecimal(num).divide(BigDecimal(den), 2, RoundingMode.HALF_UP)

    /** For saving; [parse] reads it back. */
    override fun toString() = "$num/$den"

    companion object {
        /** Far beyond typed input; only endlessly continued calculations get there and are then rounded to 34 digits. */
        private const val MAX_BITS = 16_000

        fun of(value: BigDecimal): Fraction =
            if (value.scale() > 0) of(value.unscaledValue(), BigInteger.TEN.pow(value.scale()))
            else Fraction(value.toBigIntegerExact(), BigInteger.ONE)

        fun parse(text: String): Fraction {
            if ('/' !in text) return of(BigDecimal(text))
            return of(BigInteger(text.substringBefore('/')), BigInteger(text.substringAfter('/')))
        }

        private fun of(num: BigInteger, den: BigInteger): Fraction {
            val divisor = num.gcd(den).let { if (den.signum() < 0) it.negate() else it }
            val result = Fraction(num / divisor, den / divisor)
            val isLong = result.num.bitLength() > MAX_BITS || result.den.bitLength() > MAX_BITS
            return if (isLong) of(result.round(MathContext.DECIMAL128)) else result
        }
    }
}
