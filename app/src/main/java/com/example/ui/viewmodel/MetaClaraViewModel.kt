package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.LocalFinanceEngine
import com.example.data.model.Challenge
import com.example.data.model.ChallengeKind
import com.example.data.model.ChallengeStatus
import com.example.data.model.DailyRate
import com.example.data.model.Goal
import com.example.data.model.ImpulseAnalysisResult
import com.example.data.model.NeedLevel
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.data.model.WeeklyAuditReport
import com.example.data.repository.FinanceDataSource
import com.example.util.ExactCurrencyMath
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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

sealed interface ImpulseAiState {
    data object Idle : ImpulseAiState
    data object Loading : ImpulseAiState
    data class Success(val result: ImpulseAnalysisResult, val needLevel: NeedLevel) : ImpulseAiState
    data class Error(val message: String) : ImpulseAiState
}

sealed interface AuditAiState {
    data object Idle : AuditAiState
    data object Loading : AuditAiState
    data class Success(val report: WeeklyAuditReport) : AuditAiState
    data class Error(val message: String) : AuditAiState
}

data class MetaClaraDashboardState(
    val settings: UserSettings = UserSettings(),
    val pockets: List<Pocket> = emptyList(),
    val transactions: List<TransactionItem> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val challenges: List<Challenge> = emptyList(),
    val rateHistory: List<DailyRate> = emptyList()
) {
    val freePocket: Pocket?
        get() = pockets.firstOrNull { it.kindEnum == PocketKind.FREE } ?: pockets.firstOrNull()

    val availableTodayPrimary: Double
        get() = freePocket?.balancePrimary ?: 0.0

    val primaryGoal: Goal?
        get() = goals.firstOrNull { it.primaryGoal } ?: goals.firstOrNull()

    val totalBalancePrimary: Double
        get() = ExactCurrencyMath.sumAmounts(
            pockets.filter { it.kindEnum != PocketKind.RECEIVABLE }.map { it.balancePrimary }
        )

    val totalReceivablePrimary: Double
        get() = ExactCurrencyMath.sumAmounts(
            pockets.filter { it.kindEnum == PocketKind.RECEIVABLE && !it.settled }.map { it.balancePrimary }
        )

    fun needsDailyRatePrompt(todayIso: String): Boolean =
        settings.lastRateDate != todayIso

    fun yesterdayReferenceRate(todayIso: String): Double =
        rateHistory.firstOrNull { it.dateIso < todayIso && it.rate > 0.0 }?.rate
            ?: settings.exchangeRate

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
    private val currentUserId: String
) : ViewModel() {

    val ownerDisplayName: String get() = repository.ownerDisplayName

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _rewardCelebrationAmount = MutableStateFlow<Double?>(null)
    val rewardCelebrationAmount: StateFlow<Double?> = _rewardCelebrationAmount.asStateFlow()

    private val _captureAiState = MutableStateFlow<CaptureAiState>(CaptureAiState.Idle)
    val captureAiState: StateFlow<CaptureAiState> = _captureAiState.asStateFlow()

    private val _impulseAiState = MutableStateFlow<ImpulseAiState>(ImpulseAiState.Idle)
    val impulseAiState: StateFlow<ImpulseAiState> = _impulseAiState.asStateFlow()

    private val _auditAiState = MutableStateFlow<AuditAiState>(AuditAiState.Idle)
    val auditAiState: StateFlow<AuditAiState> = _auditAiState.asStateFlow()

    private val _extractedTagState = MutableStateFlow<Triple<String, Double, String>?>(null)
    val extractedTagState: StateFlow<Triple<String, Double, String>?> = _extractedTagState.asStateFlow()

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
        }
    }

    private fun currentSnapshot(): MetaClaraDashboardState {
        return (dashboardState.value as? StreamUiState.Success)?.data ?: MetaClaraDashboardState()
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentHour(): Long =
        Calendar.getInstance().get(Calendar.HOUR_OF_DAY).toLong()

    fun dismissRewardCelebration() {
        _rewardCelebrationAmount.value = null
    }

    fun resetCaptureState() {
        _captureAiState.value = CaptureAiState.Idle
    }

    fun resetImpulseState() {
        _impulseAiState.value = ImpulseAiState.Idle
        _extractedTagState.value = null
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

    fun saveTodayRate(newRate: Double) {
        val current = currentSnapshot().settings
        val today = todayIso()
        val safeRate = ExactCurrencyMath.roundRate(newRate)
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = current.primaryCurrency,
                secondaryCurrency = current.secondaryCurrency,
                exchangeRate = safeRate,
                lastRateDate = today,
                dailyLimitPrimary = current.dailyLimitPrimary,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onSuccess {
                repository.recordDailyRate(currentUserId, today, safeRate)
                _events.tryEmit("Tasa de hoy guardada: ${String.format(Locale.US, "%.2f", safeRate)} Bs.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "No se pudo guardar la tasa de hoy")
            }
        }
    }

    fun keepYesterdayRate() {
        val snap = currentSnapshot()
        val current = snap.settings
        val today = todayIso()
        val yesterdayRate = ExactCurrencyMath.roundRate(snap.yesterdayReferenceRate(today))
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = current.primaryCurrency,
                secondaryCurrency = current.secondaryCurrency,
                exchangeRate = yesterdayRate,
                lastRateDate = today,
                dailyLimitPrimary = current.dailyLimitPrimary,
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onSuccess {
                repository.recordDailyRate(currentUserId, today, yesterdayRate)
                _events.tryEmit("Se mantuvo la tasa: ${String.format(Locale.US, "%.2f", yesterdayRate)} Bs.")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "No se pudo actualizar la tasa")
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
        val today = todayIso()
        val safeRate = ExactCurrencyMath.roundRate(exchangeRate)
        viewModelScope.launch {
            repository.updateSettings(
                userId = currentUserId,
                primaryCurrency = primaryCurrency.uppercase().ifBlank { "USD" },
                secondaryCurrency = secondaryCurrency.uppercase().ifBlank { "VES" },
                exchangeRate = safeRate,
                lastRateDate = today,
                dailyLimitPrimary = ExactCurrencyMath.roundMoney(dailyLimitPrimary.coerceAtLeast(1.0)),
                darkTheme = current.darkTheme,
                streakDays = current.streakDays,
                lastStreakDate = current.lastStreakDate
            ).onSuccess {
                repository.recordDailyRate(currentUserId, today, safeRate)
                _events.tryEmit("Tasa y configuración actualizadas")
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
        editedItems: List<Pair<ParsedCaptureItem, Pocket>>,
        source: TxSource,
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        viewModelScope.launch {
            var anyAnt = false
            var anyFailure: String? = null
            editedItems.forEach { (item, pocket) ->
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
                    pocketId = pocket.id,
                    pocketName = pocket.name,
                    antExpense = item.isAntExpense,
                    source = source.name,
                    merchantRef = item.merchantRef,
                    dateIso = item.dateIso,
                    hourOfDay = currentHour()
                )
                repository.addTransactionAndAdjustPocket(currentUserId, tx, pocket).onFailure {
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
        pocket: Pocket,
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
                pocketId = pocket.id,
                pocketName = pocket.name,
                antExpense = isAntExpense,
                source = TxSource.MANUAL.name,
                dateIso = effectiveDate,
                hourOfDay = currentHour()
            )
            repository.addTransactionAndAdjustPocket(currentUserId, tx, pocket)
                .onSuccess {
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
        newPocket: Pocket,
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
        val oldPocket = snap.pockets.firstOrNull { it.id == oldTx.pocketId }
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
            pocketId = newPocket.id,
            pocketName = newPocket.name,
            antExpense = if (newKind == TxKind.EXPENSE) isAntExpense else false,
            dateIso = effectiveDate
        )
        viewModelScope.launch {
            repository.editTransaction(currentUserId, oldTx, updatedTx, oldPocket, newPocket)
                .onSuccess {
                    _events.tryEmit("Movimiento actualizado y saldos recalculados")
                    onComplete()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "No se pudo editar el movimiento")
                }
        }
    }

    fun deleteTransaction(tx: TransactionItem) {
        val snap = currentSnapshot()
        val pocket = snap.pockets.firstOrNull { it.id == tx.pocketId }
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, tx, pocket)
                .onSuccess { _events.tryEmit("Movimiento eliminado") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "No se pudo eliminar") }
        }
    }

    // --- Income Split ("Págate a ti mismo primero") ---

    fun distributeIncome(
        title: String,
        originalAmount: Double,
        currency: String,
        pocketPercentages: Map<String, Int>,
        dateIso: String = todayIso(),
        category: String = "Trabajo/Ventas",
        onComplete: () -> Unit
    ) {
        val snap = currentSnapshot()
        val effectiveDate = dateIso.ifBlank { todayIso() }
        val appliedRate = snap.resolveRateForDate(effectiveDate)
        val (totalPrimary, _, safeRate) = ExactCurrencyMath.freezeAmounts(
            originalAmount = originalAmount.coerceAtLeast(0.01),
            originalCurrency = currency,
            primaryCurrency = snap.settings.primaryCurrency,
            secondaryCurrency = snap.settings.secondaryCurrency,
            rateForDate = appliedRate
        )
        val allocations = snap.pockets
            .filter { it.kindEnum != PocketKind.RECEIVABLE }
            .mapNotNull { p ->
                val pct = pocketPercentages[p.id] ?: 0
                if (pct > 0) {
                    val share = ExactCurrencyMath.divide(
                        ExactCurrencyMath.multiply(totalPrimary, pct.toDouble()),
                        100.0
                    )
                    p to share
                } else null
            }

        viewModelScope.launch {
            repository.distributeIncome(
                userId = currentUserId,
                totalPrimary = totalPrimary,
                originalAmount = ExactCurrencyMath.roundMoney(originalAmount),
                originalCurrency = currency,
                exchangeRateUsed = safeRate,
                title = title.ifBlank { "Ingreso" },
                dateIso = effectiveDate,
                hourOfDay = currentHour(),
                allocations = allocations,
                category = category
            ).onSuccess {
                _events.tryEmit("Ingreso repartido (tasa ${String.format(Locale.US, "%.2f", safeRate)} Bs.)")
                onComplete()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "No se pudo repartir el ingreso")
            }
        }
    }

    // --- Pockets & Receivables ---

    fun createPocket(name: String, kind: PocketKind, percent: Long, initialBalance: Double, debtorName: String?) {
        viewModelScope.launch {
            val icon = when (kind) {
                PocketKind.SAVINGS -> "shield"
                PocketKind.FIXED -> "home"
                PocketKind.FREE -> "sparkles"
                PocketKind.RECEIVABLE -> "handshake"
            }
            val color = when (kind) {
                PocketKind.SAVINGS -> "emerald"
                PocketKind.FIXED -> "blue"
                PocketKind.FREE -> "amber"
                PocketKind.RECEIVABLE -> "violet"
            }
            repository.addPocket(
                currentUserId,
                Pocket(
                    userId = currentUserId,
                    name = name,
                    kind = kind.name,
                    allocationPercent = percent,
                    balancePrimary = initialBalance,
                    iconName = icon,
                    colorHex = color,
                    debtorName = debtorName
                )
            ).onSuccess {
                _events.tryEmit("Bolsillo \"$name\" creado")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "No se pudo crear el bolsillo")
            }
        }
    }

    fun settleReceivable(pocket: Pocket) {
        val snap = currentSnapshot()
        val target = snap.freePocket ?: snap.pockets.firstOrNull { it.kindEnum != PocketKind.RECEIVABLE }
        viewModelScope.launch {
            repository.settleReceivablePocket(
                userId = currentUserId,
                pocket = pocket,
                targetPocket = target,
                exchangeRateUsed = snap.settings.exchangeRate,
                primaryCurrency = snap.settings.primaryCurrency,
                dateIso = todayIso(),
                hourOfDay = currentHour()
            ).onSuccess {
                _events.tryEmit("Cobro registrado en ${target?.name ?: "tu cuenta"}")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Error al marcar como cobrado")
            }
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

    fun contributeToGoal(goal: Goal, amountPrimary: Double) {
        if (amountPrimary <= 0.0) return
        viewModelScope.launch {
            repository.contributeToGoal(currentUserId, goal, amountPrimary)
                .onSuccess { _events.tryEmit("¡Abono sumado a ${goal.title}!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Error al abonar") }
        }
    }

    // --- Anti-Impulse Simulator & 48h Cooling ---

    fun extractPriceTagFromPhoto(bitmap: Bitmap) {
        val defaultCurrency = currentSnapshot().settings.primaryCurrency
        viewModelScope.launch {
            _impulseAiState.value = ImpulseAiState.Loading
            try {
                val extracted = financeEngine.extractPriceTagFromImage(bitmap, defaultCurrency)
                _extractedTagState.value = extracted
                _impulseAiState.value = ImpulseAiState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Price tag OCR failed", e)
                _impulseAiState.value = ImpulseAiState.Error(
                    e.localizedMessage ?: "No pudimos leer la etiqueta."
                )
            }
        }
    }

    fun simulateImpulse(
        productName: String,
        priceInput: Double,
        currencyInput: String,
        needLevel: NeedLevel
    ) {
        val snap = currentSnapshot()
        val weeklyFreeBudget = (snap.settings.dailyLimitPrimary * 7.0).coerceAtLeast(50.0)
        viewModelScope.launch {
            _impulseAiState.value = ImpulseAiState.Loading
            try {
                val result = financeEngine.simulateImpulsePurchase(
                    productName = productName,
                    priceInput = priceInput,
                    currencyInput = currencyInput,
                    needLevel = needLevel,
                    primaryGoal = snap.primaryGoal,
                    freePocketBalancePrimary = snap.availableTodayPrimary,
                    weeklyFreeBudgetPrimary = weeklyFreeBudget,
                    settings = snap.settings
                )
                _impulseAiState.value = ImpulseAiState.Success(result, needLevel)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Impulse simulation failed", e)
                _impulseAiState.value = ImpulseAiState.Error(
                    e.localizedMessage ?: "Error al simular compra."
                )
            }
        }
    }

    fun startCoolingChallenge(
        result: ImpulseAnalysisResult,
        needLevel: NeedLevel,
        onSaved: () -> Unit
    ) {
        val settings = currentSnapshot().settings
        val fortyEightHoursMs = 48L * 60L * 60L * 1000L
        viewModelScope.launch {
            val challenge = Challenge(
                userId = currentUserId,
                kind = ChallengeKind.COOLING_48H.name,
                title = result.productName,
                amountPrimary = result.pricePrimary,
                originalCurrency = settings.primaryCurrency,
                needLevel = needLevel.name,
                delayDays = result.delayDays,
                weeklyBudgetPercent = result.weeklyBudgetPercent,
                futureValuePrimary = result.futureValuePrimary,
                aiVerdict = result.verdict,
                status = ChallengeStatus.WAITING.name,
                unlockAtMillis = System.currentTimeMillis() + fortyEightHoursMs
            )
            repository.addChallenge(currentUserId, challenge)
                .onSuccess {
                    _events.tryEmit("Enviado a Reto de Enfriamiento 48h")
                    resetImpulseState()
                    onSaved()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "No se pudo guardar el reto")
                }
        }
    }

    fun resolveCoolingChallenge(challenge: Challenge, skippedAndSaved: Boolean) {
        val snap = currentSnapshot()
        val newStatus = if (skippedAndSaved) ChallengeStatus.SKIPPED_SAVED else ChallengeStatus.BOUGHT
        viewModelScope.launch {
            repository.resolveCoolingChallenge(
                userId = currentUserId,
                challenge = challenge,
                newStatus = newStatus,
                primaryGoal = snap.primaryGoal
            ).onSuccess {
                if (skippedAndSaved) {
                    _rewardCelebrationAmount.value = challenge.amountPrimary
                } else {
                    _events.tryEmit("Registrado como comprado")
                }
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "No se pudo actualizar el reto")
            }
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
