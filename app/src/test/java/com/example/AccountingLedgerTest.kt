package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MetaClaraDatabase
import com.example.data.model.LocalProfile
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.repository.RoomFinanceRepository
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountingLedgerTest {

    private lateinit var db: MetaClaraDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MetaClaraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun zeroPhantomMoneyEquationHoldsAcrossContributionsWithdrawalsAndDeletions() = runBlocking {
        val userId = "user_ledger"
        val initialBalance = 10.0
        val profile = LocalProfile(
            onboardingCompletado = true,
            profileId = userId,
            displayName = "Ana",
            preferredPrimaryCurrency = "USD",
            initialExchangeRate = 940.0,
            initialDailyLimit = 40.0,
            initialBalancePrimary = initialBalance,
            initialGoalTitle = "Laptop",
            initialGoalTarget = 500.0
        )
        val repo = RoomFinanceRepository(db.metaClaraDao(), profile)
        repo.ensureSeeded(userId).getOrThrow()

        suspend fun available(): Double =
            repo.observePockets(userId).first().sumOf { it.balancePrimary }

        suspend fun primaryGoal() = repo.observeGoals(userId).first().first()

        // 1. Seeded with initial balance ($10) and $0 in goal
        assertEquals(10.0, available(), 0.001)
        assertEquals(0.0, primaryGoal().savedPrimary, 0.001)

        // 2. Option A: Attempting to transfer $25 from $10 available must fail (zero phantom money)
        val overAvailable = repo.contributeToGoal(
            userId = userId,
            goal = primaryGoal(),
            amountUsd = 25.0,
            amountBs = 23500.0,
            rateUsed = 940.0,
            originalAmount = 25.0,
            originalCurrency = "USD",
            fromAvailable = true,
            conceptNote = "",
            dateIso = "2026-12-15",
            hourOfDay = 10L
        )
        assertTrue(overAvailable.isFailure)
        assertEquals(10.0, available(), 0.001)
        assertEquals(0.0, primaryGoal().savedPrimary, 0.001)

        // 3. Option B: Direct new income to goal ($25) creates INCOME tx, adds to goal, keeps Disponible unchanged
        repo.contributeToGoal(
            userId = userId,
            goal = primaryGoal(),
            amountUsd = 25.0,
            amountBs = 23500.0,
            rateUsed = 940.0,
            originalAmount = 25.0,
            originalCurrency = "USD",
            fromAvailable = false,
            conceptNote = "Bono en Binance",
            dateIso = "2026-12-15",
            hourOfDay = 11L
        ).getOrThrow()
        assertEquals(10.0, available(), 0.001)
        assertEquals(25.0, primaryGoal().savedPrimary, 0.001)

        // 4. Register normal income (+$100) -> Disponible becomes $110
        repo.addTransactionDirect(
            userId = userId,
            tx = TransactionItem(
                title = "Salario",
                kind = TxKind.INCOME.name,
                amountPrimary = 100.0,
                montoUsd = 100.0,
                montoBs = 94000.0,
                tasaAplicada = 940.0,
                originalAmount = 100.0,
                originalCurrency = "USD",
                exchangeRateUsed = 940.0,
                category = "Trabajo",
                dateIso = "2026-12-15",
                hourOfDay = 12L
            )
        ).getOrThrow()
        assertEquals(110.0, available(), 0.001)

        // 5. Option A: Contribute $40 from Disponible -> logs TRANSFER, Disponible = $70, Goal = $65
        repo.contributeToGoal(
            userId = userId,
            goal = primaryGoal(),
            amountUsd = 40.0,
            amountBs = 37600.0,
            rateUsed = 940.0,
            originalAmount = 40.0,
            originalCurrency = "USD",
            fromAvailable = true,
            conceptNote = "",
            dateIso = "2026-12-15",
            hourOfDay = 13L
        ).getOrThrow()
        assertEquals(70.0, available(), 0.001)
        assertEquals(65.0, primaryGoal().savedPrimary, 0.001)

        // 6. Withdraw $15 from Goal -> Disponible (transferToAvailable = true) -> logs TRANSFER, Disponible = $85, Goal = $50
        repo.withdrawFromGoal(
            userId = userId,
            goal = primaryGoal(),
            withdrawUsd = 15.0,
            withdrawBs = 14100.0,
            rateUsed = 940.0,
            originalAmount = 15.0,
            originalCurrency = "USD",
            reason = "Efectivo semanal",
            transferToAvailable = true,
            dateIso = "2026-12-15",
            hourOfDay = 14L
        ).getOrThrow()
        assertEquals(85.0, available(), 0.001)
        assertEquals(50.0, primaryGoal().savedPrimary, 0.001)

        // 7. Withdraw $10 from Goal -> Direct Expense (transferToAvailable = false) -> logs EXPENSE, Disponible = $85, Goal = $40
        repo.withdrawFromGoal(
            userId = userId,
            goal = primaryGoal(),
            withdrawUsd = 10.0,
            withdrawBs = 9400.0,
            rateUsed = 940.0,
            originalAmount = 10.0,
            originalCurrency = "USD",
            reason = "Cable USB",
            transferToAvailable = false,
            dateIso = "2026-12-15",
            hourOfDay = 15L
        ).getOrThrow()
        assertEquals(85.0, available(), 0.001)
        assertEquals(40.0, primaryGoal().savedPrimary, 0.001)

        // 8. Check transaction kinds & monthly totals excluding TRANSFER and goal-direct flows matching equation
        val allTxs = repo.observeTransactions(userId).first()
        val transfers = allTxs.filter { it.kindEnum == TxKind.TRANSFER }
        val incomes = allTxs.filter { it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT }
        val expenses = allTxs.filter { it.kindEnum == TxKind.EXPENSE }

        assertEquals(2, transfers.size) // 1 Abono a meta ($40), 1 Retiro a disponible ($15)
        assertEquals(125.0, ExactCurrencyMath.sumAmounts(incomes.map { it.frozenUsd }), 0.001) // $100 Salario + $25 Bono Binance
        assertEquals(10.0, ExactCurrencyMath.sumAmounts(expenses.map { it.frozenUsd }), 0.001) // $10 Cable USB

        // Verify exact Available Today equation:
        // Disponible = initialBalance + walletIncomes - walletExpenses - transferredToGoals + transferredFromGoals
        val walletIncomes = incomes.filterNot { it.pocketId.startsWith("goal_income_") }.sumOf { it.frozenUsd }
        val walletExpenses = expenses.filterNot { it.pocketId.startsWith("goal_direct_") }.sumOf { it.frozenUsd }
        val abonosToGoal = transfers.filter { it.pocketId.startsWith("transfer_to_goal_") }.sumOf { it.frozenUsd }
        val retirosFromGoal = transfers.filter { it.pocketId.startsWith("transfer_from_goal_") }.sumOf { it.frozenUsd }
        val expectedAvailable = initialBalance + walletIncomes - walletExpenses - abonosToGoal + retirosFromGoal
        assertEquals(expectedAvailable, available(), 0.001)

        // 9. Deleting the $40 transfer-to-goal reverses both Disponible (+$40 -> $125) and Goal (-$40 -> $0)
        val abonoTx = transfers.first { it.pocketId.startsWith("transfer_to_goal_") }
        repo.deleteTransaction(userId, abonoTx).getOrThrow()
        assertEquals(125.0, available(), 0.001)
        assertEquals(0.0, primaryGoal().savedPrimary, 0.001)
    }
}
