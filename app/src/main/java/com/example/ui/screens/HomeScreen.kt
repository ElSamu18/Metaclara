package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.ui.components.AnimatedEmeraldProgressBar
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: MetaClaraDashboardState,
    onOpenCaptureExpense: () -> Unit,
    onOpenCaptureIncome: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenGoalsTab: () -> Unit,
    onOpenAllMovements: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val currentMonthPrefix = remember(todayIso) { todayIso.take(7) }

    var quickTypeFilter by remember { mutableStateOf(MovementTypeFilter.ALL) }

    val todayExpenses = remember(state.transactions, todayIso) {
        state.transactions.filter { it.kindEnum == TxKind.EXPENSE && it.dateIso == todayIso }
    }
    val todaySpentPrimary = ExactCurrencyMath.sumAmounts(todayExpenses.map { it.frozenUsd })
    val todayAntCount = todayExpenses.count { it.antExpense }
    val isOverDailyLimit = todaySpentPrimary > settings.dailyLimitPrimary && settings.dailyLimitPrimary > 0.0

    // Monthly Cash Flow Calculations (strictly frozen historical amounts via ExactCurrencyMath)
    val monthTransactions = remember(state.transactions, currentMonthPrefix) {
        state.transactions.filter { it.dateIso.startsWith(currentMonthPrefix) }
    }
    val monthIncomes = remember(monthTransactions) {
        monthTransactions.filter { it.kindEnum != TxKind.EXPENSE }
    }
    val monthExpenses = remember(monthTransactions) {
        monthTransactions.filter { it.kindEnum == TxKind.EXPENSE }
    }
    val totalIncomeUsd = remember(monthIncomes) {
        ExactCurrencyMath.sumAmounts(monthIncomes.map { it.frozenUsd })
    }
    val totalIncomeBs = remember(monthIncomes) {
        ExactCurrencyMath.sumAmounts(monthIncomes.map { it.frozenBs })
    }
    val totalExpenseUsd = remember(monthExpenses) {
        ExactCurrencyMath.sumAmounts(monthExpenses.map { it.frozenUsd })
    }
    val totalExpenseBs = remember(monthExpenses) {
        ExactCurrencyMath.sumAmounts(monthExpenses.map { it.frozenBs })
    }
    val netFlowUsd = remember(totalIncomeUsd, totalExpenseUsd) {
        ExactCurrencyMath.subtract(totalIncomeUsd, totalExpenseUsd)
    }
    val netFlowBs = remember(totalIncomeBs, totalExpenseBs) {
        ExactCurrencyMath.subtract(totalIncomeBs, totalExpenseBs)
    }

    val filteredRecent = remember(state.transactions, quickTypeFilter) {
        state.transactions.filter { tx ->
            when (quickTypeFilter) {
                MovementTypeFilter.ALL -> true
                MovementTypeFilter.INCOME -> tx.kindEnum != TxKind.EXPENSE
                MovementTypeFilter.EXPENSE -> tx.kindEnum == TxKind.EXPENSE
            }
        }.take(10)
    }

    val secondaryEquivalent = ExactCurrencyMath.convertUsdToBs(state.availableTodayPrimary, settings.exchangeRate)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Balance & Primary Goal Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Disponible hoy",
                                style = MaterialTheme.typography.bodyLarge,
                                color = ext.textSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.emeraldSoft,
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenCaptureIncome)
                                    .testTag("home_income_split_chip")
                            ) {
                                Text(
                                    text = "+ Ingreso",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = formatCurrency(state.availableTodayPrimary, settings.primaryCurrency),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = "≈ ${ExactCurrencyMath.formatBsVe(secondaryEquivalent)} · Fondo Libre",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )

                        val goal = state.primaryGoal
                        if (goal != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = ext.cardBorder)
                            Spacer(modifier = Modifier.height(14.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenGoalsTab)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Meta: ${goal.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${goal.progressPercent}%",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${formatCurrency(goal.savedPrimary, settings.primaryCurrency)} / ${formatCurrency(goal.targetPrimary, settings.primaryCurrency)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                AnimatedEmeraldProgressBar(progress = goal.progressFraction)
                            }
                        }
                    }
                }
            }

            // Monthly Cash Flow Card (3 indicators + visual comparative bar)
            item {
                MonthlyCashFlowCard(
                    totalIncomeUsd = totalIncomeUsd,
                    totalIncomeBs = totalIncomeBs,
                    totalExpenseUsd = totalExpenseUsd,
                    totalExpenseBs = totalExpenseBs,
                    netFlowUsd = netFlowUsd,
                    netFlowBs = netFlowBs,
                    primaryCurrency = settings.primaryCurrency
                )
            }

            // Two Featured Quick Action Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmeraldPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(104.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenCaptureExpense)
                            .testTag("home_capture_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(listOf(EmeraldPrimary, EmeraldDark))
                                )
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Anotar egreso",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Nota de voz",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = "Escanear ticket",
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ext.amberSoft,
                        border = BorderStroke(1.5.dp, AmberAlert.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(104.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenSimulator)
                            .testTag("home_simulator_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = AmberAlert,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "¿Me lo compro?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (ext.isDark) AmberAlert else Color(0xFF92400E)
                            )
                            Text(
                                text = "Simulador IA",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ext.isDark) AmberAlert.copy(alpha = 0.8f) else Color(0xFFB45309)
                            )
                        }
                    }
                }
            }

            // Daily Limit & Ant-Expense Status Alert
            if (isOverDailyLimit || todayAntCount > 0) {
                item {
                    val alertColor = if (isOverDailyLimit) CoralDanger else AmberAlert
                    val alertBg = if (isOverDailyLimit) ext.coralSoft else ext.amberSoft
                    val alertText = if (isOverDailyLimit) {
                        "Excediste tu límite diario (${formatCurrency(todaySpentPrimary, settings.primaryCurrency)} / ${formatCurrency(settings.dailyLimitPrimary, settings.primaryCurrency)})"
                    } else {
                        "Alerta hormiga: llevas $todayAntCount gasto(s) hormiga hoy. ¡Cuida tu racha!"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = alertBg,
                        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Alerta de presupuesto",
                                tint = alertColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = alertText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Recent Movements Header + Filter Chips + "Ver todos"
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Movimientos",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onOpenAllMovements,
                            modifier = Modifier.testTag("home_view_all_movements_button")
                        ) {
                            Text(
                                text = "Ver historial (${state.transactions.size})",
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MovementTypeFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = quickTypeFilter == filter,
                                onClick = { quickTypeFilter = filter },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("home_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredRecent.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = ext.textSecondary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Sin movimientos para mostrar",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca + para registrar un ingreso o egreso en Bs. o USD.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredRecent, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        primaryCurrency = settings.primaryCurrency,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onDeleteTransaction(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyCashFlowCard(
    totalIncomeUsd: Double,
    totalIncomeBs: Double,
    totalExpenseUsd: Double,
    totalExpenseBs: Double,
    netFlowUsd: Double,
    netFlowBs: Double,
    primaryCurrency: String
) {
    val ext = LocalExtendedColors.current
    val isPositive = netFlowUsd >= 0.0
    val netColor = if (isPositive) EmeraldPrimary else CoralDanger
    val netSign = if (isPositive) "+" else "-"

    val combinedFlow = (totalIncomeUsd + totalExpenseUsd).coerceAtLeast(0.0)
    val incomeRatio = if (combinedFlow > 0.0) (totalIncomeUsd / combinedFlow).toFloat().coerceIn(0f, 1f) else 0.5f

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_monthly_cashflow_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Flujo de caja del mes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Entradas vs Salidas",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }

            // 3 compact indicators
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CashFlowIndicator(
                    label = "Ingresos totales",
                    usdText = "+${formatCurrency(totalIncomeUsd, primaryCurrency)}",
                    bsText = ExactCurrencyMath.formatBsVe(totalIncomeBs),
                    valueColor = EmeraldPrimary,
                    bgColor = ext.emeraldSoft,
                    modifier = Modifier.weight(1f)
                )
                CashFlowIndicator(
                    label = "Egresos totales",
                    usdText = "-${formatCurrency(totalExpenseUsd, primaryCurrency)}",
                    bsText = ExactCurrencyMath.formatBsVe(totalExpenseBs),
                    valueColor = CoralDanger,
                    bgColor = ext.coralSoft,
                    modifier = Modifier.weight(1f)
                )
                CashFlowIndicator(
                    label = "Balance neto",
                    usdText = "$netSign${formatCurrency(abs(netFlowUsd), primaryCurrency)}",
                    bsText = "$netSign${ExactCurrencyMath.formatBsVe(abs(netFlowBs))}",
                    valueColor = netColor,
                    bgColor = if (isPositive) ext.emeraldSoft else ext.coralSoft,
                    modifier = Modifier.weight(1f)
                )
            }

            // Comparative visual bar (Emerald incoming vs Coral outgoing)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(if (combinedFlow > 0.0) CoralDanger else ext.surfaceElevated)
                ) {
                    if (combinedFlow > 0.0 && incomeRatio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(incomeRatio)
                                .fillMaxHeight()
                                .background(EmeraldPrimary)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val inPct = if (combinedFlow > 0.0) (incomeRatio * 100).toInt() else 0
                    val outPct = if (combinedFlow > 0.0) (100 - inPct) else 0
                    Text(
                        text = "Entra $inPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Sale $outPct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = CoralDanger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun CashFlowIndicator(
    label: String,
    usdText: String,
    bsText: String,
    valueColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor.copy(alpha = 0.55f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = usdText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bsText,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionItem,
    primaryCurrency: String,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val isIncome = tx.kindEnum != TxKind.EXPENSE
    val amountColor = if (isIncome) EmeraldPrimary else CoralDanger
    val sign = if (isIncome) "+" else "-"
    val timeLabel = remember(tx.createdAtMillis, tx.hourOfDay) {
        if (tx.createdAtMillis > 0L) {
            SimpleDateFormat("HH:mm", Locale.US).format(Date(tx.createdAtMillis))
        } else {
            String.format(Locale.US, "%02d:00", tx.hourOfDay.coerceIn(0L, 23L))
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isIncome) ext.emeraldSoft
                        else if (tx.antExpense) ext.amberSoft
                        else ext.coralSoft
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(tx.category, isIncome),
                    contentDescription = tx.category,
                    tint = if (isIncome) EmeraldPrimary else if (tx.antExpense) AmberAlert else CoralDanger,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tx.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tx.antExpense && !isIncome) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = ext.amberSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Hormiga",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAlert,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${tx.dateIso} · $timeLabel · ${tx.pocketName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${formatCurrency(tx.frozenUsd, primaryCurrency)} $primaryCurrency",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                Text(
                    text = "${ExactCurrencyMath.formatBsVe(tx.frozenBs)} · Tasa ${String.format(Locale.US, "%.2f", tx.frozenRate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }

            if (onEdit != null) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Editar movimiento",
                        tint = ext.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar movimiento",
                        tint = ext.textSecondary.copy(alpha = 0.75f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun categoryIcon(category: String, isIncome: Boolean): ImageVector {
    val lower = category.lowercase()
    if (isIncome) {
        return when {
            "trabajo" in lower || "venta" in lower -> Icons.Rounded.Work
            "pago" in lower -> Icons.Rounded.Payments
            "ahorro" in lower -> Icons.Rounded.Savings
            else -> Icons.Rounded.AccountBalanceWallet
        }
    }
    return when {
        "gusto" in lower || "hormiga" in lower || "café" in lower || "cafe" in lower -> Icons.Rounded.LocalCafe
        "comida" in lower -> Icons.Rounded.Restaurant
        "transporte" in lower -> Icons.Rounded.DirectionsCar
        "servicio" in lower || "vivienda" in lower -> Icons.Rounded.Home
        "salud" in lower -> Icons.Rounded.MedicalServices
        "compra" in lower -> Icons.Rounded.ShoppingBag
        else -> Icons.Rounded.Bolt
    }
}
