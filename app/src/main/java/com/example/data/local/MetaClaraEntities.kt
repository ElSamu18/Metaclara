package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Challenge
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.Pocket
import com.example.data.model.TransactionItem
import com.example.data.model.UserSettings

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val userId: String,
    val id: String = "preferences",
    val primaryCurrency: String = "USD",
    val secondaryCurrency: String = "VES",
    val exchangeRate: Double = 48.50,
    val usdRate: Double = 0.0,
    val usdtRate: Double = 0.0,
    val lastRateDate: String = "",
    val dailyLimitPrimary: Double = 40.0,
    val darkTheme: Boolean = true,
    val streakDays: Long = 0L,
    val lastStreakDate: String = "2026-12-13",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain() = UserSettings(
        id = id,
        userId = userId,
        primaryCurrency = primaryCurrency,
        secondaryCurrency = secondaryCurrency,
        exchangeRate = exchangeRate,
        usdRate = usdRate,
        usdtRate = usdtRate,
        lastRateDate = lastRateDate,
        dailyLimitPrimary = dailyLimitPrimary,
        darkTheme = darkTheme,
        streakDays = streakDays,
        lastStreakDate = lastStreakDate,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "daily_rates", primaryKeys = ["userId", "dateIso"])
data class DailyRateEntity(
    val userId: String,
    val dateIso: String,
    val rate: Double,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain() = DailyRate(
        dateIso = dateIso,
        userId = userId,
        rate = rate,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "pockets")
data class PocketEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val kind: String,
    val allocationPercent: Long,
    val balancePrimary: Double,
    val iconName: String,
    val colorHex: String,
    val debtorName: String?,
    val settled: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = Pocket(
        id = id,
        userId = userId,
        name = name,
        kind = kind,
        allocationPercent = allocationPercent,
        balancePrimary = balancePrimary,
        iconName = iconName,
        colorHex = colorHex,
        debtorName = debtorName,
        settled = settled,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val kind: String,
    val amountPrimary: Double,
    val montoUsd: Double = amountPrimary,
    val montoBs: Double = 0.0,
    val tasaAplicada: Double = 1.0,
    val originalAmount: Double,
    val originalCurrency: String,
    val exchangeRateUsed: Double,
    val category: String,
    val pocketId: String,
    val pocketName: String,
    val antExpense: Boolean,
    val source: String,
    val merchantRef: String?,
    val evidenceImage: String? = null,
    val dateIso: String,
    val hourOfDay: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = TransactionItem(
        id = id,
        userId = userId,
        title = title,
        kind = kind,
        amountPrimary = amountPrimary,
        montoUsd = if (montoUsd > 0.0) montoUsd else amountPrimary,
        montoBs = montoBs,
        tasaAplicada = if (tasaAplicada > 0.0) tasaAplicada else exchangeRateUsed,
        originalAmount = originalAmount,
        originalCurrency = originalCurrency,
        exchangeRateUsed = exchangeRateUsed,
        category = category,
        pocketId = pocketId,
        pocketName = pocketName,
        antExpense = antExpense,
        source = source,
        merchantRef = merchantRef,
        evidenceImage = evidenceImage,
        dateIso = dateIso,
        hourOfDay = hourOfDay,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val targetPrimary: Double,
    val savedPrimary: Double,
    val currency: String = "USD",
    val targetDateIso: String,
    val primaryGoal: Boolean,
    val completed: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = Goal(
        id = id,
        userId = userId,
        title = title,
        targetPrimary = targetPrimary,
        savedPrimary = savedPrimary,
        currency = currency,
        targetDateIso = targetDateIso,
        primaryGoal = primaryGoal,
        completed = completed,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

@Entity(tableName = "challenges")
data class ChallengeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val kind: String,
    val title: String,
    val amountPrimary: Double,
    val originalCurrency: String,
    val needLevel: String,
    val delayDays: Long,
    val weeklyBudgetPercent: Double,
    val futureValuePrimary: Double,
    val aiVerdict: String,
    val status: String,
    val unlockAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain() = Challenge(
        id = id,
        userId = userId,
        kind = kind,
        title = title,
        amountPrimary = amountPrimary,
        originalCurrency = originalCurrency,
        needLevel = needLevel,
        delayDays = delayDays,
        weeklyBudgetPercent = weeklyBudgetPercent,
        futureValuePrimary = futureValuePrimary,
        aiVerdict = aiVerdict,
        status = status,
        unlockAtMillis = unlockAtMillis,
        createdAtMillis = createdAtMillis,
        updatedAtMillis = updatedAtMillis
    )
}

fun UserSettings.toEntity() = UserSettingsEntity(
    userId = userId,
    id = id,
    primaryCurrency = primaryCurrency,
    secondaryCurrency = secondaryCurrency,
    exchangeRate = exchangeRate,
    usdRate = usdRate,
    usdtRate = usdtRate,
    lastRateDate = lastRateDate,
    dailyLimitPrimary = dailyLimitPrimary,
    darkTheme = darkTheme,
    streakDays = streakDays,
    lastStreakDate = lastStreakDate,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun DailyRate.toEntity() = DailyRateEntity(
    userId = userId,
    dateIso = dateIso,
    rate = rate,
    updatedAtMillis = updatedAtMillis
)

fun Pocket.toEntity() = PocketEntity(
    id = id,
    userId = userId,
    name = name,
    kind = kind,
    allocationPercent = allocationPercent,
    balancePrimary = balancePrimary,
    iconName = iconName,
    colorHex = colorHex,
    debtorName = debtorName,
    settled = settled,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun TransactionItem.toEntity() = TransactionEntity(
    id = id,
    userId = userId,
    title = title,
    kind = kind,
    amountPrimary = amountPrimary,
    montoUsd = frozenUsd,
    montoBs = frozenBs,
    tasaAplicada = frozenRate,
    originalAmount = originalAmount,
    originalCurrency = originalCurrency,
    exchangeRateUsed = frozenRate,
    category = category,
    pocketId = pocketId,
    pocketName = pocketName,
    antExpense = antExpense,
    source = source,
    merchantRef = merchantRef,
    evidenceImage = evidenceImage,
    dateIso = dateIso,
    hourOfDay = hourOfDay,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun Goal.toEntity() = GoalEntity(
    id = id,
    userId = userId,
    title = title,
    targetPrimary = targetPrimary,
    savedPrimary = savedPrimary,
    currency = currency,
    targetDateIso = targetDateIso,
    primaryGoal = primaryGoal,
    completed = completed,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun Challenge.toEntity() = ChallengeEntity(
    id = id,
    userId = userId,
    kind = kind,
    title = title,
    amountPrimary = amountPrimary,
    originalCurrency = originalCurrency,
    needLevel = needLevel,
    delayDays = delayDays,
    weeklyBudgetPercent = weeklyBudgetPercent,
    futureValuePrimary = futureValuePrimary,
    aiVerdict = aiVerdict,
    status = status,
    unlockAtMillis = unlockAtMillis,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)
