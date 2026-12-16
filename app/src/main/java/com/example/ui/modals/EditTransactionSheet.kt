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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.data.model.UserSettings
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.LocalModalKeyboardOpen
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.util.ExactCurrencyMath
import java.util.Locale

private val EXPENSE_CATEGORIES = listOf(
    "Comida", "Transporte", "Servicios", "Salud", "Compras", "Gustos/Hormiga", "Otros"
)

private val INCOME_CATEGORIES = listOf(
    "Trabajo/Ventas", "Pago recibido", "Ahorro extra", "Otros"
)

@Composable
fun EditTransactionSheet(
    tx: TransactionItem,
    settings: UserSettings,
    resolveRateForDate: (String) -> Double,
    onSaveEdit: (
        oldTx: TransactionItem,
        newTitle: String,
        newRawAmount: Double,
        newMoneda: String,
        newKind: TxKind,
        newCategory: String,
        isAntExpense: Boolean,
        newDateIso: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val initialIsVes = tx.originalCurrency.equals("VES", ignoreCase = true) ||
        tx.originalCurrency.equals("BS", ignoreCase = true) ||
        tx.originalCurrency.equals(settings.secondaryCurrency, ignoreCase = true)
    val initialAmount = if (initialIsVes) tx.frozenBs else tx.frozenUsd

    var title by rememberSaveable(tx.id) { mutableStateOf(tx.title) }
    var selectedKind by rememberSaveable(tx.id) {
        mutableStateOf(if (tx.kindEnum == TxKind.EXPENSE) TxKind.EXPENSE else TxKind.INCOME)
    }
    var isVes by rememberSaveable(tx.id) { mutableStateOf(initialIsVes) }
    var amountText by rememberSaveable(tx.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialAmount))
    }
    var category by rememberSaveable(tx.id) { mutableStateOf(tx.category) }
    var isAnt by rememberSaveable(tx.id) { mutableStateOf(tx.antExpense) }

    val categories = if (selectedKind == TxKind.EXPENSE) EXPENSE_CATEGORIES else INCOME_CATEGORIES
    val effectiveCategory = if (category in categories) category else categories.first()
    val accent = if (selectedKind == TxKind.INCOME) EmeraldPrimary else CoralDanger

    val parsedAmount = parseEditDecimal(amountText) ?: 0.0
    val appliedRate = if (tx.frozenRate > 0.0) tx.frozenRate else resolveRateForDate(tx.dateIso)
    val liveCalc = ExactCurrencyMath.calculateFromDetectedCurrency(
        rawAmount = parsedAmount,
        monedaDetectada = if (isVes) "VES" else "USD",
        tasaDelDia = appliedRate
    )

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
                    text = "Editar movimiento",
                    style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_tx_close_button")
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

            // - Egreso | + Ingreso top toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.surfaceElevated,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf(
                        TxKind.EXPENSE to "- Egreso" to CoralDanger,
                        TxKind.INCOME to "+ Ingreso" to EmeraldPrimary
                    ).forEach { (kindPair, pillColor) ->
                        val (kind, label) = kindPair
                        val active = selectedKind == kind
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) pillColor else Color.Transparent)
                                .clickable {
                                    selectedKind = kind
                                    category = if (kind == TxKind.EXPENSE) EXPENSE_CATEGORIES.first() else INCOME_CATEGORIES.first()
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else ext.textSecondary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Descripción") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("edit_tx_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto (${if (isVes) "Bs." else "USD"})") },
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
                        .weight(1f)
                        .bringIntoViewOnFocus()
                        .testTag("edit_tx_amount_input")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        listOf(true to "Bs.", false to "USD").forEach { (vesFlag, label) ->
                            val selected = isVes == vesFlag
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable { isVes = vesFlag }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isVes) {
                                "${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)} → ${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)} (Tasa ${String.format(Locale.US, "%.2f", appliedRate)})"
                            } else {
                                "${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)} → ${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)} (Tasa ${String.format(Locale.US, "%.2f", appliedRate)})"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
            }

            Text(
                text = "Categoría",
                style = MaterialTheme.typography.labelLarge,
                color = ext.textSecondary
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = effectiveCategory == cat,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            if (selectedKind == TxKind.EXPENSE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("¿Es un gasto hormiga?", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = isAnt, onCheckedChange = { isAnt = it })
                }
            }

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
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        if (title.isNotBlank() && parsedAmount > 0.0) {
                            onSaveEdit(
                                tx,
                                title.trim(),
                                parsedAmount,
                                if (isVes) "VES" else "USD",
                                selectedKind,
                                effectiveCategory,
                                isAnt,
                                tx.dateIso
                            )
                        }
                    },
                    enabled = title.isNotBlank() && parsedAmount > 0.0,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("edit_tx_save_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Guardar cambios", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private fun parseEditDecimal(raw: String): Double? {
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
