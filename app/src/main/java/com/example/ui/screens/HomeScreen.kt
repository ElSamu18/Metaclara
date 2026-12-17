package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.ui.components.UsdtBadgeChip
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.UsdtTeal
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: MetaClaraDashboardState,
    onOpenCapture: () -> Unit,
    onOpenSavingsTab: () -> Unit,
    onOpenAllMovements: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onSelectTransaction: (TransactionItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val currentMonthPrefix = remember(todayIso) { todayIso.take(7) }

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
        monthTransactions.filter { it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT }
    }
    val monthExpenses = remember(monthTransactions) {
        monthTransactions.filter { it.kindEnum == TxKind.EXPENSE }
    }
    val totalIncomeUsd = remember(monthIncomes) {
        ExactCurrencyMath.sumAmounts(monthIncomes.map { it.frozenUsd })
    }
    val totalExpenseUsd = remember(monthExpenses) {
        ExactCurrencyMath.sumAmounts(monthExpenses.map { it.frozenUsd })
    }
    val netFlowUsd = remember(totalIncomeUsd, totalExpenseUsd) {
        ExactCurrencyMath.subtract(totalIncomeUsd, totalExpenseUsd)
    }

    val recentThree = remember(state.transactions) {
        state.transactions.take(3)
    }

    val walletBreakdown = state.walletBreakdown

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
            // 1. Hero Card: Disponible hoy (USD vs USDT + Bs.) + Primary Goal progress bar inside
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Disponible hoy",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textSecondary
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = formatCurrency(state.availableTodayPrimary, "USD"),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("home_wallet_breakdown_row")
                        ) {
                            Surface(
                                color = ext.emeraldSoft,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "USD: ${formatCurrency(walletBreakdown.usdAmount, "USD")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = UsdtTeal.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "USDT: ${String.format(Locale.US, "%,.2f", walletBreakdown.usdtAmount)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = UsdtTeal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "≈ ${ExactCurrencyMath.formatBsVe(walletBreakdown.totalBsEquivalent)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.textSecondary,
                            modifier = Modifier.testTag("home_total_bs_equivalent")
                        )

                        val goal = state.primaryGoal
                        if (goal != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = ext.cardBorder)
                            Spacer(modifier = Modifier.height(12.dp))

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenSavingsTab)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = "Meta: ${goal.title}",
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
                                    text = "${formatCurrency(goal.savedPrimary, goal.effectiveCurrency)} / ${formatCurrency(goal.targetPrimary, goal.effectiveCurrency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                AnimatedEmeraldProgressBar(progress = goal.progressFraction)
                            }
                        }
                    }
                }
            }

            // 2. Primary full-width action button: + Registrar (text, voice, receipt camera)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EmeraldPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenCapture)
                        .testTag("home_capture_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(EmeraldPrimary, EmeraldDark))
                            )
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Registrar movimiento",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Gasto o ingreso por texto, voz o foto",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Dictar por voz",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = "Escanear factura",
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Single-row compact monthly summary strip: Ingresos | Egresos | Balance
            item {
                CompactMonthlyStrip(
                    totalIncomeUsd = totalIncomeUsd,
                    totalExpenseUsd = totalExpenseUsd,
                    netFlowUsd = netFlowUsd,
                    primaryCurrency = settings.primaryCurrency
                )
            }

            // Daily Limit / Ant-Expense Alert (shown only when relevant)
            if (isOverDailyLimit || todayAntCount > 0) {
                item {
                    val alertColor = if (isOverDailyLimit) CoralDanger else AmberAlert
                    val alertBg = if (isOverDailyLimit) ext.coralSoft else ext.amberSoft
                    val alertText = if (isOverDailyLimit) {
                        "Excediste tu límite diario (${formatCurrency(todaySpentPrimary, settings.primaryCurrency)} / ${formatCurrency(settings.dailyLimitPrimary, settings.primaryCurrency)})"
                    } else {
                        "Llevas $todayAntCount gasto(s) hormiga hoy. ¡Cuida tu racha!"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = alertBg,
                        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Alerta de presupuesto",
                                tint = alertColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = alertText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // 4. Last 3 movements + "Ver todos"
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimos movimientos",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onOpenAllMovements,
                        modifier = Modifier.testTag("home_view_all_movements_button")
                    ) {
                        Text(
                            text = "Ver todos",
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
            }

            if (recentThree.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = ext.textSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Aún no tienes movimientos",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca \"+ Registrar\" para anotar un gasto o ingreso.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(recentThree, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        primaryCurrency = settings.primaryCurrency,
                        onClick = { onSelectTransaction(tx) },
                        onEdit = if (tx.kindEnum == TxKind.TRANSFER) null else ({ onEditTransaction(tx) }),
                        onDelete = { onDeleteTransaction(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactMonthlyStrip(
    totalIncomeUsd: Double,
    totalExpenseUsd: Double,
    netFlowUsd: Double,
    primaryCurrency: String
) {
    val ext = LocalExtendedColors.current
    val isPositive = netFlowUsd >= 0.0
    val netColor = if (isPositive) EmeraldPrimary else CoralDanger
    val netSign = if (isPositive) "+" else "-"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_monthly_cashflow_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactStripMetric(
                label = "Ingresos",
                valueText = "+${formatCurrency(totalIncomeUsd, primaryCurrency)}",
                valueColor = EmeraldPrimary,
                alignment = Alignment.Start,
                modifier = Modifier.weight(1f)
            )
            CompactStripMetric(
                label = "Egresos",
                valueText = "-${formatCurrency(totalExpenseUsd, primaryCurrency)}",
                valueColor = CoralDanger,
                alignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            )
            CompactStripMetric(
                label = "Balance",
                valueText = "$netSign${formatCurrency(abs(netFlowUsd), primaryCurrency)}",
                valueColor = netColor,
                alignment = Alignment.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactStripMetric(
    label: String,
    valueText: String,
    valueColor: Color,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = alignment
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ext.textSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = valueText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionItem,
    primaryCurrency: String,
    onClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val isTransfer = tx.kindEnum == TxKind.TRANSFER
    val isIncome = tx.kindEnum == TxKind.INCOME || tx.kindEnum == TxKind.REPAYMENT
    val amountColor = when {
        isTransfer -> SkyInfo
        isIncome -> EmeraldPrimary
        else -> CoralDanger
    }
    val sign = when {
        isTransfer -> "⇄ "
        isIncome -> "+"
        else -> "-"
    }
    val iconContainerColor = when {
        isTransfer -> SkyInfo.copy(alpha = 0.14f)
        isIncome -> ext.emeraldSoft
        tx.antExpense -> ext.amberSoft
        else -> ext.coralSoft
    }
    val iconTint = when {
        isTransfer -> SkyInfo
        isIncome -> EmeraldPrimary
        tx.antExpense -> AmberAlert
        else -> CoralDanger
    }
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
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag("tx_row_card_${tx.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconContainerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isTransfer) Icons.Rounded.SwapHoriz else categoryIcon(tx.category, isIncome),
                    contentDescription = tx.category,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            val isUsdtTx = tx.originalCurrency.equals("USDT", ignoreCase = true)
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
                    if (isUsdtTx) {
                        Spacer(modifier = Modifier.width(6.dp))
                        UsdtBadgeChip()
                    }
                    if (isTransfer) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = SkyInfo.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Traspaso",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyInfo,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (tx.antExpense && !isIncome) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${tx.dateIso} · $timeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1
                    )
                    if (!tx.evidenceImage.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = "Tiene comprobante",
                            tint = EmeraldPrimary,
                            modifier = Modifier
                                .size(14.dp)
                                .testTag("tx_evidence_icon_${tx.id}")
                        )
                    }
                    Text(
                        text = "· ${tx.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                val formattedAmount = if (isUsdtTx) {
                    ExactCurrencyMath.formatUsdt(tx.frozenUsd)
                } else {
                    formatCurrency(tx.frozenUsd, "USD")
                }
                Text(
                    text = "$sign$formattedAmount",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                Text(
                    text = ExactCurrencyMath.formatBsVe(tx.frozenBs),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }

            if (onEdit != null && !isTransfer) {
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
