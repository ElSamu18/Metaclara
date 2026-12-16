package com.example.data.repository

import com.example.data.model.Challenge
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
        lastStreakDate: String,
        usdRate: Double = -1.0,
        usdtRate: Double = -1.0
    ): Result<Unit>

    suspend fun recordDailyRate(
        userId: String,
        dateIso: String,
        rate: Double
    ): Result<Unit>

    suspend fun addTransactionDirect(
        userId: String,
        tx: TransactionItem
    ): Result<Unit>

    suspend fun addGoal(userId: String, goal: Goal): Result<Unit>

    suspend fun contributeToGoal(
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
    ): Result<Unit>

    suspend fun withdrawFromGoal(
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
    ): Result<Unit>

    suspend fun deleteGoal(userId: String, goal: Goal): Result<Unit>

    suspend fun addChallenge(userId: String, challenge: Challenge): Result<Unit>

    suspend fun editTransaction(
        userId: String,
        oldTx: TransactionItem,
        newTx: TransactionItem
    ): Result<Unit>

    suspend fun deleteTransaction(userId: String, tx: TransactionItem): Result<Unit>
}
