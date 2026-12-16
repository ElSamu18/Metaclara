package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Goal
import com.example.data.model.UserSettings
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.LocalModalKeyboardOpen
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.util.ExactCurrencyMath
import java.util.Locale

private val WITHDRAW_REASON_SUGGESTIONS = listOf(
    "Emergencia",
    "Imprevisto",
    "Gasto necesario",
    "Otro"
)

@Composable
fun WithdrawGoalSheet(
    goal: Goal,
    settings: UserSettings,
    onConfirmWithdraw: (
        rawAmount: Double,
        monedaInput: String,
        reason: String,
        transferToAvailable: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val rate = settings.exchangeRate.coerceAtLeast(1.0)
    val savedPrimary = ExactCurrencyMath.roundMoney(goal.savedPrimary.coerceAtLeast(0.0))
    val savedBs = ExactCurrencyMath.convertUsdToBs(savedPrimary, rate)

    var useBs by rememberSaveable(goal.id) { mutableStateOf(false) }
    var amountText by rememberSaveable(goal.id) { mutableStateOf("") }
    var reasonText by rememberSaveable(goal.id) { mutableStateOf("Emergencia") }
    var transferToAvailable by rememberSaveable(goal.id) { mutableStateOf(true) }

    val parsedAmount = parseWithdrawDecimal(amountText) ?: 0.0
    val monedaInput = if (useBs) "VES" else "USD"
    val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
        rawAmount = parsedAmount,
        monedaDetectada = monedaInput,
        tasaDelDia = rate
    )
    val exceedsSaved = parsedAmount > 0.0 && calc.montoUsd > savedPrimary + 0.01
    val canConfirm = parsedAmount > 0.0 && !exceedsSaved && reasonText.isNotBlank()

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Disponer de meta",
                        style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isKeyboardOpen) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = AmberAlert,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("withdraw_goal_close_button")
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

            // Available saved pill + quick Max button
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.amberSoft,
                border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Disponible en esta meta",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )
                        Text(
                            text = "${formatCurrency(savedPrimary, settings.primaryCurrency)} · ${ExactCurrencyMath.formatBsVe(savedBs)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = {
                            val maxValue = if (useBs) savedBs else savedPrimary
                            amountText = String.format(Locale.US, "%.2f", maxValue)
                        },
                        modifier = Modifier.testTag("withdraw_goal_max_button")
                    ) {
                        Text("Máximo", color = AmberAlert, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 1. Monto a disponer + [ USD | Bs. ] toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto a disponer (${if (useBs) "Bs." else settings.primaryCurrency})") },
                    placeholder = { Text("Ej. 20.00") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    ),
                    isError = exceedsSaved,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .bringIntoViewOnFocus()
                        .testTag("withdraw_goal_amount_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.testTag("withdraw_goal_currency_toggle")
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        listOf(false to settings.primaryCurrency, true to "Bs.").forEach { (bsFlag, label) ->
                            val selected = useBs == bsFlag
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) AmberAlert else Color.Transparent)
                                    .clickable {
                                        if (useBs != bsFlag) {
                                            useBs = bsFlag
                                            if (parsedAmount > 0.0) {
                                                val converted = if (bsFlag) calc.montoBs else calc.montoUsd
                                                amountText = String.format(Locale.US, "%.2f", converted)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag(if (bsFlag) "withdraw_currency_ves" else "withdraw_currency_usd"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else ext.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (exceedsSaved) {
                Text(
                    text = "El monto (${ExactCurrencyMath.formatUsd(calc.montoUsd)}) excede lo ahorrado en esta meta (${formatCurrency(savedPrimary, settings.primaryCurrency)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralDanger,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.testTag("withdraw_goal_exceeds_error")
                )
            } else if (parsedAmount > 0.0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (useBs) {
                                "${ExactCurrencyMath.formatBsVe(calc.montoBs)} → ${ExactCurrencyMath.formatUsd(calc.montoUsd)} (Tasa ${ExactCurrencyMath.formatRateVe(rate)} Bs.)"
                            } else {
                                "${ExactCurrencyMath.formatUsd(calc.montoUsd)} → ${ExactCurrencyMath.formatBsVe(calc.montoBs)} (Tasa ${ExactCurrencyMath.formatRateVe(rate)} Bs.)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 2. Motivo o destino + 1-tap chips
            Text(
                text = "Motivo o destino",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WITHDRAW_REASON_SUGGESTIONS.forEach { suggestion ->
                    FilterChip(
                        selected = reasonText.equals(suggestion, ignoreCase = true),
                        onClick = { reasonText = suggestion },
                        label = { Text(suggestion) },
                        modifier = Modifier.testTag("withdraw_reason_chip_${suggestion.lowercase().replace(" ", "_")}")
                    )
                }
            }

            OutlinedTextField(
                value = reasonText,
                onValueChange = { reasonText = it },
                label = { Text("Describe brevemente el motivo") },
                placeholder = { Text("Ej. Reparación, consulta médica...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("withdraw_goal_reason_input")
            )

            // 3. ¿Qué pasará con este dinero? (2 opciones claras)
            Text(
                text = "¿Qué pasará con este dinero?",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )

            WithdrawDestinationCard(
                selected = transferToAvailable,
                icon = Icons.Rounded.AccountBalanceWallet,
                accent = EmeraldPrimary,
                title = "Pasar a mi saldo disponible",
                description = "Resta el monto de la meta y lo suma a Disponible hoy para usarlo en el día.",
                onClick = { transferToAvailable = true },
                tag = "withdraw_option_to_available"
            )

            WithdrawDestinationCard(
                selected = !transferToAvailable,
                icon = Icons.Rounded.ReceiptLong,
                accent = AmberAlert,
                title = "Usar en un gasto directo",
                description = "Resta de la meta y registra un egreso en tu historial con el motivo indicado, sin alterar Disponible hoy.",
                onClick = { transferToAvailable = false },
                tag = "withdraw_option_direct_expense"
            )

                Spacer(modifier = Modifier.height(12.dp))
            }

            HorizontalDivider(color = ext.cardBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = if (isKeyboardOpen) 10.dp else 14.dp,
                        bottom = bottomSafePadding
                    ),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("withdraw_goal_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        if (canConfirm) {
                            onConfirmWithdraw(
                                parsedAmount,
                                monedaInput,
                                reasonText.trim(),
                                transferToAvailable
                            )
                        }
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (transferToAvailable) EmeraldPrimary else AmberAlert,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("withdraw_goal_confirm_button")
                ) {
                    Text("Confirmar retiro", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun WithdrawDestinationCard(
    selected: Boolean,
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
    tag: String
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.12f) else ext.surfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else ext.cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Seleccionado",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun parseWithdrawDecimal(raw: String): Double? {
    val clean = raw.trim().replace(" ", "")
    if (clean.isEmpty()) return null
    val normalized = when {
        clean.contains(',') && clean.contains('.') -> {
            if (clean.lastIndexOf(',') > clean.lastIndexOf('.')) clean.replace(".", "").replace(',', '.')
            else clean.replace(",", "")
        }
        clean.contains(',') -> clean.replace(',', '.')
        else -> clean
    }
    return normalized.toDoubleOrNull()
}
