package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class MovementTypeFilter(val label: String) {
    ALL("Todos"),
    INCOME("Ingresos (+)"),
    EXPENSE("Egresos (-)")
}

enum class MovementPeriodFilter(val label: String) {
    TODAY("Hoy"),
    WEEK("Esta semana"),
    MONTH("Este mes")
}

@Composable
fun MovementsScreen(
    state: MetaClaraDashboardState,
    onBack: () -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    var typeFilter by remember { mutableStateOf(MovementTypeFilter.ALL) }
    var periodFilter by remember { mutableStateOf(MovementPeriodFilter.MONTH) }

    BackHandler(onBack = onBack)

    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val monthPrefix = remember(todayIso) { todayIso.take(7) }
    val weekStartIso = remember(todayIso) {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply {
            time = Date()
            add(Calendar.DAY_OF_YEAR, -6)
        }
        fmt.format(cal.time)
    }

    val filtered = remember(state.transactions, typeFilter, periodFilter, todayIso, weekStartIso, monthPrefix) {
        state.transactions.filter { tx ->
            val matchesType = when (typeFilter) {
                MovementTypeFilter.ALL -> true
                MovementTypeFilter.INCOME -> tx.kindEnum != TxKind.EXPENSE
                MovementTypeFilter.EXPENSE -> tx.kindEnum == TxKind.EXPENSE
            }
            val matchesPeriod = when (periodFilter) {
                MovementPeriodFilter.TODAY -> tx.dateIso == todayIso
                MovementPeriodFilter.WEEK -> tx.dateIso >= weekStartIso && tx.dateIso <= todayIso
                MovementPeriodFilter.MONTH -> tx.dateIso.startsWith(monthPrefix)
            }
            matchesType && matchesPeriod
        }
    }

    val sumInUsd = remember(filtered) {
        ExactCurrencyMath.sumAmounts(filtered.filter { it.kindEnum != TxKind.EXPENSE }.map { it.frozenUsd })
    }
    val sumOutUsd = remember(filtered) {
        ExactCurrencyMath.sumAmounts(filtered.filter { it.kindEnum == TxKind.EXPENSE }.map { it.frozenUsd })
    }
    val netUsd = remember(sumInUsd, sumOutUsd) {
        ExactCurrencyMath.subtract(sumInUsd, sumOutUsd)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("movements_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver al inicio"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Historial de Movimientos",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${filtered.size} registro(s) · ${periodFilter.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            // Period summary bar
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Ingresos", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                        Text(
                            text = "+${ExactCurrencyMath.formatUsd(sumInUsd)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Egresos", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                        Text(
                            text = "-${ExactCurrencyMath.formatUsd(sumOutUsd)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CoralDanger
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Neto", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                        val netSign = if (netUsd >= 0.0) "+" else "-"
                        Text(
                            text = "$netSign${ExactCurrencyMath.formatUsd(kotlin.math.abs(netUsd))}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (netUsd >= 0.0) EmeraldPrimary else CoralDanger
                        )
                    }
                }
            }

            // Type Filters: Todos | Ingresos (+) | Egresos (-)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MovementTypeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = typeFilter == filter,
                        onClick = { typeFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("movements_type_${filter.name.lowercase()}")
                    )
                }
            }

            // Period Filters: Hoy | Esta semana | Este mes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MovementPeriodFilter.entries.forEach { period ->
                    FilterChip(
                        selected = periodFilter == period,
                        onClick = { periodFilter = period },
                        label = { Text(period.label) },
                        modifier = Modifier.testTag("movements_period_${period.name.lowercase()}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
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
                                    text = "Sin movimientos en este filtro",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Prueba cambiando el período o registra uno nuevo con el botón +.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            primaryCurrency = state.settings.primaryCurrency,
                            onEdit = { onEditTransaction(tx) },
                            onDelete = { onDeleteTransaction(tx) }
                        )
                    }
                }
            }
        }
    }
}
