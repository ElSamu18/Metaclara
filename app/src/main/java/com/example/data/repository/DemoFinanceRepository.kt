package com.example.data.repository

import com.example.data.model.Challenge
import com.example.data.model.ChallengeKind
import com.example.data.model.ChallengeStatus
import com.example.data.model.Goal
import com.example.data.model.NeedLevel
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

class DemoFinanceRepository : FinanceDataSource {

    override val isDemoMode: Boolean = true
    override val ownerDisplayName: String = "Diego"

    private val nowSeconds = System.currentTimeMillis() / 1000L

    private val _settings = MutableStateFlow(
        UserSettings(
            id = "preferences",
            userId = "demo_user",
            primaryCurrency = "USD",
            secondaryCurrency = "VES",
            exchangeRate = 48.50,
            dailyLimitPrimary = 45.0,
            darkTheme = true,
            streakDays = 5L,
            lastStreakDate = "2026-12-13"
        )
    )

    private val _pockets = MutableStateFlow(
        listOf(
            Pocket(
                id = "pocket_savings",
                userId = "demo_user",
                name = "Ahorro Intocable",
                kind = PocketKind.SAVINGS.name,
                allocationPercent = 30L,
                balancePrimary = 1250.0,
                iconName = "shield",
                colorHex = "emerald"
            ),
            Pocket(
                id = "pocket_fixed",
                userId = "demo_user",
                name = "Gastos Fijos",
                kind = PocketKind.FIXED.name,
                allocationPercent = 45L,
                balancePrimary = 640.0,
                iconName = "home",
                colorHex = "blue"
            ),
            Pocket(
                id = "pocket_free",
                userId = "demo_user",
                name = "Fondo Libre",
                kind = PocketKind.FREE.name,
                allocationPercent = 25L,
                balancePrimary = 184.20,
                iconName = "sparkles",
                colorHex = "amber"
            ),
            Pocket(
                id = "pocket_carlos",
                userId = "demo_user",
                name = "Préstamo a Carlos",
                kind = PocketKind.RECEIVABLE.name,
                allocationPercent = 0L,
                balancePrimary = 45.0,
                iconName = "handshake",
                colorHex = "violet",
                debtorName = "Carlos Méndez",
                settled = false
            )
        )
    )

    private val _transactions = MutableStateFlow(
        listOf(
            TransactionItem(
                id = "tx_1",
                userId = "demo_user",
                title = "Café",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 4.50,
                originalAmount = 218.25,
                originalCurrency = "VES",
                exchangeRateUsed = 48.50,
                category = "Café y Snacks",
                pocketId = "pocket_free",
                pocketName = "Fondo Libre",
                antExpense = true,
                source = TxSource.VOICE_AI.name,
                merchantRef = "Hace 1h · Pago Móvil",
                dateIso = "2026-12-13",
                hourOfDay = 9L,
                createdAt = Timestamp(nowSeconds - 3600, 0)
            ),
            TransactionItem(
                id = "tx_2",
                userId = "demo_user",
                title = "Almuerzo",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 10.00,
                originalAmount = 10.00,
                originalCurrency = "USD",
                exchangeRateUsed = 48.50,
                category = "Comida",
                pocketId = "pocket_free",
                pocketName = "Fondo Libre",
                antExpense = false,
                source = TxSource.TEXT_AI.name,
                merchantRef = "Hoy · Bistro Central",
                dateIso = "2026-12-13",
                hourOfDay = 13L,
                createdAt = Timestamp(nowSeconds - 7200, 0)
            ),
            TransactionItem(
                id = "tx_3",
                userId = "demo_user",
                title = "Delivery nocturno",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 16.80,
                originalAmount = 814.80,
                originalCurrency = "VES",
                exchangeRateUsed = 48.50,
                category = "Delivery",
                pocketId = "pocket_free",
                pocketName = "Fondo Libre",
                antExpense = true,
                source = TxSource.OCR_AI.name,
                merchantRef = "PedidosYa · 22:30",
                dateIso = "2026-12-11",
                hourOfDay = 22L,
                createdAt = Timestamp(nowSeconds - 172800, 0)
            ),
            TransactionItem(
                id = "tx_4",
                userId = "demo_user",
                title = "Suscripción Streaming",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 12.99,
                originalAmount = 12.99,
                originalCurrency = "USD",
                exchangeRateUsed = 48.50,
                category = "Suscripciones",
                pocketId = "pocket_fixed",
                pocketName = "Gastos Fijos",
                antExpense = true,
                source = TxSource.MANUAL.name,
                merchantRef = "Cargo automático",
                dateIso = "2026-12-09",
                hourOfDay = 8L,
                createdAt = Timestamp(nowSeconds - 345600, 0)
            ),
            TransactionItem(
                id = "tx_5",
                userId = "demo_user",
                title = "Snacks y bebidas",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 6.40,
                originalAmount = 310.40,
                originalCurrency = "VES",
                exchangeRateUsed = 48.50,
                category = "Café y Snacks",
                pocketId = "pocket_free",
                pocketName = "Fondo Libre",
                antExpense = true,
                source = TxSource.TEXT_AI.name,
                merchantRef = "Farmatodo",
                dateIso = "2026-12-07",
                hourOfDay = 16L,
                createdAt = Timestamp(nowSeconds - 518400, 0)
            ),
            TransactionItem(
                id = "tx_6",
                userId = "demo_user",
                title = "Renta e Internet",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 320.00,
                originalAmount = 320.00,
                originalCurrency = "USD",
                exchangeRateUsed = 48.50,
                category = "Vivienda y Servicios",
                pocketId = "pocket_fixed",
                pocketName = "Gastos Fijos",
                antExpense = false,
                source = TxSource.MANUAL.name,
                merchantRef = "Pago Móvil / Transferencia",
                dateIso = "2026-12-02",
                hourOfDay = 10L,
                createdAt = Timestamp(nowSeconds - 950400, 0)
            ),
            TransactionItem(
                id = "tx_7",
                userId = "demo_user",
                title = "Pago quincenal",
                kind = TxKind.INCOME.name,
                amountPrimary = 950.00,
                originalAmount = 950.00,
                originalCurrency = "USD",
                exchangeRateUsed = 48.50,
                category = "Ingreso",
                pocketId = "pocket_savings",
                pocketName = "Ahorro Intocable",
                antExpense = false,
                source = TxSource.INCOME_SPLIT.name,
                merchantRef = "Nómina",
                dateIso = "2026-12-01",
                hourOfDay = 9L,
                createdAt = Timestamp(nowSeconds - 1036800, 0)
            ),
            TransactionItem(
                id = "tx_8",
                userId = "demo_user",
                title = "Traslado madrugada",
                kind = TxKind.EXPENSE.name,
                amountPrimary = 14.50,
                originalAmount = 703.25,
                originalCurrency = "VES",
                exchangeRateUsed = 48.50,
                category = "Transporte",
                pocketId = "pocket_free",
                pocketName = "Fondo Libre",
                antExpense = true,
                source = TxSource.OCR_AI.name,
                merchantRef = "Yummy Rides",
                dateIso = "2026-11-28",
                hourOfDay = 23L,
                createdAt = Timestamp(nowSeconds - 1296000, 0)
            )
        )
    )

    private val _goals = MutableStateFlow(
        listOf(
            Goal(
                id = "goal_emergency",
                userId = "demo_user",
                title = "Fondo de Emergencia",
                targetPrimary = 2000.0,
                savedPrimary = 1250.0,
                targetDateIso = "2027-06-01",
                primaryGoal = true,
                completed = false
            ),
            Goal(
                id = "goal_laptop",
                userId = "demo_user",
                title = "Laptop de Trabajo",
                targetPrimary = 1100.0,
                savedPrimary = 420.0,
                targetDateIso = "2027-09-15",
                primaryGoal = false,
                completed = false
            )
        )
    )

    private val _challenges = MutableStateFlow(
        listOf(
            Challenge(
                id = "chal_cooling_1",
                userId = "demo_user",
                kind = ChallengeKind.COOLING_48H.name,
                title = "Audífonos Noise Cancelling",
                amountPrimary = 89.0,
                originalCurrency = "USD",
                needLevel = NeedLevel.LOW.name,
                delayDays = 5L,
                weeklyBudgetPercent = 48.3,
                futureValuePrimary = 104.25,
                aiVerdict = "Esta compra consume el 48.3% de tu presupuesto libre y retrasa 5 días tu Fondo de Emergencia.",
                status = ChallengeStatus.WAITING.name,
                // Ready to decide or cooling down
                unlockAtMillis = System.currentTimeMillis() - 60_000L
            )
        )
    )

    override fun observeSettings(userId: String): Flow<UserSettings> = _settings.asStateFlow()
    override fun observePockets(userId: String): Flow<List<Pocket>> = _pockets.asStateFlow()
    override fun observeTransactions(userId: String): Flow<List<TransactionItem>> = _transactions.asStateFlow()
    override fun observeGoals(userId: String): Flow<List<Goal>> = _goals.asStateFlow()
    override fun observeChallenges(userId: String): Flow<List<Challenge>> = _challenges.asStateFlow()

    override suspend fun ensureSeeded(userId: String): Result<Unit> = Result.success(Unit)

    override suspend fun updateSettings(
        userId: String,
        primaryCurrency: String,
        secondaryCurrency: String,
        exchangeRate: Double,
        dailyLimitPrimary: Double,
        darkTheme: Boolean,
        streakDays: Long,
        lastStreakDate: String
    ): Result<Unit> {
        _settings.update {
            it.copy(
                primaryCurrency = primaryCurrency,
                secondaryCurrency = secondaryCurrency,
                exchangeRate = exchangeRate,
                dailyLimitPrimary = dailyLimitPrimary,
                darkTheme = darkTheme,
                streakDays = streakDays,
                lastStreakDate = lastStreakDate
            )
        }
        return Result.success(Unit)
    }

    override suspend fun addTransactionAndAdjustPocket(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket
    ): Result<Unit> {
        val newTx = tx.copy(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            userId = "demo_user",
            pocketId = pocket.id,
            pocketName = pocket.name,
            createdAt = Timestamp.now()
        )
        _transactions.update { listOf(newTx) + it }
        val delta = when (tx.kindEnum) {
            TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) tx.amountPrimary else -tx.amountPrimary
            TxKind.INCOME, TxKind.REPAYMENT -> tx.amountPrimary
        }
        _pockets.update { list ->
            list.map { if (it.id == pocket.id) it.copy(balancePrimary = it.balancePrimary + delta) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun distributeIncome(
        userId: String,
        totalPrimary: Double,
        originalAmount: Double,
        originalCurrency: String,
        exchangeRateUsed: Double,
        title: String,
        dateIso: String,
        hourOfDay: Long,
        allocations: List<Pair<Pocket, Double>>
    ): Result<Unit> {
        val created = mutableListOf<TransactionItem>()
        val deltaMap = mutableMapOf<String, Double>()
        allocations.filter { it.second > 0.0 }.forEach { (pocket, sharePrimary) ->
            val shareOrig = if (totalPrimary > 0.0) originalAmount * (sharePrimary / totalPrimary) else sharePrimary
            created.add(
                TransactionItem(
                    id = "tx_${UUID.randomUUID().toString().take(8)}",
                    userId = "demo_user",
                    title = "$title → ${pocket.name}",
                    kind = TxKind.INCOME.name,
                    amountPrimary = sharePrimary,
                    originalAmount = shareOrig,
                    originalCurrency = originalCurrency,
                    exchangeRateUsed = exchangeRateUsed,
                    category = "Ingreso",
                    pocketId = pocket.id,
                    pocketName = pocket.name,
                    antExpense = false,
                    source = TxSource.INCOME_SPLIT.name,
                    dateIso = dateIso,
                    hourOfDay = hourOfDay,
                    createdAt = Timestamp.now()
                )
            )
            deltaMap[pocket.id] = (deltaMap[pocket.id] ?: 0.0) + sharePrimary
        }
        _transactions.update { created + it }
        _pockets.update { list ->
            list.map { p ->
                val add = deltaMap[p.id] ?: 0.0
                if (add != 0.0) p.copy(balancePrimary = p.balancePrimary + add) else p
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addPocket(userId: String, pocket: Pocket): Result<Unit> {
        val created = pocket.copy(id = "pocket_${UUID.randomUUID().toString().take(8)}", userId = "demo_user")
        _pockets.update { it + created }
        return Result.success(Unit)
    }

    override suspend fun settleReceivablePocket(
        userId: String,
        pocket: Pocket,
        targetPocket: Pocket?,
        exchangeRateUsed: Double,
        primaryCurrency: String,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit> {
        val amount = pocket.balancePrimary.coerceAtLeast(0.0)
        _pockets.update { list ->
            list.map { item ->
                when (item.id) {
                    pocket.id -> item.copy(balancePrimary = 0.0, settled = true)
                    targetPocket?.id -> item.copy(balancePrimary = item.balancePrimary + amount)
                    else -> item
                }
            }
        }
        if (amount > 0.0 && targetPocket != null) {
            _transactions.update {
                listOf(
                    TransactionItem(
                        id = "tx_${UUID.randomUUID().toString().take(8)}",
                        userId = "demo_user",
                        title = "Cobro: ${pocket.debtorName ?: pocket.name}",
                        kind = TxKind.REPAYMENT.name,
                        amountPrimary = amount,
                        originalAmount = amount,
                        originalCurrency = primaryCurrency,
                        exchangeRateUsed = exchangeRateUsed,
                        category = "Por Cobrar",
                        pocketId = targetPocket.id,
                        pocketName = targetPocket.name,
                        antExpense = false,
                        source = TxSource.MANUAL.name,
                        dateIso = dateIso,
                        hourOfDay = hourOfDay,
                        createdAt = Timestamp.now()
                    )
                ) + it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addGoal(userId: String, goal: Goal): Result<Unit> {
        val created = goal.copy(id = "goal_${UUID.randomUUID().toString().take(8)}", userId = "demo_user")
        _goals.update { it + created }
        return Result.success(Unit)
    }

    override suspend fun contributeToGoal(userId: String, goal: Goal, amountPrimary: Double): Result<Unit> {
        _goals.update { list ->
            list.map {
                if (it.id == goal.id) {
                    val newSaved = it.savedPrimary + amountPrimary
                    it.copy(savedPrimary = newSaved, completed = newSaved >= it.targetPrimary)
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addChallenge(userId: String, challenge: Challenge): Result<Unit> {
        val created = challenge.copy(
            id = "chal_${UUID.randomUUID().toString().take(8)}",
            userId = "demo_user",
            createdAt = Timestamp.now()
        )
        _challenges.update { listOf(created) + it }
        return Result.success(Unit)
    }

    override suspend fun resolveCoolingChallenge(
        userId: String,
        challenge: Challenge,
        newStatus: ChallengeStatus,
        primaryGoal: Goal?
    ): Result<Unit> {
        _challenges.update { list ->
            list.map { if (it.id == challenge.id) it.copy(status = newStatus.name) else it }
        }
        if (newStatus == ChallengeStatus.SKIPPED_SAVED && primaryGoal != null && challenge.amountPrimary > 0.0) {
            contributeToGoal(userId, primaryGoal, challenge.amountPrimary)
        }
        return Result.success(Unit)
    }

    override suspend fun deleteTransaction(userId: String, tx: TransactionItem, pocket: Pocket?): Result<Unit> {
        _transactions.update { list -> list.filterNot { it.id == tx.id } }
        if (pocket != null) {
            val revertDelta = when (tx.kindEnum) {
                TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) -tx.amountPrimary else tx.amountPrimary
                TxKind.INCOME, TxKind.REPAYMENT -> -tx.amountPrimary
            }
            _pockets.update { list ->
                list.map { if (it.id == pocket.id) it.copy(balancePrimary = it.balancePrimary + revertDelta) else it }
            }
        }
        return Result.success(Unit)
    }
}
