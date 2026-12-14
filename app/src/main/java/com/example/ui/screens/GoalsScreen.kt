package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Challenge
import com.example.data.model.ChallengeKind
import com.example.data.model.ChallengeStatus
import com.example.data.model.Goal
import com.example.ui.components.AnimatedEmeraldProgressBar
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.delay

@Composable
fun GoalsScreen(
    state: MetaClaraDashboardState,
    rewardCelebrationAmount: Double?,
    onDismissReward: () -> Unit,
    onCreateGoal: (String, Double, String) -> Unit,
    onContributeGoal: (Goal, Double) -> Unit,
    onOpenSimulator: () -> Unit,
    onResolveCoolingChallenge: (Challenge, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings

    var showNewGoalDialog by remember { mutableStateOf(false) }
    var contributeTarget by remember { mutableStateOf<Goal?>(null) }

    // Tick every 30 seconds for live 48h countdown
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val coolingItems = remember(state.challenges) {
        state.challenges.filter { it.kindEnum == ChallengeKind.COOLING_48H }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Celebratory Reward Banner when user resists an impulse purchase
            item {
                AnimatedVisibility(
                    visible = rewardCelebrationAmount != null,
                    enter = fadeIn() + scaleIn(animationSpec = spring(dampingRatio = 0.6f))
                ) {
                    if (rewardCelebrationAmount != null) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = ext.emeraldSoft,
                            border = BorderStroke(1.5.dp, EmeraldPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Celebration,
                                    contentDescription = "Recompensa",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "¡Victoria anti-impulsos!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Abonaste ${formatCurrency(rewardCelebrationAmount, settings.primaryCurrency)} directo a tu meta principal.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(onClick = onDismissReward) {
                                    Text("Genial", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tus Metas de Ahorro",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = { showNewGoalDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.testTag("goals_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Nueva meta",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nueva Meta")
                    }
                }
            }

            items(state.goals, key = { it.id }) { goal ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (goal.primaryGoal) 1.5.dp else 1.dp,
                        color = if (goal.primaryGoal) EmeraldPrimary.copy(alpha = 0.5f) else ext.cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ext.emeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (goal.completed) Icons.Rounded.CheckCircle else Icons.Rounded.Flag,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (goal.primaryGoal) "Meta principal · Fecha obj. ${goal.targetDateIso}" else "Fecha obj. ${goal.targetDateIso}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                            Text(
                                text = "${goal.progressPercent}%",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        AnimatedEmeraldProgressBar(progress = goal.progressFraction)

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${formatCurrency(goal.savedPrimary, settings.primaryCurrency)} de ${formatCurrency(goal.targetPrimary, settings.primaryCurrency)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "≈ ${formatCurrency(ExactCurrencyMath.convertUsdToBs(goal.savedPrimary, settings.exchangeRate), settings.secondaryCurrency)} ${settings.secondaryCurrency}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary
                                )
                            }

                            Button(
                                onClick = { contributeTarget = goal },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Savings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Abonar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 48h Cooling-Off Waiting Room
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reto de Enfriamiento 48h",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Si superas las 48h sin comprarlo, suma el monto a tu meta.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textSecondary
                        )
                    }
                    TextButton(onClick = onOpenSimulator) {
                        Text("+ Simular", color = AmberAlert, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (coolingItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = AmberAlert,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Tu sala de espera está vacía. Usa \"¿Me lo compro?\" cuando sientas un impulso.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(coolingItems, key = { it.id }) { item ->
                    CoolingChallengeCard(
                        challenge = item,
                        nowMillis = nowMillis,
                        primaryCurrency = settings.primaryCurrency,
                        onResolve = onResolveCoolingChallenge
                    )
                }
            }
        }
    }

    if (showNewGoalDialog) {
        NewGoalDialog(
            currency = settings.primaryCurrency,
            onDismiss = { showNewGoalDialog = false },
            onConfirm = { title, target, date ->
                onCreateGoal(title, target, date)
                showNewGoalDialog = false
            }
        )
    }

    contributeTarget?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            currency = settings.primaryCurrency,
            onDismiss = { contributeTarget = null },
            onConfirm = { amount ->
                onContributeGoal(goal, amount)
                contributeTarget = null
            }
        )
    }
}

@Composable
private fun CoolingChallengeCard(
    challenge: Challenge,
    nowMillis: Long,
    primaryCurrency: String,
    onResolve: (Challenge, Boolean) -> Unit
) {
    val ext = LocalExtendedColors.current
    val remainingMs = (challenge.unlockAtMillis - nowMillis).coerceAtLeast(0L)
    val isUnlocked = remainingMs == 0L
    val hours = remainingMs / (1000L * 60L * 60L)
    val minutes = (remainingMs % (1000L * 60L * 60L)) / (1000L * 60L)
    val isWaiting = challenge.statusEnum == ChallengeStatus.WAITING

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when (challenge.statusEnum) {
                ChallengeStatus.SKIPPED_SAVED -> EmeraldPrimary.copy(alpha = 0.5f)
                ChallengeStatus.WAITING -> AmberAlert.copy(alpha = 0.45f)
                else -> ext.cardBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (challenge.statusEnum == ChallengeStatus.SKIPPED_SAVED) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        tint = if (challenge.statusEnum == ChallengeStatus.SKIPPED_SAVED) EmeraldPrimary else AmberAlert,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = challenge.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                !isWaiting -> challenge.statusEnum.labelEs
                                isUnlocked -> "¡48h completadas! Listo para cobrar tu ahorro"
                                else -> "Faltan ${hours}h ${minutes}m de enfriamiento"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnlocked && isWaiting) EmeraldPrimary else ext.textSecondary
                        )
                    }
                }

                Text(
                    text = formatCurrency(challenge.amountPrimary, primaryCurrency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (challenge.statusEnum == ChallengeStatus.SKIPPED_SAVED) EmeraldPrimary else AmberAlert
                )
            }

            if (challenge.aiVerdict.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = challenge.aiVerdict,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (isWaiting) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onResolve(challenge, true) },
                        enabled = isUnlocked,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("cooling_skip_save_${challenge.id}")
                    ) {
                        Text(
                            text = if (isUnlocked) "No lo compré" else "Espera 48h",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { onResolve(challenge, false) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.4f)),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Sí lo compré", color = CoralDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun NewGoalDialog(
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("1000") }
    var dateText by remember { mutableStateOf("2027-06-01") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva Meta de Ahorro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre de la meta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Objetivo ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Fecha límite (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = targetText.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && target > 0.0) {
                        onConfirm(title.trim(), target, dateText.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Crear Meta", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ContributeGoalDialog(
    goal: Goal,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("25") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Abonar a ${goal.title}") },
        text = {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Monto a abonar ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) onConfirm(amt)
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Abonar", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
