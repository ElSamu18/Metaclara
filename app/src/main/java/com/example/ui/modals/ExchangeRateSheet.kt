package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyRate
import com.example.data.model.UserSettings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeRateSheet(
    settings: UserSettings,
    rateHistory: List<DailyRate>,
    onSave: (String, String, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var primaryCurr by remember { mutableStateOf(settings.primaryCurrency) }
    var secondaryCurr by remember { mutableStateOf(settings.secondaryCurrency) }
    var rateText by remember { mutableStateOf(String.format(Locale.US, "%.2f", settings.exchangeRate)) }
    var dailyLimitText by remember { mutableStateOf(String.format(Locale.US, "%.2f", settings.dailyLimitPrimary)) }

    val parsedRate = rateText.trim().replace(',', '.').toDoubleOrNull()
    val parsedLimit = dailyLimitText.trim().replace(',', '.').toDoubleOrNull()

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
            Text(
                text = "Monedas y Tasa de Cambio",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Moneda Principal",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("USD", "USDT").forEach { code ->
                    FilterChip(
                        selected = primaryCurr == code,
                        onClick = { primaryCurr = code },
                        label = { Text(code) }
                    )
                }
            }

            Text(
                text = "Moneda Secundaria / Local",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = secondaryCurr == "VES",
                    onClick = { secondaryCurr = "VES" },
                    label = { Text("VES (Bolívares)") }
                )
            }

            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it },
                label = { Text("Tasa de hoy (1 $primaryCurr = ? Bs.)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exchange_rate_input")
            )

            OutlinedTextField(
                value = dailyLimitText,
                onValueChange = { dailyLimitText = it },
                label = { Text("Límite diario recomendado ($primaryCurr)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val r = parsedRate ?: settings.exchangeRate
                    val d = parsedLimit ?: settings.dailyLimitPrimary
                    onSave(primaryCurr, secondaryCurr, r, d)
                    onDismiss()
                },
                enabled = (parsedRate ?: 0.0) > 0.0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_exchange_rate_button")
            ) {
                Text("Guardar tasa y límites", color = Color.White, fontWeight = FontWeight.Bold)
            }

            if (rateHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Historial de tasas diarias",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rateHistory.take(7).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.dateIso,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.textSecondary
                                )
                                Text(
                                    text = "1 $primaryCurr = ${String.format(Locale.US, "%.2f", entry.rate)} Bs.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
