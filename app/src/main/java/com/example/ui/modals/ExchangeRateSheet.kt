package com.example.ui.modals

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.UserSettings
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExchangeRateSheet(
    settings: UserSettings,
    onSave: (String, String, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var primaryCurr by remember { mutableStateOf(settings.primaryCurrency) }
    var secondaryCurr by remember { mutableStateOf(settings.secondaryCurrency) }
    var rateText by remember { mutableStateOf(settings.exchangeRate.toString()) }
    var dailyLimitText by remember { mutableStateOf(settings.dailyLimitPrimary.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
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
                listOf("USD", "USDT", "EUR").forEach { code ->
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
                listOf("MXN", "VES", "COP", "ARS", "PEN", "CLP").forEach { code ->
                    FilterChip(
                        selected = secondaryCurr == code,
                        onClick = { secondaryCurr = code },
                        label = { Text(code) }
                    )
                }
            }

            OutlinedTextField(
                value = rateText,
                onValueChange = { rateText = it },
                label = { Text("Tasa activa (1 $primaryCurr = ? $secondaryCurr)") },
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
                    val r = rateText.toDoubleOrNull() ?: settings.exchangeRate
                    val d = dailyLimitText.toDoubleOrNull() ?: settings.dailyLimitPrimary
                    onSave(primaryCurr, secondaryCurr, r, d)
                    onDismiss()
                },
                enabled = (rateText.toDoubleOrNull() ?: 0.0) > 0.0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_exchange_rate_button")
            ) {
                Text("Guardar tasa y límites", color = Color.White, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
