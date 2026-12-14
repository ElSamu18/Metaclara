package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.WeeklyAuditReport
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.AuditAiState
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.CsvExportHelper

private enum class CsvFilter(val label: String) {
    ALL("Todos"),
    ANT_ONLY("Solo hormiga"),
    INCOME_ONLY("Solo ingresos")
}

@Composable
fun AuditorScreen(
    state: MetaClaraDashboardState,
    auditState: AuditAiState,
    onRunAudit: () -> Unit,
    onAcceptMicroChallenge: (WeeklyAuditReport) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val settings = state.settings
    var selectedCsvFilter by remember { mutableStateOf(CsvFilter.ALL) }

    val filteredForCsv = remember(state.transactions, selectedCsvFilter) {
        when (selectedCsvFilter) {
            CsvFilter.ALL -> state.transactions
            CsvFilter.ANT_ONLY -> state.transactions.filter { it.antExpense }
            CsvFilter.INCOME_ONLY -> state.transactions.filter { it.kindEnum != TxKind.EXPENSE }
        }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Gamification Streak & AI Audit Launcher Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(ext.emeraldSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Racha de Ahorro: ${settings.streakDays} días",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Sin gastos hormiga ni excesos diarios",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.textSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onRunAudit,
                            enabled = auditState !is AuditAiState.Loading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("run_ai_audit_button")
                        ) {
                            if (auditState is AuditAiState.Loading) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Ejecutando auditoría Python + IA...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analizar últimos 30 días con IA", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            when (auditState) {
                is AuditAiState.Idle -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "¿Qué descubre el Auditor IA?",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "• Tus 3 principales fugas de dinero (horarios y categorías críticas).\n• Gráfico exacto calculado con ejecución de código Python.\n• 1 micro-reto semanal accionable adaptado a tus hábitos.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                            }
                        }
                    }
                }

                is AuditAiState.Loading -> Unit

                is AuditAiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ext.coralSoft,
                            border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = auditState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralDanger,
                                modifier = Modifier.padding(16.dp)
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

            // Export CSV Section
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Exportar historial CSV",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CsvFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedCsvFilter == filter,
                                    onClick = { selectedCsvFilter = filter },
                                    label = { Text(filter.label) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                if (filteredForCsv.isEmpty()) {
                                    onShowMessage("No hay movimientos para exportar con este filtro.")
                                } else {
                                    CsvExportHelper.exportTransactionsCsv(
                                        context = context,
                                        transactions = filteredForCsv,
                                        primaryCurrency = settings.primaryCurrency
                                    ).onSuccess { shareIntent ->
                                        context.startActivity(shareIntent)
                                    }.onFailure {
                                        onShowMessage("No se pudo generar el CSV.")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = EmeraldPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Descargar CSV (${filteredForCsv.size} registros)")
                        }
                    }
                }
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

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Summary + Donut Chart Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Gasto 30 días",
                            style = MaterialTheme.typography.bodyMedium,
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
                            text = "Gastos hormiga (${report.antExpensePercent}%)",
                            style = MaterialTheme.typography.bodyMedium,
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
                    Spacer(modifier = Modifier.height(18.dp))
                    CategoryDonutBreakdown(
                        categories = report.categories.take(5),
                        colors = chartColors,
                        primaryCurrency = primaryCurrency
                    )
                }
            }
        }

        // Top 3 Leaks
        if (report.leaks.isNotEmpty()) {
            Text(
                text = "3 Principales fugas de dinero",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            report.leaks.take(3).forEach { leak ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.amberSoft,
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = leak.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = leak.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatCurrency(leak.impactPrimary, primaryCurrency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = CoralDanger
                        )
                    }
                }
            }
        }

        // Actionable Micro-Challenge
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ext.emeraldSoft,
            border = BorderStroke(1.5.dp, EmeraldPrimary.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Micro-reto de la semana",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = report.microChallengeTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.microChallengeDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onAcceptMicroChallenge,
                    shape = RoundedCornerShape(14.dp),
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
        Canvas(modifier = Modifier.size(120.dp)) {
            val strokeWidth = 22.dp.toPx()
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

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.category,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${formatCurrency(item.totalPrimary, primaryCurrency)} (${item.percentage.toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textSecondary
                    )
                }
            }
        }
    }
}
