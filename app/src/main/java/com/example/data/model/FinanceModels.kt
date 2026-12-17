package com.example.data.model

enum class PocketKind(val labelEs: String) {
    SAVINGS("Ahorro Intocable"),
    FIXED("Gastos Fijos"),
    FREE("Fondo Libre"),
    RECEIVABLE("Por Cobrar")
}

enum class TxKind(val labelEs: String) {
    EXPENSE("Gasto"),
    INCOME("Ingreso"),
    TRANSFER("Traspaso"),
    REPAYMENT("Cobro")
}

enum class TxSource(val labelEs: String) {
    MANUAL("Manual"),
    TEXT_AI("Texto rápido"),
    VOICE_AI("Nota de voz"),
    OCR_AI("Escáner OCR"),
    INCOME_SPLIT("Reparto de Ingreso"),
    CHALLENGE("Reto 48h")
}

enum class ChallengeKind {
    COOLING_48H,
    WEEKLY_MICRO
}

enum class NeedLevel(val labelEs: String) {
    LOW("Capricho"),
    MEDIUM("Útil"),
    HIGH("Necesario")
}

enum class ChallengeStatus(val labelEs: String) {
    WAITING("Enfriándose 48h"),
    SKIPPED_SAVED("No comprado · Ahorrado"),
    BOUGHT("Comprado"),
    ACTIVE("Reto activo"),
    COMPLETED("Completado")
}

inline fun <reified T : Enum<T>> safeEnumValue(raw: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

enum class RateOrigin(val badgeLabel: String) {
    AUTO_BCV("Auto BCV"),
    AUTO_USDT("Auto USDT"),
    MANUAL("Manual"),
    OFFLINE("Offline")
}

data class LocalProfile(
    val onboardingCompletado: Boolean = false,
    val profileId: String = "local_user",
    val displayName: String = "",
    val preferredPrimaryCurrency: String = "USD",
    val initialExchangeRate: Double = 48.50,
    val initialDailyLimit: Double = 40.0,
    val initialBalancePrimary: Double = 0.0,
    val initialGoalTitle: String = "Fondo de Emergencia",
    val initialGoalTarget: Double = 2000.0,
    val lastKnownRate: Double = 0.0,
    val lastKnownUsdRate: Double = 0.0,
    val lastKnownUsdtRate: Double = 0.0,
    val lastRateUpdatedAt: Long = 0L,
    val lastRateSource: String = RateOrigin.MANUAL.name,
    val manualUsdPinned: Boolean = false,
    val manualUsdtPinned: Boolean = false,
    val soundsEnabled: Boolean = true
) {
    val rateOriginEnum: RateOrigin
        get() = safeEnumValue(lastRateSource, RateOrigin.MANUAL)
}

data class UserSettings(
    val id: String = "preferences",
    val userId: String = "",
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
    val effectiveUsdRate: Double
        get() = when {
            usdRate > 0.0 -> usdRate
            else -> exchangeRate
        }

    val effectiveUsdtRate: Double
        get() = when {
            usdtRate > 0.0 -> usdtRate
            else -> exchangeRate
        }

    fun rateForCurrency(currency: String): Double =
        if (currency.equals("USDT", ignoreCase = true)) effectiveUsdtRate else effectiveUsdRate
}

data class DailyRate(
    val dateIso: String,
    val userId: String = "",
    val rate: Double,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class Pocket(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = PocketKind.FREE.name,
    val allocationPercent: Long = 0L,
    val balancePrimary: Double = 0.0,
    val iconName: String = "wallet",
    val colorHex: String = "emerald",
    val debtorName: String? = null,
    val settled: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val kindEnum: PocketKind
        get() = safeEnumValue(kind, PocketKind.FREE)
}

data class TransactionItem(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = TxKind.EXPENSE.name,
    val amountPrimary: Double = 0.0,
    val montoUsd: Double = 0.0,
    val montoBs: Double = 0.0,
    val tasaAplicada: Double = 1.0,
    val originalAmount: Double = 0.0,
    val originalCurrency: String = "USD",
    val exchangeRateUsed: Double = 1.0,
    val category: String = "Comida",
    val pocketId: String = "",
    val pocketName: String = "",
    val antExpense: Boolean = false,
    val source: String = TxSource.MANUAL.name,
    val merchantRef: String? = null,
    val evidenceImage: String? = null,
    val dateIso: String = "2026-12-13",
    val hourOfDay: Long = 12L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val kindEnum: TxKind
        get() = safeEnumValue(kind, TxKind.EXPENSE)

    val sourceEnum: TxSource
        get() = safeEnumValue(source, TxSource.MANUAL)

    /** Immutable historical USD value frozen at transaction creation. */
    val frozenUsd: Double
        get() = if (montoUsd > 0.0) montoUsd else amountPrimary

    /** Immutable historical Bs. value frozen at transaction creation. */
    val frozenBs: Double
        get() = if (montoBs > 0.0) montoBs else amountPrimary * tasaAplicada.coerceAtLeast(0.01)

    val frozenRate: Double
        get() = if (tasaAplicada > 0.0) tasaAplicada else exchangeRateUsed
}

data class Goal(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetPrimary: Double = 1000.0,
    val savedPrimary: Double = 0.0,
    val currency: String = "USD",
    val targetDateIso: String = "2027-06-01",
    val primaryGoal: Boolean = false,
    val completed: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val effectiveCurrency: String
        get() = if (currency.equals("USDT", ignoreCase = true)) "USDT" else "USD"

    val progressFraction: Float
        get() = if (targetPrimary <= 0.0) 0f else (savedPrimary / targetPrimary).toFloat().coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class Challenge(
    val id: String = "",
    val userId: String = "",
    val kind: String = ChallengeKind.COOLING_48H.name,
    val title: String = "",
    val amountPrimary: Double = 0.0,
    val originalCurrency: String = "USD",
    val needLevel: String = NeedLevel.LOW.name,
    val delayDays: Long = 0L,
    val weeklyBudgetPercent: Double = 0.0,
    val futureValuePrimary: Double = 0.0,
    val aiVerdict: String = "",
    val status: String = ChallengeStatus.WAITING.name,
    val unlockAtMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val kindEnum: ChallengeKind
        get() = safeEnumValue(kind, ChallengeKind.COOLING_48H)

    val needLevelEnum: NeedLevel
        get() = safeEnumValue(needLevel, NeedLevel.LOW)

    val statusEnum: ChallengeStatus
        get() = safeEnumValue(status, ChallengeStatus.WAITING)
}

// Extraction & Analysis Output Models
data class ParsedCaptureItem(
    val title: String,
    val amount: Double,
    val currency: String,
    val convertedAmountPrimary: Double,
    val category: String,
    val pocketKindSuggestion: PocketKind,
    val isAntExpense: Boolean,
    val merchantRef: String?,
    val dateIso: String,
    val kind: TxKind = TxKind.EXPENSE,
    val monedaDetectada: String = when {
        currency.equals("VES", ignoreCase = true) || currency.equals("BS", ignoreCase = true) || currency.equals("BS.", ignoreCase = true) -> "VES"
        currency.equals("USDT", ignoreCase = true) -> "USDT"
        else -> "USD"
    },
    val montoBs: Double = 0.0,
    val montoUsd: Double = convertedAmountPrimary,
    val tasaAplicada: Double = 1.0
)

data class ImpulseAnalysisResult(
    val productName: String,
    val pricePrimary: Double,
    val delayDays: Long,
    val weeklyBudgetPercent: Double,
    val futureValuePrimary: Double,
    val verdict: String,
    val pythonCodeUsed: String = ""
)

data class MoneyLeak(
    val title: String,
    val detail: String,
    val impactPrimary: Double
)

data class CategoryBreakdownItem(
    val category: String,
    val totalPrimary: Double,
    val percentage: Double,
    val antCount: Int
)

data class WeeklyAuditReport(
    val headline: String,
    val total30DaysPrimary: Double,
    val antExpenseTotalPrimary: Double,
    val antExpensePercent: Double,
    val leaks: List<MoneyLeak>,
    val categories: List<CategoryBreakdownItem>,
    val microChallengeTitle: String,
    val microChallengeDescription: String,
    val estimatedWeeklySavingsPrimary: Double
)
