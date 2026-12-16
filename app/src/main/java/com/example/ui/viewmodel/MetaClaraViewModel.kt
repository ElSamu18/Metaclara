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
import com.example.util.ExactCurrencyMath
import com.example.util.MetaClaraSoundPlayer
import com.example.util.NoOpSoundPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
        val source: TxSource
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
    val lastKnownUsdtRate: Double = 0.0
)

data class RatePillNotice(
    val id: Long = System.nanoTime(),
    val text: String,
    val isOffline: Boolean = false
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
}

class MetaClaraViewModel(
    private val repository: FinanceDataSource,
    private val financeEngine: LocalFinanceEngine,
    private val currentUserId: String,
    private val profileStore: LocalProfileStore? = null,
    private val exchangeRateService: ExchangeRateService = ExchangeRateService(),
    private val soundPlayer: MetaClaraSoundPlayer = NoOpSoundPlayer
) : ViewModel() {

    val ownerDisplayName: String get() = repository.ownerDisplayName

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _captureAiState = MutableStateFlow<CaptureAiState>(CaptureAiState.Idle)
    val captureAiState: StateFlow<CaptureAiState> = _captureAiState.asStateFlow()

    private val _auditAiState = MutableStateFlow<AuditAiState>(AuditAiState.Idle)
    val auditAiState: StateFlow<AuditAiState> = _auditAiState.asStateFlow()

    private val _rateSyncState = MutableStateFlow(RateSyncUiState())
    val rateSyncState: StateFlow<RateSyncUiState> = _rateSyncState.asStateFlow()

    private val _ratePillNotice = MutableStateFlow<RatePillNotice?>(null)
    val ratePillNotice: StateFlow<RatePillNotice?> = _ratePillNotice.asStateFlow()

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
                    lastKnownUsdtRate = cachedProfile.lastKnownUsdtRate
                )
            }
            val currentSettings = runCatching { repository.observeSettings(currentUserId).first() }.getOrNull()
            val currency = currentSettings?.primaryCurrency ?: cachedProfile?.preferredPrimaryCurrency ?: "USD"
            fetchExchangeRates(
                targetCurrency = currency,
                showPillOnSuccess = false,
                showOfflineFeedback = false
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
                _events.tryEmit("No se pudo cambiar el tema.")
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
            soundPlayer.playTap()
        }
    }

    fun clearRatePillNotice() {
        _ratePillNotice.value = null
    }

    fun refreshExchangeRatesManual() {
        soundPlayer.playTap()
        val currency = currentSnapshot().settings.primaryCurrency.ifBlank { "USD" }
        fetchExchangeRates(
            targetCurrency = currency,
            showPillOnSuccess = true,
            showOfflineFeedback = true
        )
    }

    fun switchPrimaryCurrency(newCurrency: String) {
        val cleanCurr = newCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        fetchExchangeRates(
            targetCurrency = cleanCurr,
            showPillOnSuccess = true,
            showOfflineFeedback = true
        )
    }

    fun fetchExchangeRates(
        targetCurrency: String? = null,
        showPillOnSuccess: Boolean = false,
        showOfflineFeedback: Boolean = false
    ) {
        val cleanCurr = (targetCurrency ?: currentSnapshot().settings.primaryCurrency)
            .uppercase()
            .let { if (it == "USDT") "USDT" else "USD" }

        viewModelScope.launch {
            _rateSyncState.value = _rateSyncState.value.copy(isRefreshing = true)
            val current = runCatching { repository.observeSettings(currentUserId).first() }
                .getOrNull() ?: currentSnapshot().settings
            val today = todayIso()

            when (val result = exchangeRateService.fetchExchangeRates(cleanCurr)) {
                is FetchRatesResult.Success -> {
                    val safeRate = ExactCurrencyMath.roundRate(result.appliedRate)
                    repository.updateSettings(
                        userId = currentUserId,
                        primaryCurrency = cleanCurr,
                        secondaryCurrency = current.secondaryCurrency.ifBlank { "VES" },
                        exchangeRate = safeRate,
                        lastRateDate = today,
                        dailyLimitPrimary = current.dailyLimitPrimary,
                        darkTheme = current.darkTheme,
                        streakDays = current.streakDays,
                        lastStreakDate = current.lastStreakDate
                    ).onSuccess {
                        // Record today's rate for new movements; past transactions keep their frozen amounts intact
                        repository.recordDailyRate(currentUserId, today, safeRate)
                    }

                    profileStore?.saveLastKnownRate(
                        activeRate = safeRate,
                        primaryCurrency = cleanCurr,
                        origin = result.origin,
                        officialRate = result.officialBcvRate,
                        parallelRate = result.parallelUsdtRate,
                        updatedAtMillis = result.fetchedAtMillis
                    )

                    val prevState = _rateSyncState.value
                    _rateSyncState.value = RateSyncUiState(
                        isRefreshing = false,
                        origin = result.origin,
                        lastUpdatedAtMillis = result.fetchedAtMillis,
                        lastKnownUsdRate = result.officialBcvRate ?: prevState.lastKnownUsdRate,
                        lastKnownUsdtRate = result.parallelUsdtRate ?: prevState.lastKnownUsdtRate
                    )

                    if (showPillOnSuccess) {
                        _ratePillNotice.value = RatePillNotice(
                            id = System.nanoTime(),
                            text = "Tasa al día: ${ExactCurrencyMath.formatRateVe(safeRate)} Bs.",
                            isOffline = false
                        )
                    }
                }

                is FetchRatesResult.Offline -> {
                    val cached = runCatching { profileStore?.profileFlow?.first() }.getOrNull()
                    val fallbackRate = when {
                        cleanCurr == "USDT" && (cached?.lastKnownUsdtRate ?: 0.0) > 0.0 -> cached!!.lastKnownUsdtRate
                        cleanCurr == "USD" && (cached?.lastKnownUsdRate ?: 0.0) > 0.0 -> cached!!.lastKnownUsdRate
                        (cached?.lastKnownRate ?: 0.0) > 0.0 -> cached!!.lastKnownRate
                        else -> current.exchangeRate
                    }.let { ExactCurrencyMath.roundRate(it) }

                    if (current.primaryCurrency != cleanCurr || abs(current.exchangeRate - fallbackRate) > 0.001) {
                        repository.updateSettings(
                            userId = currentUserId,
                            primaryCurrency = cleanCurr,
                            secondaryCurrency = current.secondaryCurrency.ifBlank { "VES" },
                            exchangeRate = fallbackRate,
                            lastRateDate = current.lastRateDate.ifBlank { today },
                            dailyLimitPrimary = current.dailyLimitPrimary,
                            darkTheme = current.darkTheme,
                            streakDays = current.streakDays,
                            lastStreakDate = current.lastStreakDate
                        )
                    }

                    _rateSyncState.value = _rateSyncState.value.copy(
                        isRefreshing = false,
                        origin = RateOrigin.OFFLINE,
                        lastUpdatedAtMillis = cached?.lastRateUpdatedAt ?: _rateSyncState.value.lastUpdatedAtMillis
                    )

                    if (showOfflineFeedback) {
                        _ratePillNotice.value = RatePillNotice(
                            id = System.nanoTime(),
                            text = "Sin conexión · ${ExactCurrencyMath.formatRateVe(fallbackRate)} Bs.",
                            isOffline = true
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
        dailyLimitPrimary: Double
    ) {
        val current = currentSnapshot().settings
        val cleanCurr = primaryCurrency.uppercase().let { if (it == "USDT") "USDT" else "USD" }
        val cleanSec = secondaryCurrency.uppercase().ifBlank { "VES" }
        val cleanLimit = ExactCurrencyMath.roundMoney(dailyLimitPrimary.coerceAtLeast(1.0))
        val today = todayIso()
        val safeRate = ExactCurrencyMath.roundRate(exchangeRate)
        val currencyChangedWithoutManualRate = cleanCurr != current.primaryCurrency &&
            abs(safeRate - ExactCurrencyMath.roundRate(current.exchangeRate)) < 0.01

        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = cleanCurr,
                secondaryCurrency = cleanSec,
                exchangeRate = safeRate,
                lastRateDate = today,
                dailyLimitPrimary = cleanLimit,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onSuccess {
                if (currencyChangedWithoutManualRate) {
                    fetchExchangeRates(
                        targetCurrency = cleanCurr,
                        showPillOnSuccess = true,
                        showOfflineFeedback = true
                    )
                } else {
                    val now = System.currentTimeMillis()
                    repository.recordDailyRate(currentUserId, today, safeRate)
                    profileStore?.saveLastKnownRate(
                        activeRate = safeRate,
                        primaryCurrency = cleanCurr,
                        origin = RateOrigin.MANUAL,
                        updatedAtMillis = now
                    )
                    _rateSyncState.value = _rateSyncState.value.copy(
                        isRefreshing = false,
                        origin = RateOrigin.MANUAL,
                        lastUpdatedAtMillis = now,
                        lastKnownUsdRate = if (cleanCurr == "USD") safeRate else _rateSyncState.value.lastKnownUsdRate,
                        lastKnownUsdtRate = if (cleanCurr == "USDT") safeRate else _rateSyncState.value.lastKnownUsdtRate
                    )
                    _events.tryEmit("Tasa manual guardada: ${ExactCurrencyMath.formatRateVe(safeRate)} Bs./$cleanCurr")
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Error al guardar configuración")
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
            _events.tryEmit("Configuración actualizada")
        }
    }

    // --- Local Multimodal Capture ---

    fun analyzeNaturalText(text: String, preferredKind: TxKind? = null) {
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
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.TEXT_AI)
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

    fun analyzeVoiceText(spokenText: String, preferredKind: TxKind? = null) {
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
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.VOICE_AI)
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

    fun analyzeReceiptImage(bitmap: Bitmap, preferredKind: TxKind? = null) {
        val snap = currentSnapshot()
        viewModelScope.launch {
            _captureAiState.value = CaptureAiState.Loading("Escaneando comprobante en el dispositivo...")
            try {
                val items = financeEngine.parseReceiptOrTransferImage(
                    bitmap = bitmap,
                    settings = snap.settings,
                    todayIso = todayIso(),
                    rateHistory = snap.rateHistory,
                    preferredKind = preferredKind
                )
                _captureAiState.value = CaptureAiState.ReadyToConfirm(items, TxSource.OCR_AI)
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

    fun saveConfirmedCaptureItems(
        editedItems: List<ParsedCaptureItem>,
        source: TxSource,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        viewModelScope.launch {
            var anyAnt = false
            var anyFailure: String? = null
            editedItems.forEach { item ->
                if (item.isAntExpense && item.kind == TxKind.EXPENSE) anyAnt = true
                val appliedRate = snap.resolveRateForDate(item.dateIso)
                val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
                    rawAmount = item.amount.coerceAtLeast(0.01),
                    monedaDetectada = item.monedaDetectada,
                    tasaDelDia = appliedRate
                )
                val frozenUsd = calc.montoUsd.coerceAtLeast(0.01)
                val frozenBs = calc.montoBs
                val tx = TransactionItem(
                    userId = currentUserId,
                    title = item.title,
                    kind = item.kind.name,
                    amountPrimary = frozenUsd,
                    montoUsd = frozenUsd,
                    montoBs = frozenBs,
                    tasaAplicada = calc.tasaAplicada,
                    originalAmount = ExactCurrencyMath.roundMoney(item.amount),
                    originalCurrency = if (calc.monedaDetectada == "VES") snap.settings.secondaryCurrency else item.currency,
                    exchangeRateUsed = calc.tasaAplicada,
                    category = item.category,
                    pocketId = "",
                    pocketName = "",
                    antExpense = item.isAntExpense,
                    source = source.name,
                    merchantRef = item.merchantRef,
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
                _events.tryEmit(anyFailure!!)
            } else {
                if (editedItems.isNotEmpty()) {
                    if (editedItems.all { it.kind == TxKind.INCOME }) {
                        soundPlayer.playIncome()
                    } else {
                        soundPlayer.playExpense()
                    }
                }
                _events.tryEmit("Movimiento(s) guardados")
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
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val effectiveDate = dateIso.ifBlank { todayIso() }
        val appliedRate = snap.resolveRateForDate(effectiveDate)
        val (frozenUsd, frozenBs, safeRate) = ExactCurrencyMath.freezeAmounts(
            originalAmount = amount.coerceAtLeast(0.01),
            originalCurrency = currency,
            primaryCurrency = snap.settings.primaryCurrency,
            secondaryCurrency = snap.settings.secondaryCurrency,
            rateForDate = appliedRate
        )
        viewModelScope.launch {
            val tx = TransactionItem(
                userId = currentUserId,
                title = title,
                kind = kind.name,
                amountPrimary = frozenUsd,
                montoUsd = frozenUsd,
                montoBs = frozenBs,
                tasaAplicada = safeRate,
                originalAmount = ExactCurrencyMath.roundMoney(amount.coerceAtLeast(0.01)),
                originalCurrency = currency,
                exchangeRateUsed = safeRate,
                category = category,
                pocketId = "",
                pocketName = "",
                antExpense = isAntExpense,
                source = TxSource.MANUAL.name,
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
                    _events.tryEmit("Registro guardado (tasa ${String.format(Locale.US, "%.2f", safeRate)} Bs.)")
                    onComplete()
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Error al guardar")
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
        val appliedRate = if (effectiveDate == oldTx.dateIso && oldTx.frozenRate > 0.0) {
            oldTx.frozenRate
        } else {
            snap.resolveRateForDate(effectiveDate)
        }
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = newRawAmount.coerceAtLeast(0.01),
            monedaDetectada = newMoneda,
            tasaDelDia = appliedRate
        )
        val updatedTx = oldTx.copy(
            title = newTitle.trim().ifBlank { oldTx.title },
            kind = newKind.name,
            amountPrimary = calc.montoUsd,
            montoUsd = calc.montoUsd,
            montoBs = calc.montoBs,
            tasaAplicada = calc.tasaAplicada,
            originalAmount = ExactCurrencyMath.roundMoney(newRawAmount.coerceAtLeast(0.01)),
            originalCurrency = if (calc.monedaDetectada == "VES") snap.settings.secondaryCurrency else snap.settings.primaryCurrency,
            exchangeRateUsed = calc.tasaAplicada,
            category = newCategory,
            antExpense = if (newKind == TxKind.EXPENSE) isAntExpense else false,
            dateIso = effectiveDate
        )
        viewModelScope.launch {
            repository.editTransaction(currentUserId, oldTx, updatedTx)
                .onSuccess {
                    _events.tryEmit("Movimiento actualizado y saldo recalculado")
                    onComplete()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "No se pudo editar el movimiento")
                }
        }
    }

    fun deleteTransaction(tx: TransactionItem) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, tx)
                .onSuccess { _events.tryEmit("Movimiento eliminado") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "No se pudo eliminar") }
        }
    }

    // --- Goals ---

    fun createGoal(title: String, targetPrimary: Double, targetDateIso: String) {
        viewModelScope.launch {
            val hasPrimary = currentSnapshot().goals.any { it.primaryGoal }
            repository.addGoal(
                currentUserId,
                Goal(
                    userId = currentUserId,
                    title = title,
                    targetPrimary = targetPrimary.coerceAtLeast(1.0),
                    savedPrimary = 0.0,
                    targetDateIso = targetDateIso.ifBlank { "2027-06-01" },
                    primaryGoal = !hasPrimary,
                    completed = false
                )
            ).onSuccess {
                _events.tryEmit("Meta \"$title\" agregada")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Error al crear meta")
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
        val rate = snap.resolveRateForDate(today)
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = rawAmount,
            monedaDetectada = monedaInput,
            tasaDelDia = rate
        )
        if (calc.montoUsd <= 0.0) return
        if (fromAvailable) {
            val available = ExactCurrencyMath.roundMoney(snap.availableTodayPrimary)
            if (available <= 0.0 || calc.montoUsd > available + 0.001) {
                _events.tryEmit(
                    "Saldo disponible insuficiente. Registra primero un ingreso o selecciona 'Es un ingreso nuevo directo a la meta'."
                )
                return
            }
        }
        val origCurrency = if (calc.monedaDetectada == "VES") settings.secondaryCurrency else settings.primaryCurrency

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
                val msg = if (fromAvailable) {
                    "Traspaso de ${ExactCurrencyMath.formatUsd(calc.montoUsd)} a \"${goal.title}\""
                } else {
                    "Ingreso directo de ${ExactCurrencyMath.formatUsd(calc.montoUsd)} abonado a \"${goal.title}\""
                }
                _events.tryEmit(msg)
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Error al abonar")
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
        val rate = snap.resolveRateForDate(today)
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = rawAmount,
            monedaDetectada = monedaInput,
            tasaDelDia = rate
        )
        if (calc.montoUsd <= 0.0 || calc.montoUsd > goal.savedPrimary + 0.01) {
            _events.tryEmit("El monto excede lo ahorrado en \"${goal.title}\".")
            return
        }
        val origCurrency = if (calc.monedaDetectada == "VES") settings.secondaryCurrency else settings.primaryCurrency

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
                    "Retiro pasado a tu saldo disponible"
                } else {
                    "Gasto directo registrado desde \"${goal.title}\""
                }
                _events.tryEmit(msg)
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "No se pudo realizar el retiro")
            }
        }
    }

    fun deleteGoal(goal: Goal) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goal)
                .onSuccess { _events.tryEmit("Meta \"${goal.title}\" eliminada") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "No se pudo eliminar la meta") }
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
                _events.tryEmit("Micro-reto semanal activado")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Error al guardar micro-reto")
            }
        }
    }
}
