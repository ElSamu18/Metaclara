package com.example.ui.modals

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.TransactionItem
import com.example.data.model.TxKind
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.ToastKind
import com.example.ui.components.UsdtBadgeChip
import com.example.ui.components.formatCurrency
import com.example.ui.components.showToast
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.UsdtTeal
import com.example.util.EvidenceImageHelper
import com.example.util.ExactCurrencyMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionDetailSheet(
    tx: TransactionItem,
    onAttachOrReplaceEvidence: (ByteArray) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val scope = rememberCoroutineScope()

    var showZoomViewer by remember { mutableStateOf(false) }
    var isCompressing by remember { mutableStateOf(false) }

    val hasEvidencePath = !tx.evidenceImage.isNullOrBlank()
    val evidenceBitmapState = produceState<Pair<Boolean, Bitmap?>>(
        initialValue = hasEvidencePath to null,
        key1 = tx.evidenceImage
    ) {
        val path = tx.evidenceImage
        if (path.isNullOrBlank()) {
            value = false to null
        } else {
            val decoded = withContext(Dispatchers.IO) {
                EvidenceImageHelper.decodeEvidenceBitmap(path)
            }
            value = false to decoded
        }
    }
    val isLoadingBitmap = evidenceBitmapState.value.first
    val evidenceBitmap = evidenceBitmapState.value.second

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isCompressing = true
                try {
                    val compressed = withContext(Dispatchers.Default) {
                        EvidenceImageHelper.compressEvidenceImage(context, uri).getOrNull()
                    }
                    if (compressed != null) {
                        onAttachOrReplaceEvidence(compressed.bytes)
                    } else {
                        showToast("No se pudo procesar la imagen", ToastKind.ERROR)
                    }
                } finally {
                    isCompressing = false
                }
            }
        }
    }

    val isTransfer = tx.kindEnum == TxKind.TRANSFER
    val isIncome = tx.kindEnum == TxKind.INCOME || tx.kindEnum == TxKind.REPAYMENT
    val isUsdt = tx.originalCurrency.equals("USDT", ignoreCase = true)
    val kindLabel = when (tx.kindEnum) {
        TxKind.INCOME -> "Ingreso"
        TxKind.REPAYMENT -> "Cobro"
        TxKind.TRANSFER -> "Traspaso"
        TxKind.EXPENSE -> "Egreso"
    }
    val accentColor = when {
        isTransfer -> SkyInfo
        isIncome -> EmeraldPrimary
        else -> CoralDanger
    }
    val badgeBg = when {
        isTransfer -> SkyInfo.copy(alpha = 0.16f)
        isIncome -> ext.emeraldSoft
        else -> ext.coralSoft
    }
    val sign = when {
        isTransfer -> "⇄ "
        isIncome -> "+"
        else -> "-"
    }
    val timeLabel = remember(tx.createdAtMillis, tx.hourOfDay) {
        if (tx.createdAtMillis > 0L) {
            SimpleDateFormat("HH:mm", Locale.US).format(Date(tx.createdAtMillis))
        } else {
            String.format(Locale.US, "%02d:00", tx.hourOfDay.coerceIn(0L, 23L))
        }
    }
    val primaryAmountLabel = if (isUsdt) {
        ExactCurrencyMath.formatUsdt(tx.frozenUsd)
    } else {
        formatCurrency(tx.frozenUsd, "USD")
    }
    val rateUnitLabel = if (isUsdt) "USDT" else "USD"
    val originalAmountDisplay = ExactCurrencyMath.formatUnit(
        amount = if (tx.originalAmount > 0.0) tx.originalAmount else tx.frozenUsd,
        currency = tx.originalCurrency
    )

    PersistentBottomSheetDialog(onDismiss = onDismiss) {
        val bottomSafePadding = LocalModalBottomSafePadding.current

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detalle del movimiento",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_tx_close_button")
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
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Summary header card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = badgeBg,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = kindLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                            if (isUsdt) {
                                UsdtBadgeChip()
                            }
                            if (tx.antExpense && !isIncome && !isTransfer) {
                                Surface(
                                    color = ext.amberSoft,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Hormiga",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberAlert,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = tx.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "$sign$primaryAmountLabel",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor,
                            modifier = Modifier.testTag("detail_tx_amount_text")
                        )

                        Text(
                            text = "Equivalente: ${ExactCurrencyMath.formatBsVe(tx.frozenBs)} · Tasa congelada: 1 $rateUnitLabel = ${ExactCurrencyMath.formatRateVe(tx.frozenRate)} Bs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }

                // Metadata details card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailInfoRow(label = "Monto original", value = originalAmountDisplay)
                        HorizontalDivider(color = ext.cardBorder)
                        DetailInfoRow(label = "Categoría", value = tx.category)
                        HorizontalDivider(color = ext.cardBorder)
                        DetailInfoRow(label = "Fecha y hora", value = "${tx.dateIso} · $timeLabel")
                        HorizontalDivider(color = ext.cardBorder)
                        DetailInfoRow(label = "Origen", value = tx.sourceEnum.labelEs)
                        if (!tx.merchantRef.isNullOrBlank()) {
                            HorizontalDivider(color = ext.cardBorder)
                            DetailInfoRow(label = "Referencia", value = tx.merchantRef)
                        }
                    }
                }

                // Evidence / Comprobante card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ext.surfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (evidenceBitmap != null) EmeraldPrimary.copy(alpha = 0.45f) else ext.cardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_tx_evidence_section")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Evidencia / Comprobante",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (evidenceBitmap != null) {
                                Surface(
                                    color = ext.emeraldSoft,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Adjunto",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        when {
                            isLoadingBitmap -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = EmeraldPrimary,
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }

                            evidenceBitmap != null -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 160.dp, max = 260.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .clickable { showZoomViewer = true }
                                        .testTag("detail_tx_evidence_image")
                                ) {
                                    Image(
                                        bitmap = evidenceBitmap.asImageBitmap(),
                                        contentDescription = "Comprobante del movimiento",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 160.dp, max = 260.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xCC0B0F19),
                                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ZoomIn,
                                                contentDescription = null,
                                                tint = EmeraldPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Toca para ampliar con zoom",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(vertical = 20.dp, horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = ext.textSecondary.copy(alpha = 0.65f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            text = "Sin comprobante adjunto",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                galleryPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isCompressing,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("detail_tx_attach_evidence_button")
                        ) {
                            if (isCompressing) {
                                CircularProgressIndicator(
                                    color = EmeraldPrimary,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Procesando imagen...", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (evidenceBitmap != null) {
                                        "Reemplazar imagen"
                                    } else {
                                        "Agregar imagen desde galería"
                                    },
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Pinned modal footer with explicit 48.dp bottom safe padding on Android
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomSafePadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralDanger),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("detail_tx_delete_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }

                if (!isTransfer) {
                    Button(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("detail_tx_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    val zoomBmp = evidenceBitmap
    if (showZoomViewer && zoomBmp != null) {
        ZoomableEvidenceDialog(
            bitmap = zoomBmp,
            title = tx.title,
            onDismiss = { showZoomViewer = false }
        )
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String
) {
    val ext = LocalExtendedColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ZoomableEvidenceDialog(
    bitmap: Bitmap,
    title: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .testTag("evidence_zoom_dialog")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            if (newScale <= 1.01f) {
                                offset = Offset.Zero
                            } else {
                                val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (offset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Vista ampliada de $title",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xCC111827),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = if (scale > 1.05f) {
                            "Zoom ${String.format(Locale.US, "%.1f", scale)}x · Doble toque para restablecer"
                        } else {
                            "Pellizca o toca dos veces para ampliar"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color(0xCC111827),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("evidence_zoom_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar vista ampliada",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
