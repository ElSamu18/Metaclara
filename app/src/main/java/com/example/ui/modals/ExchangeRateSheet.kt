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
import com.example.ui.theme.UsdtTeal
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
    onSave: (String, String, Double, Double, Double?, Double?) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val initialUsdRate = listOf(
        rateSyncState.lastKnownUsdRate,
        settings.usdRate,
        settings.exchangeRate
    ).firstOrNull { it > 0.0 } ?: settings.exchangeRate

    val initialUsdtRate = listOf(
        rateSyncState.lastKnownUsdtRate,
        settings.usdtRate,
        settings.exchangeRate
    ).firstOrNull { it > 0.0 } ?: settings.exchangeRate

    var primaryCurr by rememberSaveable(settings.primaryCurrency) { mutableStateOf(settings.primaryCurrency) }
    var secondaryCurr by rememberSaveable(settings.secondaryCurrency) { mutableStateOf(settings.secondaryCurrency) }
    var usdRateText by rememberSaveable(initialUsdRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialUsdRate))
    }
    var usdtRateText by rememberSaveable(initialUsdtRate) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialUsdtRate))
    }
    var dailyLimitText by rememberSaveable(settings.dailyLimitPrimary) {
        mutableStateOf(String.format(Locale.US, "%.2f", settings.dailyLimitPrimary))
    }

    LaunchedEffect(settings.primaryCurrency, initialUsdRate, initialUsdtRate) {
        primaryCurr = settings.primaryCurrency
        usdRateText = String.format(Locale.US, "%.2f", initialUsdRate)
        usdtRateText = String.format(Locale.US, "%.2f", initialUsdtRate)
    }

    val parsedUsdRate = usdRateText.trim().replace(',', '.').toDoubleOrNull()
    val parsedUsdtRate = usdtRateText.trim().replace(',', '.').toDoubleOrNull()
    val parsedLimit = dailyLimitText.trim().replace(',', '.').toDoubleOrNull()

    val originColor = when (rateSyncState.origin) {
        RateOrigin.AUTO_BCV -> EmeraldPrimary
        RateOrigin.AUTO_USDT -> UsdtTeal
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
                    text = "Tasas USD y USDT",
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
                                text = "Actualizado: $updatedLabel",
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
                            Text("Auto en línea", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Text(
                    text = "Referencia mostrada en barra superior",
                    style = MaterialTheme.typography.labelLarge,
                    color = ext.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("USD" to "USD (BCV)", "USDT" to "USDT (P2P)").forEach { (code, label) ->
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

                OutlinedTextField(
                    value = usdRateText,
                    onValueChange = { usdRateText = it },
                    label = {
                        Text(
                            if (rateSyncState.manualUsdPinned) {
                                "Tasa USD manual (1 USD = ? Bs.)"
                            } else {
                                "Tasa USD oficial (1 USD = ? Bs.)"
                            }
                        )
                    },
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
                    value = usdtRateText,
                    onValueChange = { usdtRateText = it },
                    label = {
                        Text(
                            if (rateSyncState.manualUsdtPinned) {
                                "Tasa USDT manual (1 USDT = ? Bs.)"
                            } else {
                                "Tasa USDT P2P (1 USDT = ? Bs.)"
                            }
                        )
                    },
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
                        .testTag("exchange_rate_usdt_input")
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
                        val validUsd = parsedUsdRate?.takeIf { it > 0.0 } ?: initialUsdRate
                        val validUsdt = parsedUsdtRate?.takeIf { it > 0.0 } ?: initialUsdtRate
                        val active = if (primaryCurr == "USDT") validUsdt else validUsd
                        val d = parsedLimit ?: settings.dailyLimitPrimary
                        onSave(primaryCurr, secondaryCurr, active, d, validUsd, validUsdt)
                        onDismiss()
                    },
                    enabled = (parsedUsdRate ?: 0.0) > 0.0 && (parsedUsdtRate ?: 0.0) > 0.0,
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
                    Text("Guardar tasas y límites", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
