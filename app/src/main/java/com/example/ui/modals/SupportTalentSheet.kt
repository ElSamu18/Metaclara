package com.example.ui.modals

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.ToastKind
import com.example.ui.components.showToast
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay

const val METACLARA_BINANCE_PAY_ID = "1273639870"

@Composable
fun SupportTalentSheet(
    onPlayTap: () -> Unit = {},
    onOpenShare: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ext = LocalExtendedColors.current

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(ext.emeraldSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = CoralDanger,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Apoya el talento venezolano 🇻🇪",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("support_sheet_close_button")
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
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomSafePadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SupportVenezuelanTalentCardContent(
                    onPlayTap = onPlayTap,
                    onOpenShare = onOpenShare
                )
            }
        }
    }
}

@Composable
fun SupportVenezuelanTalentCardContent(
    onPlayTap: () -> Unit = {},
    onOpenShare: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(3000L)
            copied = false
        }
    }

    val buttonColor by animateColorAsState(
        targetValue = if (copied) EmeraldDark else EmeraldPrimary,
        label = "copy_binance_id_color"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ext.surfaceElevated,
        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("support_talent_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "MetaClara es una app gratuita, sin anuncios ni suscripciones, desarrollada en Venezuela para ayudarte a cuidar tus ahorros. Si te aporta valor en tu día a día, puedes apoyar su mejora continua.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )

            // Highlighted Binance ID block + 1-tap Copy ID button
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Binance ID (Binance Pay)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = METACLARA_BINANCE_PAY_ID,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.2.sp
                            ),
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("binance_pay_id_text")
                        )

                        Button(
                            onClick = {
                                onPlayTap()
                                copyBinanceIdToClipboard(context, METACLARA_BINANCE_PAY_ID)
                                copied = true
                                showToast("ID de Binance copiado", ToastKind.SUCCESS)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonColor,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("copy_binance_id_button")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = if (copied) "ID copiado" else "Copiar ID de Binance",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (copied) "¡ID copiado! ✓" else "Copiar ID",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Quick 3-step instructions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SupportStepRow(
                    stepNumber = "1",
                    text = buildAnnotatedString {
                        append("Abre ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append("Binance")
                        }
                        append(" y entra en ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append("Pay → Enviar")
                        }
                        append(" (Enviar a un usuario de Binance).")
                    }
                )
                SupportStepRow(
                    stepNumber = "2",
                    text = buildAnnotatedString {
                        append("Elige ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append("ID de Binance")
                        }
                        append(" y pega ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = EmeraldPrimary)) {
                            append(METACLARA_BINANCE_PAY_ID)
                        }
                        append(".")
                    }
                )
                SupportStepRow(
                    stepNumber = "3",
                    text = buildAnnotatedString {
                        append("Envía el monto que desees en ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                            append("USDT")
                        }
                        append(" (transferencia inmediata y ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = EmeraldPrimary)) {
                            append("0% comisión")
                        }
                        append(").")
                    }
                )
            }

            // Privacy note
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = ext.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Aporte 100% voluntario. No se solicitan ni exponen datos bancarios ni de Pago Móvil.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }

            if (onOpenShare != null) {
                HorizontalDivider(color = ext.cardBorder)
                OutlinedButton(
                    onClick = onOpenShare,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("support_open_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Compartir app con código QR",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportStepRow(
    stepNumber: String,
    text: androidx.compose.ui.text.AnnotatedString
) {
    val ext = LocalExtendedColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(ext.emeraldSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = EmeraldPrimary
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = ext.textSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun copyBinanceIdToClipboard(context: Context, idText: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Binance Pay ID", idText))
}
