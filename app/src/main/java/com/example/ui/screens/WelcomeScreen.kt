package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BrandLogo
import com.example.ui.components.BrandLogoVariant
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.SkyInfo
import com.example.ui.theme.UsdtTeal
import kotlinx.coroutines.delay

@Composable
fun WelcomeScreen(
    onContinueToTutorial: () -> Unit,
    canDismiss: Boolean = false,
    onDismiss: () -> Unit = {}
) {
    val ext = LocalExtendedColors.current
    val bgColor = MaterialTheme.colorScheme.background

    if (canDismiss) {
        BackHandler(onBack = onDismiss)
    }

    var revealHero by remember { mutableStateOf(false) }
    var revealCards by remember { mutableStateOf(false) }
    var revealCta by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        revealHero = true
        delay(80L)
        revealCards = true
        delay(90L)
        revealCta = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                // Top-center ambient emerald aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            EmeraldPrimary.copy(alpha = if (ext.isDark) 0.22f else 0.14f),
                            UsdtTeal.copy(alpha = if (ext.isDark) 0.08f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.18f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.18f)
                )

                // Subtle bottom-right depth accent
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SkyInfo.copy(alpha = if (ext.isDark) 0.10f else 0.06f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.86f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.86f)
                )

                // Architectural concentric rings framing the hero emblem
                val ringCenter = Offset(size.width * 0.5f, size.height * 0.17f)
                val ringAlpha = if (ext.isDark) 0.08f else 0.10f
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = ringAlpha),
                    radius = size.minDimension * 0.34f,
                    center = ringCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = EmeraldPrimary.copy(alpha = ringAlpha * 0.6f),
                    radius = size.minDimension * 0.48f,
                    center = ringCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header Pill + Optional Dismiss Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ext.surfaceElevated.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary)
                        )
                        Text(
                            text = "¿Qué es MetaClara?",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (canDismiss) {
                    Surface(
                        shape = CircleShape,
                        color = ext.surfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ext.cardBorder)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("welcome_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Volver al inicio",
                                tint = ext.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }

            // Scrollable Hero + Feature Cards Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                AnimatedVisibility(
                    visible = revealHero,
                    enter = fadeIn(tween(240)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it / 6 }
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Framed Hero Logo Showcase
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = ext.surfaceElevated.copy(alpha = if (ext.isDark) 0.72f else 0.90f),
                            border = BorderStroke(
                                1.dp,
                                Brush.linearGradient(
                                    colors = listOf(
                                        EmeraldPrimary.copy(alpha = 0.45f),
                                        ext.cardBorder,
                                        UsdtTeal.copy(alpha = 0.30f)
                                    )
                                )
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                BrandLogo(
                                    variant = BrandLogoVariant.FULL,
                                    contentDescription = "Logo MetaClara - Ahorro Inteligente",
                                    modifier = Modifier
                                        .height(86.dp)
                                        .fillMaxWidth()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = "TU COPILOTO FINANCIERO EN VENEZUELA",
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 1.2.sp
                            ),
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = buildAnnotatedString {
                                append("Bienvenido a ")
                                withStyle(SpanStyle(color = EmeraldPrimary)) {
                                    append("MetaClara")
                                }
                            },
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Protege tu dinero cada día, controla movimientos en bolívares, dólares y USDT con tasa congelada y cumple tus metas sin complicaciones.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Supported Currency Pill Strip
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CurrencyTrustBadge(label = "USD", accent = EmeraldPrimary)
                            CurrencyTrustBadge(label = "USDT", accent = UsdtTeal)
                            CurrencyTrustBadge(label = "Bs. BCV", accent = SkyInfo)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedVisibility(
                    visible = revealCards,
                    enter = fadeIn(tween(260)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetY = { it / 5 }
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WelcomeFeatureCard(
                            icon = Icons.Rounded.CurrencyExchange,
                            accent = EmeraldPrimary,
                            badge = "MULTIMONEDA",
                            title = "USD, USDT y Bs. con tasa congelada",
                            description = "Registra por texto, voz o manual. Cada operación guarda su tasa exacta del día para que tus balances nunca se distorsionen."
                        )

                        WelcomeFeatureCard(
                            icon = Icons.Rounded.DocumentScanner,
                            accent = SkyInfo,
                            badge = "ESCÁNER IA",
                            title = "Recibos y capturas en tu historial",
                            description = "Fotografía una factura o sube una captura de Pago Móvil; la IA extrae el monto y adjunta el comprobante optimizado."
                        )

                        WelcomeFeatureCard(
                            icon = Icons.Rounded.Flag,
                            accent = AmberAlert,
                            badge = "METAS Y AUDITORÍA",
                            title = "Ahorro real y control de fugas",
                            description = "Sigue tus metas en tiempo real, consulta tu disponible exacto de hoy y detecta gastos hormiga con tu auditoría inteligente."
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
            }

            // Bottom Action Area
            AnimatedVisibility(
                visible = revealCta,
                enter = fadeIn(tween(240)) + slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    initialOffsetY = { it / 3 }
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Tus datos y recibos permanecen 100% privados en tu teléfono",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = onContinueToTutorial,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldPrimary,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 4.dp,
                            pressedElevation = 1.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("welcome_continue_tutorial_button")
                    ) {
                        Text(
                            text = "Continuar al tutorial",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyTrustBadge(
    label: String,
    accent: Color
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = if (ext.isDark) 0.14f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun WelcomeFeatureCard(
    icon: ImageVector,
    accent: Color,
    badge: String,
    title: String,
    description: String
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.38f),
                    ext.cardBorder
                )
            )
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            ext.surfaceElevated.copy(alpha = 0.96f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accent.copy(alpha = 0.26f),
                                    accent.copy(alpha = 0.10f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.9.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textSecondary
                    )
                }
            }
        }
    }
}
