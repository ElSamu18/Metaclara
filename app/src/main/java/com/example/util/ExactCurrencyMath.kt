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

    fun subtract(a: Double, b: Double): Double =
        BigDecimal.valueOf(a)
            .subtract(BigDecimal.valueOf(b))
            .setScale(MONEY_SCALE, RoundingMode.HALF_UP)
            .toDouble()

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
            originalCurrency.equals("BS", ignoreCase = true) ||
            originalCurrency.equals("BS.", ignoreCase = true)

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

    data class DetectedCurrencyAmounts(
        val monedaDetectada: String,
        val montoBs: Double,
        val montoUsd: Double,
        val tasaAplicada: Double
    )

    /**
     * Strict formula based on monedaDetectada ("VES", "USD", or "USDT"):
     * - VES: rawAmount is montoBs -> montoUsd = montoBs / tasaDelDia (never multiply!)
     * - USD / USDT: rawAmount is montoUsd -> montoBs = montoUsd * tasaDelDia
     */
    fun calculateFromDetectedCurrency(
        rawAmount: Double,
        monedaDetectada: String,
        tasaDelDia: Double
    ): DetectedCurrencyAmounts {
        val safeRate = roundRate(tasaDelDia)
        val safeAmount = roundMoney(rawAmount.coerceAtLeast(0.0))
        val upper = monedaDetectada.trim().uppercase()
        val isVes = upper == "VES" || upper == "BS" || upper == "BS."
        val isUsdt = upper == "USDT" || upper == "TETHER"
        return when {
            isVes -> {
                val montoBs = safeAmount
                val montoUsd = if (montoBs > 0.0) convertBsToUsd(montoBs, safeRate).coerceAtLeast(0.01) else 0.0
                DetectedCurrencyAmounts(
                    monedaDetectada = "VES",
                    montoBs = montoBs,
                    montoUsd = montoUsd,
                    tasaAplicada = safeRate
                )
            }
            isUsdt -> {
                val montoUsd = safeAmount
                val montoBs = if (montoUsd > 0.0) convertUsdToBs(montoUsd, safeRate) else 0.0
                DetectedCurrencyAmounts(
                    monedaDetectada = "USDT",
                    montoBs = montoBs,
                    montoUsd = montoUsd,
                    tasaAplicada = safeRate
                )
            }
            else -> {
                val montoUsd = safeAmount
                val montoBs = if (montoUsd > 0.0) convertUsdToBs(montoUsd, safeRate) else 0.0
                DetectedCurrencyAmounts(
                    monedaDetectada = "USD",
                    montoBs = montoBs,
                    montoUsd = montoUsd,
                    tasaAplicada = safeRate
                )
            }
        }
    }

    fun normalizeCurrencyLabel(rawCurrency: String): String = when (rawCurrency.trim().uppercase()) {
        "VES", "BS", "BS." -> "Bs."
        "USDT", "TETHER" -> "USDT"
        else -> "USD"
    }

    fun formatBsVe(amount: Double): String {
        val symbols = java.text.DecimalFormatSymbols(java.util.Locale("es", "VE")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = java.text.DecimalFormat("#,##0.00", symbols)
        return "Bs. ${df.format(roundMoney(amount))}"
    }

    fun formatRateVe(rate: Double): String {
        val symbols = java.text.DecimalFormatSymbols(java.util.Locale("es", "VE")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val df = java.text.DecimalFormat("#,##0.00", symbols)
        return df.format(roundMoney(rate))
    }

    fun formatUsd(amount: Double): String =
        java.lang.String.format(java.util.Locale.US, "$%,.2f USD", roundMoney(amount))

    fun formatUsdt(amount: Double): String =
        java.lang.String.format(java.util.Locale.US, "%,.2f USDT", roundMoney(amount))

    fun formatUnit(amount: Double, currency: String): String = when (normalizeCurrencyLabel(currency)) {
        "Bs." -> formatBsVe(amount)
        "USDT" -> formatUsdt(amount)
        else -> formatUsd(amount)
    }
}
