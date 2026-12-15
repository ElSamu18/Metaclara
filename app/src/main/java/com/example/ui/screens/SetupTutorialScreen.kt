package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.LocalProfile
import com.example.data.model.RateOrigin
import com.example.data.remote.ExchangeRateService
import com.example.data.remote.FetchRatesResult
import com.example.ui.components.BrandLogo
import com.example.ui.components.BrandLogoVariant
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.VioletAccent
import com.example.util.ExactCurrencyMath
import java.util.Locale

private const val SETUP_STEPS_COUNT = 3

@Composable
fun SetupTutorialScreen(
    initialProfile: LocalProfile,
    onBackToWelcome: () -> Unit,
    canDismiss: Boolean = false,
    onDismiss: () -> Unit = {},
    onFinishSetup: (
        displayName: String,
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double,
        rateOrigin: RateOrigin,
        initialBalance: Double
    ) -> Unit
) {
    val ext = LocalExtendedColors.current
    val rateService = remember { ExchangeRateService() }
    var currentStep by rememberSaveable { mutableIntStateOf(0) }

    var nameText by rememberSaveable { mutableStateOf(initialProfile.displayName) }
    var primaryCurrency by rememberSaveable {
        mutableStateOf(initialProfile.preferredPrimaryCurrency.ifBlank { "USD" })
    }
    var autoRate by rememberSaveable {
        mutableDoubleStateOf(initialProfile.initialExchangeRate.coerceAtLeast(1.0))
    }
    var autoRateOrigin by rememberSaveable {
        mutableStateOf(RateOrigin.OFFLINE.name)
    }
    var dailyLimitText by rememberSaveable {
        mutableStateOf(
            String.format(Locale.US, "%.2f", initialProfile.initialDailyLimit.coerceAtLeast(1.0))
        )
    }
    var initialBalanceText by rememberSaveable {
        mutableStateOf(
            if (initialProfile.initialBalancePrimary > 0.0) {
                String.format(Locale.US, "%.2f", initialProfile.initialBalancePrimary)
            } else {
                ""
            }
        )
    }
    var goalTitleText by rememberSaveable {
        mutableStateOf(initialProfile.initialGoalTitle.ifBlank { "Fondo de emergencia" })
    }
    var goalTargetText by rememberSaveable {
        mutableStateOf(initialProfile.initialGoalTarget.coerceAtLeast(10.0).toInt().toString())
    }
    var stepError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(primaryCurrency) {
        when (val res = rateService.fetchExchangeRates(primaryCurrency)) {
            is FetchRatesResult.Success -> {
                autoRate = res.appliedRate
                autoRateOrigin = res.origin.name
            }
            is FetchRatesResult.Offline -> {
                autoRateOrigin = RateOrigin.OFFLINE.name
            }
        }
    }

    BackHandler {
        if (currentStep > 0) {
            stepError = null
            currentStep -= 1
        } else {
            onBackToWelcome()
        }
    }

    val progressFraction by animateFloatAsState(
        targetValue = (currentStep + 1) / SETUP_STEPS_COUNT.toFloat(),
        animationSpec = tween(300),
        label = "setup_progress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        ext.emeraldSoft.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top progress header ("Paso 1 de 3", "2 de 3", "3 de 3")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Configuración inicial · Paso ${currentStep + 1} de $SETUP_STEPS_COUNT",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("setup_step_indicator")
                    )

                    if (canDismiss) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("setup_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar tutorial",
                                tint = ext.textSecondary
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(ext.surfaceElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFraction)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("1. Tu perfil", "2. Límite diario", "3. Primera meta").forEachIndexed { idx, label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == currentStep) FontWeight.Bold else FontWeight.Medium,
                            color = if (idx <= currentStep) EmeraldPrimary else ext.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Step content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BrandLogo(
                    variant = BrandLogoVariant.FULL,
                    contentDescription = "Logo MetaClara - Ahorro Inteligente",
                    modifier = Modifier
                        .height(92.dp)
                        .fillMaxWidth()
                )

                AnimatedContent(targetState = currentStep, label = "setup_step_anim") { step ->
                    when (step) {
                        0 -> StepOneProfile(
                            nameText = nameText,
                            onNameChange = {
                                nameText = it
                                stepError = null
                            },
                            primaryCurrency = primaryCurrency,
                            onCurrencyChange = { primaryCurrency = it },
                            errorText = stepError
                        )

                        1 -> StepTwoDailyRules(
                            primaryCurrency = primaryCurrency,
                            autoRate = autoRate,
                            autoRateOrigin = RateOrigin.entries.firstOrNull { it.name == autoRateOrigin } ?: RateOrigin.OFFLINE,
                            dailyLimitText = dailyLimitText,
                            onDailyLimitChange = {
                                dailyLimitText = it
                                stepError = null
                            },
                            showInitialBalanceInput = !canDismiss,
                            initialBalanceText = initialBalanceText,
                            onInitialBalanceChange = {
                                initialBalanceText = it
                                stepError = null
                            },
                            errorText = stepError
                        )

                        else -> StepThreeFirstGoal(
                            primaryCurrency = primaryCurrency,
                            goalTitleText = goalTitleText,
                            onGoalTitleChange = {
                                goalTitleText = it
                                stepError = null
                            },
                            goalTargetText = goalTargetText,
                            onGoalTargetChange = {
                                goalTargetText = it
                                stepError = null
                            },
                            errorText = stepError
                        )
                    }
                }
            }

            // Bottom navigation buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        stepError = null
                        if (currentStep > 0) {
                            currentStep -= 1
                        } else {
                            onBackToWelcome()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("setup_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (currentStep == 0) "Bienvenida" else "Anterior")
                }

                Button(
                    onClick = {
                        when (currentStep) {
                            0 -> {
                                if (nameText.trim().isEmpty()) {
                                    stepError = "Escribe tu nombre o apodo para continuar."
                                } else {
                                    stepError = null
                                    currentStep = 1
                                }
                            }

                            1 -> {
                                val parsedLimit = parseFlexibleDecimal(dailyLimitText)
                                val hasBalanceInput = initialBalanceText.isNotBlank()
                                val parsedInitBalance = if (!canDismiss && hasBalanceInput) {
                                    parseFlexibleDecimal(initialBalanceText)
                                } else {
                                    0.0
                                }
                                if (parsedLimit == null || parsedLimit <= 0.0) {
                                    stepError = "Ingresa un límite máximo diario mayor que 0."
                                } else if (parsedInitBalance == null || parsedInitBalance < 0.0) {
                                    stepError = "Ingresa un saldo inicial válido (0 o mayor)."
                                } else {
                                    stepError = null
                                    currentStep = 2
                                }
                            }

                            else -> {
                                val cleanTitle = goalTitleText.trim()
                                val parsedTarget = parseFlexibleDecimal(goalTargetText)
                                val parsedLimit = parseFlexibleDecimal(dailyLimitText) ?: 40.0
                                val parsedInitBalance = if (!canDismiss && initialBalanceText.isNotBlank()) {
                                    (parseFlexibleDecimal(initialBalanceText) ?: 0.0).coerceAtLeast(0.0)
                                } else {
                                    initialProfile.initialBalancePrimary.coerceAtLeast(0.0)
                                }
                                val resolvedOrigin = RateOrigin.entries.firstOrNull { it.name == autoRateOrigin } ?: RateOrigin.OFFLINE
                                when {
                                    cleanTitle.isEmpty() -> {
                                        stepError = "Escribe qué meta quieres lograr."
                                    }
                                    parsedTarget == null || parsedTarget < 1.0 -> {
                                        stepError = "Ingresa un monto objetivo válido en $primaryCurrency."
                                    }
                                    else -> {
                                        stepError = null
                                        onFinishSetup(
                                            nameText.trim(),
                                            primaryCurrency,
                                            autoRate,
                                            parsedLimit,
                                            cleanTitle,
                                            parsedTarget,
                                            resolvedOrigin,
                                            parsedInitBalance
                                        )
                                    }
                                }
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .height(54.dp)
                        .minimumInteractiveComponentSize()
                        .testTag(if (currentStep < SETUP_STEPS_COUNT - 1) "setup_next_button" else "setup_finish_button")
                ) {
                    if (currentStep < SETUP_STEPS_COUNT - 1) {
                        Text(
                            text = "Siguiente",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Empezar a ahorrar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStepShell(
    icon: ImageVector,
    accent: Color,
    title: String,
    explanation: String,
    content: @Composable () -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(30.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyLarge,
            color = ext.textSecondary
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun StepOneProfile(
    nameText: String,
    onNameChange: (String) -> Unit,
    primaryCurrency: String,
    onCurrencyChange: (String) -> Unit,
    errorText: String?
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    SetupStepShell(
        icon = Icons.Rounded.Person,
        accent = EmeraldPrimary,
        title = "Tu perfil básico",
        explanation = "Todo se guarda 100% en tu dispositivo, sin cuentas externas ni correos. Solo dinos cómo llamarte y tu moneda principal."
    ) {
        OutlinedTextField(
            value = nameText,
            onValueChange = onNameChange,
            label = { Text("¿Cómo quieres que te llamemos?") },
            placeholder = { Text("Ej. Samuel, Ana...") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .testTag("setup_name_input")
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Moneda principal de referencia (secundaria: Bolívares VES)",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    "USD" to "Dólar (USD)",
                    "USDT" to "Tether (USDT)"
                ).forEach { (code, subtitle) ->
                    val selected = primaryCurrency == code
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) ext.emeraldSoft else ext.surfaceElevated,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) EmeraldPrimary else ext.cardBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onCurrencyChange(code) }
                            .testTag("setup_currency_${code.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Seleccionada",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralDanger
            )
        }
    }
}

@Composable
private fun StepTwoDailyRules(
    primaryCurrency: String,
    autoRate: Double,
    autoRateOrigin: RateOrigin,
    dailyLimitText: String,
    onDailyLimitChange: (String) -> Unit,
    showInitialBalanceInput: Boolean,
    initialBalanceText: String,
    onInitialBalanceChange: (String) -> Unit,
    errorText: String?
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val parsedLimit = parseFlexibleDecimal(dailyLimitText)

    SetupStepShell(
        icon = Icons.Rounded.CurrencyExchange,
        accent = SkyInfo,
        title = "Tu límite diario",
        explanation = "Define cuánto puedes gastar como máximo al día y, si deseas, tu saldo real inicial. La tasa se actualizará automáticamente y quedará congelada en cada movimiento."
    ) {
        OutlinedTextField(
            value = dailyLimitText,
            onValueChange = onDailyLimitChange,
            label = { Text("Límite máximo de gasto diario (en $primaryCurrency)") },
            placeholder = { Text("Ej. 40.00") },
            prefix = { Text("$") },
            suffix = { Text(primaryCurrency) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = if (showInitialBalanceInput) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .testTag("setup_daily_limit_input")
        )

        if (showInitialBalanceInput) {
            OutlinedTextField(
                value = initialBalanceText,
                onValueChange = onInitialBalanceChange,
                label = { Text("Saldo inicial disponible (opcional, en $primaryCurrency)") },
                placeholder = { Text("0.00") },
                prefix = { Text("$") },
                suffix = { Text(primaryCurrency) },
                supportingText = {
                    Text("Solo dinero real con el que ya cuentas hoy. Si empiezas en $0, déjalo vacío.")
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("setup_initial_balance_input")
            )
        }

        if (parsedLimit != null && parsedLimit > 0.0) {
            val showAutoEquiv = autoRateOrigin != RateOrigin.OFFLINE && autoRate > 0.0
            val limitInBs = ExactCurrencyMath.convertUsdToBs(parsedLimit, autoRate)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.emeraldSoft,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tu tope diario:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.US, "$%,.2f %s", parsedLimit, primaryCurrency),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }
                    if (showAutoEquiv) {
                        Text(
                            text = "≈ ${ExactCurrencyMath.formatBsVe(limitInBs)} · Tasa ${autoRateOrigin.badgeLabel} (${ExactCurrencyMath.formatRateVe(autoRate)} Bs.)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                }
            }
        }

        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralDanger
            )
        }
    }
}

@Composable
private fun StepThreeFirstGoal(
    primaryCurrency: String,
    goalTitleText: String,
    onGoalTitleChange: (String) -> Unit,
    goalTargetText: String,
    onGoalTargetChange: (String) -> Unit,
    errorText: String?
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    SetupStepShell(
        icon = Icons.Rounded.Flag,
        accent = VioletAccent,
        title = "Tu primera meta",
        explanation = "Tus metas siguen tu progreso en tiempo real. Puedes crear varias metas, abonar o disponer de ellas cuando lo necesites."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Ideas rápidas:",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Fondo de emergencia", "Reloj", "Teléfono").forEach { suggestion ->
                    FilterChip(
                        selected = goalTitleText.equals(suggestion, ignoreCase = true),
                        onClick = { onGoalTitleChange(suggestion) },
                        label = { Text(suggestion) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = goalTitleText,
            onValueChange = onGoalTitleChange,
            label = { Text("¿Qué quieres lograr?") },
            placeholder = { Text("Ej. Fondo de emergencia, reloj, teléfono") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .testTag("setup_goal_title_input")
        )

        OutlinedTextField(
            value = goalTargetText,
            onValueChange = onGoalTargetChange,
            label = { Text("Monto objetivo en $primaryCurrency") },
            placeholder = { Text("Ej. 500") },
            prefix = { Text("$") },
            suffix = { Text(primaryCurrency) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewOnFocus()
                .testTag("setup_goal_target_input")
        )

        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralDanger
            )
        }
    }
}

internal fun parseFlexibleDecimal(raw: String): Double? {
    val cleaned = raw.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null
    val normalized = when {
        cleaned.contains(',') && cleaned.contains('.') -> {
            if (cleaned.lastIndexOf(',') > cleaned.lastIndexOf('.')) {
                cleaned.replace(".", "").replace(',', '.')
            } else {
                cleaned.replace(",", "")
            }
        }
        cleaned.contains(',') -> cleaned.replace(',', '.')
        else -> cleaned
    }
    return normalized.toDoubleOrNull()
}
