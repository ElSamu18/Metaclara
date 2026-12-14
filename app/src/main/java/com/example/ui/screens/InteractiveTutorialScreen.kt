package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.NeedLevel
import com.example.ui.components.AnimatedEmeraldProgressBar
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.VioletAccent
import java.util.Locale

private const val TOTAL_STEPS = 6

@Composable
fun InteractiveTutorialScreen(
    onFinishTutorial: () -> Unit
) {
    val ext = LocalExtendedColors.current
    var currentStep by remember { mutableIntStateOf(0) }

    if (currentStep > 0) {
        BackHandler {
            currentStep -= 1
        }
    }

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
            // Top bar: step indicator + skip
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Guía rápida · Paso ${currentStep + 1} de $TOTAL_STEPS",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = onFinishTutorial,
                        modifier = Modifier.testTag("tutorial_skip_button")
                    ) {
                        Text("Saltar tutorial", color = ext.textSecondary)
                    }
                }

                // Segmented progress bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(TOTAL_STEPS) { idx ->
                        val active = idx <= currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) EmeraldPrimary else ext.surfaceElevated
                                )
                        )
                    }
                }
            }

            // Interactive step body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(targetState = currentStep, label = "tutorial_step") { step ->
                    when (step) {
                        0 -> StepCurrencyAndHome()
                        1 -> StepPocketsAndIncomeSplit()
                        2 -> StepQuickCapture()
                        3 -> StepImpulseSimulator()
                        4 -> StepGoalsAndStreak()
                        else -> StepAuditorAndExport()
                    }
                }
            }

            // Bottom navigation buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = { currentStep -= 1 },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("tutorial_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Anterior")
                    }
                }

                Button(
                    onClick = {
                        if (currentStep < TOTAL_STEPS - 1) {
                            currentStep += 1
                        } else {
                            onFinishTutorial()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(if (currentStep > 0) 1.4f else 1f)
                        .height(52.dp)
                        .testTag("tutorial_next_button")
                ) {
                    Text(
                        text = if (currentStep < TOTAL_STEPS - 1) "Siguiente" else "Crear mi registro",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialStepContainer(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    description: String,
    interactiveContent: @Composable () -> Unit
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(32.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            color = ext.textSecondary
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PRUEBA INTERACTIVA",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold
                )
                interactiveContent()
            }
        }
    }
}

@Composable
private fun StepCurrencyAndHome() {
    val ext = LocalExtendedColors.current
    var sampleUsd by remember { mutableDoubleStateOf(10.0) }
    val rate = 48.50
    val convertedVes = sampleUsd * rate

    TutorialStepContainer(
        icon = Icons.Rounded.CurrencyExchange,
        iconTint = EmeraldPrimary,
        title = "Inicio y Doble Moneda (USD / VES)",
        description = "En la pantalla Inicio ves cuánto dinero libre tienes hoy, tu límite diario y la tasa de cambio activa en Dólares (USD o USDT) y Bolívares (VES), editable con un toque desde el encabezado."
    ) {
        Text(
            text = "Toca un monto para ver la conversión automática (Tasa: $rate Bs./USD):",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10.0, 25.0, 50.0).forEach { amt ->
                FilterChip(
                    selected = sampleUsd == amt,
                    onClick = { sampleUsd = amt },
                    label = { Text("$${amt.toInt()}") }
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.surfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "$%.2f USD", sampleUsd),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "Bs. %,.2f", convertedVes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EmeraldPrimary
                )
            }
        }
    }
}

@Composable
private fun StepPocketsAndIncomeSplit() {
    val ext = LocalExtendedColors.current
    var splitApplied by remember { mutableStateOf(false) }

    TutorialStepContainer(
        icon = Icons.Rounded.AccountBalanceWallet,
        iconTint = SkyInfo,
        title = "Bolsillos y Reparto Automático",
        description = "Organiza tu dinero en Ahorro Intocable, Gastos Fijos, Fondo Libre y una sección Por Cobrar para préstamos a amigos. Al recibir un ingreso, repártelo en segundos con porcentajes automáticos."
    ) {
        Button(
            onClick = { splitApplied = !splitApplied },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (splitApplied) ext.emeraldSoft else EmeraldPrimary,
                contentColor = if (splitApplied) EmeraldPrimary else Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (splitApplied) "Ingreso de $100 repartido ✓" else "Simular reparto de $100",
                fontWeight = FontWeight.Bold
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DemoSplitRow("Ahorro Intocable (20%)", if (splitApplied) "+$20.00" else "$0.00", EmeraldPrimary)
            DemoSplitRow("Gastos Fijos (50%)", if (splitApplied) "+$50.00" else "$0.00", SkyInfo)
            DemoSplitRow("Fondo Libre (30%)", if (splitApplied) "+$30.00" else "$0.00", AmberAlert)
        }
    }
}

@Composable
private fun DemoSplitRow(label: String, value: String, color: Color) {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ext.surfaceElevated)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun StepQuickCapture() {
    val ext = LocalExtendedColors.current
    var extracted by remember { mutableStateOf(false) }

    TutorialStepContainer(
        icon = Icons.Rounded.AddCircle,
        iconTint = EmeraldPrimary,
        title = "Botón Central + (Texto, Voz y Escáner)",
        description = "Desde el botón + inferior puedes registrar varios gastos escribiendo una frase natural, dictando por voz, escaneando un recibo/captura con OCR o ingresándolo manualmente."
    ) {
        Text(
            text = "\"Gasté 8.50 en almuerzo y 2 en café\"",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        OutlinedButton(
            onClick = { extracted = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (extracted) "Desglose listo (2 movimientos)" else "Probar desglose automático")
        }
        if (extracted) {
            DemoSplitRow("Almuerzo · Comida", "-$8.50", MaterialTheme.colorScheme.onSurface)
            DemoSplitRow("Café · Gasto Hormiga", "-$2.00", AmberAlert)
        }
    }
}

@Composable
private fun StepImpulseSimulator() {
    val ext = LocalExtendedColors.current
    var selectedNeed by remember { mutableStateOf(NeedLevel.LOW) }
    val delayDays = when (selectedNeed) {
        NeedLevel.LOW -> 5
        NeedLevel.MEDIUM -> 4
        NeedLevel.HIGH -> 2
    }
    val advice = when (selectedNeed) {
        NeedLevel.LOW -> "Consume 16% de tu presupuesto semanal y retrasa 5 días tu meta. Ideal para enviarlo al Reto de Enfriamiento 48h."
        NeedLevel.MEDIUM -> "Espera 48h para confirmar si realmente mejora tu semana antes de comprarlo."
        NeedLevel.HIGH -> "Prioritario: cúbrelo desde tu Fondo Libre sin tocar el Ahorro Intocable."
    }

    TutorialStepContainer(
        icon = Icons.Rounded.Psychology,
        iconTint = AmberAlert,
        title = "Simulador Anti-Impulsos y Reto 48h",
        description = "¿Dudas en comprar algo? El botón \"¿Me lo compro?\" calcula cuántos días retrasa tu meta principal y guarda la compra en espera 48h. Si resistes y pulsas \"No lo compré\", el monto se abona a tu meta."
    ) {
        Text(
            text = "Ejemplo: Audífonos de $45 USD · Elige nivel de necesidad:",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeedLevel.entries.forEach { level ->
                FilterChip(
                    selected = selectedNeed == level,
                    onClick = { selectedNeed = level },
                    label = { Text(level.labelEs) }
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ext.surfaceElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Impacto en meta: +$delayDays días",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = CoralDanger
                )
                Text(
                    text = advice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StepGoalsAndStreak() {
    val ext = LocalExtendedColors.current
    var savedAmount by remember { mutableDoubleStateOf(125.0) }
    val targetAmount = 200.0
    val animatedPct by animateFloatAsState(
        targetValue = (savedAmount / targetAmount).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "demo_goal"
    )

    TutorialStepContainer(
        icon = Icons.Rounded.Flag,
        iconTint = VioletAccent,
        title = "Metas de Ahorro y Racha Diaria",
        description = "Sigue tus metas con barras de progreso en tiempo real, haz abonos directos y suma días a tu Racha de Ahorro evitando gastos hormiga y respetando tu límite diario."
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Meta: Fondo de Emergencia",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${((savedAmount / targetAmount) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        AnimatedEmeraldProgressBar(progress = animatedPct)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { savedAmount = (savedAmount + 25.0).coerceAtMost(targetAmount) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("Abonar +$25")
            }
            if (savedAmount > 125.0) {
                TextButton(onClick = { savedAmount = 125.0 }) {
                    Text("Reiniciar", color = ext.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun StepAuditorAndExport() {
    val ext = LocalExtendedColors.current
    var microAccepted by remember { mutableStateOf(false) }

    TutorialStepContainer(
        icon = Icons.Rounded.Insights,
        iconTint = EmeraldPrimary,
        title = "Auditor de 30 Días y Exportación CSV",
        description = "En la pestaña Auditor analizas tus últimos 30 días, descubres tus 3 principales fugas de dinero con gráfico por categoría, activas micro-retos semanales y exportas tu historial en formato CSV."
    ) {
        DemoSplitRow("Fuga #1 · Café y Snacks", "28% del gasto", AmberAlert)
        DemoSplitRow("Fuga #2 · Compras nocturnas", "$24.50 USD", CoralDanger)
        Button(
            onClick = { microAccepted = true },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (microAccepted) ext.emeraldSoft else EmeraldPrimary,
                contentColor = if (microAccepted) EmeraldPrimary else Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (microAccepted) "Micro-reto activado ✓" else "Activar micro-reto de ejemplo",
                fontWeight = FontWeight.Bold
            )
        }
    }
}
