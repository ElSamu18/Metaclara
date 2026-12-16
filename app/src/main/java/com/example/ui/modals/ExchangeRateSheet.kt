package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyRate
import com.example.data.model.RateOrigin
import com.example.data.model.UserSettings
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.LocalModalKeyboardOpen
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.RateSyncUiState
import com.example.util.ExactCurrencyMath
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExchangeRateSheet(
    settings: UserSettings,
    rateSyncState: RateSyncUiState,
    rateHistory: List<DailyRate>,
    onSwitchCurrency: (String) -> Unit,
    onRefreshAutoRate: () -> Unit,
    onSave: (String, String, Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var primaryCurr by rememberSaveable(settings.primaryCurrency) { mutableStateOf(settings.primaryCurrency) }
    var secondaryCurr by rememberSaveable(settings.secondaryCurrency) { mutableStateOf(settings.secondaryCurrency) }
    var rateText by rememberSaveable(settings.exchangeRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", settings.exchangeRate))
    }
    var dailyLimitText by rememberSaveable(settings.dailyLimitPrimary) {
        mutableStateOf(String.format(Locale.US, "%.2f", settings.dailyLimitPrimary))
    }

    LaunchedEffect(settings.exchangeRate, settings.primaryCurrency) {
        primaryCurr = settings.primaryCurrency
        rateText = String.format(Locale.US, "%.2f", settings.exchangeRate)
    }

    val parsedRate = rateText.trim().replace(',', '.').toDoubleOrNull()
    val parsedLimit = dailyLimitText.trim().replace(',', '.').toDoubleOrNull()

    val originColor = when (rateSyncState.origin) {
        RateOrigin.AUTO_BCV, RateOrigin.AUTO_USDT -> EmeraldPrimary
        RateOrigin.OFFLINE -> AmberAlert
        RateOrigin.MANUAL -> ext.textSecondary
    }
    val updatedLabel = remember(rateSyncState.lastUpdatedAtMillis) {
        if (rateSyncState.lastUpdatedAtMillis > 0L) {
            SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(rateSyncState.lastUpdatedAtMillis))
        } else {
            "Hoy"
        }
    }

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
                    text = "Monedas y Tasa de Cambio",
                    style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("exchange_rate_sheet_close_button")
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

            // Current source status pill + 1-tap auto-fetch button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = originColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, originColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Origen: ${rateSyncState.origin.badgeLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = originColor
                        )
                        Text(
                            text = "Última actualización: $updatedLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = onRefreshAutoRate,
                        enabled = !rateSyncState.isRefreshing,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                        modifier = Modifier.testTag("sheet_refresh_auto_rate_button")
                    ) {
                        if (rateSyncState.isRefreshing) {
                            CircularProgressIndicator(
                                color = EmeraldPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Actualizar", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Moneda Principal (actualiza tasa automática al cambiar)",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("USD" to "USD (BCV)", "USDT" to "USDT (Paralelo)").forEach { (code, label) ->
                    FilterChip(
                        selected = primaryCurr == code,
                        onClick = {
                            if (primaryCurr != code) {
                                primaryCurr = code
                                onSwitchCurrency(code)
                            }
                        },
                        label = { Text(label) },
                        modifier = Modifier.testTag("sheet_currency_${code.lowercase()}")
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
                label = { Text("Editar tasa manualmente (1 $primaryCurr = ? Bs.)") },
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
                    .testTag("exchange_rate_input")
            )

            OutlinedTextField(
                value = dailyLimitText,
                onValueChange = { dailyLimitText = it },
                label = { Text("Límite diario recomendado ($primaryCurr)") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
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
            )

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
                                    text = "1 $primaryCurr = ${ExactCurrencyMath.formatRateVe(entry.rate)} Bs.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

                Spacer(modifier = Modifier.height(12.dp))
            }

            HorizontalDivider(color = ext.cardBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = if (isKeyboardOpen) 10.dp else 14.dp,
                        bottom = bottomSafePadding
                    )
            ) {
                Button(
                    onClick = {
                        val r = parsedRate ?: settings.exchangeRate
                        val d = parsedLimit ?: settings.dailyLimitPrimary
                        onSave(primaryCurr, secondaryCurr, r, d)
                        onDismiss()
                    },
                    enabled = (parsedRate ?: 0.0) > 0.0,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = EmeraldPrimary.copy(alpha = 0.42f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_exchange_rate_button")
                ) {
                    Text("Guardar tasa manual y límites", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
