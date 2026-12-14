package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Challenge
import com.example.data.model.ChallengeKind
import com.example.data.model.ChallengeStatus
import com.example.data.model.Goal
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.ui.components.AnimatedEmeraldProgressBar
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.delay

@Composable
fun AhorroScreen(
    state: MetaClaraDashboardState,
    rewardCelebrationAmount: Double?,
    onDismissReward: () -> Unit,
    onCreateGoal: (String, Double, String) -> Unit,
    onContributeGoal: (Goal, Double) -> Unit,
    onDeleteGoal: (Goal) -> Unit,
    onOpenIncomeSplit: () -> Unit,
    onCreatePocket: (String, PocketKind, Long, Double, String?) -> Unit,
    onSettleReceivable: (Pocket) -> Unit,
    onOpenSimulator: () -> Unit,
    onResolveCoolingChallenge: (Challenge, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings

    var showNewGoalDialog by remember { mutableStateOf(false) }
    var contributeTarget by remember { mutableStateOf<Goal?>(null) }
    var deleteGoalTarget by remember { mutableStateOf<Goal?>(null) }
    var showNewPocketDialog by remember { mutableStateOf(false) }

    var receivablesExpanded by remember { mutableStateOf(false) }
    var coolingExpanded by remember { mutableStateOf(false) }

    // Live 48h countdown tick while expanded or waiting items exist
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val mainPockets = remember(state.pockets) {
        state.pockets.filter { it.kindEnum != PocketKind.RECEIVABLE }
    }
    val receivablePockets = remember(state.pockets) {
        state.pockets.filter { it.kindEnum == PocketKind.RECEIVABLE }
    }
    val coolingItems = remember(state.challenges) {
        state.challenges.filter { it.kindEnum == ChallengeKind.COOLING_48H }
    }
    val activeWaitingCount = remember(coolingItems) {
        coolingItems.count { it.statusEnum == ChallengeStatus.WAITING }
    }
    val pendingLoanCount = remember(receivablePockets) {
        receivablePockets.count { !it.settled && it.balancePrimary > 0.0 }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Celebratory reward banner when resisting an impulse purchase
            item {
                AnimatedVisibility(
                    visible = rewardCelebrationAmount != null,
                    enter = fadeIn() + scaleIn(animationSpec = spring(dampingRatio = 0.6f))
                ) {
                    if (rewardCelebrationAmount != null) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ext.emeraldSoft,
                            border = BorderStroke(1.5.dp, EmeraldPrimary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Celebration,
                                    contentDescription = "Recompensa",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "¡Victoria anti-impulsos!",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = EmeraldPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Abonaste ${formatCurrency(rewardCelebrationAmount, settings.primaryCurrency)} a tu meta principal.",
                                        style = MaterialTheme.typography.bodySmall,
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

            // 1. TUS METAS DE AHORRO (Top)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tus Metas de Ahorro",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = { showNewGoalDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("goals_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Nueva meta",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nueva", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (state.goals.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goals_empty_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = ext.textSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Aún no tienes metas de ahorro",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca \"Nueva\" para crear una meta y seguir tu progreso.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(state.goals, key = { "goal_${it.id}" }) { goal ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (goal.primaryGoal) 1.5.dp else 1.dp,
                            color = if (goal.primaryGoal) EmeraldPrimary.copy(alpha = 0.5f) else ext.cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_card_${goal.id}")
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
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ext.emeraldSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (goal.completed) Icons.Rounded.CheckCircle else Icons.Rounded.Flag,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = goal.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (goal.primaryGoal) "Meta principal · ${goal.targetDateIso}" else "Obj. ${goal.targetDateIso}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.textSecondary
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${goal.progressPercent}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary
                                    )
                                    IconButton(
                                        onClick = { deleteGoalTarget = goal },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(40.dp)
                                            .testTag("delete_goal_button_${goal.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Eliminar meta ${goal.title}",
                                            tint = ext.textSecondary.copy(alpha = 0.8f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }

                        Spacer(modifier = Modifier.height(10.dp))
                        AnimatedEmeraldProgressBar(progress = goal.progressFraction)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${formatCurrency(goal.savedPrimary, settings.primaryCurrency)} de ${formatCurrency(goal.targetPrimary, settings.primaryCurrency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "≈ ${ExactCurrencyMath.formatBsVe(ExactCurrencyMath.convertUsdToBs(goal.savedPrimary, settings.exchangeRate))}",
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
                                modifier = Modifier.minimumInteractiveComponentSize()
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
            }

            // 2. BOLSILLOS (Below Goals, clean cards without duplicate subtitle text)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bolsillos",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Total: ${formatCurrency(state.totalBalancePrimary, settings.primaryCurrency)} · ${ExactCurrencyMath.formatBsVe(ExactCurrencyMath.convertUsdToBs(state.totalBalancePrimary, settings.exchangeRate))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenIncomeSplit,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pockets_income_split_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallSplit,
                                    contentDescription = "Repartir ingreso",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Repartir", color = EmeraldPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = { showNewPocketDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pockets_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Nuevo bolsillo",
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Nuevo", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            items(mainPockets, key = { "pocket_${it.id}" }) { pocket ->
                val accent = when (pocket.kindEnum) {
                    PocketKind.SAVINGS -> EmeraldPrimary
                    PocketKind.FIXED -> SkyInfo
                    PocketKind.FREE -> AmberAlert
                    PocketKind.RECEIVABLE -> VioletAccent
                }
                val icon = when (pocket.kindEnum) {
                    PocketKind.SAVINGS -> Icons.Rounded.Shield
                    PocketKind.FIXED -> Icons.Rounded.Home
                    PocketKind.FREE -> Icons.Rounded.AutoAwesome
                    PocketKind.RECEIVABLE -> Icons.Rounded.Handshake
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = pocket.name,
                                tint = accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = pocket.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = accent.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "${pocket.allocationPercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCurrency(pocket.balancePrimary, settings.primaryCurrency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = ExactCurrencyMath.formatBsVe(
                                    ExactCurrencyMath.convertUsdToBs(pocket.balancePrimary, settings.exchangeRate)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }

            // 3. COLLAPSIBLE: Préstamos por cobrar
            item {
                Spacer(modifier = Modifier.height(2.dp))
                CollapsibleSectionHeader(
                    title = "Préstamos por cobrar",
                    summary = if (pendingLoanCount > 0) {
                        "$pendingLoanCount pendiente(s) · ${formatCurrency(state.totalReceivablePrimary, settings.primaryCurrency)}"
                    } else {
                        "Sin cobros pendientes"
                    },
                    accent = VioletAccent,
                    icon = Icons.Rounded.Handshake,
                    expanded = receivablesExpanded,
                    onToggle = { receivablesExpanded = !receivablesExpanded },
                    tag = "ahorro_receivables_toggle"
                )
            }

            item {
                AnimatedVisibility(visible = receivablesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (receivablePockets.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Handshake,
                                        contentDescription = null,
                                        tint = VioletAccent
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Registra préstamos desde \"Nuevo\" en Bolsillos para no olvidar cobrarlos.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        } else {
                            receivablePockets.forEach { loan ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, ext.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(VioletAccent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (loan.settled) Icons.Rounded.CheckCircle else Icons.Rounded.Handshake,
                                                contentDescription = loan.name,
                                                tint = if (loan.settled) EmeraldPrimary else VioletAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = loan.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (loan.settled) "Cobrado" else "Deudor: ${loan.debtorName ?: "Amigo"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (loan.settled) EmeraldPrimary else ext.textSecondary
                                            )
                                        }
                                        if (!loan.settled && loan.balancePrimary > 0.0) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = formatCurrency(loan.balancePrimary, settings.primaryCurrency),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = VioletAccent
                                                )
                                                TextButton(
                                                    onClick = { onSettleReceivable(loan) },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                                ) {
                                                    Text("Marcar cobrado", color = EmeraldPrimary)
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "Saldado",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = EmeraldPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. COLLAPSIBLE: Sala de espera 48h
            item {
                CollapsibleSectionHeader(
                    title = "Sala de espera 48h",
                    summary = if (activeWaitingCount > 0) {
                        "$activeWaitingCount reto(s) activo(s)"
                    } else if (coolingItems.isNotEmpty()) {
                        "${coolingItems.size} historial"
                    } else {
                        "Vacía"
                    },
                    accent = AmberAlert,
                    icon = Icons.Rounded.HourglassTop,
                    expanded = coolingExpanded,
                    onToggle = { coolingExpanded = !coolingExpanded },
                    tag = "ahorro_cooling_toggle"
                )
            }

            item {
                AnimatedVisibility(visible = coolingExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Si superas 48h sin comprarlo, suma el monto a tu meta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenSimulator) {
                                Text("+ Simular", color = AmberAlert, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (coolingItems.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = AmberAlert,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Usa \"¿Me lo compro?\" en Inicio cuando tengas un impulso.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        } else {
                            coolingItems.forEach { item ->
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

    deleteGoalTarget?.let { goal ->
        DeleteGoalConfirmationDialog(
            goal = goal,
            currency = settings.primaryCurrency,
            onDismiss = { deleteGoalTarget = null },
            onConfirm = {
                onDeleteGoal(goal)
                deleteGoalTarget = null
            }
        )
    }

    if (showNewPocketDialog) {
        NewPocketDialog(
            currency = settings.primaryCurrency,
            onDismiss = { showNewPocketDialog = false },
            onConfirm = { name, kind, pct, bal, debtor ->
                onCreatePocket(name, kind, pct, bal, debtor)
                showNewPocketDialog = false
            }
        )
    }
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    summary: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    tag: String
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Contraer $title" else "Desplegar $title",
                tint = ext.textSecondary
            )
        }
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
        shape = RoundedCornerShape(18.dp),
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
        Column(modifier = Modifier.padding(14.dp)) {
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
                        modifier = Modifier.size(20.dp)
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
                                isUnlocked -> "¡48h completadas! Listo para cobrar"
                                else -> "Faltan ${hours}h ${minutes}m"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnlocked && isWaiting) EmeraldPrimary else ext.textSecondary
                        )
                    }
                }

                Text(
                    text = formatCurrency(challenge.amountPrimary, primaryCurrency),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (challenge.statusEnum == ChallengeStatus.SKIPPED_SAVED) EmeraldPrimary else AmberAlert
                )
            }

            if (challenge.aiVerdict.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = challenge.aiVerdict,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }

            if (isWaiting) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun DeleteGoalConfirmationDialog(
    goal: Goal,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val detailText = if (goal.savedPrimary > 0.0) {
        "¿Seguro que deseas eliminar \"${goal.title}\"? Tiene ${formatCurrency(goal.savedPrimary, currency)} registrados y esta acción no se puede deshacer."
    } else {
        "¿Seguro que deseas eliminar la meta \"${goal.title}\"? Esta acción no se puede deshacer."
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar meta") },
        text = {
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CoralDanger,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_delete_goal_button")
            ) {
                Text("Eliminar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_goal_button")
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun NewPocketDialog(
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, PocketKind, Long, Double, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(PocketKind.SAVINGS) }
    var percentText by remember { mutableStateOf("15") }
    var balanceText by remember { mutableStateOf("0") }
    var debtorName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Bolsillo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(PocketKind.SAVINGS, PocketKind.FIXED).forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(if (k == PocketKind.SAVINGS) "Ahorro" else "Fijo") }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(PocketKind.FREE, PocketKind.RECEIVABLE).forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(if (k == PocketKind.FREE) "Libre" else "Por Cobrar") }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (selectedKind == PocketKind.RECEIVABLE) "Concepto del préstamo" else "Nombre del bolsillo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedKind == PocketKind.RECEIVABLE) {
                    OutlinedTextField(
                        value = debtorName,
                        onValueChange = { debtorName = it },
                        label = { Text("¿Quién te debe?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = percentText,
                        onValueChange = { percentText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("% de reparto automático") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text(if (selectedKind == PocketKind.RECEIVABLE) "Monto prestado ($currency)" else "Saldo inicial ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toDoubleOrNull() ?: 0.0
                    val pct = if (selectedKind == PocketKind.RECEIVABLE) 0L else (percentText.toLongOrNull() ?: 10L).coerceIn(0L, 100L)
                    if (name.isNotBlank()) {
                        onConfirm(
                            name.trim(),
                            selectedKind,
                            pct,
                            bal,
                            debtorName.trim().takeIf { selectedKind == PocketKind.RECEIVABLE && it.isNotEmpty() }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Crear", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
