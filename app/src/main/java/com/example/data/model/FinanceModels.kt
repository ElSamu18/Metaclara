package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PocketKind(val labelEs: String) {
    SAVINGS("Ahorro Intocable"),
    FIXED("Gastos Fijos"),
    FREE("Fondo Libre"),
    RECEIVABLE("Por Cobrar")
}

enum class TxKind(val labelEs: String) {
    EXPENSE("Gasto"),
    INCOME("Ingreso"),
    REPAYMENT("Cobro")
}

enum class TxSource(val labelEs: String) {
    MANUAL("Manual"),
    TEXT_AI("Texto IA"),
    VOICE_AI("Voz IA"),
    OCR_AI("Escáner IA"),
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

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val primaryCurrency: String = "USD",
    val secondaryCurrency: String = "MXN",
    val exchangeRate: Double = 20.15,
    val dailyLimitPrimary: Double = 40.0,
    val darkTheme: Boolean = true,
    val streakDays: Long = 0L,
    val lastStreakDate: String = "2026-12-13",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "primaryCurrency" to primaryCurrency.trim().take(6).ifBlank { "USD" },
        "secondaryCurrency" to secondaryCurrency.trim().take(6).ifBlank { "MXN" },
        "exchangeRate" to exchangeRate.coerceIn(0.0001, 100000000.0),
        "dailyLimitPrimary" to dailyLimitPrimary.coerceIn(0.0, 10000000.0),
        "darkTheme" to darkTheme,
        "streakDays" to streakDays.coerceIn(0L, 36500L),
        "lastStreakDate" to lastStreakDate.take(20).ifBlank { "2026-12-13" },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Pocket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val kind: String = PocketKind.FREE.name,
    val allocationPercent: Long = 0L,
    val balancePrimary: Double = 0.0,
    val iconName: String = "wallet",
    val colorHex: String = "emerald",
    val debtorName: String? = null,
    val settled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val kindEnum: PocketKind
        get() = safeEnumValue(kind, PocketKind.FREE)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to name.trim().take(60).ifBlank { "Bolsillo" },
            "kind" to kindEnum.name,
            "allocationPercent" to allocationPercent.coerceIn(0L, 100L),
            "balancePrimary" to balancePrimary.coerceIn(-100000000.0, 100000000.0),
            "iconName" to iconName.take(40).ifBlank { "wallet" },
            "colorHex" to colorHex.take(20).ifBlank { "emerald" },
            "debtorName" to debtorName?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            "settled" to settled,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class TransactionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = TxKind.EXPENSE.name,
    val amountPrimary: Double = 0.0,
    val originalAmount: Double = 0.0,
    val originalCurrency: String = "USD",
    val exchangeRateUsed: Double = 1.0,
    val category: String = "Comida",
    val pocketId: String = "",
    val pocketName: String = "Fondo Libre",
    val antExpense: Boolean = false,
    val source: String = TxSource.MANUAL.name,
    val merchantRef: String? = null,
    val dateIso: String = "2026-12-13",
    val hourOfDay: Long = 12L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val kindEnum: TxKind
        get() = safeEnumValue(kind, TxKind.EXPENSE)

    val sourceEnum: TxSource
        get() = safeEnumValue(source, TxSource.MANUAL)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "title" to title.trim().take(100).ifBlank { "Movimiento" },
            "kind" to kindEnum.name,
            "amountPrimary" to amountPrimary.coerceIn(0.01, 100000000.0),
            "originalAmount" to originalAmount.coerceIn(0.01, 1000000000.0),
            "originalCurrency" to originalCurrency.trim().take(6).ifBlank { "USD" },
            "exchangeRateUsed" to exchangeRateUsed.coerceIn(0.0001, 100000000.0),
            "category" to category.trim().take(40).ifBlank { "Otros" },
            "pocketId" to pocketId.take(128).ifBlank { "default_free" },
            "pocketName" to pocketName.trim().take(60).ifBlank { "Fondo Libre" },
            "antExpense" to antExpense,
            "source" to sourceEnum.name,
            "merchantRef" to merchantRef?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            "dateIso" to dateIso.take(20).ifBlank { "2026-12-13" },
            "hourOfDay" to hourOfDay.coerceIn(0L, 23L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Goal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val targetPrimary: Double = 1000.0,
    val savedPrimary: Double = 0.0,
    val targetDateIso: String = "2027-06-01",
    val primaryGoal: Boolean = false,
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressFraction: Float
        get() = if (targetPrimary <= 0.0) 0f else (savedPrimary / targetPrimary).toFloat().coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "title" to title.trim().take(80).ifBlank { "Meta de Ahorro" },
        "targetPrimary" to targetPrimary.coerceIn(1.0, 1000000000.0),
        "savedPrimary" to savedPrimary.coerceIn(0.0, 1000000000.0),
        "targetDateIso" to targetDateIso.take(20).ifBlank { "2027-06-01" },
        "primaryGoal" to primaryGoal,
        "completed" to completed,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Challenge(
    @DocumentId val id: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val kindEnum: ChallengeKind
        get() = safeEnumValue(kind, ChallengeKind.COOLING_48H)

    val needLevelEnum: NeedLevel
        get() = safeEnumValue(needLevel, NeedLevel.LOW)

    val statusEnum: ChallengeStatus
        get() = safeEnumValue(status, ChallengeStatus.WAITING)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "kind" to kindEnum.name,
        "title" to title.trim().take(100).ifBlank { "Compra en espera" },
        "amountPrimary" to amountPrimary.coerceIn(0.0, 100000000.0),
        "originalCurrency" to originalCurrency.trim().take(6).ifBlank { "USD" },
        "needLevel" to needLevelEnum.name,
        "delayDays" to delayDays.coerceIn(0L, 36500L),
        "weeklyBudgetPercent" to weeklyBudgetPercent.coerceIn(0.0, 10000.0),
        "futureValuePrimary" to futureValuePrimary.coerceIn(0.0, 1000000000.0),
        "aiVerdict" to aiVerdict.trim().take(600),
        "status" to statusEnum.name,
        "unlockAtMillis" to unlockAtMillis.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

// AI Output Models (Structured Outputs & Code Execution)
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
    val kind: TxKind = TxKind.EXPENSE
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
