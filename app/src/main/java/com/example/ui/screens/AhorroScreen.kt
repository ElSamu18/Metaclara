package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.clickable
import com.example.data.model.Goal
import com.example.ui.components.AnimatedEmeraldProgressBar
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.LocalModalKeyboardOpen
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.UsdtBadgeChip
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.formatCurrency
import com.example.ui.modals.ContributeGoalSheet
import com.example.ui.modals.WithdrawGoalSheet
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.UsdtTeal
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath

@Composable
fun AhorroScreen(
    state: MetaClaraDashboardState,
    onCreateGoal: (String, Double, String, String) -> Unit,
    onContributeGoal: (
        goal: Goal,
        rawAmount: Double,
        monedaInput: String,
        fromAvailable: Boolean,
        conceptNote: String,
        onComplete: () -> Unit
    ) -> Unit,
    onWithdrawGoal: (
        goal: Goal,
        rawAmount: Double,
        monedaInput: String,
        reason: String,
        transferToAvailable: Boolean,
        onComplete: () -> Unit
    ) -> Unit,
    onDeleteGoal: (Goal) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings

    var showNewGoalDialog by rememberSaveable { mutableStateOf(false) }
    var contributeGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var withdrawGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteGoalId by rememberSaveable { mutableStateOf<String?>(null) }

    val contributeTarget = contributeGoalId?.let { id -> state.goals.firstOrNull { it.id == id } }
    val withdrawTarget = withdrawGoalId?.let { id -> state.goals.firstOrNull { it.id == id } }
    val deleteGoalTarget = deleteGoalId?.let { id -> state.goals.firstOrNull { it.id == id } }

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
            // 1. Header exclusively for Savings Goals + "+ Nueva Meta"
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Metas de Ahorro",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Button(
                        onClick = { showNewGoalDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("goals_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Nueva meta",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Nueva Meta", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 2. Clean recommendation card: separate account / Binance tip
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.amberSoft.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.38f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goals_protection_tip_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AmberAlert.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = "Consejo para proteger tu meta",
                                tint = AmberAlert,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "💡 Consejo para proteger tu meta",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Se recomienda mantener el dinero de tus ahorros en una cuenta aparte de tu cuenta principal de gastos diarios, o en un banco o billetera separada como Binance, para evitar gastarlo por accidente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }

            // 3. Goals list or clean empty state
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
                            modifier = Modifier.padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = ext.textSecondary,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Aún no tienes metas de ahorro",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca \"+ Nueva Meta\" para crear una meta y seguir tu progreso.",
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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = goal.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (goal.effectiveCurrency == "USDT") {
                                                UsdtBadgeChip()
                                            }
                                        }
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
                                        onClick = { deleteGoalId = goal.id },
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

                            val goalCurrency = goal.effectiveCurrency
                            val goalRate = settings.rateForCurrency(goalCurrency)
                            Column {
                                Text(
                                    text = "${formatCurrency(goal.savedPrimary, goalCurrency)} de ${formatCurrency(goal.targetPrimary, goalCurrency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "≈ ${ExactCurrencyMath.formatBsVe(ExactCurrencyMath.convertUsdToBs(goal.savedPrimary, goalRate))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { withdrawGoalId = goal.id },
                                    enabled = goal.savedPrimary > 0.0,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (goal.savedPrimary > 0.0) AmberAlert.copy(alpha = 0.65f) else ext.cardBorder
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("withdraw_goal_button_${goal.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = null,
                                        tint = if (goal.savedPrimary > 0.0) AmberAlert else ext.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Retirar",
                                        color = if (goal.savedPrimary > 0.0) AmberAlert else ext.textSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = { contributeGoalId = goal.id },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldPrimary,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("contribute_goal_button_${goal.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Savings,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("+ Abonar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewGoalDialog) {
        NewGoalDialog(
            initialCurrency = settings.primaryCurrency,
            onDismiss = { showNewGoalDialog = false },
            onConfirm = { title, target, date, goalCurr ->
                onCreateGoal(title, target, date, goalCurr)
                showNewGoalDialog = false
            }
        )
    }

    contributeTarget?.let { goal ->
        ContributeGoalSheet(
            goal = goal,
            settings = settings,
            availableTodayPrimary = state.availableTodayPrimary,
            onConfirmContribute = { rawAmount, monedaInput, fromAvailable, conceptNote ->
                onContributeGoal(goal, rawAmount, monedaInput, fromAvailable, conceptNote) {
                    contributeGoalId = null
                }
            },
            onDismiss = { contributeGoalId = null }
        )
    }

    withdrawTarget?.let { goal ->
        WithdrawGoalSheet(
            goal = goal,
            settings = settings,
            onConfirmWithdraw = { rawAmount, monedaInput, reason, transferToAvailable ->
                onWithdrawGoal(goal, rawAmount, monedaInput, reason, transferToAvailable) {
                    withdrawGoalId = null
                }
            },
            onDismiss = { withdrawGoalId = null }
        )
    }

    deleteGoalTarget?.let { goal ->
        DeleteGoalConfirmationDialog(
            goal = goal,
            currency = goal.effectiveCurrency,
            onDismiss = { deleteGoalId = null },
            onConfirm = {
                onDeleteGoal(goal)
                deleteGoalId = null
            }
        )
    }
}

@Composable
private fun NewGoalDialog(
    initialCurrency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, String, String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var title by rememberSaveable { mutableStateOf("") }
    var targetText by rememberSaveable { mutableStateOf("1000") }
    var dateText by rememberSaveable { mutableStateOf("2027-06-01") }
    var selectedCurrency by rememberSaveable {
        mutableStateOf(if (initialCurrency.equals("USDT", ignoreCase = true)) "USDT" else "USD")
    }
    val parsedTarget = parseFlexibleDecimal(targetText) ?: 0.0
    val canConfirm = title.isNotBlank() && parsedTarget > 0.0

    PersistentBottomSheetDialog(onDismiss = onDismiss) {
        val isKeyboardOpen = LocalModalKeyboardOpen.current
        val bottomSafePadding = LocalModalBottomSafePadding.current

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (isKeyboardOpen) 2.dp else 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Nueva Meta de Ahorro",
                    style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_goal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        tint = ext.textSecondary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = if (isKeyboardOpen) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isKeyboardOpen) 10.dp else 12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre de la meta") },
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
                        .testTag("new_goal_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Moneda del objetivo",
                        style = MaterialTheme.typography.labelLarge,
                        color = ext.textSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.testTag("new_goal_currency_selector")
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf("USD", "USDT").forEach { code ->
                                val selected = selectedCurrency == code
                                val activeColor = if (code == "USDT") UsdtTeal else EmeraldPrimary
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (selected) activeColor else Color.Transparent)
                                        .clickable { selectedCurrency = code }
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("new_goal_currency_${code.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else ext.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Objetivo ($selectedCurrency)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewOnFocus()
                        .testTag("new_goal_target_input")
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Fecha límite (YYYY-MM-DD)") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
                        .testTag("new_goal_date_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            HorizontalDivider(color = ext.cardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = if (isKeyboardOpen) 10.dp else 14.dp,
                        bottom = bottomSafePadding
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("new_goal_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        if (canConfirm) {
                            onConfirm(title.trim(), parsedTarget, dateText.trim(), selectedCurrency)
                        }
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = EmeraldPrimary.copy(alpha = 0.42f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("new_goal_confirm_button")
                ) {
                    Text("Crear Meta", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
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
        onDismissRequest = { /* No cerrar automáticamente; usar botones explícitos */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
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
