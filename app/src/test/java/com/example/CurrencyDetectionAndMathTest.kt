package com.example

import com.example.ai.LocalFinanceEngine
import com.example.data.model.UserSettings
import com.example.util.ExactCurrencyMath
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyDetectionAndMathTest {

    private val engine = LocalFinanceEngine()
    private val settings = UserSettings(
        primaryCurrency = "USD",
        secondaryCurrency = "VES",
        exchangeRate = 939.00,
        lastRateDate = "2026-12-14"
    )

    @Test
    fun venezuelanReceiptWithRifAndIva16DefaultsToVesAndDividesByRate() {
        val ocrText = """
            AUTOMERCADOS PLAZA'S
            RIF J-00012345-6
            FECHA 14/12/2026
            SUBTOTAL 5.435,18
            IVA 16% 869,63
            TOTAL A PAGAR 6.304,81
        """.trimIndent()

        val items = engine.parseReceiptTextLines(ocrText, settings, "2026-12-14")
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals("VES", item.monedaDetectada)
        assertEquals(6304.81, item.amount, 0.001)
        assertEquals(6304.81, item.montoBs, 0.001)
        assertEquals(6.71, item.montoUsd, 0.001)
        assertEquals(6.71, item.convertedAmountPrimary, 0.001)
    }

    @Test
    fun posOrBankTransferWithoutCurrencySymbolDefaultsToVes() {
        val posText = """
            BANESCO PUNTO DE VENTA
            LOTE 0042 REF 891234
            APROBADO
            MONTO 1.878,00
        """.trimIndent()

        val items = engine.parseReceiptTextLines(posText, settings, "2026-12-14")
        val item = items.first()
        assertEquals("VES", item.monedaDetectada)
        assertEquals(1878.00, item.montoBs, 0.001)
        assertEquals(2.00, item.montoUsd, 0.001)
    }

    @Test
    fun explicitDollarOrZelleClassifiedAsUsdAndMultiplied() {
        val items = engine.parseNaturalText(
            "Gasté \$8.50 en almuerzo y 1.878 Bs en café",
            settings,
            "2026-12-14"
        )
        assertEquals(2, items.size)
        assertEquals("USD", items[0].monedaDetectada)
        assertEquals(8.50, items[0].montoUsd, 0.001)
        assertEquals(7981.50, items[0].montoBs, 0.001)

        assertEquals("VES", items[1].monedaDetectada)
        assertEquals(1878.00, items[1].montoBs, 0.001)
        assertEquals(2.00, items[1].montoUsd, 0.001)
    }

    @Test
    fun togglingCurrencyBetweenVesAndUsdRecalculatesExactValues() {
        val asVes = ExactCurrencyMath.calculateFromDetectedCurrency(6304.81, "VES", 939.00)
        assertEquals("VES", asVes.monedaDetectada)
        assertEquals(6304.81, asVes.montoBs, 0.001)
        assertEquals(6.71, asVes.montoUsd, 0.001)
        assertEquals("Bs. 6.304,81", ExactCurrencyMath.formatBsVe(asVes.montoBs))
        assertEquals("$6.71 USD", ExactCurrencyMath.formatUsd(asVes.montoUsd))

        val asUsd = ExactCurrencyMath.calculateFromDetectedCurrency(10.00, "USD", 939.00)
        assertEquals("USD", asUsd.monedaDetectada)
        assertEquals(10.00, asUsd.montoUsd, 0.001)
        assertEquals(9390.00, asUsd.montoBs, 0.001)
    }

    @Test
    fun incomeTextAndCashFlowNetMathUseExactCategoriesAndDecimals() {
        val incomes = engine.parseNaturalText(
            "Recibí \$80 por diseño y 2.400 Bs de pago móvil",
            settings.copy(exchangeRate = 48.00),
            "2026-12-14",
            preferredKind = com.example.data.model.TxKind.INCOME
        )
        assertEquals(2, incomes.size)
        assertEquals(com.example.data.model.TxKind.INCOME, incomes[0].kind)
        assertEquals("USD", incomes[0].monedaDetectada)
        assertEquals(80.00, incomes[0].montoUsd, 0.001)

        assertEquals(com.example.data.model.TxKind.INCOME, incomes[1].kind)
        assertEquals("VES", incomes[1].monedaDetectada)
        assertEquals("Pago recibido", incomes[1].category)
        assertEquals(50.00, incomes[1].montoUsd, 0.001)

        val totalIn = ExactCurrencyMath.sumAmounts(incomes.map { it.montoUsd })
        val totalOut = 32.45
        val net = ExactCurrencyMath.subtract(totalIn, totalOut)
        assertEquals(130.00, totalIn, 0.001)
        assertEquals(97.55, net, 0.001)
    }
}
