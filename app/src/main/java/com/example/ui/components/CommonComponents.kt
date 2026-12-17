package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.UserSettings
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.RatePillDarkBg
import com.example.ui.theme.UsdtTeal
import com.example.ui.viewmodel.RateSyncUiState
import com.example.util.ExactCurrencyMath
import java.util.Locale

enum class BrandLogoVariant {
    FULL,
    ICON
}

@Composable
fun BrandLogo(
    variant: BrandLogoVariant,
    modifier: Modifier = Modifier,
    contentDescription: String? = "MetaClara"
) {
    val isDark = LocalExtendedColors.current.isDark
    val resId = when (variant) {
        BrandLogoVariant.FULL -> if (isDark) {
            R.drawable.brand_logo_full_dark_bg
        } else {
            R.drawable.brand_logo_full_light_bg
        }
        BrandLogoVariant.ICON -> if (isDark) {
            R.drawable.brand_icon_flag_dark_bg
        } else {
            R.drawable.brand_icon_flag_light_bg
        }
    }
    Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier.testTag("brand_logo_${variant.name.lowercase()}")
    )
}

fun formatCurrency(amount: Double, currencyCode: String): String {
    val upper = currencyCode.trim().uppercase()
    return when (upper) {
        "USDT" -> String.format(Locale.US, "%,.2f USDT", amount)
        "VES", "BS", "BS." -> ExactCurrencyMath.formatBsVe(amount)
        else -> String.format(Locale.US, "$%,.2f", amount)
    }
}

@Composable
fun UsdtBadgeChip(modifier: Modifier = Modifier) {
    Surface(
        color = UsdtTeal.copy(alpha = 0.20f),
        shape = RoundedCornerShape(6.dp),
        modifier = modifier.testTag("usdt_badge_chip")
    ) {
        Text(
            text = "USDT",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = UsdtTeal,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ThreeCurrencySelector(
    selectedCurrency: String,
    accentColor: Color,
    onSelect: (String) -> Unit,
    testTagPrefix: String = "currency",
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val normalized = when (selectedCurrency.trim().uppercase()) {
        "VES", "BS", "BS." -> "VES"
        "USDT", "TETHER" -> "USDT"
        else -> "USD"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ext.surfaceElevated,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier.testTag("${testTagPrefix}_selector_3")
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            listOf(
                "USD" to "USD",
                "USDT" to "USDT",
                "VES" to "Bs."
            ).forEach { (code, label) ->
                val selected = normalized == code
                val chipColor = if (selected) {
                    if (code == "USDT") UsdtTeal else accentColor
                } else {
                    Color.Transparent
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(chipColor)
                        .clickable { onSelect(code) }
                        .padding(horizontal = 9.dp, vertical = 10.dp)
                        .testTag("${testTagPrefix}_${code.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) Color.White else ext.textSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun MetaClaraHeader(
    displayName: String,
    settings: UserSettings,
    rateSyncState: RateSyncUiState,
    showGreetingAndStreak: Boolean,
    onSwitchCurrency: (String) -> Unit = {},
    onEditExchangeRate: () -> Unit,
    onRefreshExchangeRate: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenShare: (() -> Unit)? = null,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    var showRatePopover by remember { mutableStateOf(false) }

    val usdRateValue = listOf(
        rateSyncState.lastKnownUsdRate,
        settings.usdRate,
        settings.exchangeRate
    ).firstOrNull { it > 0.0 } ?: settings.exchangeRate

    val usdtRateValue = listOf(
        rateSyncState.lastKnownUsdtRate,
        settings.usdtRate,
        settings.exchangeRate
    ).firstOrNull { it > 0.0 } ?: settings.exchangeRate

    val isUsdtActive = settings.primaryCurrency.equals("USDT", ignoreCase = true)
    val activeRate = if (isUsdtActive) usdtRateValue else usdRateValue

    val infiniteTransition = rememberInfiniteTransition(label = "rate_spin")
    val spinDegrees by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rate_spin_angle"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandLogo(
                    variant = BrandLogoVariant.ICON,
                    contentDescription = "Logo MetaClara",
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MetaClara",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Box(modifier = Modifier.weight(1f, fill = false)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isUsdtActive) UsdtTeal.copy(alpha = 0.55f) else ext.cardBorder
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable { showRatePopover = true }
                            .testTag("exchange_rate_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isUsdtActive) UsdtTeal else EmeraldPrimary)
                            )
                            val rateFormatted = ExactCurrencyMath.formatRateVe(activeRate)
                            Text(
                                text = "1 ${settings.primaryCurrency} = $rateFormatted Bs.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Ver USD y USDT",
                                tint = ext.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = showRatePopover,
                        onDismissRequest = { showRatePopover = false },
                        containerColor = if (ext.isDark) RatePillDarkBg else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier.testTag("rate_dual_popover")
                    ) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldPrimary)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (rateSyncState.manualUsdPinned) "USD (Manual)" else "USD (BCV)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.textSecondary
                                        )
                                        Text(
                                            text = "1 USD = ${ExactCurrencyMath.formatRateVe(usdRateValue)} Bs.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (!isUsdtActive) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Activa",
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                showRatePopover = false
                                onSwitchCurrency("USD")
                            },
                            modifier = Modifier.testTag("popover_select_usd")
                        )

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(UsdtTeal)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (rateSyncState.manualUsdtPinned) "USDT (Manual)" else "USDT (P2P)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = UsdtTeal
                                        )
                                        Text(
                                            text = "1 USDT = ${ExactCurrencyMath.formatRateVe(usdtRateValue)} Bs.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (isUsdtActive) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Activa",
                                            tint = UsdtTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            onClick = {
                                showRatePopover = false
                                onSwitchCurrency("USDT")
                            },
                            modifier = Modifier.testTag("popover_select_usdt")
                        )

                        HorizontalDivider(color = ext.cardBorder)

                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Editar tasas USD / USDT...",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = EmeraldPrimary
                                    )
                                }
                            },
                            onClick = {
                                showRatePopover = false
                                onEditExchangeRate()
                            },
                            modifier = Modifier.testTag("popover_edit_rates_button")
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshExchangeRate,
                    enabled = !rateSyncState.isRefreshing,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_exchange_rate_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar tasa de cambio",
                        tint = if (rateSyncState.isRefreshing) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(19.dp)
                            .rotate(if (rateSyncState.isRefreshing) spinDegrees else 0f)
                    )
                }

                IconButton(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("support_talent_header_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Apoyar el talento venezolano",
                        tint = CoralDanger.copy(alpha = 0.92f),
                        modifier = Modifier.size(19.dp)
                    )
                }

                if (onOpenShare != null) {
                    IconButton(
                        onClick = onOpenShare,
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("share_app_header_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Compartir MetaClara",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (settings.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (settings.darkTheme) "Cambiar a modo claro" else "Cambiar a modo oscuro",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (showGreetingAndStreak) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("inicio_greeting_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Hola, $displayName",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = ext.emeraldSoft,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("inicio_streak_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Racha de ahorro",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${settings.streakDays}d racha",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedEmeraldProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    barColor: Color = EmeraldPrimary
) {
    val ext = LocalExtendedColors.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "goal_progress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CircleShape)
            .background(ext.surfaceElevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedProgress)
                .height(10.dp)
                .clip(CircleShape)
                .background(barColor)
        )
    }
}
