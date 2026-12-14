package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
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
import com.example.ui.components.MainTab
import com.example.ui.components.MetaClaraBottomBar
import com.example.ui.components.MetaClaraHeader
import com.example.ui.modals.CaptureSheet
import com.example.ui.modals.DailyRatePromptDialog
import com.example.ui.modals.EditTransactionSheet
import com.example.ui.modals.ExchangeRateSheet
import com.example.ui.modals.ImpulseSimulatorSheet
import com.example.ui.modals.IncomeSplitSheet
import com.example.ui.screens.AuditorScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovementsScreen
import com.example.ui.screens.PocketsScreen
import com.example.ui.screens.SetupTutorialScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.MetaClaraTheme
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.ui.viewmodel.MetaClaraViewModel
import com.example.ui.viewmodel.StreamUiState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                    CircularProgressIndicator(color = EmeraldPrimary)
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
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = profile.profileId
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
                    currentUserId = sessionKey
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

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.INICIO) }
    var showMovementsScreen by rememberSaveable { mutableStateOf(false) }
    var showCaptureSheet by remember { mutableStateOf(false) }
    var initialCaptureKind by remember { mutableStateOf(TxKind.EXPENSE) }
    var editingTransaction by remember { mutableStateOf<TransactionItem?>(null) }
    var showSimulatorSheet by remember { mutableStateOf(false) }
    var showIncomeSplitSheet by remember { mutableStateOf(false) }
    var showExchangeRateSheet by remember { mutableStateOf(false) }
    var revisitingOnboarding by rememberSaveable { mutableStateOf(false) }
    var revisitPage by rememberSaveable { mutableIntStateOf(0) }
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    if (currentTab != MainTab.INICIO && !revisitingOnboarding && !showMovementsScreen) {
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
                        onFinishSetup = { name, primaryCurr, rate, dailyLimit, goalTitle, goalTarget ->
                            scope.launch {
                                profileStore.completeOnboarding(
                                    displayName = name,
                                    primaryCurrency = primaryCurr,
                                    exchangeRate = rate,
                                    dailyLimit = dailyLimit,
                                    goalTitle = goalTitle,
                                    goalTarget = goalTarget,
                                    existingProfileId = localProfile.profileId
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
                if (loadedData != null && !showMovementsScreen) {
                    MetaClaraBottomBar(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it },
                        onQuickCaptureClick = {
                            viewModel.resetCaptureState()
                            initialCaptureKind = TxKind.EXPENSE
                            showCaptureSheet = true
                        }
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
                                onEditExchangeRate = { showExchangeRateSheet = true },
                                onToggleTheme = { viewModel.toggleTheme() },
                                onOpenHelp = {
                                    revisitPage = 0
                                    revisitingOnboarding = true
                                }
                            )

                            if (showMovementsScreen) {
                                MovementsScreen(
                                    state = data,
                                    onBack = { showMovementsScreen = false },
                                    onEditTransaction = { editingTransaction = it },
                                    onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                )
                            } else {
                                when (currentTab) {
                                    MainTab.INICIO -> HomeScreen(
                                        state = data,
                                        onOpenCaptureExpense = {
                                            viewModel.resetCaptureState()
                                            initialCaptureKind = TxKind.EXPENSE
                                            showCaptureSheet = true
                                        },
                                        onOpenCaptureIncome = {
                                            viewModel.resetCaptureState()
                                            initialCaptureKind = TxKind.INCOME
                                            showCaptureSheet = true
                                        },
                                        onOpenSimulator = {
                                            viewModel.resetImpulseState()
                                            showSimulatorSheet = true
                                        },
                                        onOpenGoalsTab = { currentTab = MainTab.METAS },
                                        onOpenAllMovements = { showMovementsScreen = true },
                                        onEditTransaction = { editingTransaction = it },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) }
                                    )

                                    MainTab.BOLSILLOS -> PocketsScreen(
                                        state = data,
                                        onOpenIncomeSplit = { showIncomeSplitSheet = true },
                                        onCreatePocket = { name, kind, pct, bal, debtor ->
                                            viewModel.createPocket(name, kind, pct, bal, debtor)
                                        },
                                        onSettleReceivable = { viewModel.settleReceivable(it) }
                                    )

                                    MainTab.METAS -> GoalsScreen(
                                        state = data,
                                        rewardCelebrationAmount = rewardCelebration,
                                        onDismissReward = { viewModel.dismissRewardCelebration() },
                                        onCreateGoal = { title, target, date ->
                                            viewModel.createGoal(title, target, date)
                                        },
                                        onContributeGoal = { goal, amt ->
                                            viewModel.contributeToGoal(goal, amt)
                                        },
                                        onOpenSimulator = {
                                            viewModel.resetImpulseState()
                                            showSimulatorSheet = true
                                        },
                                        onResolveCoolingChallenge = { chal, skipped ->
                                            viewModel.resolveCoolingChallenge(chal, skipped)
                                        }
                                    )

                                    MainTab.AUDITOR -> AuditorScreen(
                                        state = data,
                                        auditState = auditAiState,
                                        onRunAudit = { viewModel.runWeeklyAudit() },
                                        onAcceptMicroChallenge = { report ->
                                            viewModel.acceptWeeklyMicroChallenge(report)
                                        },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )
                                }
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
                                        currentTab = MainTab.METAS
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
                                rateHistory = data.rateHistory,
                                onSave = { pCurr, sCurr, rate, limit ->
                                    viewModel.saveExchangeAndBudgetSettings(pCurr, sCurr, rate, limit)
                                },
                                onDismiss = { showExchangeRateSheet = false }
                            )
                        }

                        if (data.needsDailyRatePrompt(todayIso) && !showExchangeRateSheet) {
                            DailyRatePromptDialog(
                                primaryCurrency = data.settings.primaryCurrency,
                                yesterdayRate = data.yesterdayReferenceRate(todayIso),
                                lastRateDate = data.settings.lastRateDate,
                                onSaveTodayRate = { newRate -> viewModel.saveTodayRate(newRate) },
                                onKeepYesterdayRate = { viewModel.keepYesterdayRate() }
                            )
                        }
                    }
                }
            }
        }
    }
}
