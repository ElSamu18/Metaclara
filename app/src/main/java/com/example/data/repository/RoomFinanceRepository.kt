package com.example.data.repository

import com.example.data.local.DailyRateEntity
import com.example.data.local.MetaClaraDao
import com.example.data.local.UserSettingsEntity
import com.example.data.local.toEntity
import com.example.data.model.Challenge
import com.example.data.model.ChallengeStatus
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.LocalProfile
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class RoomFinanceRepository(
    private val dao: MetaClaraDao,
    private val localProfile: LocalProfile
) : FinanceDataSource {

    override val ownerDisplayName: String
        get() = localProfile.displayName.ifBlank { "Usuario" }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    override fun observeSettings(userId: String): Flow<UserSettings> =
        dao.observeSettings(userId).map { entity ->
            entity?.toDomain() ?: UserSettings(
                userId = userId,
                primaryCurrency = localProfile.preferredPrimaryCurrency,
                secondaryCurrency = "VES",
                exchangeRate = localProfile.initialExchangeRate,
                lastRateDate = todayIso(),
                dailyLimitPrimary = localProfile.initialDailyLimit
            )
        }

    override fun observeRateHistory(userId: String): Flow<List<DailyRate>> =
        dao.observeDailyRates(userId).map { list -> list.map { it.toDomain() } }

    override fun observePockets(userId: String): Flow<List<Pocket>> =
        dao.observePockets(userId).map { list -> list.map { it.toDomain() } }

    override fun observeTransactions(userId: String): Flow<List<TransactionItem>> =
        dao.observeTransactions(userId).map { list -> list.map { it.toDomain() } }

    override fun observeGoals(userId: String): Flow<List<Goal>> =
        dao.observeGoals(userId).map { list -> list.map { it.toDomain() } }

    override fun observeChallenges(userId: String): Flow<List<Challenge>> =
        dao.observeChallenges(userId).map { list -> list.map { it.toDomain() } }

    override suspend fun ensureSeeded(userId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val today = todayIso()
        val initialRate = ExactCurrencyMath.roundRate(localProfile.initialExchangeRate)
        val isFirstSeed = dao.getSettingsOnce(userId) == null
        if (isFirstSeed) {
            dao.upsertSettings(
                UserSettingsEntity(
                    userId = userId,
                    id = "preferences",
                    primaryCurrency = localProfile.preferredPrimaryCurrency.ifBlank { "USD" },
                    secondaryCurrency = "VES",
                    exchangeRate = initialRate,
                    lastRateDate = today,
                    dailyLimitPrimary = localProfile.initialDailyLimit.coerceAtLeast(1.0),
                    darkTheme = true,
                    streakDays = 0L,
                    lastStreakDate = today,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )
            dao.upsertDailyRate(
                DailyRateEntity(
                    userId = userId,
                    dateIso = today,
                    rate = initialRate,
                    updatedAtMillis = now
                )
            )
        }
        if (dao.countPockets(userId) == 0) {
            dao.upsertPockets(
                listOf(
                    Pocket(
                        id = "pocket_${UUID.randomUUID().toString().take(8)}",
                        userId = userId,
                        name = "Ahorro Intocable",
                        kind = PocketKind.SAVINGS.name,
                        allocationPercent = 20L,
                        balancePrimary = 0.0,
                        iconName = "shield",
                        colorHex = "emerald",
                        createdAtMillis = now,
                        updatedAtMillis = now
                    ).toEntity(),
                    Pocket(
                        id = "pocket_${UUID.randomUUID().toString().take(8)}",
                        userId = userId,
                        name = "Gastos Fijos",
                        kind = PocketKind.FIXED.name,
                        allocationPercent = 50L,
                        balancePrimary = 0.0,
                        iconName = "home",
                        colorHex = "blue",
                        createdAtMillis = now + 1,
                        updatedAtMillis = now + 1
                    ).toEntity(),
                    Pocket(
                        id = "pocket_${UUID.randomUUID().toString().take(8)}",
                        userId = userId,
                        name = "Fondo Libre",
                        kind = PocketKind.FREE.name,
                        allocationPercent = 30L,
                        balancePrimary = 0.0,
                        iconName = "sparkles",
                        colorHex = "amber",
                        createdAtMillis = now + 2,
                        updatedAtMillis = now + 2
                    ).toEntity()
                )
            )
        }
        if (isFirstSeed && dao.countGoals(userId) == 0) {
            dao.upsertGoal(
                Goal(
                    id = "goal_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    title = localProfile.initialGoalTitle.ifBlank { "Fondo de Emergencia" },
                    targetPrimary = localProfile.initialGoalTarget.coerceAtLeast(10.0),
                    savedPrimary = 0.0,
                    targetDateIso = "2027-06-01",
                    primaryGoal = true,
                    completed = false,
                    createdAtMillis = now,
                    updatedAtMillis = now
                ).toEntity()
            )
        }
    }

    override suspend fun updateSettings(
        userId: String,
        primaryCurrency: String,
        secondaryCurrency: String,
        exchangeRate: Double,
        lastRateDate: String,
        dailyLimitPrimary: Double,
        darkTheme: Boolean,
        streakDays: Long,
        lastStreakDate: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = dao.getSettingsOnce(userId)
        val safeRate = ExactCurrencyMath.roundRate(exchangeRate)
        dao.upsertSettings(
            UserSettingsEntity(
                userId = userId,
                id = "preferences",
                primaryCurrency = primaryCurrency.trim().take(6).ifBlank { "USD" },
                secondaryCurrency = secondaryCurrency.trim().take(6).ifBlank { "VES" },
                exchangeRate = safeRate,
                lastRateDate = lastRateDate.take(20).ifBlank { todayIso() },
                dailyLimitPrimary = dailyLimitPrimary.coerceIn(0.0, 10000000.0),
                darkTheme = darkTheme,
                streakDays = streakDays.coerceIn(0L, 36500L),
                lastStreakDate = lastStreakDate.take(20).ifBlank { todayIso() },
                createdAtMillis = existing?.createdAtMillis ?: now,
                updatedAtMillis = now
            )
        )
    }

    override suspend fun recordDailyRate(
        userId: String,
        dateIso: String,
        rate: Double
    ): Result<Unit> = runCatching {
        dao.upsertDailyRate(
            DailyRateEntity(
                userId = userId,
                dateIso = dateIso,
                rate = ExactCurrencyMath.roundRate(rate),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    override suspend fun addTransactionAndAdjustPocket(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val txId = tx.id.ifBlank { "tx_${UUID.randomUUID().toString().take(8)}" }
        val frozenUsd = tx.frozenUsd
        val delta = when (tx.kindEnum) {
            TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) frozenUsd else -frozenUsd
            TxKind.INCOME, TxKind.REPAYMENT -> frozenUsd
        }
        val stored = tx.copy(
            id = txId,
            userId = userId,
            amountPrimary = frozenUsd,
            montoUsd = frozenUsd,
            montoBs = tx.frozenBs,
            tasaAplicada = tx.frozenRate,
            exchangeRateUsed = tx.frozenRate,
            pocketId = pocket.id,
            pocketName = pocket.name,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.addTransactionAndUpdatePocket(stored.toEntity(), pocket.id, delta)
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
        allocations: List<Pair<Pocket, Double>>,
        category: String
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val safeRate = ExactCurrencyMath.roundRate(exchangeRateUsed)
        val active = allocations.filter { it.second > 0.0 }
        val txs = active.mapIndexed { idx, (pocket, shareUsd) ->
            val cleanUsd = ExactCurrencyMath.roundMoney(shareUsd)
            val cleanBs = ExactCurrencyMath.convertUsdToBs(cleanUsd, safeRate)
            val shareOrig = if (originalCurrency.equals("VES", ignoreCase = true)) cleanBs else cleanUsd
            TransactionItem(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "$title → ${pocket.name}",
                kind = TxKind.INCOME.name,
                amountPrimary = cleanUsd,
                montoUsd = cleanUsd,
                montoBs = cleanBs,
                tasaAplicada = safeRate,
                originalAmount = shareOrig,
                originalCurrency = originalCurrency,
                exchangeRateUsed = safeRate,
                category = category.ifBlank { "Trabajo/Ventas" },
                pocketId = pocket.id,
                pocketName = pocket.name,
                antExpense = false,
                source = TxSource.INCOME_SPLIT.name,
                dateIso = dateIso,
                hourOfDay = hourOfDay,
                createdAtMillis = now + idx,
                updatedAtMillis = now + idx
            ).toEntity()
        }
        val increments = active.map { (pocket, share) -> pocket.id to ExactCurrencyMath.roundMoney(share) }
        dao.distributeIncomeAtomically(txs, increments)
    }

    override suspend fun addPocket(userId: String, pocket: Pocket): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val entity = pocket.copy(
            id = pocket.id.ifBlank { "pocket_${UUID.randomUUID().toString().take(8)}" },
            userId = userId,
            createdAtMillis = now,
            updatedAtMillis = now
        ).toEntity()
        dao.upsertPocket(entity)
    }

    override suspend fun settleReceivablePocket(
        userId: String,
        pocket: Pocket,
        targetPocket: Pocket?,
        exchangeRateUsed: Double,
        primaryCurrency: String,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val amountUsd = ExactCurrencyMath.roundMoney(pocket.balancePrimary.coerceAtLeast(0.0))
        val safeRate = ExactCurrencyMath.roundRate(exchangeRateUsed)
        val amountBs = ExactCurrencyMath.convertUsdToBs(amountUsd, safeRate)
        val repaymentTx = if (amountUsd > 0.0 && targetPocket != null) {
            TransactionItem(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "Cobro: ${pocket.debtorName ?: pocket.name}",
                kind = TxKind.REPAYMENT.name,
                amountPrimary = amountUsd,
                montoUsd = amountUsd,
                montoBs = amountBs,
                tasaAplicada = safeRate,
                originalAmount = amountUsd,
                originalCurrency = primaryCurrency,
                exchangeRateUsed = safeRate,
                category = "Por Cobrar",
                pocketId = targetPocket.id,
                pocketName = targetPocket.name,
                antExpense = false,
                source = TxSource.MANUAL.name,
                dateIso = dateIso,
                hourOfDay = hourOfDay,
                createdAtMillis = now,
                updatedAtMillis = now
            ).toEntity()
        } else null

        dao.settleReceivableAtomically(
            receivableId = pocket.id,
            targetPocketId = targetPocket?.id,
            settledAmount = amountUsd,
            repaymentTx = repaymentTx
        )
    }

    override suspend fun addGoal(userId: String, goal: Goal): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val entity = goal.copy(
            id = goal.id.ifBlank { "goal_${UUID.randomUUID().toString().take(8)}" },
            userId = userId,
            createdAtMillis = now,
            updatedAtMillis = now
        ).toEntity()
        dao.upsertGoal(entity)
    }

    override suspend fun contributeToGoal(
        userId: String,
        goal: Goal,
        amountPrimary: Double
    ): Result<Unit> = runCatching {
        val current = dao.getGoalById(goal.id) ?: goal.toEntity()
        val newSaved = ExactCurrencyMath.sumAmounts(listOf(current.savedPrimary, amountPrimary))
        dao.upsertGoal(
            current.copy(
                savedPrimary = newSaved,
                completed = newSaved >= current.targetPrimary,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    override suspend fun deleteGoal(userId: String, goal: Goal): Result<Unit> = runCatching {
        dao.deleteGoalAndPromoteNext(userId, goal.id)
    }

    override suspend fun addChallenge(userId: String, challenge: Challenge): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val entity = challenge.copy(
            id = challenge.id.ifBlank { "chal_${UUID.randomUUID().toString().take(8)}" },
            userId = userId,
            createdAtMillis = now,
            updatedAtMillis = now
        ).toEntity()
        dao.upsertChallenge(entity)
    }

    override suspend fun resolveCoolingChallenge(
        userId: String,
        challenge: Challenge,
        newStatus: ChallengeStatus,
        primaryGoal: Goal?
    ): Result<Unit> = runCatching {
        val contribution = if (newStatus == ChallengeStatus.SKIPPED_SAVED && primaryGoal != null) {
            challenge.amountPrimary.coerceAtLeast(0.0)
        } else {
            0.0
        }
        dao.resolveChallengeAndContributeGoal(
            challengeId = challenge.id,
            newStatus = newStatus.name,
            goalId = primaryGoal?.id,
            contributionAmount = contribution
        )
    }

    override suspend fun editTransaction(
        userId: String,
        oldTx: TransactionItem,
        newTx: TransactionItem,
        oldPocket: Pocket?,
        newPocket: Pocket
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val oldAmount = oldTx.frozenUsd
        val revertOldDelta = if (oldPocket != null) {
            when (oldTx.kindEnum) {
                TxKind.EXPENSE -> if (oldPocket.kindEnum == PocketKind.RECEIVABLE) -oldAmount else oldAmount
                TxKind.INCOME, TxKind.REPAYMENT -> -oldAmount
            }
        } else 0.0

        val newAmount = newTx.frozenUsd
        val applyNewDelta = when (newTx.kindEnum) {
            TxKind.EXPENSE -> if (newPocket.kindEnum == PocketKind.RECEIVABLE) newAmount else -newAmount
            TxKind.INCOME, TxKind.REPAYMENT -> newAmount
        }

        val stored = newTx.copy(
            id = oldTx.id,
            userId = userId,
            amountPrimary = newAmount,
            montoUsd = newAmount,
            montoBs = newTx.frozenBs,
            tasaAplicada = newTx.frozenRate,
            exchangeRateUsed = newTx.frozenRate,
            pocketId = newPocket.id,
            pocketName = newPocket.name,
            createdAtMillis = oldTx.createdAtMillis,
            updatedAtMillis = now
        )
        dao.editTransactionAndAdjustPockets(
            updatedTx = stored.toEntity(),
            oldPocketId = oldPocket?.id,
            revertOldDelta = revertOldDelta,
            newPocketId = newPocket.id,
            applyNewDelta = applyNewDelta
        )
    }

    override suspend fun deleteTransaction(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket?
    ): Result<Unit> = runCatching {
        val revertAmount = tx.frozenUsd
        val revertDelta = if (pocket != null) {
            when (tx.kindEnum) {
                TxKind.EXPENSE -> if (pocket.kindEnum == PocketKind.RECEIVABLE) -revertAmount else revertAmount
                TxKind.INCOME, TxKind.REPAYMENT -> -revertAmount
            }
        } else 0.0
        dao.deleteTransactionAndRevertPocket(tx.id, pocket?.id, revertDelta)
    }
}
