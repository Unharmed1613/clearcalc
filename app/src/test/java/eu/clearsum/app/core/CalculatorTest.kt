package eu.clearsum.app.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class CalculatorTest {
    private fun result(expression: String, carry: Carry? = null): String =
        when (val e = evaluate(expression, carry)) {
            is Evaluation.Value -> toCanonical(e.value)
            else -> e.toString()
        }

    private fun check(vararg cases: Pair<String, String>) =
        cases.forEach { (expression, expected) -> assertEquals(expression, expected, result(expression)) }

    @Test fun decimalsAreExact() = check("0.1+0.2" to "0.3", "1.10-1" to "0.1", "49.90×3" to "149.7")

    @Test fun precedenceAndBrackets() = check(
        "2+3×4" to "14", "(2+3)×4" to "20", "(2+3" to "5", "8÷2÷2" to "2", "10-3-2" to "5", "2×(3+(4-1" to "12",
    )

    @Test fun percent() = check(
        "250+19%" to "297.5", "250-10%" to "225", "200×10%" to "20", "10%" to "0.1", "100+10%+10%" to "121",
        "100+10%×50" to "105", "-10%" to "-0.1", "50÷10%" to "500",
    )

    @Test fun negativeNumbers() = check("5×-3" to "-15", "-5+3" to "-2", "-(2+3)" to "-5", "5--3" to "8")

    @Test fun continuingARoundedResultStaysExact() {
        val third = (evaluate("1÷3") as Evaluation.Value).value
        assertEquals("0.333333333333", toCanonical(third))
        val carry = Carry(toCanonical(third), third)
        assertEquals("1", result("0.333333333333×3", carry))
        assertEquals("0.999", result("0.333×3", carry))
        assertEquals("-1", result("-0.333333333333×3", Carry(carry.text, carry.value)))
    }

    @Test fun repeatingDecimalsStayExact() {
        check("1÷3×3-1" to "0", "10÷3×3-10" to "0", "5÷(1÷3×3-1)" to "DivisionByZero", "2÷3+1÷3" to "1")
        val one = (evaluate("1÷3×3") as Evaluation.Value).value
        assertEquals("0", result("1-1", Carry("1", one)))
        fun gross(expression: String) =
            applyVat((evaluate(expression) as Evaluation.Value).value, BigDecimal("19"), VatMode.ADD).total.toPlainString()
        assertEquals("7.74", gross("13÷12×6"))
        assertEquals("6.55", gross("11÷6×3"))
    }

    @Test fun endlesslyContinuedCalculationsKeepWorking() {
        var value = Fraction.of(BigDecimal.ONE)
        repeat(20_000) { value = value / Fraction.of(BigDecimal("3.7")) * Fraction.of(BigDecimal("3.7")) + Fraction.of(BigDecimal("0.1")) }
        assertEquals("2001", toCanonical(value))
        repeat(2_000) { value = value / Fraction.of(BigDecimal(1 + it % 97)) * Fraction.of(BigDecimal(1 + it % 89)) }
        assertEquals(value, Fraction.parse(value.toString()))
    }

    @Test fun errors() = check(
        "5÷0" to "DivisionByZero", "5÷(2-2)" to "DivisionByZero", "5+" to "Incomplete", "" to "Incomplete",
        "(" to "Incomplete", "()" to "Incomplete", "-" to "Incomplete", "1.5E" to "Incomplete", "2)" to "Incomplete",
        "9E999×9E999" to "TooLarge", "1E-999÷10" to "TooLarge", ".E20+1" to "Incomplete", "E5" to "Incomplete", "1E999999999999" to "TooLarge",
    )

    @Test fun largeAndSmallNumbersUsePowersOfTen() = check(
        "999999999999+0" to "999999999999", "999999999999+1" to "1E12", "1÷1000000000000" to "1E-12",
        "1.5E20×2" to "3E20", "1E-12×2" to "2E-12", "0.00012×1" to "0.00012", "0×5" to "0",
    )

    @Test fun vatIsAddedAndTakenOut() {
        val added = applyVat(Fraction.of(BigDecimal("250")), BigDecimal("19"), VatMode.ADD)
        assertEquals("297.50" to "47.50", added.total.toPlainString() to added.tax.toPlainString())
        val removed = applyVat(Fraction.of(BigDecimal("297.50")), BigDecimal("19"), VatMode.REMOVE)
        assertEquals("250.00" to "47.50", removed.total.toPlainString() to removed.tax.toPlainString())
        val negative = applyVat(Fraction.of(BigDecimal("-100")), BigDecimal("19"), VatMode.ADD)
        assertEquals("-119.00" to "-19.00", negative.total.toPlainString() to negative.tax.toPlainString())
        assertEquals("0.13", applyVat(Fraction.of(BigDecimal("0.125")), BigDecimal.ZERO, VatMode.ADD).total.toPlainString())
    }

    @Test fun netPlusTaxIsAlwaysGross() {
        for (cents in 1..2000) {
            val gross = BigDecimal(cents).movePointLeft(2)
            val r = applyVat(Fraction.of(gross), BigDecimal("7"), VatMode.REMOVE)
            assertEquals(gross, r.total + r.tax)
        }
    }

    @Test fun formatting() {
        val german = NumberSymbols(',', '.')
        val english = NumberSymbols('.', ',')
        assertEquals("1.234.567,5 + 2", formatExpression("1234567.5+2", german))
        assertEquals("1,234,567.5 + 2", formatExpression("1234567.5+2", english))
        assertEquals("250 + 19 %", formatExpression("250+19%", german))
        assertEquals("5 × −3", formatExpression("5×-3", german))
        assertEquals("−5 + (2 − 1)", formatExpression("-5+(2-1)", german))
        assertEquals("1,5E−20", formatExpression("1.5E-20", german))
        assertEquals("0,", formatExpression("0.", german))
        assertEquals("297,50", formatExpression("297.50", german))
    }

    @Test fun separatorsFitTheDigits() {
        assertEquals(NumberSymbols(',', '.'), NumberSymbols.of(Locale.GERMANY))
        for (tag in listOf("ar-EG", "fa-IR", "hi-IN", "zh-Hant-TW")) {
            assertEquals(tag, NumberSymbols('.', ','), NumberSymbols.of(Locale.forLanguageTag(tag)))
        }
    }

    @Test fun rateInOtherDigits() {
        assertEquals(BigDecimal("12.5"), parseRate("١٢٫٥"))
        assertEquals(BigDecimal("18"), parseRate("१८"))
        assertEquals(null, parseRate("١٠١"))
    }
}
