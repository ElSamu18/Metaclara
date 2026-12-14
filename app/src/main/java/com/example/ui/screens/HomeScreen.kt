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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.MetaClaraDashboardState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    state: MetaClaraDashboardState,
    onOpenCapture: () -> Unit,
    onOpenSimulator: () -> Unit,
    onOpenIncomeSplit: () -> Unit,
    onOpenGoalsTab: () -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    val todayExpenses = remember(state.transactions, todayIso) {
        state.transactions.filter { it.kindEnum == TxKind.EXPENSE && it.dateIso == todayIso }
    }
    val todaySpentPrimary = todayExpenses.sumOf { it.amountPrimary }
    val todayAntCount = todayExpenses.count { it.antExpense }
    val isOverDailyLimit = todaySpentPrimary > settings.dailyLimitPrimary && settings.dailyLimitPrimary > 0.0

    val secondaryEquivalent = state.availableTodayPrimary * settings.exchangeRate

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
            // Hero Balance & Primary Goal Card (matching reference hierarchy)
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
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenIncomeSplit)
                                    .testTag("home_income_split_chip")
                            ) {
                                Text(
                                    text = "+ Ingreso",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
                            text = "≈ ${formatCurrency(secondaryEquivalent, settings.secondaryCurrency)} ${settings.secondaryCurrency} · Fondo Libre",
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

            // Two Featured Quick Action Cards (matching reference layout)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // + Anotar gasto (Mic & Camera icons)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = EmeraldPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(104.dp)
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
                                        text = "Anotar gasto",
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

                    // ? ¿Me lo compro? (Anti-Impulse Simulator)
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
                                imageVector = Icons.Rounded.HelpOutline,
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

            // Recent Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Últimos gastos",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${state.transactions.size} movimientos",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                }
            }

            if (state.transactions.isEmpty()) {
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
                                text = "Aún no tienes movimientos",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toca + para dictar un gasto, escribirlo o escanear un ticket.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(state.transactions.take(15), key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        primaryCurrency = settings.primaryCurrency,
                        onDelete = { onDeleteTransaction(tx) }
                    )
                }
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionItem,
    primaryCurrency: String,
    onDelete: (() -> Unit)? = null
) {
    val ext = LocalExtendedColors.current
    val isIncome = tx.kindEnum != TxKind.EXPENSE
    val amountColor = when {
        isIncome -> EmeraldPrimary
        tx.antExpense -> AmberAlert
        else -> MaterialTheme.colorScheme.onSurface
    }
    val sign = if (isIncome) "+" else "-"

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isIncome) ext.emeraldSoft
                        else if (tx.antExpense) ext.amberSoft
                        else ext.surfaceElevated
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(tx.category, isIncome),
                    contentDescription = tx.category,
                    tint = if (isIncome) EmeraldPrimary else if (tx.antExpense) AmberAlert else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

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
                    text = listOfNotNull(
                        tx.merchantRef?.takeIf { it.isNotBlank() } ?: tx.dateIso,
                        tx.pocketName
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$sign${formatCurrency(tx.amountPrimary, primaryCurrency)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                if (!tx.originalCurrency.equals(primaryCurrency, ignoreCase = true)) {
                    Text(
                        text = "${formatCurrency(tx.originalAmount, tx.originalCurrency)} ${tx.originalCurrency}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                }
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar movimiento",
                        tint = ext.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun categoryIcon(category: String, isIncome: Boolean): ImageVector {
    if (isIncome) return Icons.Rounded.Payments
    val lower = category.lowercase()
    return when {
        "café" in lower || "cafe" in lower -> Icons.Rounded.LocalCafe
        "snack" in lower || "delivery" in lower -> Icons.Rounded.Fastfood
        "comida" in lower || "almuerzo" in lower -> Icons.Rounded.Restaurant
        "transporte" in lower || "uber" in lower -> Icons.Rounded.DirectionsCar
        "suscrip" in lower -> Icons.Rounded.Subscriptions
        "vivienda" in lower || "servicio" in lower -> Icons.Rounded.Home
        "compra" in lower -> Icons.Rounded.ShoppingBag
        else -> Icons.Rounded.Bolt
    }
}
