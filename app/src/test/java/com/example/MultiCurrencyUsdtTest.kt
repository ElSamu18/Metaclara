package com.example

import com.example.ai.LocalFinanceEngine
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.UserSettings
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.CsvExportHelper
import com.example.util.ExactCurrencyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiCurrencyUsdtTest {

    private val engine = LocalFinanceEngine()
    private val dualRateSettings = UserSettings(
        primaryCurrency = "USD",
        secondaryCurrency = "VES",
        exchangeRate = 50.0,
        usdRate = 50.0,
        usdtRate = 65.0,
        lastRateDate = "2026-12-16"
    )

    @Test
    fun parsesMixedUsdUsdtAndVesWithDedicatedFrozenRates() {
        val input = "Gasté \$8.50 en almuerzo, 15 USDT en Binance y 1.500 Bs en café"
        val items = engine.parseNaturalText(
            textInput = input,
            settings = dualRateSettings,
            todayIso = "2026-12-16"
        )

        assertEquals(3, items.size)

        // 1) $8.50 -> USD at tasaUSD (50.0) = 425.00 Bs.
        assertEquals("USD", items[0].monedaDetectada)
        assertEquals(8.50, items[0].montoUsd, 0.001)
        assertEquals(50.0, items[0].tasaAplicada, 0.001)
        assertEquals(425.00, items[0].montoBs, 0.001)

        // 2) 15 USDT -> USDT at tasaUSDT (65.0) = 975.00 Bs.
        assertEquals("USDT", items[1].monedaDetectada)
        assertEquals(15.00, items[1].montoUsd, 0.001)
        assertEquals(65.0, items[1].tasaAplicada, 0.001)
        assertEquals(975.00, items[1].montoBs, 0.001)

        // 3) 1.500 Bs -> VES at active rate (50.0) = 30.00 USD
        assertEquals("VES", items[2].monedaDetectada)
        assertEquals(1500.00, items[2].montoBs, 0.001)
        assertEquals(50.0, items[2].tasaAplicada, 0.001)
        assertEquals(30.00, items[2].montoUsd, 0.001)
    }

    @Test
    fun detectsTetherKeywordAndBinanceContextAsUsdt() {
        val items = engine.parseNaturalText(
            textInput = "Recibí 20 tether en Binance",
            settings = dualRateSettings,
            todayIso = "2026-12-16",
            preferredKind = TxKind.INCOME
        )
        assertEquals(1, items.size)
        assertEquals("USDT", items.first().monedaDetectada)
        assertEquals(20.00, items.first().montoUsd, 0.001)
        assertEquals(65.00, items.first().tasaAplicada, 0.001)
        assertEquals(1300.00, items.first().montoBs, 0.001)
    }

    @Test
    fun csvExportIncludesExplicitMonedaColumnForUsdUsdtAndBs() {
        val txs = listOf(
            TransactionItem(
                id = "t1",
                title = "Almuerzo",
                kind = TxKind.EXPENSE.name,
                montoUsd = 8.50,
                montoBs = 425.00,
                tasaAplicada = 50.0,
                originalAmount = 8.50,
                originalCurrency = "USD",
                dateIso = "2026-12-16"
            ),
            TransactionItem(
                id = "t2",
                title = "Binance P2P",
                kind = TxKind.INCOME.name,
                montoUsd = 15.00,
                montoBs = 975.00,
                tasaAplicada = 65.0,
                originalAmount = 15.00,
                originalCurrency = "USDT",
                dateIso = "2026-12-16"
            ),
            TransactionItem(
                id = "t3",
                title = "Café",
                kind = TxKind.EXPENSE.name,
                montoUsd = 30.00,
                montoBs = 1500.00,
                tasaAplicada = 50.0,
                originalAmount = 1500.00,
                originalCurrency = "VES",
                dateIso = "2026-12-16"
            )
        )

        val csv = CsvExportHelper.buildCsvContent(txs, "USD")
        val lines = csv.trim().lines()
        assertTrue(lines.first().contains(",Moneda,"))
        assertTrue(lines[1].contains("\"USD\""))
        assertTrue(lines[2].contains("\"USDT\""))
        assertTrue(lines[3].contains("\"Bs.\""))
    }

    @Test
    fun walletBreakdownSplitsUsdAndUsdtWithDedicatedRates() {
        val state = MetaClaraDashboardState(
            settings = dualRateSettings,
            pockets = listOf(
                Pocket(id = "free", name = "Disponible", kind = PocketKind.FREE.name, balancePrimary = 100.0)
            ),
            transactions = listOf(
                TransactionItem(
                    id = "u1",
                    title = "Pago USDT",
                    kind = TxKind.INCOME.name,
                    montoUsd = 40.0,
                    montoBs = 2600.0,
                    tasaAplicada = 65.0,
                    originalAmount = 40.0,
                    originalCurrency = "USDT",
                    dateIso = "2026-12-16"
                ),
                TransactionItem(
                    id = "u2",
                    title = "Retiro USDT",
                    kind = TxKind.EXPENSE.name,
                    montoUsd = 10.0,
                    montoBs = 650.0,
                    tasaAplicada = 65.0,
                    originalAmount = 10.0,
                    originalCurrency = "USDT",
                    dateIso = "2026-12-16"
                )
            )
        )

        val breakdown = state.walletBreakdown
        assertEquals(70.0, breakdown.usdAmount, 0.001)
        assertEquals(30.0, breakdown.usdtAmount, 0.001)
        // 70 * 50 + 30 * 65 = 3500 + 1950 = 5450 Bs.
        assertEquals(5450.0, breakdown.totalBsEquivalent, 0.001)
        assertEquals("USD", ExactCurrencyMath.normalizeCurrencyLabel("USD"))
        assertEquals("USDT", ExactCurrencyMath.normalizeCurrencyLabel("tether"))
        assertEquals("Bs.", ExactCurrencyMath.normalizeCurrencyLabel("VES"))
    }
}
