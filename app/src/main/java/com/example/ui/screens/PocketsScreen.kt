package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.VioletAccent
import com.example.ui.viewmodel.MetaClaraDashboardState
import com.example.util.ExactCurrencyMath

@Composable
fun PocketsScreen(
    state: MetaClaraDashboardState,
    onOpenIncomeSplit: () -> Unit,
    onCreatePocket: (String, PocketKind, Long, Double, String?) -> Unit,
    onSettleReceivable: (Pocket) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val settings = state.settings
    var showNewPocketDialog by remember { mutableStateOf(false) }

    val mainPockets = remember(state.pockets) {
        state.pockets.filter { it.kindEnum != PocketKind.RECEIVABLE }
    }
    val receivablePockets = remember(state.pockets) {
        state.pockets.filter { it.kindEnum == PocketKind.RECEIVABLE }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Total Net Pockets Balance + Income Split CTA
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Total en tus bolsillos",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.textSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(state.totalBalancePrimary, settings.primaryCurrency),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "≈ ${formatCurrency(ExactCurrencyMath.convertUsdToBs(state.totalBalancePrimary, settings.exchangeRate), settings.secondaryCurrency)} ${settings.secondaryCurrency}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.textSecondary
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenIncomeSplit,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pockets_income_split_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallSplit,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Repartir ingreso", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { showNewPocketDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pockets_add_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Nuevo bolsillo",
                                    tint = EmeraldPrimary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Nuevo")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Págate a ti mismo primero",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(mainPockets, key = { it.id }) { pocket ->
                val accent = when (pocket.kindEnum) {
                    PocketKind.SAVINGS -> EmeraldPrimary
                    PocketKind.FIXED -> SkyInfo
                    PocketKind.FREE -> AmberAlert
                    PocketKind.RECEIVABLE -> VioletAccent
                }
                val icon = when (pocket.kindEnum) {
                    PocketKind.SAVINGS -> Icons.Rounded.Shield
                    PocketKind.FIXED -> Icons.Rounded.Home
                    PocketKind.FREE -> Icons.Rounded.AutoAwesome
                    PocketKind.RECEIVABLE -> Icons.Rounded.Handshake
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = pocket.name,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pocket.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = accent.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${pocket.allocationPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = pocket.kindEnum.labelEs,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatCurrency(pocket.balancePrimary, settings.primaryCurrency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatCurrency(ExactCurrencyMath.convertUsdToBs(pocket.balancePrimary, settings.exchangeRate), settings.secondaryCurrency),
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }

            // Receivables / Loans to Friends section
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Por Cobrar / Préstamos a amigos",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = formatCurrency(state.totalReceivablePrimary, settings.primaryCurrency),
                        style = MaterialTheme.typography.titleMedium,
                        color = VioletAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (receivablePockets.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Handshake,
                                contentDescription = null,
                                tint = VioletAccent
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Registra préstamos a amigos desde \"+ Nuevo\" para no olvidar cobrarlos.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(receivablePockets, key = { it.id }) { loan ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VioletAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (loan.settled) Icons.Rounded.CheckCircle else Icons.Rounded.Handshake,
                                    contentDescription = loan.name,
                                    tint = if (loan.settled) EmeraldPrimary else VioletAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = loan.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (loan.settled) "Cobrado" else "Deudor: ${loan.debtorName ?: "Amigo"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (loan.settled) EmeraldPrimary else ext.textSecondary
                                )
                            }
                            if (!loan.settled && loan.balancePrimary > 0.0) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatCurrency(loan.balancePrimary, settings.primaryCurrency),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VioletAccent
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    TextButton(
                                        onClick = { onSettleReceivable(loan) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Marcar cobrado", color = EmeraldPrimary)
                                    }
                                }
                            } else {
                                Text(
                                    text = "Saldado",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewPocketDialog) {
        NewPocketDialog(
            currency = settings.primaryCurrency,
            onDismiss = { showNewPocketDialog = false },
            onConfirm = { name, kind, pct, bal, debtor ->
                onCreatePocket(name, kind, pct, bal, debtor)
                showNewPocketDialog = false
            }
        )
    }
}

@Composable
private fun NewPocketDialog(
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (String, PocketKind, Long, Double, String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf(PocketKind.SAVINGS) }
    var percentText by remember { mutableStateOf("15") }
    var balanceText by remember { mutableStateOf("0") }
    var debtorName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo Bolsillo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(PocketKind.SAVINGS, PocketKind.FIXED, PocketKind.FREE, PocketKind.RECEIVABLE)
                        .take(2)
                        .forEach { k ->
                            FilterChip(
                                selected = selectedKind == k,
                                onClick = { selectedKind = k },
                                label = { Text(if (k == PocketKind.SAVINGS) "Ahorro" else "Fijo") }
                            )
                        }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(PocketKind.FREE, PocketKind.RECEIVABLE).forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = { selectedKind = k },
                            label = { Text(if (k == PocketKind.FREE) "Libre" else "Por Cobrar") }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (selectedKind == PocketKind.RECEIVABLE) "Concepto del préstamo" else "Nombre del bolsillo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedKind == PocketKind.RECEIVABLE) {
                    OutlinedTextField(
                        value = debtorName,
                        onValueChange = { debtorName = it },
                        label = { Text("¿Quién te debe?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = percentText,
                        onValueChange = { percentText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("% de reparto automático") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text(if (selectedKind == PocketKind.RECEIVABLE) "Monto prestado ($currency)" else "Saldo inicial ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toDoubleOrNull() ?: 0.0
                    val pct = if (selectedKind == PocketKind.RECEIVABLE) 0L else (percentText.toLongOrNull() ?: 10L).coerceIn(0L, 100L)
                    if (name.isNotBlank()) {
                        onConfirm(
                            name.trim(),
                            selectedKind,
                            pct,
                            bal,
                            debtorName.trim().takeIf { selectedKind == PocketKind.RECEIVABLE && it.isNotEmpty() }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Crear", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
