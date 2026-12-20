package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LocalProfile
import com.example.data.model.RateOrigin
import com.example.data.remote.ExchangeRateService
import com.example.data.remote.FetchRatesResult
import com.example.ui.components.BrandLogo
import com.example.ui.components.BrandLogoVariant
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.UsdtTeal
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
    val bgColor = MaterialTheme.colorScheme.background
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
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "setup_progress"
    )

    val stepAccent = when (currentStep) {
        0 -> EmeraldPrimary
        1 -> SkyInfo
        else -> AmberAlert
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                // Top-center ambient emerald/teal aura matching WelcomeScreen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            EmeraldPrimary.copy(alpha = if (ext.isDark) 0.22f else 0.14f),
                            UsdtTeal.copy(alpha = if (ext.isDark) 0.08f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.16f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.16f)
                )

                // Subtle bottom-right depth accent matching WelcomeScreen
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            stepAccent.copy(alpha = if (ext.isDark) 0.10f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.88f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.88f)
                )

                // Architectural concentric rings framing the hero emblem
                val ringCenter = Offset(size.width * 0.5f, size.height * 0.16f)
                val ringAlpha = if (ext.isDark) 0.08f else 0.10f
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = ringAlpha),
                    radius = size.minDimension * 0.34f,
                    center = ringCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = ringAlpha * 0.6f),
                    radius = size.minDimension * 0.48f,
                    center = ringCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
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
            // Top Header Pill + Step Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.surfaceElevated.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary)
                            )
                            Text(
                                text = "Configuración · Paso ${currentStep + 1} de $SETUP_STEPS_COUNT",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("setup_step_indicator")
                            )
                        }
                    }

                    if (canDismiss) {
                        Surface(
                            shape = CircleShape,
                            color = ext.surfaceElevated.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("setup_close_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cerrar tutorial",
                                    tint = ext.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                }

                // Gradient progress track
                Surface(
                    shape = CircleShape,
                    color = ext.surfaceElevated.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(9.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(EmeraldPrimary, UsdtTeal, SkyInfo)
                                    )
                                )
                        )
                    }
                }

                // Compact step label pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "1. Perfil" to EmeraldPrimary,
                        "2. Límite diario" to SkyInfo,
                        "3. Primera meta" to AmberAlert
                    ).forEachIndexed { idx, (label, color) ->
                        val isActive = idx == currentStep
                        val isDone = idx < currentStep
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = when {
                                isActive -> color.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
                                isDone -> EmeraldPrimary.copy(alpha = 0.08f)
                                else -> Color.Transparent
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    isActive -> color.copy(alpha = 0.45f)
                                    isDone -> EmeraldPrimary.copy(alpha = 0.25f)
                                    else -> ext.cardBorder.copy(alpha = 0.6f)
                                }
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isActive || isDone) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isActive) color else EmeraldPrimary)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        isActive -> color
                                        isDone -> EmeraldPrimary
                                        else -> ext.textSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Scrollable Hero Logo + Active Step Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Framed Hero Logo Showcase matching WelcomeScreen
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ext.surfaceElevated.copy(alpha = if (ext.isDark) 0.72f else 0.90f),
                    border = BorderStroke(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                EmeraldPrimary.copy(alpha = 0.45f),
                                ext.cardBorder,
                                UsdtTeal.copy(alpha = 0.30f)
                            )
                        )
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BrandLogo(
                            variant = BrandLogoVariant.FULL,
                            contentDescription = "Logo MetaClara - Ahorro Inteligente",
                            modifier = Modifier
                                .height(64.dp)
                                .fillMaxWidth()
                        )
                    }
                }

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        (fadeIn(tween(220)) + slideInHorizontally(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            initialOffsetX = { if (forward) it / 5 else -it / 5 }
                        )) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(
                            animationSpec = tween(180),
                            targetOffsetX = { if (forward) -it / 6 else it / 6 }
                        ))
                    },
                    label = "setup_step_anim"
                ) { step ->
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

            // Bottom Privacy Notice + Navigation Buttons matching WelcomeScreen
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Puedes ajustar estos valores luego desde la app",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }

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
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.surfaceElevated.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("setup_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (currentStep == 0) "Bienvenida" else "Anterior",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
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
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 1.dp
                        ),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(56.dp)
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
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun setupTextFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = accent,
    unfocusedBorderColor = LocalExtendedColors.current.cardBorder,
    focusedLabelColor = accent,
    unfocusedLabelColor = LocalExtendedColors.current.textSecondary,
    cursorColor = accent,
    focusedContainerColor = LocalExtendedColors.current.surfaceElevated.copy(alpha = 0.7f),
    unfocusedContainerColor = LocalExtendedColors.current.surfaceElevated.copy(alpha = 0.42f)
)

@Composable
private fun SetupStepShell(
    icon: ImageVector,
    accent: Color,
    badge: String,
    title: String,
    explanation: String,
    content: @Composable () -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header row matching WelcomeFeatureCard styling
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.28f),
                                accent.copy(alpha = 0.10f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.0.sp
                    ),
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        // Gradient-bordered elevated card matching WelcomeScreen
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.40f),
                        ext.cardBorder
                    )
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                ext.surfaceElevated.copy(alpha = 0.96f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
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
        badge = "PASO 1 · PERFIL",
        title = "Tu perfil básico",
        explanation = "Todo se guarda 100% en tu dispositivo, sin cuentas externas ni correos. Solo dinos cómo llamarte y tu moneda principal."
    ) {
        OutlinedTextField(
            value = nameText,
            onValueChange = onNameChange,
            label = { Text("¿Cómo quieres que te llamemos?") },
            placeholder = { Text("Ej. Samuel, Ana...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = setupTextFieldColors(EmeraldPrimary),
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
                text = "MONEDA PRINCIPAL (secundaria: Bolívares Bs.)",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                fontWeight = FontWeight.Bold,
                color = ext.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    Triple("USD", "Dólar (USD)", EmeraldPrimary),
                    Triple("USDT", "Tether (USDT)", UsdtTeal)
                ).forEach { (code, subtitle, accent) ->
                    val selected = primaryCurrency == code
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) accent.copy(alpha = if (ext.isDark) 0.16f else 0.12f) else ext.surfaceElevated.copy(alpha = 0.65f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else ext.cardBorder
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
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) accent else ext.textSecondary.copy(alpha = 0.5f))
                                    )
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                                    )
                                }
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
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (errorText != null) {
            SetupErrorBanner(errorText = errorText)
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
        badge = "PASO 2 · LÍMITE Y SALDO",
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
            shape = RoundedCornerShape(14.dp),
            colors = setupTextFieldColors(SkyInfo),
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
                shape = RoundedCornerShape(14.dp),
                colors = setupTextFieldColors(SkyInfo),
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
                shape = RoundedCornerShape(16.dp),
                color = EmeraldPrimary.copy(alpha = if (ext.isDark) 0.14f else 0.10f),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary)
                            )
                            Text(
                                text = "Tu tope diario",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
            SetupErrorBanner(errorText = errorText)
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
        accent = AmberAlert,
        badge = "PASO 3 · PRIMERA META",
        title = "Tu primera meta",
        explanation = "Tus metas siguen tu progreso en tiempo real. Puedes crear varias metas, abonar o disponer de ellas cuando lo necesites."
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "IDEAS RÁPIDAS",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                fontWeight = FontWeight.Bold,
                color = ext.textSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Fondo de emergencia", "Reloj", "Teléfono").forEach { suggestion ->
                    val selected = goalTitleText.equals(suggestion, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) AmberAlert.copy(alpha = if (ext.isDark) 0.18f else 0.14f) else ext.surfaceElevated.copy(alpha = 0.68f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) AmberAlert.copy(alpha = 0.6f) else ext.cardBorder
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { onGoalTitleChange(suggestion) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AmberAlert)
                                )
                            }
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) AmberAlert else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = goalTitleText,
            onValueChange = onGoalTitleChange,
            label = { Text("¿Qué quieres lograr?") },
            placeholder = { Text("Ej. Fondo de emergencia, reloj, teléfono") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = setupTextFieldColors(AmberAlert),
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
            shape = RoundedCornerShape(14.dp),
            colors = setupTextFieldColors(AmberAlert),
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
            SetupErrorBanner(errorText = errorText)
        }
    }
}

@Composable
private fun SetupErrorBanner(errorText: String) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ext.coralSoft,
        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = errorText,
            style = MaterialTheme.typography.bodyMedium,
            color = CoralDanger,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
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
