package com.example.ui.modals

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.ui.components.LocalModalBottomSafePadding
import com.example.ui.components.LocalModalKeyboardOpen
import com.example.ui.components.PersistentBottomSheetDialog
import com.example.ui.components.ToastKind
import com.example.ui.components.bringIntoViewOnFocus
import com.example.ui.components.showToast
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.CaptureAiState
import com.example.util.ExactCurrencyMath
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class CaptureTab(val label: String) {
    TEXT("Texto"),
    VOICE("Voz"),
    OCR("Escáner"),
    MANUAL("Manual")
}

private val CAPTURE_EXPENSE_CATEGORIES = listOf(
    "Comida", "Transporte", "Servicios", "Salud", "Compras", "Gustos/Hormiga", "Otros"
)

private val CAPTURE_INCOME_CATEGORIES = listOf(
    "Trabajo/Ventas", "Pago recibido", "Ahorro extra", "Otros"
)

private fun shiftDateIso(daysOffset: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance().apply {
        time = Date()
        add(Calendar.DAY_OF_YEAR, daysOffset)
    }
    return fmt.format(cal.time)
}

@Composable
fun CaptureSheet(
    settings: UserSettings,
    captureState: CaptureAiState,
    initialKind: TxKind = TxKind.EXPENSE,
    resolveRateForDate: (String) -> Double,
    onAnalyzeText: (String, TxKind) -> Unit,
    onAnalyzeVoiceText: (String, TxKind) -> Unit,
    onAnalyzeImage: (Bitmap, TxKind) -> Unit,
    onConfirmAiItems: (List<ParsedCaptureItem>, TxSource) -> Unit,
    onSaveManual: (String, Double, String, String, Boolean, TxKind, String) -> Unit,
    onResetAiState: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    var selectedKind by rememberSaveable(initialKind) { mutableStateOf(initialKind) }
    var selectedTab by rememberSaveable { mutableStateOf(CaptureTab.TEXT) }

    val activeAccent = if (selectedKind == TxKind.INCOME) EmeraldPrimary else CoralDanger

    PersistentBottomSheetDialog(onDismiss = onDismiss) {
        val isKeyboardOpen = LocalModalKeyboardOpen.current

        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = if (isKeyboardOpen) 2.dp else 6.dp, bottom = if (isKeyboardOpen) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isKeyboardOpen) 6.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Registrar movimiento",
                        style = if (isKeyboardOpen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("capture_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = ext.textSecondary
                        )
                    }
                }

                // Unified Top Selector: Gasto (Coral) | Ingreso (Emerald)
                if (captureState !is CaptureAiState.ReadyToConfirm) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_kind_selector")
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf(
                                Triple(TxKind.EXPENSE, "Gasto", CoralDanger),
                                Triple(TxKind.INCOME, "Ingreso", EmeraldPrimary)
                            ).forEach { (kind, label, color) ->
                                val selected = selectedKind == kind
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) color else Color.Transparent)
                                        .clickable {
                                            selectedKind = kind
                                            if (captureState is CaptureAiState.Error) onResetAiState()
                                        }
                                        .padding(vertical = if (isKeyboardOpen) 6.dp else 10.dp)
                                        .testTag(if (kind == TxKind.EXPENSE) "capture_kind_expense" else "capture_kind_income"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else ext.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptureTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = {
                                    selectedTab = tab
                                    if (captureState is CaptureAiState.Error) onResetAiState()
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("capture_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (captureState is CaptureAiState.ReadyToConfirm) {
                ConfirmExtractedItemsSection(
                    items = captureState.items,
                    primaryCurrency = settings.primaryCurrency,
                    secondaryCurrency = settings.secondaryCurrency,
                    resolveRateForDate = resolveRateForDate,
                    onCancel = onResetAiState,
                    onConfirmAll = { confirmedItems ->
                        onConfirmAiItems(confirmedItems, captureState.source)
                    },
                    modifier = Modifier.weight(1f, fill = false)
                )
            } else {
                when (selectedTab) {
                    CaptureTab.TEXT -> TextCaptureSection(
                        selectedKind = selectedKind,
                        accent = activeAccent,
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeText = { text -> onAnalyzeText(text, selectedKind) },
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    CaptureTab.VOICE -> VoiceCaptureSection(
                        selectedKind = selectedKind,
                        accent = activeAccent,
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeVoiceText = { spoken -> onAnalyzeVoiceText(spoken, selectedKind) },
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    CaptureTab.OCR -> OcrCaptureSection(
                        context = context,
                        selectedKind = selectedKind,
                        accent = activeAccent,
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeImage = { bmp -> onAnalyzeImage(bmp, selectedKind) },
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    CaptureTab.MANUAL -> ManualCaptureSection(
                        selectedKind = selectedKind,
                        accent = activeAccent,
                        settings = settings,
                        resolveRateForDate = resolveRateForDate,
                        onSaveManual = onSaveManual,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}

@Composable
private fun TextCaptureSection(
    selectedKind: TxKind,
    accent: Color,
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val isKeyboardOpen = LocalModalKeyboardOpen.current
    val bottomSafePadding = LocalModalBottomSafePadding.current
    var inputText by rememberSaveable { mutableStateOf("") }
    val isIncome = selectedKind == TxKind.INCOME
    val exampleText = if (isIncome) {
        "Recibí \$80 por diseño y 2.400 Bs de pago móvil"
    } else {
        "Gasté \$8.50 en almuerzo y 1.500 Bs en café"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = if (isKeyboardOpen) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (isKeyboardOpen) 8.dp else 10.dp)
        ) {
            Text(
                text = if (isIncome) {
                    "Escribe uno o varios ingresos en lenguaje natural:"
                } else {
                    "Escribe uno o varios egresos en lenguaje natural:"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ej. $exampleText") },
                minLines = if (isKeyboardOpen) 2 else 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewOnFocus()
                    .testTag("capture_natural_text_input")
            )

            TextButton(
                onClick = { inputText = exampleText },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Usar ejemplo: \"$exampleText\"",
                    color = accent,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoralDanger
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        HorizontalDivider(color = ext.cardBorder)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = if (isKeyboardOpen) 10.dp else 14.dp,
                    bottom = bottomSafePadding
                )
        ) {
            Button(
                onClick = { onAnalyzeText(inputText.trim()) },
                enabled = inputText.isNotBlank() && !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    disabledContainerColor = EmeraldPrimary.copy(alpha = 0.42f),
                    disabledContentColor = Color.White.copy(alpha = 0.85f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("capture_analyze_text_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(loadingLabel ?: "Procesando...", color = Color.White)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isIncome) "Registrar ingreso" else "Registrar gasto",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCaptureSection(
    selectedKind: TxKind,
    accent: Color,
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeVoiceText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val bottomSafePadding = LocalModalBottomSafePadding.current
    var micError by remember { mutableStateOf<String?>(null) }
    val isIncome = selectedKind == TxKind.INCOME

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                micError = null
                onAnalyzeVoiceText(spoken)
            } else {
                micError = "No detectamos voz clara. Intenta hablar más cerca o usa la pestaña Texto."
                showToast("No detectamos voz clara", ToastKind.WARNING)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = bottomSafePadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isIncome) {
                "Toca el micrófono y dicta tu ingreso (ej. \"Recibí 45 dólares de una venta\")"
            } else {
                "Toca el micrófono y dicta tu egreso (ej. \"Pagué 12 dólares de transporte\")"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(accent),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-VE")
                        putExtra(
                            RecognizerIntent.EXTRA_PROMPT,
                            if (isIncome) "Di tu ingreso (ej. Recibí 45 dólares)" else "Di tu gasto (ej. Gasté 8.50 en almuerzo)"
                        )
                    }
                    try {
                        micError = null
                        speechLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        micError = "Tu dispositivo no tiene dictado por voz habilitado. Usa la pestaña Texto."
                        showToast("Dictado por voz no disponible", ToastKind.ERROR)
                    }
                },
                enabled = !isLoading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(92.dp)
                    .testTag("capture_voice_record_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Dictar por voz",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        if (isLoading && loadingLabel != null) {
            Text(loadingLabel, style = MaterialTheme.typography.bodyMedium, color = accent)
        }

        val combinedError = micError ?: errorMessage
        if (combinedError != null) {
            Text(combinedError, style = MaterialTheme.typography.bodyMedium, color = CoralDanger)
        }
    }
}

@Composable
private fun OcrCaptureSection(
    context: Context,
    selectedKind: TxKind,
    accent: Color,
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeImage: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val bottomSafePadding = LocalModalBottomSafePadding.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var imageError by remember { mutableStateOf<String?>(null) }
    val isIncome = selectedKind == TxKind.INCOME

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                imageError = null
                onAnalyzeImage(bmp)
            } else {
                imageError = "No se pudo leer la imagen seleccionada."
                showToast("No se pudo leer la imagen", ToastKind.ERROR)
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraUri
        if (success && uri != null) {
            val bmp = decodeBitmapFromUri(context, uri)
            if (bmp != null) {
                imageError = null
                onAnalyzeImage(bmp)
            } else {
                imageError = "No se pudo procesar la foto tomada."
                showToast("No se pudo procesar la foto", ToastKind.ERROR)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = bottomSafePadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isIncome) {
                "Sube una captura de Pago Móvil, transferencia recibida o comprobante de cobro:"
            } else {
                "Escanea un ticket físico o captura de Pago Móvil / transferencia:"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val uri = createTempImageUri(context)
                    cameraUri = uri
                    takePictureLauncher.launch(uri)
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("ocr_take_photo_button")
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tomar foto", color = Color.White, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("ocr_pick_gallery_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = accent)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Galería")
            }
        }

        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = accent, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(loadingLabel ?: "Extrayendo datos del comprobante...", color = accent)
            }
        }

        val combinedError = imageError ?: errorMessage
        if (combinedError != null) {
            Text(combinedError, style = MaterialTheme.typography.bodyMedium, color = CoralDanger)
        }
    }
}

@Composable
private fun ConfirmExtractedItemsSection(
    items: List<ParsedCaptureItem>,
    primaryCurrency: String,
    secondaryCurrency: String,
    resolveRateForDate: (String) -> Double,
    onCancel: () -> Unit,
    onConfirmAll: (List<ParsedCaptureItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val isKeyboardOpen = LocalModalKeyboardOpen.current
    val bottomSafePadding = LocalModalBottomSafePadding.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayIso = remember { shiftDateIso(0) }
    val yesterdayIso = remember { shiftDateIso(-1) }
    val editableItems = remember(items) {
        mutableStateListOf<ParsedCaptureItem>().apply { addAll(items) }
    }
    val rawAmountTexts = remember(items) {
        mutableStateMapOf<Int, String>().apply {
            items.forEachIndexed { idx, parsed ->
                put(idx, String.format(Locale.US, "%.2f", parsed.amount))
            }
        }
    }

    fun parseInputAmount(raw: String): Double? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val normalized = when {
            clean.contains(',') && clean.contains('.') -> {
                if (clean.lastIndexOf(',') > clean.lastIndexOf('.')) {
                    clean.replace(".", "").replace(',', '.')
                } else {
                    clean.replace(",", "")
                }
            }
            clean.contains(',') -> clean.replace(',', '.')
            else -> clean
        }
        return normalized.toDoubleOrNull()
    }

    fun recalculateItem(
        currentItem: ParsedCaptureItem,
        rawAmount: Double,
        newMoneda: String,
        newDateIso: String
    ): ParsedCaptureItem {
        val rate = resolveRateForDate(newDateIso)
        val calc = ExactCurrencyMath.calculateFromDetectedCurrency(
            rawAmount = rawAmount,
            monedaDetectada = newMoneda,
            tasaDelDia = rate
        )
        val displayCurrency = if (calc.monedaDetectada == "VES") secondaryCurrency else primaryCurrency
        return currentItem.copy(
            amount = ExactCurrencyMath.roundMoney(rawAmount),
            currency = displayCurrency,
            monedaDetectada = calc.monedaDetectada,
            montoBs = calc.montoBs,
            montoUsd = calc.montoUsd,
            tasaAplicada = calc.tasaAplicada,
            convertedAmountPrimary = calc.montoUsd,
            dateIso = newDateIso
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = if (isKeyboardOpen) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Confirma moneda, tipo y concepto (${editableItems.size}):",
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldPrimary
            )

        editableItems.forEachIndexed { index, item ->
            val appliedRate = resolveRateForDate(item.dateIso)
            val isVes = item.monedaDetectada.equals("VES", ignoreCase = true)
            val isIncome = item.kind != TxKind.EXPENSE
            val itemAccent = if (isIncome) EmeraldPrimary else CoralDanger
            val liveCalc = ExactCurrencyMath.calculateFromDetectedCurrency(
                rawAmount = item.amount,
                monedaDetectada = if (isVes) "VES" else "USD",
                tasaDelDia = appliedRate
            )
            val categories = if (isIncome) CAPTURE_INCOME_CATEGORIES else CAPTURE_EXPENSE_CATEGORIES

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.surfaceElevated,
                border = BorderStroke(1.dp, itemAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(TxKind.EXPENSE to "Gasto", TxKind.INCOME to "Ingreso").forEach { (k, lbl) ->
                            val selected = (k == TxKind.INCOME) == isIncome
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val newCats = if (k == TxKind.INCOME) CAPTURE_INCOME_CATEGORIES else CAPTURE_EXPENSE_CATEGORIES
                                    val updatedCat = if (item.category in newCats) item.category else newCats.first()
                                    editableItems[index] = item.copy(
                                        kind = k,
                                        category = updatedCat,
                                        isAntExpense = if (k == TxKind.INCOME) false else item.isAntExpense
                                    )
                                },
                                label = { Text(lbl, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = item.title,
                        onValueChange = { newTitle ->
                            editableItems[index] = item.copy(title = newTitle)
                        },
                        label = { Text("Concepto") },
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
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = rawAmountTexts[index] ?: String.format(Locale.US, "%.2f", item.amount),
                            onValueChange = { raw ->
                                rawAmountTexts[index] = raw
                                val parsedAmt = parseInputAmount(raw)
                                if (parsedAmt != null && parsedAmt > 0.0) {
                                    editableItems[index] = recalculateItem(
                                        currentItem = item,
                                        rawAmount = parsedAmt,
                                        newMoneda = item.monedaDetectada,
                                        newDateIso = item.dateIso
                                    )
                                }
                            },
                            label = { Text("Monto leído (${if (isVes) "Bs." else "USD"})") },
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
                                .testTag("capture_read_amount_input_$index")
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier.testTag("capture_currency_toggle_$index")
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                listOf("VES" to "Bs.", "USD" to "USD").forEach { (code, label) ->
                                    val selected = (code == "VES") == isVes
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(if (selected) itemAccent else Color.Transparent)
                                            .clickable {
                                                editableItems[index] = recalculateItem(
                                                    currentItem = item,
                                                    rawAmount = item.amount,
                                                    newMoneda = code,
                                                    newDateIso = item.dateIso
                                                )
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("capture_currency_${code.lowercase()}_$index"),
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

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = itemAccent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, itemAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("capture_live_conversion_$index")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = itemAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                val liveText = if (isVes) {
                                    "${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)}  →  ${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)}"
                                } else {
                                    "${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)}  →  ${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)}"
                                }
                                Text(
                                    text = liveText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = itemAccent
                                )
                            }
                            Text(
                                text = "Detectado: ${if (isVes) "Bolívares (VES)" else "Dólares (USD)"} · Tasa ${item.dateIso}: ${String.format(Locale.US, "%.2f", appliedRate)} Bs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(todayIso to "Hoy", yesterdayIso to "Ayer").forEach { (iso, label) ->
                                FilterChip(
                                    selected = item.dateIso == iso,
                                    onClick = {
                                        editableItems[index] = recalculateItem(
                                            currentItem = item,
                                            rawAmount = item.amount,
                                            newMoneda = item.monedaDetectada,
                                            newDateIso = iso
                                        )
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        if (!isIncome) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Hormiga",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isAntExpense) AmberAlert else ext.textSecondary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = item.isAntExpense,
                                    onCheckedChange = { checked ->
                                        editableItems[index] = item.copy(isAntExpense = checked)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = item.category == cat,
                                onClick = { editableItems[index] = item.copy(category = cat) },
                                label = { Text(cat) }
                            )
                        }
                    }

                    if (!item.merchantRef.isNullOrBlank()) {
                        Text(
                            text = "Ref: ${item.merchantRef} · ${item.dateIso}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                }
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
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text("Volver")
            }
            Button(
                onClick = { onConfirmAll(editableItems.toList()) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("capture_confirm_all_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Confirmar registro", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ManualCaptureSection(
    selectedKind: TxKind,
    accent: Color,
    settings: UserSettings,
    resolveRateForDate: (String) -> Double,
    onSaveManual: (String, Double, String, String, Boolean, TxKind, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    val isKeyboardOpen = LocalModalKeyboardOpen.current
    val bottomSafePadding = LocalModalBottomSafePadding.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayIso = remember { shiftDateIso(0) }
    val yesterdayIso = remember { shiftDateIso(-1) }
    val isIncome = selectedKind == TxKind.INCOME

    var title by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var useSecondary by rememberSaveable { mutableStateOf(false) }
    var selectedDateIso by rememberSaveable { mutableStateOf(todayIso) }
    val categories = if (isIncome) CAPTURE_INCOME_CATEGORIES else CAPTURE_EXPENSE_CATEGORIES
    var category by rememberSaveable(selectedKind) { mutableStateOf(categories.first()) }
    var isAnt by rememberSaveable { mutableStateOf(false) }

    val currency = if (useSecondary) settings.secondaryCurrency else settings.primaryCurrency
    val appliedRate = resolveRateForDate(selectedDateIso)
    val parsedAmount = parseManualFlexibleDecimal(amountText) ?: 0.0
    val liveCalc = ExactCurrencyMath.calculateFromDetectedCurrency(
        rawAmount = parsedAmount,
        monedaDetectada = if (useSecondary) "VES" else "USD",
        tasaDelDia = appliedRate
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = if (isKeyboardOpen) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = {
                    Text(if (isIncome) "Concepto (ej. Pago de cliente, Quincena)" else "Concepto (ej. Almuerzo)")
                },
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
                    .testTag("manual_title_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto (${if (useSecondary) "Bs." else settings.primaryCurrency})") },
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
                        .testTag("manual_amount_input")
                )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.surfaceElevated,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    listOf(true to "Bs.", false to settings.primaryCurrency).forEach { (vesFlag, label) ->
                        val selected = useSecondary == vesFlag
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (selected) accent else Color.Transparent)
                                .clickable { useSecondary = vesFlag }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag(if (vesFlag) "manual_currency_ves" else "manual_currency_usd"),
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedDateIso == todayIso,
                onClick = { selectedDateIso = todayIso },
                label = { Text("Hoy") }
            )
            FilterChip(
                selected = selectedDateIso == yesterdayIso,
                onClick = { selectedDateIso = yesterdayIso },
                label = { Text("Ayer") }
            )
            Text(
                text = "Tasa ${selectedDateIso}: ${String.format(Locale.US, "%.2f", appliedRate)} Bs.",
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }

        if (parsedAmount > 0.0) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (useSecondary) {
                        "Congelado: ${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)} → ${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)}"
                    } else {
                        "Congelado: ${ExactCurrencyMath.formatUsd(liveCalc.montoUsd)} → ${ExactCurrencyMath.formatBsVe(liveCalc.montoBs)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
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
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat) }
                )
            }
        }

        if (!isIncome) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("¿Es un gasto hormiga?", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = isAnt, onCheckedChange = { isAnt = it })
            }
        }

            Spacer(modifier = Modifier.height(12.dp))
        }

        val canSubmit = title.isNotBlank() && parsedAmount > 0.0
        HorizontalDivider(color = ext.cardBorder)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = if (isKeyboardOpen) 10.dp else 14.dp,
                    bottom = bottomSafePadding
                )
        ) {
            Button(
                onClick = {
                    onSaveManual(
                        title.trim(),
                        parsedAmount,
                        currency,
                        category,
                        if (isIncome) false else isAnt,
                        selectedKind,
                        selectedDateIso
                    )
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    disabledContainerColor = EmeraldPrimary.copy(alpha = 0.42f),
                    disabledContentColor = Color.White.copy(alpha = 0.85f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("manual_save_button")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isIncome) "Registrar ingreso" else "Registrar gasto",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun parseManualFlexibleDecimal(raw: String): Double? {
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

fun createTempImageUri(context: Context): Uri {
    val dir = File(context.cacheDir, "images").apply { mkdirs() }
    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.isMutableRequired = true
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (_: Exception) {
        null
    }
}
