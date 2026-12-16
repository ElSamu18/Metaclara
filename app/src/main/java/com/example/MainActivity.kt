package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.LocalFinanceEngine
import com.example.data.local.LocalProfileStore
import com.example.data.local.MetaClaraDatabase
import com.example.data.model.LocalProfile
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.remote.AppUpdateChecker
import com.example.data.remote.AppUpdateInfo
import com.example.data.repository.RoomFinanceRepository
import com.example.ui.components.BrandLogo
import com.example.ui.components.BrandLogoVariant
import com.example.ui.components.MainTab
import com.example.ui.components.MetaClaraBottomBar
import com.example.ui.components.MetaClaraHeader
import com.example.ui.modals.CaptureSheet
import com.example.ui.modals.EditTransactionSheet
import com.example.ui.modals.ExchangeRateSheet
import com.example.ui.modals.SupportTalentSheet
import com.example.ui.modals.UpdateAvailableModal
import com.example.ui.screens.AhorroScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ResumenScreen
import com.example.ui.screens.SetupTutorialScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MetaClaraTheme
import com.example.ui.theme.RatePillDarkBg
import com.example.ui.theme.RatePillText
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.ui.viewmodel.MetaClaraViewModel
import com.example.ui.viewmodel.StreamUiState
import com.example.util.AndroidSoundEffectsEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MetaClaraRoot()
        }
    }
}

@Composable
fun MetaClaraRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val profileStore = remember(context) { LocalProfileStore(context.applicationContext) }
    val profileState by profileStore.profileFlow.collectAsStateWithLifecycle(initialValue = null)
    val updateChecker = remember { AppUpdateChecker() }
    val updateCheckInFlight = remember { AtomicBoolean(false) }

    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var postponedVersions by remember { mutableStateOf<Set<String>>(emptySet()) }
    val latestPostponed by rememberUpdatedState(postponedVersions)

    DisposableEffect(lifecycleOwner, updateChecker) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && updateCheckInFlight.compareAndSet(false, true)) {
                scope.launch {
                    try {
                        val update = updateChecker.checkForUpdate(latestPostponed)
                        if (update != null && update.version !in latestPostponed) {
                            availableUpdate = update
                        }
                    } finally {
                        updateCheckInFlight.set(false)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var onboardingPage by rememberSaveable { mutableIntStateOf(0) } // 0 = Welcome, 1 = 3-Step Tutorial

    val profile = profileState
    if (profile == null) {
        MetaClaraTheme(darkTheme = true) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        BrandLogo(
                            variant = BrandLogoVariant.ICON,
                            contentDescription = "MetaClara",
                            modifier = Modifier.size(72.dp)
                        )
                        CircularProgressIndicator(
                            color = EmeraldPrimary,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }
        }
        return
    }

    if (!profile.onboardingCompletado) {
        MetaClaraTheme(darkTheme = true) {
            AnimatedContent(targetState = onboardingPage, label = "initial_onboarding") { page ->
                if (page == 0) {
                    WelcomeScreen(
                        onContinueToTutorial = { onboardingPage = 1 }
                    )
                } else {
                    SetupTutorialScreen(
                        initialProfile = profile,
                        onBackToWelcome = { onboardingPage = 0 },
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget, rateOrigin, initialBalance ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = profile.profileId,
                                    rateOrigin = rateOrigin,
                                    initialBalance = initialBalance
                                )
                            }
                        }
                    )
                }
            }
        }
    } else {
        key(profile.profileId) {
            MetaClaraAppShell(
                sessionKey = profile.profileId,
                localProfile = profile,
                profileStore = profileStore
            )
        }
    }

    val pendingUpdate = availableUpdate
    if (pendingUpdate != null && profile.onboardingCompletado) {
        MetaClaraTheme(darkTheme = true) {
            UpdateAvailableModal(
                updateInfo = pendingUpdate,
                onDownload = {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pendingUpdate.url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                },
                onPostpone = {
                    postponedVersions = postponedVersions + pendingUpdate.version
                    availableUpdate = null
                }
            )
        }
    }
}

@Composable
fun MetaClaraAppShell(
    sessionKey: String,
    localProfile: LocalProfile,
    profileStore: LocalProfileStore
) {
    val scope = rememberCoroutineScope()
    val soundPlayer = remember(sessionKey) {
        AndroidSoundEffectsEngine(initialEnabled = localProfile.soundsEnabled)
    }

    val viewModel: MetaClaraViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dao = MetaClaraDatabase.getInstance(app).metaClaraDao()
                val repo = RoomFinanceRepository(dao, localProfile)
                MetaClaraViewModel(
                    repository = repo,
                    financeEngine = LocalFinanceEngine(),
                    currentUserId = sessionKey,
                    profileStore = profileStore,
                    soundPlayer = soundPlayer
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val captureAiState by viewModel.captureAiState.collectAsStateWithLifecycle()
    val auditAiState by viewModel.auditAiState.collectAsStateWithLifecycle()
    val rateSyncState by viewModel.rateSyncState.collectAsStateWithLifecycle()
    val ratePillNotice by viewModel.ratePillNotice.collectAsStateWithLifecycle()
    val soundsEnabled by viewModel.soundsEnabled.collectAsStateWithLifecycle()

    LaunchedEffect(ratePillNotice?.id) {
        if (ratePillNotice != null) {
            delay(2000L)
            viewModel.clearRatePillNotice()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.INICIO) }
    var showCaptureSheet by rememberSaveable { mutableStateOf(false) }
    var initialCaptureKindName by rememberSaveable { mutableStateOf(TxKind.EXPENSE.name) }
    var editingTransactionId by rememberSaveable { mutableStateOf<String?>(null) }
    var showExchangeRateSheet by rememberSaveable { mutableStateOf(false) }
    var showSupportSheet by rememberSaveable { mutableStateOf(false) }
    var revisitingOnboarding by rememberSaveable { mutableStateOf(false) }
    var revisitPage by rememberSaveable { mutableIntStateOf(0) }

    if (currentTab != MainTab.INICIO && !revisitingOnboarding) {
        BackHandler {
            currentTab = MainTab.INICIO
        }
    }

    val loadedData: MetaClaraDashboardState? = (dashboardState as? StreamUiState.Success)?.data
    val darkTheme = loadedData?.settings?.darkTheme ?: true

    MetaClaraTheme(darkTheme = darkTheme) {
        if (revisitingOnboarding) {
            val prefillProfile = remember(localProfile, loadedData) {
                if (loadedData != null) {
                    localProfile.copy(
                        preferredPrimaryCurrency = loadedData.settings.primaryCurrency,
                        initialExchangeRate = loadedData.settings.exchangeRate,
                        initialDailyLimit = loadedData.settings.dailyLimitPrimary,
                        initialGoalTitle = loadedData.primaryGoal?.title ?: localProfile.initialGoalTitle,
                        initialGoalTarget = loadedData.primaryGoal?.targetPrimary ?: localProfile.initialGoalTarget
                    )
                } else {
                    localProfile
                }
            }
            AnimatedContent(targetState = revisitPage, label = "revisit_onboarding") { page ->
                if (page == 0) {
                    WelcomeScreen(
                        onContinueToTutorial = { revisitPage = 1 },
                        canDismiss = true,
                        onDismiss = { revisitingOnboarding = false }
                    )
                } else {
                    SetupTutorialScreen(
                        initialProfile = prefillProfile,
                        onBackToWelcome = { revisitPage = 0 },
                        canDismiss = true,
                        onDismiss = { revisitingOnboarding = false },
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget, rateOrigin, _ ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = localProfile.profileId,
                                    rateOrigin = rateOrigin,
                                    initialBalance = localProfile.initialBalancePrimary
                                )
                                viewModel.applyOnboardingUpdate(
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget
                                )
                                revisitingOnboarding = false
                            }
                        }
                    )
                }
            }
            return@MetaClaraTheme
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            ),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 84.dp)
                )
            },
            bottomBar = {
                if (loadedData != null) {
                    MetaClaraBottomBar(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (val uiState = dashboardState) {
                    is StreamUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = EmeraldPrimary)
                        }
                    }

                    is StreamUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "No pudimos cargar tus datos locales",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = uiState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = {
                                        revisitPage = 0
                                        revisitingOnboarding = true
                                    }) {
                                        Text("Ver guía inicial")
                                    }
                                }
                            }
                        }
                    }

                    is StreamUiState.Success -> {
                        val data = uiState.data
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                MetaClaraHeader(
                                    displayName = localProfile.displayName.ifBlank { viewModel.ownerDisplayName },
                                    settings = data.settings,
                                    rateSyncState = rateSyncState,
                                    showGreetingAndStreak = currentTab == MainTab.INICIO,
                                    onEditExchangeRate = { showExchangeRateSheet = true },
                                    onRefreshExchangeRate = { viewModel.refreshExchangeRatesManual() },
                                    onOpenSupport = { showSupportSheet = true },
                                    onToggleTheme = { viewModel.toggleTheme() }
                                )

                                when (currentTab) {
                                    MainTab.INICIO -> HomeScreen(
                                        state = data,
                                        onOpenCapture = {
                                            viewModel.resetCaptureState()
                                            initialCaptureKindName = TxKind.EXPENSE.name
                                            showCaptureSheet = true
                                        },
                                        onOpenSavingsTab = { currentTab = MainTab.AHORRO },
                                        onOpenAllMovements = { currentTab = MainTab.RESUMEN },
                                        onEditTransaction = { editingTransactionId = it.id },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                    )

                                    MainTab.AHORRO -> AhorroScreen(
                                        state = data,
                                        onCreateGoal = { title, target, date ->
                                            viewModel.createGoal(title, target, date)
                                        },
                                        onContributeGoal = { goal, rawAmount, monedaInput, fromAvailable, conceptNote, onDone ->
                                            viewModel.contributeToGoal(
                                                goal = goal,
                                                rawAmount = rawAmount,
                                                monedaInput = monedaInput,
                                                fromAvailable = fromAvailable,
                                                conceptNote = conceptNote,
                                                onComplete = onDone
                                            )
                                        },
                                        onWithdrawGoal = { goal, rawAmount, monedaInput, reason, transferToAvailable, onDone ->
                                            viewModel.withdrawFromGoal(
                                                goal = goal,
                                                rawAmount = rawAmount,
                                                monedaInput = monedaInput,
                                                reason = reason,
                                                transferToAvailable = transferToAvailable,
                                                onComplete = onDone
                                            )
                                        },
                                        onDeleteGoal = { goal ->
                                            viewModel.deleteGoal(goal)
                                        }
                                    )

                                    MainTab.RESUMEN -> ResumenScreen(
                                        state = data,
                                        auditState = auditAiState,
                                        soundsEnabled = soundsEnabled,
                                        onToggleSounds = { enabled -> viewModel.setSoundsEnabled(enabled) },
                                        onRunAudit = { viewModel.runWeeklyAudit() },
                                        onAcceptMicroChallenge = { report ->
                                            viewModel.acceptWeeklyMicroChallenge(report)
                                        },
                                        onEditTransaction = { editingTransactionId = it.id },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onOpenHelp = {
                                            revisitPage = 0
                                            revisitingOnboarding = true
                                        },
                                        onOpenSupport = { showSupportSheet = true },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = ratePillNotice != null,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { -it / 2 },
                                exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { -it / 2 },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 54.dp)
                                    .zIndex(50f)
                            ) {
                                val notice = ratePillNotice
                                if (notice != null) {
                                    val dotColor = if (notice.isOffline) AmberAlert else EmeraldPrimary
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = RatePillDarkBg.copy(alpha = 0.95f),
                                        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.40f)),
                                        shadowElevation = 8.dp,
                                        modifier = Modifier.testTag("rate_update_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Text(
                                                text = notice.text,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                                fontWeight = FontWeight.Medium,
                                                color = RatePillText,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showCaptureSheet) {
                            val resolvedInitialKind = TxKind.entries.firstOrNull {
                                it.name == initialCaptureKindName
                            } ?: TxKind.EXPENSE
                            CaptureSheet(
                                settings = data.settings,
                                captureState = captureAiState,
                                initialKind = resolvedInitialKind,
                                resolveRateForDate = { dateIso -> data.resolveRateForDate(dateIso) },
                                onAnalyzeText = { text, kind -> viewModel.analyzeNaturalText(text, kind) },
                                onAnalyzeVoiceText = { spoken, kind -> viewModel.analyzeVoiceText(spoken, kind) },
                                onAnalyzeImage = { bmp, kind -> viewModel.analyzeReceiptImage(bmp, kind) },
                                onConfirmAiItems = { items, source ->
                                    viewModel.saveConfirmedCaptureItems(items, source) {
                                        showCaptureSheet = false
                                    }
                                },
                                onSaveManual = { title, amt, curr, cat, isAnt, kind, dateIso ->
                                    viewModel.saveManualTransaction(
                                        title, amt, curr, cat, isAnt, kind, dateIso
                                    ) { showCaptureSheet = false }
                                },
                                onResetAiState = { viewModel.resetCaptureState() },
                                onDismiss = { showCaptureSheet = false }
                            )
                        }

                        val txToEdit = editingTransactionId?.let { editId ->
                            data.transactions.firstOrNull { it.id == editId }
                        }
                        if (txToEdit != null) {
                            EditTransactionSheet(
                                tx = txToEdit,
                                settings = data.settings,
                                resolveRateForDate = { dateIso -> data.resolveRateForDate(dateIso) },
                                onSaveEdit = { oldTx, newTitle, newAmt, newMoneda, newKind, newCat, isAnt, newDate ->
                                    viewModel.editTransaction(
                                        oldTx = oldTx,
                                        newTitle = newTitle,
                                        newRawAmount = newAmt,
                                        newMoneda = newMoneda,
                                        newKind = newKind,
                                        newCategory = newCat,
                                        isAntExpense = isAnt,
                                        newDateIso = newDate,
                                        onComplete = { editingTransactionId = null }
                                    )
                                },
                                onDismiss = { editingTransactionId = null }
                            )
                        }

                        if (showExchangeRateSheet) {
                            ExchangeRateSheet(
                                settings = data.settings,
                                rateSyncState = rateSyncState,
                                rateHistory = data.rateHistory,
                                onSwitchCurrency = { newCurr -> viewModel.switchPrimaryCurrency(newCurr) },
                                onRefreshAutoRate = { viewModel.refreshExchangeRatesManual() },
                                onSave = { pCurr, sCurr, rate, limit ->
                                    viewModel.saveExchangeAndBudgetSettings(pCurr, sCurr, rate, limit)
                                },
                                onDismiss = { showExchangeRateSheet = false }
                            )
                        }

                        if (showSupportSheet) {
                            SupportTalentSheet(
                                onDismiss = { showSupportSheet = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
