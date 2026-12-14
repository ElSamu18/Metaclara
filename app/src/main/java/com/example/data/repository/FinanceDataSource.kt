package com.example.data.repository

import com.example.data.model.Challenge
import com.example.data.model.ChallengeStatus
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.Pocket
import com.example.data.model.TransactionItem
import com.example.data.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface FinanceDataSource {
    val ownerDisplayName: String

    fun observeSettings(userId: String): Flow<UserSettings>
    fun observeRateHistory(userId: String): Flow<List<DailyRate>>
    fun observePockets(userId: String): Flow<List<Pocket>>
    fun observeTransactions(userId: String): Flow<List<TransactionItem>>
    fun observeGoals(userId: String): Flow<List<Goal>>
    fun observeChallenges(userId: String): Flow<List<Challenge>>

    suspend fun ensureSeeded(userId: String): Result<Unit>

    suspend fun updateSettings(
        userId: String,
        primaryCurrency: String,
        secondaryCurrency: String,
        exchangeRate: Double,
        lastRateDate: String,
        dailyLimitPrimary: Double,
        darkTheme: Boolean,
        streakDays: Long,
        lastStreakDate: String
    ): Result<Unit>

    suspend fun recordDailyRate(
        userId: String,
        dateIso: String,
        rate: Double
    ): Result<Unit>

    suspend fun addTransactionAndAdjustPocket(
        userId: String,
        tx: TransactionItem,
        pocket: Pocket
    ): Result<Unit>

    suspend fun distributeIncome(
        userId: String,
        totalPrimary: Double,
        originalAmount: Double,
        originalCurrency: String,
        exchangeRateUsed: Double,
        title: String,
        dateIso: String,
        hourOfDay: Long,
        allocations: List<Pair<Pocket, Double>>,
        category: String = "Trabajo/Ventas"
    ): Result<Unit>

    suspend fun addPocket(userId: String, pocket: Pocket): Result<Unit>

    suspend fun settleReceivablePocket(
        userId: String,
        pocket: Pocket,
        targetPocket: Pocket?,
        exchangeRateUsed: Double,
        primaryCurrency: String,
        dateIso: String,
        hourOfDay: Long
    ): Result<Unit>

    suspend fun addGoal(userId: String, goal: Goal): Result<Unit>

    suspend fun contributeToGoal(userId: String, goal: Goal, amountPrimary: Double): Result<Unit>

    suspend fun deleteGoal(userId: String, goal: Goal): Result<Unit>

    suspend fun addChallenge(userId: String, challenge: Challenge): Result<Unit>

    suspend fun resolveCoolingChallenge(
        userId: String,
        challenge: Challenge,
        newStatus: ChallengeStatus,
        primaryGoal: Goal?
    ): Result<Unit>

    suspend fun editTransaction(
        userId: String,
        oldTx: TransactionItem,
        newTx: TransactionItem,
        oldPocket: Pocket?,
        newPocket: Pocket
    ): Result<Unit>

    suspend fun deleteTransaction(userId: String, tx: TransactionItem, pocket: Pocket?): Result<Unit>
}
