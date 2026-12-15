package com.example

import com.example.data.model.Goal
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.UserSettings
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalWithdrawalAndDirectFlowTest {

    @Test
    fun availableTodayPrimarySumsWalletBalanceDirectly() {
        val state = MetaClaraDashboardState(
            settings = UserSettings(primaryCurrency = "USD", exchangeRate = 940.0),
            pockets = listOf(
                Pocket(
                    id = "wallet_1",
                    name = "Saldo Disponible",
                    kind = PocketKind.FREE.name,
                    balancePrimary = 125.50
                )
            )
        )
        assertEquals(125.50, state.availableTodayPrimary, 0.001)
    }

    @Test
    fun goalWithdrawalBsConversionAndLimitCheckAreExact() {
        val goal = Goal(
            id = "goal_1",
            title = "Fondo de Emergencia",
            targetPrimary = 500.0,
            savedPrimary = 100.0
        )
        val rate = 940.0

        // Valid withdrawal in Bs.: 18.800 Bs = 20.00 USD <= 100.00 USD
        val validBs = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = 18800.0,
            monedaDetectada = "VES",
            tasaDelDia = rate
        )
        assertEquals(20.00, validBs.montoUsd, 0.001)
        assertTrue(validBs.montoUsd <= goal.savedPrimary + 0.01)

        // Excessive withdrawal in Bs.: 95.000 Bs = 101.06 USD > 100.00 USD
        val excessiveBs = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = 95000.0,
            monedaDetectada = "VES",
            tasaDelDia = rate
        )
        assertTrue(excessiveBs.montoUsd > goal.savedPrimary + 0.01)
    }
}
