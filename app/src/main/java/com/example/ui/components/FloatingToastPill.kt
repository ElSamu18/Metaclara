package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.RatePillDarkBg
import com.example.ui.theme.RatePillText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ToastKind {
    SUCCESS,
    WARNING,
    ERROR
}

data class ToastNotice(
    val id: Long = System.nanoTime(),
    val message: String,
    val kind: ToastKind = ToastKind.SUCCESS
)

/**
 * Canal global unificado para notificaciones flotantes de MetaClara.
 * Reemplaza los Snackbar grises y avisos nativos por una píldora oscura compacta.
 */
object MetaClaraToast {
    private val _current = MutableStateFlow<ToastNotice?>(null)
    val current: StateFlow<ToastNotice?> = _current.asStateFlow()

    fun show(message: String, kind: ToastKind = ToastKind.SUCCESS) {
        val clean = message.trim()
        if (clean.isEmpty()) return
        _current.value = ToastNotice(
            id = System.nanoTime(),
            message = clean,
            kind = kind
        )
    }

    fun clear() {
        _current.value = null
    }
}

fun showToast(mensaje: String, tipo: ToastKind = ToastKind.SUCCESS) {
    MetaClaraToast.show(mensaje, tipo)
}

@Composable
fun FloatingToastPill(
    notice: ToastNotice?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = notice != null,
        enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.92f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.94f),
        modifier = modifier
    ) {
        if (notice != null) {
            val dotColor = when (notice.kind) {
                ToastKind.SUCCESS -> EmeraldPrimary
                ToastKind.WARNING -> AmberAlert
                ToastKind.ERROR -> CoralDanger
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = RatePillDarkBg.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .testTag("floating_toast_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.size(13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = 0.32f))
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                    Text(
                        text = notice.message,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        fontWeight = FontWeight.Medium,
                        color = RatePillText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
