package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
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
import com.example.data.repository.RoomFinanceRepository
import com.example.ui.components.BrandLogo
import com.example.ui.components.BrandLogoVariant
import com.example.ui.components.MainTab
import com.example.ui.components.MetaClaraBottomBar
import com.example.ui.components.MetaClaraHeader
import com.example.ui.modals.CaptureSheet
import com.example.ui.modals.EditTransactionSheet
import com.example.ui.modals.ExchangeRateSheet
import com.example.ui.modals.ImpulseSimulatorSheet
import com.example.ui.modals.IncomeSplitSheet
import com.example.ui.modals.SupportTalentSheet
import com.example.ui.screens.AhorroScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ResumenScreen
import com.example.ui.screens.SetupTutorialScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MetaClaraTheme
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.ui.viewmodel.MetaClaraViewModel
import com.example.ui.viewmodel.StreamUiState
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    val profileStore = remember(context) { LocalProfileStore(context.applicationContext) }
    val profileState by profileStore.profileFlow.collectAsStateWithLifecycle(initialValue = null)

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
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget, rateOrigin ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = profile.profileId,
                                    rateOrigin = rateOrigin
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
}

@Composable
fun MetaClaraAppShell(
    sessionKey: String,
    localProfile: LocalProfile,
    profileStore: LocalProfileStore
) {
    val scope = rememberCoroutineScope()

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
                    profileStore = profileStore
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val captureAiState by viewModel.captureAiState.collectAsStateWithLifecycle()
    val impulseAiState by viewModel.impulseAiState.collectAsStateWithLifecycle()
    val auditAiState by viewModel.auditAiState.collectAsStateWithLifecycle()
    val extractedTag by viewModel.extractedTagState.collectAsStateWithLifecycle()
    val rewardCelebration by viewModel.rewardCelebrationAmount.collectAsStateWithLifecycle()
    val rateSyncState by viewModel.rateSyncState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.INICIO) }
    var showCaptureSheet by remember { mutableStateOf(false) }
    var initialCaptureKind by remember { mutableStateOf(TxKind.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<TransactionItem?>(null) }
    var showSimulatorSheet by remember { mutableStateOf(false) }
    var showIncomeSplitSheet by remember { mutableStateOf(false) }
    var showExchangeRateSheet by remember { mutableStateOf(false) }
    var showSupportSheet by remember { mutableStateOf(false) }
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
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget, rateOrigin ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = localProfile.profileId,
                                    rateOrigin = rateOrigin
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
                                        initialCaptureKind = TxKind.EXPENSE
                                        showCaptureSheet = true
                                    },
                                    onOpenSimulator = {
                                        viewModel.resetImpulseState()
                                        showSimulatorSheet = true
                                    },
                                    onOpenSavingsTab = { currentTab = MainTab.AHORRO },
                                    onOpenAllMovements = { currentTab = MainTab.RESUMEN },
                                    onEditTransaction = { editingTransaction = it },
                                    onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                )

                                MainTab.AHORRO -> AhorroScreen(
                                    state = data,
                                    rewardCelebrationAmount = rewardCelebration,
                                    onDismissReward = { viewModel.dismissRewardCelebration() },
                                    onCreateGoal = { title, target, date ->
                                        viewModel.createGoal(title, target, date)
                                    },
                                    onContributeGoal = { goal, amt ->
                                        viewModel.contributeToGoal(goal, amt)
                                    },
                                    onDeleteGoal = { goal ->
                                        viewModel.deleteGoal(goal)
                                    },
                                    onOpenIncomeSplit = { showIncomeSplitSheet = true },
                                    onCreatePocket = { name, kind, pct, bal, debtor ->
                                        viewModel.createPocket(name, kind, pct, bal, debtor)
                                    },
                                    onSettleReceivable = { viewModel.settleReceivable(it) },
                                    onOpenSimulator = {
                                        viewModel.resetImpulseState()
                                        showSimulatorSheet = true
                                    },
                                    onResolveCoolingChallenge = { chal, skipped ->
                                        viewModel.resolveCoolingChallenge(chal, skipped)
                                    }
                                )

                                MainTab.RESUMEN -> ResumenScreen(
                                    state = data,
                                    auditState = auditAiState,
                                    onRunAudit = { viewModel.runWeeklyAudit() },
                                    onAcceptMicroChallenge = { report ->
                                        viewModel.acceptWeeklyMicroChallenge(report)
                                    },
                                    onEditTransaction = { editingTransaction = it },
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

                        if (showCaptureSheet) {
                            CaptureSheet(
                                settings = data.settings,
                                pockets = data.pockets,
                                captureState = captureAiState,
                                initialKind = initialCaptureKind,
                                resolveRateForDate = { dateIso -> data.resolveRateForDate(dateIso) },
                                onAnalyzeText = { text, kind -> viewModel.analyzeNaturalText(text, kind) },
                                onAnalyzeVoiceText = { spoken, kind -> viewModel.analyzeVoiceText(spoken, kind) },
                                onAnalyzeImage = { bmp, kind -> viewModel.analyzeReceiptImage(bmp, kind) },
                                onConfirmAiItems = { items, source ->
                                    viewModel.saveConfirmedCaptureItems(items, source) {
                                        showCaptureSheet = false
                                    }
                                },
                                onSaveManual = { title, amt, curr, cat, pocket, isAnt, kind, dateIso ->
                                    viewModel.saveManualTransaction(
                                        title, amt, curr, cat, pocket, isAnt, kind, dateIso
                                    ) { showCaptureSheet = false }
                                },
                                onDistributeIncome = { title, amt, curr, pcts, dateIso, cat ->
                                    viewModel.distributeIncome(title, amt, curr, pcts, dateIso, cat) {
                                        showCaptureSheet = false
                                    }
                                },
                                onResetAiState = { viewModel.resetCaptureState() },
                                onDismiss = { showCaptureSheet = false }
                            )
                        }

                        val txToEdit = editingTransaction
                        if (txToEdit != null) {
                            EditTransactionSheet(
                                tx = txToEdit,
                                settings = data.settings,
                                pockets = data.pockets,
                                resolveRateForDate = { dateIso -> data.resolveRateForDate(dateIso) },
                                onSaveEdit = { oldTx, newTitle, newAmt, newMoneda, newKind, newCat, newPocket, isAnt, newDate ->
                                    viewModel.editTransaction(
                                        oldTx = oldTx,
                                        newTitle = newTitle,
                                        newRawAmount = newAmt,
                                        newMoneda = newMoneda,
                                        newKind = newKind,
                                        newCategory = newCat,
                                        newPocket = newPocket,
                                        isAntExpense = isAnt,
                                        newDateIso = newDate,
                                        onComplete = { editingTransaction = null }
                                    )
                                },
                                onDismiss = { editingTransaction = null }
                            )
                        }

                        if (showSimulatorSheet) {
                            ImpulseSimulatorSheet(
                                settings = data.settings,
                                impulseState = impulseAiState,
                                extractedTag = extractedTag,
                                onScanTagPhoto = { viewModel.extractPriceTagFromPhoto(it) },
                                onSimulate = { name, price, curr, need ->
                                    viewModel.simulateImpulse(name, price, curr, need)
                                },
                                onStartCooling48h = { res, need ->
                                    viewModel.startCoolingChallenge(res, need) {
                                        showSimulatorSheet = false
                                        currentTab = MainTab.AHORRO
                                    }
                                },
                                onDismiss = { showSimulatorSheet = false }
                            )
                        }

                        if (showIncomeSplitSheet) {
                            IncomeSplitSheet(
                                settings = data.settings,
                                pockets = data.pockets,
                                resolveRateForDate = { dateIso -> data.resolveRateForDate(dateIso) },
                                onConfirmSplit = { title, amt, curr, pcts, dateIso ->
                                    viewModel.distributeIncome(title, amt, curr, pcts, dateIso) {
                                        showIncomeSplitSheet = false
                                    }
                                },
                                onDismiss = { showIncomeSplitSheet = false }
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
