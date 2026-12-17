package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.LocalFinanceEngine
import com.example.data.local.LocalProfileStore
import com.example.data.model.Challenge
import com.example.data.model.ChallengeKind
import com.example.data.model.ChallengeStatus
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.NeedLevel
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.RateOrigin
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.data.model.WeeklyAuditReport
import com.example.data.remote.ExchangeRateService
import com.example.data.remote.FetchRatesResult
import com.example.data.repository.FinanceDataSource
import com.example.ui.components.ToastKind
import com.example.ui.components.showToast
import com.example.util.EvidenceImageHelper
import com.example.util.ExactCurrencyMath
import com.example.util.MetaClaraSoundPlayer
import com.example.util.NoOpSoundPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val TAG = "MetaClaraVM"
private const val STOP_TIMEOUT_MS = 5_000L

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

sealed interface CaptureAiState {
    data object Idle : CaptureAiState
    data class Loading(val label: String) : CaptureAiState
    data class ReadyToConfirm(
        val items: List<ParsedCaptureItem>,
        val source: TxSource,
        val evidenceBytes: ByteArray? = null
    ) : CaptureAiState
    data class Error(val message: String) : CaptureAiState
}

sealed interface AuditAiState {
    data object Idle : AuditAiState
    data object Loading : AuditAiState
    data class Success(val report: WeeklyAuditReport) : AuditAiState
    data class Error(val message: String) : AuditAiState
}

data class RateSyncUiState(
    val isRefreshing: Boolean = false,
    val origin: RateOrigin = RateOrigin.MANUAL,
    val lastUpdatedAtMillis: Long = 0L,
    val lastKnownUsdRate: Double = 0.0,
    val lastKnownUsdtRate: Double = 0.0,
    val manualUsdPinned: Boolean = false,
    val manualUsdtPinned: Boolean = false
)

data class WalletCurrencyBreakdown(
    val usdAmount: Double = 0.0,
    val usdtAmount: Double = 0.0,
    val totalBsEquivalent: Double = 0.0
)

data class MetaClaraDashboardState(
    val settings: UserSettings = UserSettings(),
    val pockets: List<Pocket> = emptyList(),
    val transactions: List<TransactionItem> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
    val rateHistory: List<DailyRate> = emptyList()
) {
    val availableTodayPrimary: Double
        get() = ExactCurrencyMath.sumAmounts(
            pockets.filter { it.kindEnum != PocketKind.RECEIVABLE }.map { it.balancePrimary }
        )

    val walletBreakdown: WalletCurrencyBreakdown
        get() {
            val totalAvailable = availableTodayPrimary.coerceAtLeast(0.0)
            var rawUsdtNet = 0.0
            transactions.forEach { tx ->
                if (!tx.originalCurrency.equals("USDT", ignoreCase = true)) return@forEach
                if (tx.pocketId.startsWith("goal_income_") || tx.pocketId.startsWith("goal_direct_")) {
                    return@forEach
                }
                val signed = when {
                    tx.kindEnum == TxKind.INCOME ||
                        tx.kindEnum == TxKind.REPAYMENT ||
                        tx.pocketId.startsWith("transfer_from_goal_") -> tx.frozenUsd
                    tx.kindEnum == TxKind.EXPENSE ||
                        tx.pocketId.startsWith("transfer_to_goal_") -> -tx.frozenUsd
                    else -> 0.0
                }
                rawUsdtNet += signed
            }
            val usdtPart = ExactCurrencyMath.roundMoney(rawUsdtNet.coerceIn(0.0, totalAvailable))
            val usdPart = ExactCurrencyMath.subtract(totalAvailable, usdtPart).coerceAtLeast(0.0)
            val totalBs = ExactCurrencyMath.roundMoney(
                ExactCurrencyMath.convertUsdToBs(usdPart, settings.effectiveUsdRate) +
                    ExactCurrencyMath.convertUsdToBs(usdtPart, settings.effectiveUsdtRate)
            )
            return WalletCurrencyBreakdown(
                usdAmount = usdPart,
                usdtAmount = usdtPart,
                totalBsEquivalent = totalBs
            )
        }

    val primaryGoal: Goal?
        get() = goals.firstOrNull { it.primaryGoal } ?: goals.firstOrNull()

    fun resolveRateForDate(dateIso: String): Double {
        val exact = rateHistory.firstOrNull { it.dateIso == dateIso && it.rate > 0.0 }?.rate
        if (exact != null) return ExactCurrencyMath.roundRate(exact)
        val prior = rateHistory
            .filter { it.dateIso <= dateIso && it.rate > 0.0 }
            .maxByOrNull { it.dateIso }
            ?.rate
        return ExactCurrencyMath.roundRate(prior ?: settings.exchangeRate)
    }

    fun resolveRateForCurrencyAndDate(
        currency: String,
        dateIso: String,
        todayIso: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
        vesFallbackCurrency: String = settings.primaryCurrency
    ): Double {
        val upper = currency.trim().uppercase()
        val liveCurrencyRate = when (upper) {
            "USDT", "TETHER" -> settings.effectiveUsdtRate
            "USD" -> settings.effectiveUsdRate
            else -> settings.rateForCurrency(vesFallbackCurrency)
        }
        if (dateIso.isBlank() || dateIso == todayIso) {
            return ExactCurrencyMath.roundRate(liveCurrencyRate)
        }
        if ((upper == "USDT" || upper == "TETHER") &&
            settings.effectiveUsdtRate > 0.0 &&
            settings.effectiveUsdtRate != settings.effectiveUsdRate
        ) {
            return ExactCurrencyMath.roundRate(settings.effectiveUsdtRate)
        }
        val exact = rateHistory.firstOrNull { it.dateIso == dateIso && it.rate > 0.0 }?.rate
        if (exact != null) return ExactCurrencyMath.roundRate(exact)
        val prior = rateHistory
            .filter { it.dateIso <= dateIso && it.rate > 0.0 }
            .maxByOrNull { it.dateIso }
            ?.rate
        return ExactCurrencyMath.roundRate(prior ?: liveCurrencyRate)
    }
}

class MetaClaraViewModel(
    private val repository: FinanceDataSource,
    private val financeEngine: LocalFinanceEngine,
    private val currentUserId: String,
    private val profileStore: LocalProfileStore? = null,
    private val exchangeRateService: ExchangeRateService = ExchangeRateService(),
    private val soundPlayer: MetaClaraSoundPlayer = NoOpSoundPlayer,
    private val evidenceWriter: (suspend (ByteArray, String) -> Result<String>)? = null,
    private val evidenceDeleter: ((String?) -> Unit)? = null
) : ViewModel() {

    val ownerDisplayName: String get() = repository.ownerDisplayName

    private val _captureAiState = MutableStateFlow<CaptureAiState>(CaptureAiState.Idle)
    val captureAiState: StateFlow<CaptureAiState> = _captureAiState.asStateFlow()

    private val _auditAiState = MutableStateFlow<AuditAiState>(AuditAiState.Idle)
    val auditAiState: StateFlow<AuditAiState> = _auditAiState.asStateFlow()

    private val _rateSyncState = MutableStateFlow(RateSyncUiState())
    val rateSyncState: StateFlow<RateSyncUiState> = _rateSyncState.asStateFlow()

    private val _soundsEnabled = MutableStateFlow(true)
    val soundsEnabled: StateFlow<Boolean> = _soundsEnabled.asStateFlow()

    private val baseStreams = combine(
        repository.observeSettings(currentUserId),
        repository.observePockets(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeGoals(currentUserId),
        repository.observeChallenges(currentUserId)
    ) { settings, pockets, transactions, goals, challenges ->
        MetaClaraDashboardState(
            settings = settings,
            pockets = pockets,
            transactions = transactions,
            goals = goals,
            challenges = challenges
        )
    }

    val dashboardState: StateFlow<StreamUiState<MetaClaraDashboardState>> = combine(
        baseStreams,
        repository.observeRateHistory(currentUserId)
    ) { base, rates ->
        base.copy(rateHistory = rates)
    }
        .map<MetaClaraDashboardState, StreamUiState<MetaClaraDashboardState>> { StreamUiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing MetaClara data", error)
            emit(StreamUiState.Error(error.localizedMessage ?: "No se pudieron cargar tus datos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = StreamUiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureSeeded(currentUserId).onFailure { err ->
                Log.w(TAG, "Seed check warning", err)
            }
            val cachedProfile = runCatching { profileStore?.profileFlow?.first() }.getOrNull()
            if (cachedProfile != null) {
                _soundsEnabled.value = cachedProfile.soundsEnabled
                soundPlayer.setEnabled(cachedProfile.soundsEnabled)
                _rateSyncState.value = RateSyncUiState(
                    isRefreshing = false,
                    origin = cachedProfile.rateOriginEnum,
                    lastUpdatedAtMillis = cachedProfile.lastRateUpdatedAt,
                    lastKnownUsdRate = cachedProfile.lastKnownUsdRate,
                    lastKnownUsdtRate = cachedProfile.lastKnownUsdtRate,
                    manualUsdPinned = cachedProfile.manualUsdPinned,
                    manualUsdtPinned = cachedProfile.manualUsdtPinned
                )
            }
            val currentSettings = runCatching { repository.observeSettings(currentUserId).first() }.getOrNull()
            val currency = currentSettings?.primaryCurrency ?: cachedProfile?.preferredPrimaryCurrency ?: "USD"
            fetchExchangeRates(
                targetCurrency = currency,
                showPillOnSuccess = false,
                showOfflineFeedback = false,
                respectManualPins = true
            )
        }
    }

    private fun currentSnapshot(): MetaClaraDashboardState {
        return (dashboardState.value as? StreamUiState.Success)?.data ?: MetaClaraDashboardState()
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentHour(): Long =
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY).toLong()

    fun resetCaptureState() {
        _captureAiState.value = CaptureAiState.Idle
    }

    fun toggleTheme() {
        val current = currentSnapshot().settings
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = current.primaryCurrency,
                secondaryCurrency = current.secondaryCurrency,
                exchangeRate = current.exchangeRate,
                lastRateDate = current.lastRateDate,
                dailyLimitPrimary = current.dailyLimitPrimary,
                darkTheme = !current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onFailure {
                showToast("No se pudo cambiar el tema.", ToastKind.ERROR)
            }
        }
    }

    fun setSoundsEnabled(enabled: Boolean) {
        _soundsEnabled.value = enabled
        soundPlayer.setEnabled(enabled)
        viewModelScope.launch {
            runCatching { profileStore?.setSoundsEnabled(enabled) }
        }
        if (enabled) {
            soundPlayer.playIncome()
            showToast("Efectos de sonido activados", ToastKind.SUCCESS)
        } else {
            showToast("Efectos de sonido silenciados", ToastKind.WARNING)
        }
    }

    fun playTapSound() {
        soundPlayer.playTap()
    }

    fun refreshExchangeRatesManual() {
        soundPlayer.playTap()
        val currency = currentSnapshot().settings.primaryCurrency.ifBlank { "USD" }
        fetchExchangeRates(
            targetCurrency = currency,
            showPillOnSuccess = true,
            showOfflineFeedback = true,
            respectManualPins = true
        )
    }

    fun refreshAutoRatesFromNetwork() {
        soundPlayer.playTap()
        val currency = currentSnapshot().settings.primaryCurrency.ifBlank { "USD" }
        fetchExchangeRates(
            targetCurrency = currency,
            showPillOnSuccess = true,
            showOfflineFeedback = true,
            respectManualPins = false
        )
    }

    fun switchPrimaryCurrency(newCurrency: String) {
        val cleanCurr = newCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val current = currentSnapshot().settings
        val syncState = _rateSyncState.value
        val targetRate = when (cleanCurr) {
            "USDT" -> listOf(
                syncState.lastKnownUsdtRate,
                current.usdtRate,
                current.exchangeRate
            ).firstOrNull { it > 0.0 } ?: current.exchangeRate
            else -> listOf(
                syncState.lastKnownUsdRate,
                current.usdRate,
                current.exchangeRate
            ).firstOrNull { it > 0.0 } ?: current.exchangeRate
        }.let { ExactCurrencyMath.roundRate(it) }

        soundPlayer.playTap()
        viewModelScope.launch {
            val today = todayIso()
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = cleanCurr,
                secondaryCurrency = current.secondaryCurrency.ifBlank { "VES" },
                exchangeRate = targetRate,
                lastRateDate = current.lastRateDate.ifBlank { today },
                dailyLimitPrimary = current.dailyLimitPrimary,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate,
                usdRate = current.effectiveUsdRate,
                usdtRate = current.effectiveUsdtRate
            )
            profileStore?.saveLastKnownRate(
                activeRate = targetRate,
                primaryCurrency = cleanCurr,
                origin = syncState.origin,
                officialRate = current.effectiveUsdRate,
                parallelRate = current.effectiveUsdtRate
            )
            showToast(
                "Referencia $cleanCurr: ${ExactCurrencyMath.formatRateVe(targetRate)} Bs.",
                ToastKind.SUCCESS
            )
        }
    }

    fun fetchExchangeRates(
        targetCurrency: String? = null,
        showPillOnSuccess: Boolean = false,
        showOfflineFeedback: Boolean = false,
        respectManualPins: Boolean = true
    ) {
        val cleanCurr = (targetCurrency ?: currentSnapshot().settings.primaryCurrency)
            .uppercase()
            .let { if (it == "USDT") "USDT" else "USD" }

        viewModelScope.launch {
            _rateSyncState.value = _rateSyncState.value.copy(isRefreshing = true)
            val current = runCatching { repository.observeSettings(currentUserId).first() }
                .getOrNull() ?: currentSnapshot().settings
            val cached = runCatching { profileStore?.profileFlow?.first() }.getOrNull()
            val today = todayIso()

            val usdPinned = respectManualPins && (cached?.manualUsdPinned ?: _rateSyncState.value.manualUsdPinned)
            val usdtPinned = respectManualPins && (cached?.manualUsdtPinned ?: _rateSyncState.value.manualUsdtPinned)

            val savedUsd = listOf(
                cached?.lastKnownUsdRate ?: 0.0,
                current.usdRate,
                if (current.primaryCurrency == "USD") current.exchangeRate else 0.0,
                current.exchangeRate
            ).firstOrNull { it > 0.0 }?.let { ExactCurrencyMath.roundRate(it) } ?: current.exchangeRate

            val savedUsdt = listOf(
                cached?.lastKnownUsdtRate ?: 0.0,
                current.usdtRate,
                if (current.primaryCurrency == "USDT") current.exchangeRate else 0.0,
                current.exchangeRate
            ).firstOrNull { it > 0.0 }?.let { ExactCurrencyMath.roundRate(it) } ?: current.exchangeRate

            when (val result = exchangeRateService.fetchExchangeRates(cleanCurr)) {
                is FetchRatesResult.Success -> {
                    val resolvedUsdRate = if (usdPinned) {
                        savedUsd
                    } else {
                        (result.officialBcvRate ?: savedUsd).let { ExactCurrencyMath.roundRate(it) }
                    }
                    val resolvedUsdtRate = if (usdtPinned) {
                        savedUsdt
                    } else {
                        (result.parallelUsdtRate ?: savedUsdt).let { ExactCurrencyMath.roundRate(it) }
                    }
                    val activeRate = if (cleanCurr == "USDT") resolvedUsdtRate else resolvedUsdRate
                    val effectiveOrigin = when {
                        (cleanCurr == "USD" && usdPinned) || (cleanCurr == "USDT" && usdtPinned) -> RateOrigin.MANUAL
                        cleanCurr == "USDT" && result.parallelUsdtRate != null -> RateOrigin.AUTO_USDT
                        else -> result.origin
                    }

                    repository.updateSettings(
                        userId = currentUserId,
                        primaryCurrency = cleanCurr,
                        secondaryCurrency = current.secondaryCurrency.ifBlank { "VES" },
                        exchangeRate = activeRate,
                        lastRateDate = today,
                        dailyLimitPrimary = current.dailyLimitPrimary,
                        darkTheme = current.darkTheme,
                        streakDays = current.streakDays,
                        lastStreakDate = current.lastStreakDate,
                        usdRate = resolvedUsdRate,
                        usdtRate = resolvedUsdtRate
                    ).onSuccess {
                        repository.recordDailyRate(currentUserId, today, activeRate)
                    }

                    profileStore?.saveLastKnownRate(
                        activeRate = activeRate,
                        primaryCurrency = cleanCurr,
                        origin = effectiveOrigin,
                        officialRate = resolvedUsdRate,
                        parallelRate = resolvedUsdtRate,
                        manualUsdPinned = if (!respectManualPins) false else null,
                        manualUsdtPinned = if (!respectManualPins) false else null,
                        updatedAtMillis = result.fetchedAtMillis
                    )

                    _rateSyncState.value = RateSyncUiState(
                        isRefreshing = false,
                        origin = effectiveOrigin,
                        lastUpdatedAtMillis = result.fetchedAtMillis,
                        lastKnownUsdRate = resolvedUsdRate,
                        lastKnownUsdtRate = resolvedUsdtRate,
                        manualUsdPinned = if (!respectManualPins) false else usdPinned,
                        manualUsdtPinned = if (!respectManualPins) false else usdtPinned
                    )

                    if (showPillOnSuccess) {
                        val toastText = if (usdPinned || usdtPinned) {
                            "Tasa al día: ${ExactCurrencyMath.formatRateVe(activeRate)} Bs. (manual fija)"
                        } else {
                            "Tasa al día: ${ExactCurrencyMath.formatRateVe(activeRate)} Bs."
                        }
                        showToast(toastText, ToastKind.SUCCESS)
                    }
                }

                is FetchRatesResult.Offline -> {
                    val activeRate = if (cleanCurr == "USDT") savedUsdt else savedUsd
                    if (current.primaryCurrency != cleanCurr ||
                        abs(current.exchangeRate - activeRate) > 0.001 ||
                        abs(current.usdRate - savedUsd) > 0.001 ||
                        abs(current.usdtRate - savedUsdt) > 0.001
                    ) {
                        repository.updateSettings(
                            userId = currentUserId,
                            primaryCurrency = cleanCurr,
                            secondaryCurrency = current.secondaryCurrency.ifBlank { "VES" },
                            exchangeRate = activeRate,
                            lastRateDate = current.lastRateDate.ifBlank { today },
                            dailyLimitPrimary = current.dailyLimitPrimary,
                            darkTheme = current.darkTheme,
                            streakDays = current.streakDays,
                            lastStreakDate = current.lastStreakDate,
                            usdRate = savedUsd,
                            usdtRate = savedUsdt
                        )
                    }

                    _rateSyncState.value = _rateSyncState.value.copy(
                        isRefreshing = false,
                        origin = RateOrigin.OFFLINE,
                        lastUpdatedAtMillis = cached?.lastRateUpdatedAt ?: _rateSyncState.value.lastUpdatedAtMillis,
                        lastKnownUsdRate = savedUsd,
                        lastKnownUsdtRate = savedUsdt
                    )

                    if (showOfflineFeedback) {
                        showToast(
                            "Sin conexión · ${ExactCurrencyMath.formatRateVe(activeRate)} Bs.",
                            ToastKind.WARNING
                        )
                    }
                }
            }
        }
    }

    fun saveExchangeAndBudgetSettings(
        primaryCurrency: String,
        secondaryCurrency: String,
        exchangeRate: Double,
        dailyLimitPrimary: Double,
        manualUsdRate: Double? = null,
        manualUsdtRate: Double? = null
    ) {
        val current = currentSnapshot().settings
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanSec = secondaryCurrency.uppercase().ifBlank { "VES" }
        val cleanLimit = ExactCurrencyMath.roundMoney(dailyLimitPrimary.coerceAtLeast(1.0))
        val today = todayIso()

        val prevUsd = ExactCurrencyMath.roundRate(current.effectiveUsdRate)
        val prevUsdt = ExactCurrencyMath.roundRate(current.effectiveUsdtRate)
        val resolvedUsd = ExactCurrencyMath.roundRate(
            manualUsdRate?.takeIf { it > 0.0 }
                ?: if (cleanCurr == "USD" && exchangeRate > 0.0) exchangeRate else prevUsd
        )
        val resolvedUsdt = ExactCurrencyMath.roundRate(
            manualUsdtRate?.takeIf { it > 0.0 }
                ?: if (cleanCurr == "USDT" && exchangeRate > 0.0) exchangeRate else prevUsdt
        )
        val activeRate = if (cleanCurr == "USDT") resolvedUsdt else resolvedUsd
        val usdChanged = abs(resolvedUsd - prevUsd) > 0.009
        val usdtChanged = abs(resolvedUsdt - prevUsdt) > 0.009
        val nextUsdPinned = usdChanged || _rateSyncState.value.manualUsdPinned
        val nextUsdtPinned = usdtChanged || _rateSyncState.value.manualUsdtPinned

        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = cleanCurr,
                secondaryCurrency = cleanSec,
                exchangeRate = activeRate,
                lastRateDate = today,
                dailyLimitPrimary = cleanLimit,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate,
                usdRate = resolvedUsd,
                usdtRate = resolvedUsdt
            ).onSuccess {
                val now = System.currentTimeMillis()
                repository.recordDailyRate(currentUserId, today, activeRate)
                profileStore?.saveLastKnownRate(
                    activeRate = activeRate,
                    primaryCurrency = cleanCurr,
                    origin = if (nextUsdPinned || nextUsdtPinned) RateOrigin.MANUAL else _rateSyncState.value.origin,
                    officialRate = resolvedUsd,
                    parallelRate = resolvedUsdt,
                    manualUsdPinned = nextUsdPinned,
                    manualUsdtPinned = nextUsdtPinned,
                    updatedAtMillis = now
                )
                _rateSyncState.value = _rateSyncState.value.copy(
                    isRefreshing = false,
                    origin = if (nextUsdPinned || nextUsdtPinned) RateOrigin.MANUAL else _rateSyncState.value.origin,
                    lastUpdatedAtMillis = now,
                    lastKnownUsdRate = resolvedUsd,
                    lastKnownUsdtRate = resolvedUsdt,
                    manualUsdPinned = nextUsdPinned,
                    manualUsdtPinned = nextUsdtPinned
                )
                showToast(
                    "Tasas guardadas · $cleanCurr ${ExactCurrencyMath.formatRateVe(activeRate)} Bs.",
                    ToastKind.SUCCESS
                )
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Error al guardar configuración", ToastKind.ERROR)
            }
        }
    }

    fun applyOnboardingUpdate(
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double
    ) {
        val snap = currentSnapshot()
        val current = snap.settings
        val today = todayIso()
        val safeRate = ExactCurrencyMath.roundRate(exchangeRate)
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanLimit = ExactCurrencyMath.roundMoney(dailyLimit.coerceAtLeast(1.0))
        val cleanGoalTitle = goalTitle.trim().ifBlank { "Fondo de emergencia" }
        val cleanGoalTarget = ExactCurrencyMath.roundMoney(goalTarget.coerceAtLeast(1.0))

        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = cleanCurr,
                secondaryCurrency = "VES",
                exchangeRate = safeRate,
                lastRateDate = today,
                dailyLimitPrimary = cleanLimit,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onSuccess {
                repository.recordDailyRate(currentUserId, today, safeRate)
            }

            val primaryGoal = snap.primaryGoal
            if (primaryGoal != null) {
                repository.addGoal(
                    currentUserId,
                    primaryGoal.copy(
                        title = cleanGoalTitle,
                        targetPrimary = cleanGoalTarget,
                        completed = primaryGoal.savedPrimary >= cleanGoalTarget,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                )
            } else {
                repository.addGoal(
                    currentUserId,
                    Goal(
                        userId = currentUserId,
                        title = cleanGoalTitle,
                        targetPrimary = cleanGoalTarget,
                        savedPrimary = 0.0,
                        targetDateIso = "2027-06-01",
                        primaryGoal = true,
                        completed = false
                    )
                )
            }
            showToast("Configuración actualizada", ToastKind.SUCCESS)
        }
    }

    // --- Local Multimodal Capture ---

    fun analyzeNaturalText(
        text: String,
        preferredKind: TxKind? = null,
        evidenceBytes: ByteArray? = null
    ) {
        if (text.isBlank()) return
        val snap = currentSnapshot()
        viewModelScope.launch {
            _captureAiState.value = CaptureAiState.Loading("Analizando texto...")
            try {
                val items = financeEngine.parseNaturalText(
                    textInput = text,
                    settings = snap.settings,
                    todayIso = todayIso(),
                    rateHistory = snap.rateHistory,
                    preferredKind = preferredKind
                )
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.TEXT_AI, evidenceBytes)
                if (items.isNotEmpty()) {
                    soundPlayer.playScanSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text parsing failed", e)
                _captureAiState.value = CaptureAiState.Error(
                    e.localizedMessage ?: "No pudimos interpretar el texto."
                )
            }
        }
    }

    fun analyzeVoiceText(
        spokenText: String,
        preferredKind: TxKind? = null,
        evidenceBytes: ByteArray? = null
    ) {
        if (spokenText.isBlank()) return
        val snap = currentSnapshot()
        viewModelScope.launch {
            _captureAiState.value = CaptureAiState.Loading("Extrayendo nota de voz...")
            try {
                val items = financeEngine.parseNaturalText(
                    textInput = spokenText,
                    settings = snap.settings,
                    todayIso = todayIso(),
                    rateHistory = snap.rateHistory,
                    preferredKind = preferredKind
                )
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.VOICE_AI, evidenceBytes)
                if (items.isNotEmpty()) {
                    soundPlayer.playScanSuccess()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice parsing failed", e)
                _captureAiState.value = CaptureAiState.Error(
                    e.localizedMessage ?: "No pudimos procesar la nota de voz."
                )
            }
        }
    }

    fun analyzeReceiptImage(
        bitmap: Bitmap,
        preferredKind: TxKind? = null,
        evidenceBytes: ByteArray? = null
    ) {
        val snap = currentSnapshot()
        viewModelScope.launch {
            _captureAiState.value = CaptureAiState.Loading("Escaneando comprobante en el dispositivo...")
            try {
                val compressedBytes = evidenceBytes ?: withContext(Dispatchers.Default) {
                    runCatching { EvidenceImageHelper.compressEvidenceImage(bitmap).bytes }.getOrNull()
                }
                val items = financeEngine.parseReceiptOrTransferImage(
                    bitmap = bitmap,
                    settings = snap.settings,
                    todayIso = todayIso(),
                    rateHistory = snap.rateHistory,
                    preferredKind = preferredKind
                )
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.OCR_AI, compressedBytes)
                if (items.isNotEmpty()) {
                    soundPlayer.playScanSuccess()
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "OCR timed out", e)
                _captureAiState.value = CaptureAiState.Error("El escaneo tardó demasiado. Intenta con otra foto.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "OCR failed", e)
                _captureAiState.value = CaptureAiState.Error(
                    e.localizedMessage ?: "No pudimos leer el comprobante."
                )
            }
        }
    }

    private suspend fun persistEvidenceWithFallback(
        bytes: ByteArray?,
        hint: String
    ): Pair<String?, Boolean> {
        if (bytes == null || bytes.isEmpty()) return null to false
        val writer = evidenceWriter ?: return null to false
        return try {
            val result = withContext(Dispatchers.IO) { writer(bytes, hint) }
            val path = result.getOrNull()
            if (path != null) {
                path to false
            } else {
                Log.w(TAG, "Evidence image save failed", result.exceptionOrNull())
                null to true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Evidence image persistence error", t)
            null to true
        }
    }

    fun saveConfirmedCaptureItems(
        editedItems: List<ParsedCaptureItem>,
        source: TxSource,
        evidenceBytes: ByteArray? = null,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val effectiveBytes = evidenceBytes ?: (captureAiState.value as? CaptureAiState.ReadyToConfirm)?.evidenceBytes
        viewModelScope.launch {
            var anyAnt = false
            var anyFailure: String? = null
            var imageSaveFailed = false
            editedItems.forEachIndexed { idx, item ->
                if (item.isAntExpense && item.kind == TxKind.EXPENSE) anyAnt = true
                val appliedRate = snap.resolveRateForCurrencyAndDate(item.monedaDetectada, item.dateIso, todayIso())
                val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
                    rawAmount = item.amount.coerceAtLeast(0.01),
                    monedaDetectada = item.monedaDetectada,
                    tasaDelDia = appliedRate
                )
                val frozenUsd = calc.montoUsd.coerceAtLeast(0.01)
                val frozenBs = calc.montoBs
                val storedOrigCurrency = when (calc.monedaDetectada) {
                    "VES" -> snap.settings.secondaryCurrency.ifBlank { "VES" }
                    "USDT" -> "USDT"
                    else -> "USD"
                }
                val (savedImagePath, failedImg) = persistEvidenceWithFallback(effectiveBytes, "cap_$idx")
                if (failedImg) imageSaveFailed = true
                val tx = TransactionItem(
                    userId = currentUserId,
                    title = item.title,
                    kind = item.kind.name,
                    amountPrimary = frozenUsd,
                    montoUsd = frozenUsd,
                    montoBs = frozenBs,
                    tasaAplicada = calc.tasaAplicada,
                    originalAmount = ExactCurrencyMath.roundMoney(item.amount),
                    originalCurrency = storedOrigCurrency,
                    exchangeRateUsed = calc.tasaAplicada,
                    category = item.category,
                    pocketId = "",
                    pocketName = "",
                    antExpense = item.isAntExpense,
                    source = source.name,
                    merchantRef = item.merchantRef,
                    evidenceImage = savedImagePath,
                    dateIso = item.dateIso,
                    hourOfDay = currentHour()
                )
                repository.addTransactionDirect(currentUserId, tx).onFailure {
                    anyFailure = it.localizedMessage ?: "Error al guardar movimiento"
                }
            }
            if (anyAnt && snap.settings.streakDays > 0) {
                repository.updateSettings(
                    userId = currentUserId,
                    primaryCurrency = snap.settings.primaryCurrency,
                    secondaryCurrency = snap.settings.secondaryCurrency,
                    exchangeRate = snap.settings.exchangeRate,
                    lastRateDate = snap.settings.lastRateDate,
                    dailyLimitPrimary = snap.settings.dailyLimitPrimary,
                    darkTheme = snap.settings.darkTheme,
                    streakDays = 0L,
                    lastStreakDate = todayIso()
                )
            }
            if (anyFailure != null) {
                showToast(anyFailure!!, ToastKind.ERROR)
            } else {
                if (editedItems.isNotEmpty()) {
                    if (editedItems.all { it.kind == TxKind.INCOME }) {
                        soundPlayer.playIncome()
                    } else {
                        soundPlayer.playExpense()
                    }
                }
                if (imageSaveFailed) {
                    showToast("Movimiento guardado sin imagen (memoria llena)", ToastKind.WARNING)
                } else {
                    showToast("Movimiento(s) guardados", ToastKind.SUCCESS)
                }
                _captureAiState.value = CaptureAiState.Idle
                onComplete()
            }
        }
    }

    fun saveManualTransaction(
        title: String,
        amount: Double,
        currency: String,
        category: String,
        isAntExpense: Boolean,
        kind: TxKind,
        dateIso: String = todayIso(),
        evidenceBytes: ByteArray? = null,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val effectiveDate = dateIso.ifBlank { todayIso() }
        val appliedRate = snap.resolveRateForCurrencyAndDate(currency, effectiveDate, todayIso())
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = amount.coerceAtLeast(0.01),
            monedaDetectada = currency,
            tasaDelDia = appliedRate
        )
        val frozenUsd = calc.montoUsd.coerceAtLeast(0.01)
        val frozenBs = calc.montoBs
        val safeRate = calc.tasaAplicada
        val storedOrigCurrency = when (calc.monedaDetectada) {
            "VES" -> snap.settings.secondaryCurrency.ifBlank { "VES" }
            "USDT" -> "USDT"
            else -> "USD"
        }
        viewModelScope.launch {
            val (savedImagePath, imageSaveFailed) = persistEvidenceWithFallback(evidenceBytes, "man")
            val tx = TransactionItem(
                userId = currentUserId,
                title = title,
                kind = kind.name,
                amountPrimary = frozenUsd,
                montoUsd = frozenUsd,
                montoBs = frozenBs,
                tasaAplicada = safeRate,
                originalAmount = ExactCurrencyMath.roundMoney(amount.coerceAtLeast(0.01)),
                originalCurrency = storedOrigCurrency,
                exchangeRateUsed = safeRate,
                category = category,
                pocketId = "",
                pocketName = "",
                antExpense = isAntExpense,
                source = TxSource.MANUAL.name,
                evidenceImage = savedImagePath,
                dateIso = effectiveDate,
                hourOfDay = currentHour()
            )
            repository.addTransactionDirect(currentUserId, tx)
                .onSuccess {
                    if (kind == TxKind.INCOME) {
                        soundPlayer.playIncome()
                    } else {
                        soundPlayer.playExpense()
                    }
                    if (imageSaveFailed) {
                        showToast("Movimiento guardado sin imagen (memoria llena)", ToastKind.WARNING)
                    } else {
                        showToast(
                            "Guardado · tasa ${ExactCurrencyMath.formatRateVe(safeRate)} Bs.",
                            ToastKind.SUCCESS
                        )
                    }
                    _captureAiState.value = CaptureAiState.Idle
                    onComplete()
                }
                .onFailure { err ->
                    showToast(err.localizedMessage ?: "Error al guardar", ToastKind.ERROR)
                }
        }
    }

    fun attachOrReplaceEvidence(
        tx: TransactionItem,
        evidenceBytes: ByteArray,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val (savedPath, imageSaveFailed) = persistEvidenceWithFallback(evidenceBytes, tx.id.ifBlank { "tx" })
            if (imageSaveFailed || savedPath == null) {
                showToast("Movimiento guardado sin imagen (memoria llena)", ToastKind.WARNING)
                return@launch
            }
            val updated = tx.copy(evidenceImage = savedPath)
            repository.editTransaction(currentUserId, tx, updated)
                .onSuccess {
                    if (!tx.evidenceImage.isNullOrBlank() && tx.evidenceImage != savedPath) {
                        evidenceDeleter?.invoke(tx.evidenceImage)
                    }
                    soundPlayer.playScanSuccess()
                    showToast("Comprobante actualizado", ToastKind.SUCCESS)
                    onComplete()
                }
                .onFailure { err ->
                    evidenceDeleter?.invoke(savedPath)
                    showToast(err.localizedMessage ?: "No se pudo guardar el comprobante", ToastKind.ERROR)
                }
        }
    }

    fun editTransaction(
        oldTx: TransactionItem,
        newTitle: String,
        newRawAmount: Double,
        newMoneda: String,
        newKind: TxKind,
        newCategory: String,
        isAntExpense: Boolean,
        newDateIso: String,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val effectiveDate = newDateIso.ifBlank { oldTx.dateIso }
        val currencyChanged = !ExactCurrencyMath.normalizeCurrencyLabel(oldTx.originalCurrency)
            .equals(ExactCurrencyMath.normalizeCurrencyLabel(newMoneda), ignoreCase = true)
        val appliedRate = if (!currencyChanged && effectiveDate == oldTx.dateIso && oldTx.frozenRate > 0.0) {
            oldTx.frozenRate
        } else {
            snap.resolveRateForCurrencyAndDate(newMoneda, effectiveDate, todayIso())
        }
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = newRawAmount.coerceAtLeast(0.01),
            monedaDetectada = newMoneda,
            tasaDelDia = appliedRate
        )
        val storedOrigCurrency = when (calc.monedaDetectada) {
            "VES" -> snap.settings.secondaryCurrency.ifBlank { "VES" }
            "USDT" -> "USDT"
            else -> "USD"
        }
        val updatedTx = oldTx.copy(
            title = newTitle.trim().ifBlank { oldTx.title },
            kind = newKind.name,
            amountPrimary = calc.montoUsd,
            montoUsd = calc.montoUsd,
            montoBs = calc.montoBs,
            tasaAplicada = calc.tasaAplicada,
            originalAmount = ExactCurrencyMath.roundMoney(newRawAmount.coerceAtLeast(0.01)),
            originalCurrency = storedOrigCurrency,
            exchangeRateUsed = calc.tasaAplicada,
            category = newCategory,
            antExpense = if (newKind == TxKind.EXPENSE) isAntExpense else false,
            evidenceImage = oldTx.evidenceImage,
            dateIso = effectiveDate
        )
        viewModelScope.launch {
            repository.editTransaction(currentUserId, oldTx, updatedTx)
                .onSuccess {
                    showToast("Movimiento actualizado", ToastKind.SUCCESS)
                    onComplete()
                }
                .onFailure {
                    showToast(it.localizedMessage ?: "No se pudo editar el movimiento", ToastKind.ERROR)
                }
        }
    }

    fun deleteTransaction(tx: TransactionItem) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, tx)
                .onSuccess {
                    evidenceDeleter?.invoke(tx.evidenceImage)
                    showToast("Movimiento eliminado", ToastKind.WARNING)
                }
                .onFailure { showToast(it.localizedMessage ?: "No se pudo eliminar", ToastKind.ERROR) }
        }
    }

    // --- Goals ---

    fun createGoal(
        title: String,
        targetPrimary: Double,
        targetDateIso: String,
        currency: String = "USD"
    ) {
        val cleanGoalCurrency = if (currency.equals("USDT", ignoreCase = true)) "USDT" else "USD"
        viewModelScope.launch {
            val hasPrimary = currentSnapshot().goals.any { it.primaryGoal }
            repository.addGoal(
                currentUserId,
                Goal(
                    userId = currentUserId,
                    title = title,
                    targetPrimary = targetPrimary.coerceAtLeast(1.0),
                    savedPrimary = 0.0,
                    currency = cleanGoalCurrency,
                    targetDateIso = targetDateIso.ifBlank { "2027-06-01" },
                    primaryGoal = !hasPrimary,
                    completed = false
                )
            ).onSuccess {
                soundPlayer.playIncome()
                showToast("Meta \"$title\" ($cleanGoalCurrency) agregada", ToastKind.SUCCESS)
            }.onFailure {
                showToast(it.localizedMessage ?: "Error al crear meta", ToastKind.ERROR)
            }
        }
    }

    fun contributeToGoal(
        goal: Goal,
        rawAmount: Double,
        monedaInput: String,
        fromAvailable: Boolean,
        conceptNote: String,
        onComplete: () -> Unit
    ) {
        if (rawAmount <= 0.0) return
        val snap = currentSnapshot()
        val settings = snap.settings
        val today = todayIso()
        val rate = snap.resolveRateForCurrencyAndDate(
            currency = monedaInput,
            dateIso = today,
            todayIso = today,
            vesFallbackCurrency = goal.effectiveCurrency
        )
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = rawAmount,
            monedaDetectada = monedaInput,
            tasaDelDia = rate
        )
        if (calc.montoUsd <= 0.0) return
        if (fromAvailable) {
            val available = ExactCurrencyMath.roundMoney(snap.availableTodayPrimary)
            if (available <= 0.0 || calc.montoUsd > available + 0.001) {
                showToast("Saldo disponible insuficiente", ToastKind.WARNING)
                return
            }
        }
        val origCurrency = when (calc.monedaDetectada) {
            "VES" -> settings.secondaryCurrency.ifBlank { "VES" }
            "USDT" -> "USDT"
            else -> "USD"
        }

        viewModelScope.launch {
            repository.contributeToGoal(
                userId = currentUserId,
                goal = goal,
                amountUsd = calc.montoUsd,
                amountBs = calc.montoBs,
                rateUsed = calc.tasaAplicada,
                originalAmount = rawAmount,
                originalCurrency = origCurrency,
                fromAvailable = fromAvailable,
                conceptNote = conceptNote,
                dateIso = today,
                hourOfDay = currentHour()
            ).onSuccess {
                val reachesComplete = goal.targetPrimary > 0.0 &&
                    (goal.savedPrimary + calc.montoUsd) >= (goal.targetPrimary - 0.01)
                if (reachesComplete) {
                    soundPlayer.playGoalComplete()
                } else {
                    soundPlayer.playIncome()
                }
                val formattedUnit = ExactCurrencyMath.formatUnit(calc.montoUsd, goal.effectiveCurrency)
                val msg = if (reachesComplete) {
                    "¡Meta \"${goal.title}\" completada!"
                } else if (fromAvailable) {
                    "Abonado $formattedUnit a \"${goal.title}\""
                } else {
                    "Ingreso de $formattedUnit abonado a \"${goal.title}\""
                }
                showToast(msg, ToastKind.SUCCESS)
                onComplete()
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Error al abonar", ToastKind.ERROR)
            }
        }
    }

    fun withdrawFromGoal(
        goal: Goal,
        rawAmount: Double,
        monedaInput: String,
        reason: String,
        transferToAvailable: Boolean,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val settings = snap.settings
        val today = todayIso()
        val rate = snap.resolveRateForCurrencyAndDate(
            currency = monedaInput,
            dateIso = today,
            todayIso = today,
            vesFallbackCurrency = goal.effectiveCurrency
        )
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = rawAmount,
            monedaDetectada = monedaInput,
            tasaDelDia = rate
        )
        if (calc.montoUsd <= 0.0 || calc.montoUsd > goal.savedPrimary + 0.01) {
            showToast("El monto excede lo ahorrado", ToastKind.WARNING)
            return
        }
        val origCurrency = when (calc.monedaDetectada) {
            "VES" -> settings.secondaryCurrency.ifBlank { "VES" }
            "USDT" -> "USDT"
            else -> "USD"
        }

        viewModelScope.launch {
            repository.withdrawFromGoal(
                userId = currentUserId,
                goal = goal,
                withdrawUsd = calc.montoUsd,
                withdrawBs = calc.montoBs,
                rateUsed = calc.tasaAplicada,
                originalAmount = rawAmount,
                originalCurrency = origCurrency,
                reason = reason,
                transferToAvailable = transferToAvailable,
                dateIso = today,
                hourOfDay = currentHour()
            ).onSuccess {
                soundPlayer.playExpense()
                val msg = if (transferToAvailable) {
                    "Retiro pasado a saldo disponible"
                } else {
                    "Gasto desde \"${goal.title}\" registrado"
                }
                showToast(msg, ToastKind.SUCCESS)
                onComplete()
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "No se pudo realizar el retiro", ToastKind.ERROR)
            }
        }
    }

    fun deleteGoal(goal: Goal) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goal)
                .onSuccess { showToast("Meta \"${goal.title}\" eliminada", ToastKind.WARNING) }
                .onFailure { showToast(it.localizedMessage ?: "No se pudo eliminar la meta", ToastKind.ERROR) }
        }
    }

    // --- Weekly AI Auditor ---

    fun runWeeklyAudit() {
        val snap = currentSnapshot()
        viewModelScope.launch {
            _auditAiState.value = AuditAiState.Loading
            try {
                val report = financeEngine.runWeeklyAudit(snap.transactions, snap.settings)
                _auditAiState.value = AuditAiState.Success(report)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audit failed", e)
                _auditAiState.value = AuditAiState.Error(
                    e.localizedMessage ?: "No se pudo completar el diagnóstico."
                )
            }
        }
    }

    fun acceptWeeklyMicroChallenge(report: WeeklyAuditReport) {
        val settings = currentSnapshot().settings
        viewModelScope.launch {
            repository.addChallenge(
                currentUserId,
                Challenge(
                    userId = currentUserId,
                    kind = ChallengeKind.WEEKLY_MICRO.name,
                    title = report.microChallengeTitle,
                    amountPrimary = report.estimatedWeeklySavingsPrimary,
                    originalCurrency = settings.primaryCurrency,
                    needLevel = NeedLevel.MEDIUM.name,
                    delayDays = 0L,
                    weeklyBudgetPercent = 0.0,
                    futureValuePrimary = report.estimatedWeeklySavingsPrimary * 52.0,
                    aiVerdict = report.microChallengeDescription,
                    status = ChallengeStatus.ACTIVE.name,
                    unlockAtMillis = System.currentTimeMillis() + 7L * 24L * 3600L * 1000L
                )
            ).onSuccess {
                soundPlayer.playIncome()
                showToast("Micro-reto semanal activado", ToastKind.SUCCESS)
            }.onFailure {
                showToast(it.localizedMessage ?: "Error al guardar micro-reto", ToastKind.ERROR)
            }
        }
    }
}
