package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Deterministic decimal arithmetic engine (BigDecimal, HALF_UP) for all
 * multi-currency conversions, divisions, multiplications, and balance sums.
 */
object ExactCurrencyMath {

    private const val MONEY_SCALE = 2
    private const val RATE_SCALE = 4

    fun roundMoney(value: Double): Double =
        BigDecimal.valueOf(value)
            .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            .toDouble()

    fun roundRate(rate: Double): Double =
        BigDecimal.valueOf(rate.coerceAtLeast(0.01))
            .setScale(RATE_SCALE, RoundingMode.HALF_UP)
            .toDouble()

    fun convertBsToUsd(montoBs: Double, tasa: Double): Double {
        val safeRate = BigDecimal.valueOf(tasa.coerceAtLeast(0.01))
        val bs = BigDecimal.valueOf(montoBs.coerceAtLeast(0.0))
        return bs.divide(safeRate, MONEY_SCALE, RoundingMode.HALF_UP).toDouble()
    }

    fun convertUsdToBs(montoUsd: Double, tasa: Double): Double {
        val safeRate = BigDecimal.valueOf(tasa.coerceAtLeast(0.01))
        val usd = BigDecimal.valueOf(montoUsd.coerceAtLeast(0.0))
        return usd.multiply(safeRate).setScale(MONEY_SCALE, RoundingMode.HALF_UP).toDouble()
    }

    fun multiply(a: Double, b: Double): Double =
        BigDecimal.valueOf(a)
            .multiply(BigDecimal.valueOf(b))
            .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            .toDouble()

    fun divide(numerator: Double, denominator: Double): Double {
        if (denominator == 0.0) return 0.0
        return BigDecimal.valueOf(numerator)
            .divide(BigDecimal.valueOf(denominator), MONEY_SCALE, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun percentage(part: Double, total: Double): Double {
        if (total <= 0.0) return 0.0
        return BigDecimal.valueOf(part)
            .multiply(BigDecimal.valueOf(100.0))
            .divide(BigDecimal.valueOf(total), MONEY_SCALE, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun sumAmounts(values: Iterable<Double>): Double {
        var acc = BigDecimal.ZERO
        for (v in values) {
            acc = acc.add(BigDecimal.valueOf(v))
        }
        return acc.setScale(MONEY_SCALE, RoundingMode.HALF_UP).toDouble()
    }

    /**
     * Resolves frozen (montoUsd, montoBs, tasaAplicada) for a transaction on its creation date.
     */
    fun freezeAmounts(
        originalAmount: Double,
        originalCurrency: String,
        primaryCurrency: String,
        secondaryCurrency: String,
        rateForDate: Double
    ): Triple<Double, Double, Double> {
        val safeRate = roundRate(rateForDate)
        val isSecondary = originalCurrency.equals(secondaryCurrency, ignoreCase = true) ||
            originalCurrency.equals("VES", ignoreCase = true) ||
            originalCurrency.equals("BS", ignoreCase = true)

        return if (isSecondary) {
            val bs = roundMoney(originalAmount)
            val usd = convertBsToUsd(bs, safeRate).coerceAtLeast(0.01)
            Triple(usd, bs, safeRate)
        } else {
            val usd = roundMoney(originalAmount).coerceAtLeast(0.01)
            val bs = convertUsdToBs(usd, safeRate)
            Triple(usd, bs, safeRate)
        }
    }
}
