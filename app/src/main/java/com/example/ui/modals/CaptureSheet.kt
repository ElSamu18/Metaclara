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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.ui.components.formatCurrency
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

private fun shiftDateIso(daysOffset: Int): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance().apply {
        time = Date()
        add(Calendar.DAY_OF_YEAR, daysOffset)
    }
    return fmt.format(cal.time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureSheet(
    settings: UserSettings,
    pockets: List<Pocket>,
    captureState: CaptureAiState,
    resolveRateForDate: (String) -> Double,
    onAnalyzeText: (String) -> Unit,
    onAnalyzeVoiceText: (String) -> Unit,
    onAnalyzeImage: (Bitmap) -> Unit,
    onConfirmAiItems: (List<Pair<ParsedCaptureItem, Pocket>>, TxSource) -> Unit,
    onSaveManual: (String, Double, String, String, Pocket, Boolean, TxKind, String) -> Unit,
    onResetAiState: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf(CaptureTab.TEXT) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Captura rápida",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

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

            // If AI returned items ready for 1-tap confirmation, render editable cards
            if (captureState is CaptureAiState.ReadyToConfirm) {
                ConfirmExtractedItemsSection(
                    items = captureState.items,
                    source = captureState.source,
                    pockets = pockets,
                    primaryCurrency = settings.primaryCurrency,
                    secondaryCurrency = settings.secondaryCurrency,
                    resolveRateForDate = resolveRateForDate,
                    onCancel = onResetAiState,
                    onConfirmAll = { edited ->
                        onConfirmAiItems(edited, captureState.source)
                    }
                )
            } else {
                when (selectedTab) {
                    CaptureTab.TEXT -> TextCaptureSection(
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeText = onAnalyzeText
                    )

                    CaptureTab.VOICE -> VoiceCaptureSection(
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeVoiceText = onAnalyzeVoiceText
                    )

                    CaptureTab.OCR -> OcrCaptureSection(
                        context = context,
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeImage = onAnalyzeImage
                    )

                    CaptureTab.MANUAL -> ManualCaptureSection(
                        settings = settings,
                        pockets = pockets,
                        resolveRateForDate = resolveRateForDate,
                        onSaveManual = onSaveManual
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun TextCaptureSection(
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeText: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    var inputText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Escribe varios gastos o ingresos en lenguaje natural:",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            placeholder = { Text("Ej. Gasté 8.50 en almuerzo y 2 en café") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("capture_natural_text_input")
        )

        TextButton(
            onClick = { inputText = "Gasté 8.50 en almuerzo y 2 en café" },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
        ) {
            Text("Usar ejemplo: \"Gasté 8.50 en almuerzo y 2 en café\"", color = EmeraldPrimary)
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = CoralDanger
            )
        }

        Button(
            onClick = { onAnalyzeText(inputText.trim()) },
            enabled = inputText.isNotBlank() && !isLoading,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("capture_analyze_text_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(loadingLabel ?: "Procesando...", color = Color.White)
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Desglosar gastos", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VoiceCaptureSection(
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeVoiceText: (String) -> Unit
) {
    val ext = LocalExtendedColors.current
    var micError by remember { mutableStateOf<String?>(null) }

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
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Toca el micrófono y dicta tu gasto (ej. \"Pagué 12 dólares de transporte\")",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(EmeraldPrimary),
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
                            "Di tu gasto o ingreso (ej. Gasté 8.50 en almuerzo)"
                        )
                    }
                    try {
                        micError = null
                        speechLauncher.launch(intent)
                    } catch (_: ActivityNotFoundException) {
                        micError = "Tu dispositivo no tiene dictado por voz habilitado. Usa la pestaña Texto."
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
                        contentDescription = "Dictar gasto por voz",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        if (isLoading && loadingLabel != null) {
            Text(loadingLabel, style = MaterialTheme.typography.bodyMedium, color = EmeraldPrimary)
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
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeImage: (Bitmap) -> Unit
) {
    val ext = LocalExtendedColors.current
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var imageError by remember { mutableStateOf<String?>(null) }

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
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Escanea un ticket físico o captura de transferencia bancaria / pago móvil:",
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
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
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
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Galería")
            }
        }

        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = EmeraldPrimary, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(loadingLabel ?: "Extrayendo datos del comprobante...", color = EmeraldPrimary)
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
    source: TxSource,
    pockets: List<Pocket>,
    primaryCurrency: String,
    secondaryCurrency: String,
    resolveRateForDate: (String) -> Double,
    onCancel: () -> Unit,
    onConfirmAll: (List<Pair<ParsedCaptureItem, Pocket>>) -> Unit
) {
    val ext = LocalExtendedColors.current
    val todayIso = remember { shiftDateIso(0) }
    val yesterdayIso = remember { shiftDateIso(-1) }
    val editableItems = remember(items) {
        mutableStateListOf<Pair<ParsedCaptureItem, Pocket>>().apply {
            items.forEach { parsed ->
                val matched = pockets.firstOrNull { it.kindEnum == parsed.pocketKindSuggestion }
                    ?: pockets.firstOrNull { it.kindEnum == PocketKind.FREE }
                    ?: pockets.first()
                add(parsed to matched)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Confirma o ajusta antes de guardar (${editableItems.size}):",
            style = MaterialTheme.typography.titleMedium,
            color = EmeraldPrimary
        )

        editableItems.forEachIndexed { index, (item, pocket) ->
            val appliedRate = resolveRateForDate(item.dateIso)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.surfaceElevated,
                border = BorderStroke(1.dp, ext.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = item.title,
                        onValueChange = { newTitle ->
                            editableItems[index] = item.copy(title = newTitle) to pocket
                        },
                        label = { Text("Concepto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = item.convertedAmountPrimary.toString(),
                            onValueChange = { raw ->
                                val parsedAmt = raw.replace(',', '.').toDoubleOrNull()
                                if (parsedAmt != null) {
                                    editableItems[index] = item.copy(convertedAmountPrimary = parsedAmt) to pocket
                                }
                            },
                            label = { Text("Monto ($primaryCurrency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Hormiga",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.isAntExpense) AmberAlert else ext.textSecondary
                            )
                            Switch(
                                checked = item.isAntExpense,
                                onCheckedChange = { checked ->
                                    editableItems[index] = item.copy(isAntExpense = checked) to pocket
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(todayIso to "Hoy", yesterdayIso to "Ayer").forEach { (iso, label) ->
                            FilterChip(
                                selected = item.dateIso == iso,
                                onClick = {
                                    val newRate = resolveRateForDate(iso)
                                    val isSecondary = item.currency.equals(secondaryCurrency, true) ||
                                        item.currency.equals("VES", true)
                                    val updatedPrimary = if (isSecondary) {
                                        ExactCurrencyMath.convertBsToUsd(item.amount, newRate).coerceAtLeast(0.01)
                                    } else {
                                        item.convertedAmountPrimary
                                    }
                                    editableItems[index] = item.copy(
                                        dateIso = iso,
                                        convertedAmountPrimary = updatedPrimary
                                    ) to pocket
                                },
                                label = { Text(label) }
                            )
                        }
                        Text(
                            text = "Tasa: ${String.format(Locale.US, "%.2f", appliedRate)} Bs.",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pockets.forEach { p ->
                            FilterChip(
                                selected = p.id == pocket.id,
                                onClick = { editableItems[index] = item to p },
                                label = { Text(p.name) }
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

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Text("Volver")
            }
            Button(
                onClick = { onConfirmAll(editableItems.toList()) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("capture_confirm_all_button")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Guardar en 1 toque", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ManualCaptureSection(
    settings: UserSettings,
    pockets: List<Pocket>,
    resolveRateForDate: (String) -> Double,
    onSaveManual: (String, Double, String, String, Pocket, Boolean, TxKind, String) -> Unit
) {
    val ext = LocalExtendedColors.current
    val todayIso = remember { shiftDateIso(0) }
    val yesterdayIso = remember { shiftDateIso(-1) }

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var useSecondary by remember { mutableStateOf(false) }
    var selectedDateIso by remember { mutableStateOf(todayIso) }
    var category by remember { mutableStateOf("Comida") }
    var isAnt by remember { mutableStateOf(false) }
    var selectedPocket by remember(pockets) {
        mutableStateOf(pockets.firstOrNull { it.kindEnum == PocketKind.FREE } ?: pockets.firstOrNull())
    }

    val currency = if (useSecondary) settings.secondaryCurrency else settings.primaryCurrency
    val appliedRate = resolveRateForDate(selectedDateIso)
    val parsedAmount = amountText.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    val previewUsd = if (useSecondary && parsedAmount > 0.0) {
        ExactCurrencyMath.convertBsToUsd(parsedAmount, appliedRate)
    } else {
        ExactCurrencyMath.roundMoney(parsedAmount)
    }
    val previewBs = if (!useSecondary && parsedAmount > 0.0) {
        ExactCurrencyMath.convertUsdToBs(parsedAmount, appliedRate)
    } else {
        ExactCurrencyMath.roundMoney(parsedAmount)
    }
    val categories = listOf("Comida", "Café y Snacks", "Transporte", "Delivery", "Suscripciones", "Compras", "Salud")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Concepto (ej. Almuerzo)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Monto ($currency)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = !useSecondary,
                onClick = { useSecondary = false },
                label = { Text(settings.primaryCurrency) }
            )
            FilterChip(
                selected = useSecondary,
                onClick = { useSecondary = true },
                label = { Text(settings.secondaryCurrency) }
            )
        }

        // Date selector (Hoy / Ayer) + automatic historical rate preview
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
                color = EmeraldPrimary
            )
        }

        if (parsedAmount > 0.0) {
            Text(
                text = "Se guardará congelado: ${formatCurrency(previewUsd, settings.primaryCurrency)} = ${formatCurrency(previewBs, settings.secondaryCurrency)}",
                style = MaterialTheme.typography.labelMedium,
                color = ext.textSecondary
            )
        }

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

        if (pockets.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pockets.forEach { p ->
                    FilterChip(
                        selected = selectedPocket?.id == p.id,
                        onClick = { selectedPocket = p },
                        label = { Text(p.name) }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("¿Es un gasto hormiga?", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = isAnt, onCheckedChange = { isAnt = it })
        }

        Button(
            onClick = {
                val pocket = selectedPocket
                if (title.isNotBlank() && parsedAmount > 0.0 && pocket != null) {
                    onSaveManual(title.trim(), parsedAmount, currency, category, pocket, isAnt, TxKind.EXPENSE, selectedDateIso)
                }
            },
            enabled = title.isNotBlank() && parsedAmount > 0.0 && selectedPocket != null,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Guardar gasto", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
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
