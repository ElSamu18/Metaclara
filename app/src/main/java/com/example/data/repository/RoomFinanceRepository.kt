package com.example.data.repository

import com.example.data.local.DailyRateEntity
import com.example.data.local.MetaClaraDao
import com.example.data.local.PocketEntity
import com.example.data.local.UserSettingsEntity
import com.example.data.local.toEntity
import com.example.data.model.Challenge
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
import kotlinx.coroutines.flow.first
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
                usdRate = if (localProfile.lastKnownUsdRate > 0.0) localProfile.lastKnownUsdRate else localProfile.initialExchangeRate,
                usdtRate = if (localProfile.lastKnownUsdtRate > 0.0) localProfile.lastKnownUsdtRate else localProfile.initialExchangeRate,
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

    private suspend fun getOrCreateMainWallet(userId: String): PocketEntity {
        val current = dao.observePockets(userId).first()
        val preferred = current.firstOrNull { it.kind == PocketKind.FREE.name }
            ?: current.firstOrNull { it.kind != PocketKind.RECEIVABLE.name }
        if (preferred != null) return preferred

        val now = System.currentTimeMillis()
        val wallet = Pocket(
            id = "wallet_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            name = "Saldo Disponible",
            kind = PocketKind.FREE.name,
            allocationPercent = 100L,
            balancePrimary = 0.0,
            iconName = "wallet",
            colorHex = "emerald",
            createdAtMillis = now,
            updatedAtMillis = now
        ).toEntity()
        dao.upsertPocket(wallet)
        return wallet
    }

    override suspend fun ensureSeeded(userId: String): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val today = todayIso()
        val initialRate = ExactCurrencyMath.roundRate(localProfile.initialExchangeRate)
        val isFirstSeed = dao.getSettingsOnce(userId) == null
        val preferredCurr = localProfile.preferredPrimaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val seedUsdRate = if (localProfile.lastKnownUsdRate > 0.0) ExactCurrencyMath.roundRate(localProfile.lastKnownUsdRate) else initialRate
        val seedUsdtRate = if (localProfile.lastKnownUsdtRate > 0.0) ExactCurrencyMath.roundRate(localProfile.lastKnownUsdtRate) else initialRate
        if (isFirstSeed) {
            dao.upsertSettings(
                UserSettingsEntity(
                    userId = userId,
                    id = "preferences",
                    primaryCurrency = preferredCurr,
                    secondaryCurrency = "VES",
                    exchangeRate = initialRate,
                    usdRate = seedUsdRate,
                    usdtRate = seedUsdtRate,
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
            val initialBalance = ExactCurrencyMath.roundMoney(
                localProfile.initialBalancePrimary.coerceAtLeast(0.0)
            )
            dao.upsertPocket(
                Pocket(
                    id = "wallet_${UUID.randomUUID().toString().take(8)}",
                    userId = userId,
                    name = "Saldo Disponible",
                    kind = PocketKind.FREE.name,
                    allocationPercent = 100L,
                    balancePrimary = initialBalance,
                    iconName = "wallet",
                    colorHex = "emerald",
                    createdAtMillis = now,
                    updatedAtMillis = now
                ).toEntity()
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
        lastStreakDate: String,
        usdRate: Double,
        usdtRate: Double
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val existing = dao.getSettingsOnce(userId)
        val cleanCurr = primaryCurrency.trim().uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val safeRate = ExactCurrencyMath.roundRate(exchangeRate)
        val resolvedUsdRate = when {
            usdRate > 0.0 -> ExactCurrencyMath.roundRate(usdRate)
            cleanCurr == "USD" -> safeRate
            (existing?.usdRate ?: 0.0) > 0.0 -> existing!!.usdRate
            else -> safeRate
        }
        val resolvedUsdtRate = when {
            usdtRate > 0.0 -> ExactCurrencyMath.roundRate(usdtRate)
            cleanCurr == "USDT" -> safeRate
            (existing?.usdtRate ?: 0.0) > 0.0 -> existing!!.usdtRate
            else -> safeRate
        }
        dao.upsertSettings(
            UserSettingsEntity(
                userId = userId,
                id = "preferences",
                primaryCurrency = cleanCurr,
                secondaryCurrency = secondaryCurrency.trim().take(6).ifBlank { "VES" },
                exchangeRate = safeRate,
                usdRate = resolvedUsdRate,
                usdtRate = resolvedUsdtRate,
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

    override suspend fun addTransactionDirect(
        userId: String,
        tx: TransactionItem
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val wallet = getOrCreateMainWallet(userId)
        val txId = tx.id.ifBlank { "tx_${UUID.randomUUID().toString().take(8)}" }
        val frozenUsd = tx.frozenUsd
        val delta = when (tx.kindEnum) {
            TxKind.EXPENSE -> -frozenUsd
            TxKind.INCOME, TxKind.REPAYMENT -> frozenUsd
            TxKind.TRANSFER -> 0.0
        }
        val stored = tx.copy(
            id = txId,
            userId = userId,
            amountPrimary = frozenUsd,
            montoUsd = frozenUsd,
            montoBs = tx.frozenBs,
            tasaAplicada = tx.frozenRate,
            exchangeRateUsed = tx.frozenRate,
            pocketId = wallet.id,
            pocketName = "Saldo Disponible",
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.addTransactionAndUpdatePocket(stored.toEntity(), wallet.id, delta)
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
        amountUsd: Double,
        amountBs: Double,
        rateUsed: Double,
        originalAmount: Double,
        originalCurrency: String,
        fromAvailable: Boolean,
        conceptNote: String,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit> = runCatching {
        val latestGoal = dao.getGoalById(goal.id) ?: goal.toEntity()
        val cleanUsd = ExactCurrencyMath.roundMoney(amountUsd)
        require(cleanUsd > 0.0) { "Ingresa un monto mayor que 0." }

        val safeRate = ExactCurrencyMath.roundRate(rateUsed)
        val cleanBs = if (amountBs > 0.0) ExactCurrencyMath.roundMoney(amountBs)
        else ExactCurrencyMath.convertUsdToBs(cleanUsd, safeRate)
        val now = System.currentTimeMillis()
        val cleanOrig = ExactCurrencyMath.roundMoney(originalAmount.coerceAtLeast(0.01))

        if (fromAvailable) {
            val wallet = getOrCreateMainWallet(userId)
            val roundedAvailable = ExactCurrencyMath.roundMoney(wallet.balancePrimary)
            require(roundedAvailable > 0.0 && cleanUsd <= roundedAvailable + 0.001) {
                "Saldo disponible insuficiente. Registra primero un ingreso o selecciona 'Es un ingreso nuevo directo a la meta'."
            }
            val transferTx = TransactionItem(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "Abono a meta: ${latestGoal.title}",
                kind = TxKind.TRANSFER.name,
                amountPrimary = cleanUsd,
                montoUsd = cleanUsd,
                montoBs = cleanBs,
                tasaAplicada = safeRate,
                originalAmount = cleanOrig,
                originalCurrency = originalCurrency,
                exchangeRateUsed = safeRate,
                category = "Traspaso",
                pocketId = "transfer_to_goal_${latestGoal.id}",
                pocketName = latestGoal.title,
                antExpense = false,
                source = TxSource.MANUAL.name,
                dateIso = dateIso,
                hourOfDay = hourOfDay,
                createdAtMillis = now,
                updatedAtMillis = now
            ).toEntity()
            dao.contributeFromAvailableAtomically(
                goalId = latestGoal.id,
                amountUsd = cleanUsd,
                tx = transferTx,
                walletPocketId = wallet.id
            )
        } else {
            val cleanNote = conceptNote.trim()
            val txTitle = if (cleanNote.isNotBlank()) {
                "$cleanNote (Meta: ${latestGoal.title})"
            } else {
                "Ingreso directo a meta: ${latestGoal.title}"
            }
            val incomeTx = TransactionItem(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = txTitle,
                kind = TxKind.INCOME.name,
                amountPrimary = cleanUsd,
                montoUsd = cleanUsd,
                montoBs = cleanBs,
                tasaAplicada = safeRate,
                originalAmount = cleanOrig,
                originalCurrency = originalCurrency,
                exchangeRateUsed = safeRate,
                category = "Ahorro extra",
                pocketId = "goal_income_${latestGoal.id}",
                pocketName = latestGoal.title,
                antExpense = false,
                source = TxSource.MANUAL.name,
                dateIso = dateIso,
                hourOfDay = hourOfDay,
                createdAtMillis = now,
                updatedAtMillis = now
            ).toEntity()
            dao.contributeDirectIncomeToGoalAtomically(
                goalId = latestGoal.id,
                amountUsd = cleanUsd,
                tx = incomeTx
            )
        }
    }

    override suspend fun withdrawFromGoal(
        userId: String,
        goal: Goal,
        withdrawUsd: Double,
        withdrawBs: Double,
        rateUsed: Double,
        originalAmount: Double,
        originalCurrency: String,
        reason: String,
        transferToAvailable: Boolean,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit> = runCatching {
        val latestGoal = dao.getGoalById(goal.id) ?: goal.toEntity()
        val availableSaved = ExactCurrencyMath.roundMoney(latestGoal.savedPrimary.coerceAtLeast(0.0))
        val roundedRequest = ExactCurrencyMath.roundMoney(withdrawUsd)
        require(roundedRequest > 0.0 && roundedRequest <= availableSaved + 0.001) {
            "El monto supera el saldo ahorrado en esta meta."
        }
        val clampedUsd = roundedRequest.coerceAtMost(availableSaved)

        val cleanReason = reason.trim().ifBlank { "Retiro" }
        val safeRate = ExactCurrencyMath.roundRate(rateUsed)
        val cleanBs = if (withdrawBs > 0.0) ExactCurrencyMath.roundMoney(withdrawBs)
        else ExactCurrencyMath.convertUsdToBs(clampedUsd, safeRate)
        val now = System.currentTimeMillis()

        val wallet = if (transferToAvailable) getOrCreateMainWallet(userId) else null
        val txTitle = if (transferToAvailable) {
            "Retiro de meta a disponible: $cleanReason"
        } else {
            "Gasto desde meta ${latestGoal.title}: $cleanReason"
        }

        val tx = TransactionItem(
            id = "tx_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = txTitle,
            kind = if (transferToAvailable) TxKind.TRANSFER.name else TxKind.EXPENSE.name,
            amountPrimary = clampedUsd,
            montoUsd = clampedUsd,
            montoBs = cleanBs,
            tasaAplicada = safeRate,
            originalAmount = ExactCurrencyMath.roundMoney(originalAmount),
            originalCurrency = originalCurrency,
            exchangeRateUsed = safeRate,
            category = if (transferToAvailable) "Traspaso" else mapWithdrawReasonToCategory(cleanReason),
            pocketId = if (transferToAvailable) "transfer_from_goal_${latestGoal.id}" else "goal_direct_${latestGoal.id}",
            pocketName = latestGoal.title,
            antExpense = false,
            source = TxSource.MANUAL.name,
            dateIso = dateIso,
            hourOfDay = hourOfDay,
            createdAtMillis = now,
            updatedAtMillis = now
        ).toEntity()

        dao.withdrawFromGoalAtomically(
            goalId = latestGoal.id,
            withdrawUsd = clampedUsd,
            tx = tx,
            walletPocketId = wallet?.id,
            walletDelta = if (transferToAvailable) clampedUsd else 0.0
        )
    }

    private fun mapWithdrawReasonToCategory(reason: String): String {
        val lower = reason.lowercase()
        return when {
            "salud" in lower || "medic" in lower -> "Salud"
            "comida" in lower || "mercado" in lower -> "Comida"
            "transporte" in lower -> "Transporte"
            "servicio" in lower -> "Servicios"
            else -> "Otros"
        }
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

    override suspend fun editTransaction(
        userId: String,
        oldTx: TransactionItem,
        newTx: TransactionItem
    ): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        val isGoalDirect = oldTx.pocketId.startsWith("goal_direct_")
        val isGoalIncome = oldTx.pocketId.startsWith("goal_income_")
        val isTransfer = oldTx.kindEnum == TxKind.TRANSFER ||
            oldTx.pocketId.startsWith("transfer_to_goal_") ||
            oldTx.pocketId.startsWith("transfer_from_goal_")

        if (isTransfer) {
            val stored = oldTx.copy(
                title = newTx.title.trim().ifBlank { oldTx.title },
                evidenceImage = newTx.evidenceImage,
                updatedAtMillis = now
            )
            dao.insertTransaction(stored.toEntity())
            return@runCatching
        }

        val oldAmount = oldTx.frozenUsd
        val newAmount = newTx.frozenUsd

        if (isGoalDirect || isGoalIncome) {
            val goalId = if (isGoalDirect) {
                oldTx.pocketId.removePrefix("goal_direct_")
            } else {
                oldTx.pocketId.removePrefix("goal_income_")
            }
            val oldGoalEffect = if (oldTx.kindEnum == TxKind.EXPENSE) -oldAmount else oldAmount
            val newGoalEffect = if (newTx.kindEnum == TxKind.EXPENSE) -newAmount else newAmount
            val goalNetDelta = newGoalEffect - oldGoalEffect

            val stored = newTx.copy(
                id = oldTx.id,
                userId = userId,
                amountPrimary = newAmount,
                montoUsd = newAmount,
                montoBs = newTx.frozenBs,
                tasaAplicada = newTx.frozenRate,
                exchangeRateUsed = newTx.frozenRate,
                pocketId = oldTx.pocketId,
                pocketName = oldTx.pocketName,
                createdAtMillis = oldTx.createdAtMillis,
                updatedAtMillis = now
            )
            dao.editTransactionAndAdjustWalletAndGoal(
                updatedTx = stored.toEntity(),
                walletPocketId = null,
                walletNetDelta = 0.0,
                goalId = goalId,
                goalNetDelta = goalNetDelta
            )
        } else {
            val wallet = getOrCreateMainWallet(userId)
            val targetPocketId = oldTx.pocketId.takeIf { it.isNotBlank() && dao.getPocketById(it) != null }
                ?: wallet.id
            val revertOldDelta = when (oldTx.kindEnum) {
                TxKind.EXPENSE -> oldAmount
                TxKind.INCOME, TxKind.REPAYMENT -> -oldAmount
                TxKind.TRANSFER -> 0.0
            }
            val applyNewDelta = when (newTx.kindEnum) {
                TxKind.EXPENSE -> -newAmount
                TxKind.INCOME, TxKind.REPAYMENT -> newAmount
                TxKind.TRANSFER -> 0.0
            }

            val stored = newTx.copy(
                id = oldTx.id,
                userId = userId,
                amountPrimary = newAmount,
                montoUsd = newAmount,
                montoBs = newTx.frozenBs,
                tasaAplicada = newTx.frozenRate,
                exchangeRateUsed = newTx.frozenRate,
                pocketId = targetPocketId,
                pocketName = "Saldo Disponible",
                createdAtMillis = oldTx.createdAtMillis,
                updatedAtMillis = now
            )
            dao.editTransactionAndAdjustWalletAndGoal(
                updatedTx = stored.toEntity(),
                walletPocketId = targetPocketId,
                walletNetDelta = revertOldDelta + applyNewDelta,
                goalId = null,
                goalNetDelta = 0.0
            )
        }
    }

    override suspend fun deleteTransaction(
        userId: String,
        tx: TransactionItem
    ): Result<Unit> = runCatching {
        val amount = tx.frozenUsd
        when {
            tx.pocketId.startsWith("transfer_to_goal_") -> {
                val goalId = tx.pocketId.removePrefix("transfer_to_goal_")
                val wallet = getOrCreateMainWallet(userId)
                dao.deleteTransactionAndAdjustWalletAndGoal(
                    txId = tx.id,
                    walletPocketId = wallet.id,
                    walletDelta = amount,
                    goalId = goalId,
                    goalDelta = -amount
                )
            }

            tx.pocketId.startsWith("transfer_from_goal_") -> {
                val goalId = tx.pocketId.removePrefix("transfer_from_goal_")
                val wallet = getOrCreateMainWallet(userId)
                dao.deleteTransactionAndAdjustWalletAndGoal(
                    txId = tx.id,
                    walletPocketId = wallet.id,
                    walletDelta = -amount,
                    goalId = goalId,
                    goalDelta = amount
                )
            }

            tx.pocketId.startsWith("goal_income_") -> {
                val goalId = tx.pocketId.removePrefix("goal_income_")
                dao.deleteTransactionAndAdjustWalletAndGoal(
                    txId = tx.id,
                    walletPocketId = null,
                    walletDelta = 0.0,
                    goalId = goalId,
                    goalDelta = -amount
                )
            }

            tx.pocketId.startsWith("goal_direct_") -> {
                val goalId = tx.pocketId.removePrefix("goal_direct_")
                dao.deleteTransactionAndAdjustWalletAndGoal(
                    txId = tx.id,
                    walletPocketId = null,
                    walletDelta = 0.0,
                    goalId = goalId,
                    goalDelta = amount
                )
            }

            else -> {
                val revertDelta = when (tx.kindEnum) {
                    TxKind.EXPENSE -> amount
                    TxKind.INCOME, TxKind.REPAYMENT -> -amount
                    TxKind.TRANSFER -> 0.0
                }
                val pocketId = tx.pocketId.takeIf { it.isNotBlank() && dao.getPocketById(it) != null }
                    ?: getOrCreateMainWallet(userId).id
                dao.deleteTransactionAndAdjustWalletAndGoal(
                    txId = tx.id,
                    walletPocketId = pocketId,
                    walletDelta = revertDelta,
                    goalId = null,
                    goalDelta = 0.0
                )
            }
        }
    }
}
