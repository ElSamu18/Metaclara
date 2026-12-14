package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.UserSettings
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun incomeShiftDateIso(daysOffset: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance().apply {
        time = Date()
        add(Calendar.DAY_OF_YEAR, daysOffset)
    }
    return fmt.format(cal.time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomeSplitSheet(
    settings: UserSettings,
    pockets: List<Pocket>,
    resolveRateForDate: (String) -> Double,
    onConfirmSplit: (String, Double, String, Map<String, Int>, String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val splitPockets = remember(pockets) {
        pockets.filter { it.kindEnum != PocketKind.RECEIVABLE }
    }
    val todayIso = remember { incomeShiftDateIso(0) }
    val yesterdayIso = remember { incomeShiftDateIso(-1) }

    var title by remember { mutableStateOf("Ingreso") }
    var amountText by remember { mutableStateOf("500") }
    var useSecondary by remember { mutableStateOf(false) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val percentages = remember(splitPockets) {
        mutableStateMapOf<String, Int>().apply {
            val totalInit = splitPockets.sumOf { it.allocationPercent.toInt() }
            if (totalInit == 100) {
                splitPockets.forEach { put(it.id, it.allocationPercent.toInt()) }
            } else if (splitPockets.isNotEmpty()) {
                val base = 100 / splitPockets.size
                splitPockets.forEachIndexed { idx, p ->
                    put(p.id, if (idx == 0) 100 - base * (splitPockets.size - 1) else base)
                }
            }
        }
    }

    val activeCurrency = if (useSecondary) settings.secondaryCurrency else settings.primaryCurrency
    val appliedRate = resolveRateForDate(selectedDateIso)
    val rawAmount = amountText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val amountPrimary = if (useSecondary) {
        ExactCurrencyMath.convertBsToUsd(rawAmount, appliedRate)
    } else {
        ExactCurrencyMath.roundMoney(rawAmount)
    }
    val totalPercent = splitPockets.sumOf { percentages[it.id] ?: 0 }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CallSplit, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Repartir Ingreso",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Origen del ingreso") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto ($activeCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = !useSecondary,
                    onClick = { useSecondary = false },
                    label = { Text(settings.primaryCurrency) }
                )
                FilterChip(
                    selected = useSecondary,
                    onClick = { useSecondary = true },
                    label = { Text(settings.secondaryCurrency) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedDateIso == todayIso,
                    onClick = { selectedDateIso = todayIso },
                    label = { Text("Hoy") }
                )
                FilterChip(
                    selected = selectedDateIso == yesterdayIso,
                    onClick = { selectedDateIso = yesterdayIso },
                    label = { Text("Ayer") }
                )
                Text(
                    text = "Tasa $selectedDateIso: ${String.format(Locale.US, "%.2f", appliedRate)} Bs.",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total asignado: $totalPercent%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (totalPercent == 100) EmeraldPrimary else AmberAlert
                )
                if (totalPercent != 100 && splitPockets.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            val diff = 100 - totalPercent
                            val target = splitPockets.first()
                            val current = percentages[target.id] ?: 0
                            percentages[target.id] = (current + diff).coerceIn(0, 100)
                        }
                    ) {
                        Text("Ajustar a 100%", color = EmeraldPrimary)
                    }
                }
            }

            splitPockets.forEach { pocket ->
                val pct = percentages[pocket.id] ?: 0
                val sharePrimary = ExactCurrencyMath.divide(
                    ExactCurrencyMath.multiply(amountPrimary, pct.toDouble()),
                    100.0
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${pocket.name} ($pct%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatCurrency(sharePrimary, settings.primaryCurrency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }
                        Slider(
                            value = pct.toFloat(),
                            onValueChange = { percentages[pocket.id] = it.roundToInt() },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = EmeraldPrimary,
                                activeTrackColor = EmeraldPrimary
                            )
                        )
                    }
                }
            }

            if (totalPercent != 100) {
                Text(
                    text = "Los porcentajes deben sumar exactamente 100% para repartir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralDanger
                )
            }

            Button(
                onClick = {
                    if (rawAmount > 0.0 && totalPercent == 100) {
                        onConfirmSplit(title.trim(), rawAmount, activeCurrency, percentages.toMap(), selectedDateIso)
                    }
                },
                enabled = rawAmount > 0.0 && totalPercent == 100,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_income_split_button")
            ) {
                Text("Repartir e Ingresar", color = Color.White, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
