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
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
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
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.util.ExactCurrencyMath
import java.util.Locale

private val DIRECT_INCOME_SOURCE_CHIPS = listOf(
    "Binance / Ahorro",
    "Pago recibido",
    "Trabajo extra",
    "Efectivo aparte"
)

@Composable
fun ContributeGoalSheet(
    goal: Goal,
    settings: UserSettings,
    availableTodayPrimary: Double,
    onConfirmContribute: (
        rawAmount: Double,
        monedaInput: String,
        fromAvailable: Boolean,
        conceptNote: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val rate = settings.exchangeRate.coerceAtLeast(1.0)
    val safeAvailableUsd = ExactCurrencyMath.roundMoney(availableTodayPrimary.coerceAtLeast(0.0))
    val safeAvailableBs = ExactCurrencyMath.convertUsdToBs(safeAvailableUsd, rate)

    var useBs by rememberSaveable(goal.id) { mutableStateOf(false) }
    var amountText by rememberSaveable(goal.id) { mutableStateOf("") }
    var fromAvailable by rememberSaveable(goal.id) { mutableStateOf(true) }
    var conceptNote by rememberSaveable(goal.id) { mutableStateOf("Binance / Ahorro") }

    val parsedAmount = parseContributeDecimal(amountText) ?: 0.0
    val monedaInput = if (useBs) "VES" else "USD"
    val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
        rawAmount = parsedAmount,
        monedaDetectada = monedaInput,
        tasaDelDia = rate
    )

    val insufficientAvailable = fromAvailable && (
        safeAvailableUsd <= 0.0 ||
            (parsedAmount > 0.0 && calc.montoUsd > safeAvailableUsd + 0.001)
        )
    val canConfirm = parsedAmount > 0.0 && !insufficientAvailable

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
                        text = "Abonar a meta",
                        style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!isKeyboardOpen) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("contribute_goal_close_button")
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

            // Current Goal Progress + Available Balance pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.emeraldSoft,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.38f)),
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
                            text = "Ahorrado en esta meta",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )
                        Text(
                            text = "${formatCurrency(goal.savedPrimary, settings.primaryCurrency)} de ${formatCurrency(goal.targetPrimary, settings.primaryCurrency)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (fromAvailable && safeAvailableUsd > 0.0) {
                        TextButton(
                            onClick = {
                                val maxVal = if (useBs) safeAvailableBs else safeAvailableUsd
                                amountText = String.format(Locale.US, "%.2f", maxVal)
                            },
                            modifier = Modifier.testTag("contribute_goal_max_available_button")
                        ) {
                            Text("Usar todo", color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Amount + [ USD | Bs. ] toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto a abonar (${if (useBs) "Bs." else settings.primaryCurrency})") },
                    placeholder = { Text("Ej. 25.00") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = if (fromAvailable) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    ),
                    isError = fromAvailable && parsedAmount > 0.0 && insufficientAvailable,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .bringIntoViewOnFocus()
                        .testTag("contribute_goal_amount_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.testTag("contribute_goal_currency_toggle")
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        listOf(false to settings.primaryCurrency, true to "Bs.").forEach { (bsFlag, label) ->
                            val selected = useBs == bsFlag
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) EmeraldPrimary else Color.Transparent)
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
                                    .testTag(if (bsFlag) "contribute_currency_ves" else "contribute_currency_usd"),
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

            if (parsedAmount > 0.0) {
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
                            tint = EmeraldPrimary,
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

            // Money Origin Selector (Option A vs Option B)
            Text(
                text = "Origen del dinero",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )

            ContributeOriginCard(
                selected = fromAvailable,
                icon = Icons.Rounded.AccountBalanceWallet,
                accent = if (insufficientAvailable) CoralDanger else SkyInfo,
                title = "Desde mi \"Disponible hoy\"",
                badgeText = "Disponible: ${formatCurrency(safeAvailableUsd, settings.primaryCurrency)}",
                description = "Mueve dinero de tu saldo disponible a esta meta y registra un traspaso neutro.",
                onClick = { fromAvailable = true },
                tag = "contribute_option_from_available"
            )

            ContributeOriginCard(
                selected = !fromAvailable,
                icon = Icons.Rounded.AddCard,
                accent = EmeraldPrimary,
                title = "Es un ingreso nuevo directo a esta meta",
                badgeText = "Registra + Ingreso",
                description = "Para dinero recibido aparte (ej. Binance o cuenta de ahorro). Crea un + Ingreso real con tasa congelada sin tocar tu Disponible hoy.",
                onClick = { fromAvailable = false },
                tag = "contribute_option_direct_income"
            )

            if (insufficientAvailable) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.coralSoft,
                    border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contribute_insufficient_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = CoralDanger,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Saldo disponible insuficiente. Registra primero un ingreso o selecciona 'Es un ingreso nuevo directo a la meta'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralDanger,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (!fromAvailable) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Origen del ingreso directo",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DIRECT_INCOME_SOURCE_CHIPS.forEach { chip ->
                            FilterChip(
                                selected = conceptNote.equals(chip, ignoreCase = true),
                                onClick = { conceptNote = chip },
                                label = { Text(chip) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = conceptNote,
                        onValueChange = { conceptNote = it },
                        label = { Text("Concepto del ingreso (opcional)") },
                        placeholder = { Text("Ej. Ahorro en Binance, bono...") },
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
                            .testTag("contribute_goal_concept_input")
                    )
                }
            }

                Spacer(modifier = Modifier.height(14.dp))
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
                        .testTag("contribute_goal_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        if (canConfirm) {
                            onConfirmContribute(
                                parsedAmount,
                                monedaInput,
                                fromAvailable,
                                conceptNote
                            )
                        }
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White,
                        disabledContainerColor = EmeraldPrimary.copy(alpha = 0.42f),
                        disabledContentColor = Color.White.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("contribute_goal_confirm_button")
                ) {
                    Text(
                        text = if (fromAvailable) "Confirmar abono" else "Registrar ingreso y abonar",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ContributeOriginCard(
    selected: Boolean,
    icon: ImageVector,
    accent: Color,
    title: String,
    badgeText: String,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Seleccionado",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }
    }
}

private fun parseContributeDecimal(raw: String): Double? {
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
