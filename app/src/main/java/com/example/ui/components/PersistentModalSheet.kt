package com.example.ui.components

import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.delay

/**
 * Exposes whether the virtual keyboard (IME) is currently open inside a
 * [PersistentBottomSheetDialog], allowing modal headers and vertical spacing
 * to compact automatically while the user types.
 */
val LocalModalKeyboardOpen = compositionLocalOf { false }

/**
 * Exposes generous bottom safe-area breathing room for modal footers so action
 * buttons never sit flush against the bottom screen edge or navigation bar.
 */
val LocalModalBottomSafePadding = compositionLocalOf { 32.dp }

/**
 * Automatically scrolls the nearest scrollable ancestor so the focused input field
 * (plus [extraBottomPadding] breathing room) stays centered and visible above the
 * virtual keyboard and pinned modal action bar.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(extraBottomPadding: Dp = 24.dp): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val extraBottomPx = with(density) { extraBottomPadding.toPx() }
    var isFocused by remember { mutableStateOf(false) }
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isKeyboardOpen = imeBottomPx > 0

    LaunchedEffect(isFocused, isKeyboardOpen, imeBottomPx) {
        if (isFocused) {
            delay(160L)
            val width = fieldSize.width.toFloat().coerceAtLeast(1f)
            val height = fieldSize.height.toFloat().coerceAtLeast(1f) + extraBottomPx
            requester.bringIntoView(Rect(0f, 0f, width, height))
        }
    }

    this
        .bringIntoViewRequester(requester)
        .onSizeChanged { fieldSize = it }
        .onFocusChanged { focusState ->
            isFocused = focusState.isFocused
        }
}

/**
 * Bottom-sheet style modal backed by a persistent [Dialog] that NEVER closes when
 * the user lowers/dismisses the soft keyboard or taps outside on the backdrop.
 * Enforces:
 * - Full-screen edge-to-edge Dialog window layout with IME + navigation bar insets
 * - Maximum height of 90% of the visible viewport (or remaining space above Gboard)
 * - Flex-column layout with clipped rounded container, scrollable body, and safe bottom padding
 * - Automatic TopCenter positioning and compact header when the virtual keyboard is open
 */
@Composable
fun PersistentBottomSheetDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalExtendedColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val isKeyboardOpen = imeBottomPx > 0
    val bottomSafePadding = when {
        isKeyboardOpen -> 16.dp
        navBottomPx > 0 -> 32.dp
        else -> 52.dp
    }

    Dialog(
        onDismissRequest = { /* Intentionally ignored so keyboard/back/outside tap never auto-closes */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { window ->
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT
                )
                @Suppress("DEPRECATION")
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                window.setDimAmount(0f)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(
                    horizontal = if (isKeyboardOpen) 8.dp else 0.dp,
                    vertical = if (isKeyboardOpen) 8.dp else 0.dp
                ),
            contentAlignment = if (isKeyboardOpen) Alignment.TopCenter else Alignment.BottomCenter
        ) {
            val availableHeight = if (isKeyboardOpen) {
                (maxHeight - 8.dp).coerceAtLeast(180.dp)
            } else {
                minOf(maxHeight * 0.84f, (maxHeight - 24.dp).coerceAtLeast(180.dp))
            }
            val sheetShape = if (isKeyboardOpen) {
                RoundedCornerShape(24.dp)
            } else {
                RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            }

            Surface(
                shape = sheetShape,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = availableHeight)
                    .clip(sheetShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Consume taps inside the sheet so they don't hit the backdrop */ }
            ) {
                CompositionLocalProvider(
                    LocalModalKeyboardOpen provides isKeyboardOpen,
                    LocalModalBottomSafePadding provides bottomSafePadding
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isKeyboardOpen) {
                            Spacer(modifier = Modifier.height(6.dp))
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(ext.textSecondary.copy(alpha = 0.35f))
                                )
                            }
                        }
                        content()
                    }
                }
            }

            val modalToast by MetaClaraToast.current.collectAsStateWithLifecycle()
            FloatingToastPill(
                notice = modalToast,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                    .zIndex(100f)
            )
        }
    }
}
