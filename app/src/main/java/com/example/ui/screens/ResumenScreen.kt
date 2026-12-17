package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.WeeklyAuditReport
import com.example.data.remote.APP_VERSION
import com.example.ui.components.ToastKind
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.UsdtTeal
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.AuditAiState
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.CsvExportHelper
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class ResumenTypeFilter(val label: String) {
    ALL("Todos"),
    INCOME("Ingresos"),
    EXPENSE("Egresos"),
    TRANSFER("Traspasos")
}

enum class ResumenPeriodFilter(val label: String) {
    ALL_TIME("Todo"),
    TODAY("Hoy"),
    WEEK("Semana"),
    MONTH("Este mes")
}

@Composable
fun ResumenScreen(
    state: MetaClaraDashboardState,
    auditState: AuditAiState,
    soundsEnabled: Boolean = true,
    onToggleSounds: (Boolean) -> Unit = {},
    onPlayTap: () -> Unit = {},
    onRunAudit: () -> Unit,
    onAcceptMicroChallenge: (WeeklyAuditReport) -> Unit,
    onEditTransaction: (TransactionItem) -> Unit,
    onDeleteTransaction: (TransactionItem) -> Unit,
    onSelectTransaction: (TransactionItem) -> Unit = {},
    onOpenHelp: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenShare: () -> Unit = {},
    onShowMessage: (String, ToastKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val settings = state.settings

    var typeFilter by remember { mutableStateOf(ResumenTypeFilter.ALL) }
    var periodFilter by remember { mutableStateOf(ResumenPeriodFilter.ALL_TIME) }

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

    val filteredTransactions = remember(
        state.transactions,
        typeFilter,
        periodFilter,
        todayIso,
        weekStartIso,
        monthPrefix
    ) {
        state.transactions.filter { tx ->
            val matchesType = when (typeFilter) {
                ResumenTypeFilter.ALL -> true
                ResumenTypeFilter.INCOME -> tx.kindEnum == TxKind.INCOME || tx.kindEnum == TxKind.REPAYMENT
                ResumenTypeFilter.EXPENSE -> tx.kindEnum == TxKind.EXPENSE
                ResumenTypeFilter.TRANSFER -> tx.kindEnum == TxKind.TRANSFER
            }
            val matchesPeriod = when (periodFilter) {
                ResumenPeriodFilter.ALL_TIME -> true
                ResumenPeriodFilter.TODAY -> tx.dateIso == todayIso
                ResumenPeriodFilter.WEEK -> tx.dateIso >= weekStartIso && tx.dateIso <= todayIso
                ResumenPeriodFilter.MONTH -> tx.dateIso.startsWith(monthPrefix)
            }
            matchesType && matchesPeriod
        }
    }

    val sumInUsd = remember(filteredTransactions) {
        ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter { it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT }
                .map { it.frozenUsd }
        )
    }
    val sumOutUsd = remember(filteredTransactions) {
        ExactCurrencyMath.sumAmounts(filteredTransactions.filter { it.kindEnum == TxKind.EXPENSE }.map { it.frozenUsd })
    }
    val netUsd = remember(sumInUsd, sumOutUsd) {
        ExactCurrencyMath.subtract(sumInUsd, sumOutUsd)
    }
    val netUsdOnly = remember(filteredTransactions) {
        val inNonUsdt = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter {
                    (it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT) &&
                        !it.originalCurrency.equals("USDT", ignoreCase = true)
                }
                .map { it.frozenUsd }
        )
        val outNonUsdt = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter {
                    it.kindEnum == TxKind.EXPENSE &&
                        !it.originalCurrency.equals("USDT", ignoreCase = true)
                }
                .map { it.frozenUsd }
        )
        ExactCurrencyMath.subtract(inNonUsdt, outNonUsdt)
    }
    val netUsdtOnly = remember(filteredTransactions) {
        val inUsdt = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter {
                    (it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT) &&
                        it.originalCurrency.equals("USDT", ignoreCase = true)
                }
                .map { it.frozenUsd }
        )
        val outUsdt = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter {
                    it.kindEnum == TxKind.EXPENSE &&
                        it.originalCurrency.equals("USDT", ignoreCase = true)
                }
                .map { it.frozenUsd }
        )
        ExactCurrencyMath.subtract(inUsdt, outUsdt)
    }
    val netBsEquivalent = remember(filteredTransactions) {
        val inBs = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter { it.kindEnum == TxKind.INCOME || it.kindEnum == TxKind.REPAYMENT }
                .map { it.frozenBs }
        )
        val outBs = ExactCurrencyMath.sumAmounts(
            filteredTransactions
                .filter { it.kindEnum == TxKind.EXPENSE }
                .map { it.frozenBs }
        )
        ExactCurrencyMath.subtract(inBs, outBs)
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
            // 1. Direct Streak + AI Audit Launcher (No info card)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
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
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ext.emeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Racha actual: ${settings.streakDays} días",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Auditoría inteligente de tus últimos 30 días",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                            }

                            IconButton(
                                onClick = onOpenHelp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("help_onboarding_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = "Ver guía inicial",
                                    tint = ext.textSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onRunAudit,
                            enabled = auditState !is AuditAiState.Loading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("run_ai_audit_button")
                        ) {
                            if (auditState is AuditAiState.Loading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Analizando tus gastos...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analizar mis gastos con IA", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // AI Audit Result (only Error or Success; no Idle info box)
            when (auditState) {
                is AuditAiState.Idle, is AuditAiState.Loading -> Unit
                is AuditAiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ext.coralSoft,
                            border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = auditState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralDanger,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                is AuditAiState.Success -> {
                    val report = auditState.report
                    item {
                        AuditReportSection(
                            report = report,
                            primaryCurrency = settings.primaryCurrency,
                            onAcceptMicroChallenge = { onAcceptMicroChallenge(report) }
                        )
                    }
                }
            }

            // 2. Full Filterable Transaction History + CSV Export
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Historial (${filteredTransactions.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        OutlinedButton(
                            onClick = {
                                if (filteredTransactions.isEmpty()) {
                                    onShowMessage("Sin movimientos para exportar", ToastKind.WARNING)
                                } else {
                                    onPlayTap()
                                    CsvExportHelper.exportTransactionsCsv(
                                        context = context,
                                        transactions = filteredTransactions,
                                        primaryCurrency = settings.primaryCurrency
                                    ).onSuccess { shareIntent ->
                                        onShowMessage("CSV listo para compartir", ToastKind.SUCCESS)
                                        context.startActivity(shareIntent)
                                    }.onFailure {
                                        onShowMessage("No se pudo generar el CSV", ToastKind.ERROR)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Exportar CSV",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar CSV", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    // Compact summary of filtered movements
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Ingresos", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                    Text(
                                        text = "+${formatCurrency(sumInUsd, "USD")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Egresos", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                    Text(
                                        text = "-${formatCurrency(sumOutUsd, "USD")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CoralDanger
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Balance", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                    val netSign = if (netUsd >= 0.0) "+" else "-"
                                    Text(
                                        text = "$netSign${formatCurrency(abs(netUsd), "USD")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (netUsd >= 0.0) EmeraldPrimary else CoralDanger
                                    )
                                }
                            }

                            HorizontalDivider(color = ext.cardBorder)

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("resumen_currency_breakdown_row"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val usdPrefix = if (netUsdOnly >= 0.0) "+" else "-"
                                    val usdtPrefix = if (netUsdtOnly >= 0.0) "+" else "-"
                                    Surface(
                                        color = ext.emeraldSoft,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "USD: $usdPrefix${formatCurrency(abs(netUsdOnly), "USD")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EmeraldPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        color = UsdtTeal.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "USDT: $usdtPrefix${String.format(Locale.US, "%,.2f", abs(netUsdtOnly))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = UsdtTeal,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                val bsPrefix = if (netBsEquivalent >= 0.0) "" else "-"
                                Text(
                                    text = "≈ $bsPrefix${ExactCurrencyMath.formatBsVe(abs(netBsEquivalent))} (histórico congelado)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.textSecondary,
                                    modifier = Modifier.testTag("resumen_total_bs_equivalent")
                                )
                            }
                        }
                    }

                    // Type filter chips: Todos | Ingresos | Egresos | Traspasos
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ResumenTypeFilter.entries.forEach { filter ->
                            val selected = typeFilter == filter
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                border = if (selected) null else BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { typeFilter = filter }
                                    .testTag("resumen_type_${filter.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }

                    // Period filter chips: Todo | Hoy | Semana | Este mes
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResumenPeriodFilter.entries.forEach { period ->
                            FilterChip(
                                selected = periodFilter == period,
                                onClick = { periodFilter = period },
                                label = { Text(period.label) },
                                modifier = Modifier.testTag("resumen_period_${period.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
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
                                text = "Sin movimientos en este filtro",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Prueba cambiando el tipo o período.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredTransactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        primaryCurrency = settings.primaryCurrency,
                        onClick = { onSelectTransaction(tx) },
                        onEdit = if (tx.kindEnum == TxKind.TRANSFER) null else ({ onEditTransaction(tx) }),
                        onDelete = { onDeleteTransaction(tx) }
                    )
                }
            }

            // 3. Minimalist audio feedback preference card
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onToggleSounds(!soundsEnabled) }
                        .testTag("resumen_sounds_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (soundsEnabled) ext.emeraldSoft
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (soundsEnabled) {
                                    Icons.Rounded.VolumeUp
                                } else {
                                    Icons.Rounded.VolumeOff
                                },
                                contentDescription = null,
                                tint = if (soundsEnabled) EmeraldPrimary else ext.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Efectos de sonido",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (soundsEnabled) {
                                    "Tonos sutiles al registrar o cumplir metas"
                                } else {
                                    "Silenciados (ideal para lugares públicos)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        Switch(
                            checked = soundsEnabled,
                            onCheckedChange = onToggleSounds,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = EmeraldPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("resumen_sounds_switch")
                        )
                    }
                }
            }

            // 4. Share MetaClara Card (QR & link)
            item {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenShare)
                        .testTag("resumen_share_app_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ext.emeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Compartir MetaClara 📲",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Muestra el código QR o envía el enlace para que tus amigos ahorren",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                        }

                        Button(
                            onClick = onOpenShare,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("resumen_open_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ver QR y enlace para compartir",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Discrete voluntary Venezuelan talent support entry card
            item {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onOpenSupport)
                        .testTag("resumen_support_talent_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(ext.emeraldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = CoralDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Apoya el talento venezolano 🇻🇪",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "App gratuita, sin anuncios ni suscripciones · Binance Pay (0% comisión)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenSupport,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("resumen_open_support_button")
                        ) {
                            Text(
                                text = "Ver Binance Pay para apoyar",
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Discrete app version footer
            item {
                Text(
                    text = "MetaClara v$APP_VERSION",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp)
                        .testTag("resumen_app_version_footer")
                )
            }
        }
    }
}

@Composable
private fun AuditReportSection(
    report: WeeklyAuditReport,
    primaryCurrency: String,
    onAcceptMicroChallenge: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val chartColors = listOf(EmeraldPrimary, AmberAlert, SkyInfo, CoralDanger, VioletAccent)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Gasto 30 días",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                        Text(
                            text = formatCurrency(report.total30DaysPrimary, primaryCurrency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Hormiga (${report.antExpensePercent}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberAlert
                        )
                        Text(
                            text = formatCurrency(report.antExpenseTotalPrimary, primaryCurrency),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = AmberAlert
                        )
                    }
                }

                if (report.categories.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    CategoryDonutBreakdown(
                        categories = report.categories.take(5),
                        colors = chartColors,
                        primaryCurrency = primaryCurrency
                    )
                }
            }
        }

        if (report.leaks.isNotEmpty()) {
            Text(
                text = "3 principales hallazgos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            report.leaks.take(3).forEach { leak ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.amberSoft,
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leak.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = leak.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCurrency(leak.impactPrimary, primaryCurrency),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = CoralDanger
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ext.emeraldSoft,
            border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Micro-reto semanal",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.microChallengeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.microChallengeDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onAcceptMicroChallenge,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aceptar reto (Ahorro est. ${formatCurrency(report.estimatedWeeklySavingsPrimary, primaryCurrency)})",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDonutBreakdown(
    categories: List<CategoryBreakdownItem>,
    colors: List<Color>,
    primaryCurrency: String
) {
    val ext = LocalExtendedColors.current
    val total = categories.sumOf { it.totalPrimary }.coerceAtLeast(1.0)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(110.dp)) {
            val strokeWidth = 20.dp.toPx()
            var startAngle = -90f
            categories.forEachIndexed { idx, item ->
                val sweep = ((item.totalPrimary / total) * 360.0).toFloat().coerceAtLeast(4f)
                drawArc(
                    color = colors[idx % colors.size],
                    startAngle = startAngle,
                    sweepAngle = sweep - 3f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                startAngle += sweep
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEachIndexed { idx, item ->
                val dotColor = colors[idx % colors.size]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${formatCurrency(item.totalPrimary, primaryCurrency)} (${item.percentage.toInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                }
            }
        }
    }
}
