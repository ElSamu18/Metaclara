package com.example.ui.modals

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Stop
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.model.ParsedCaptureItem
import com.example.data.model.Pocket
import com.example.data.model.PocketKind
import com.example.data.model.TxKind
import com.example.data.model.TxSource
import com.example.data.model.UserSettings
import com.example.media.AudioRecorderHelper
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.CaptureAiState
import java.io.File

private enum class CaptureTab(val label: String) {
    TEXT("Texto IA"),
    VOICE("Voz IA"),
    OCR("Escáner"),
    MANUAL("Manual")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureSheet(
    settings: UserSettings,
    pockets: List<Pocket>,
    captureState: CaptureAiState,
    onAnalyzeText: (String) -> Unit,
    onAnalyzeVoice: (ByteArray) -> Unit,
    onAnalyzeImage: (Bitmap) -> Unit,
    onConfirmAiItems: (List<Pair<ParsedCaptureItem, Pocket>>, TxSource) -> Unit,
    onSaveManual: (String, Double, String, String, Pocket, Boolean, TxKind) -> Unit,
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
                        context = context,
                        isLoading = captureState is CaptureAiState.Loading,
                        loadingLabel = (captureState as? CaptureAiState.Loading)?.label,
                        errorMessage = (captureState as? CaptureAiState.Error)?.message,
                        onAnalyzeVoice = onAnalyzeVoice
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
                Text("Desglosar con IA", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun VoiceCaptureSection(
    context: Context,
    isLoading: Boolean,
    loadingLabel: String?,
    errorMessage: String?,
    onAnalyzeVoice: (ByteArray) -> Unit
) {
    val ext = LocalExtendedColors.current
    val recorder = remember(context) { AudioRecorderHelper(context) }
    var isRecording by remember { mutableStateOf(false) }
    var micError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose { recorder.stopAndDiscard() }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micError = null
            val started = recorder.startRecording()
            if (started) {
                isRecording = true
            } else {
                micError = "No pudimos acceder al micrófono en este dispositivo."
            }
        } else {
            micError = "Permiso de micrófono denegado. Puedes otorgarlo en Ajustes o usar Texto IA."
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRecording) 1.15f else 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "scale"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (isRecording) "Escuchando... Toca para detener y extraer" else "Toca el micrófono y di tu gasto (ej. \"Pagué 12 dólares de Uber\")",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.textSecondary
        )

        Box(
            modifier = Modifier
                .size(92.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(if (isRecording) CoralDanger else EmeraldPrimary),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = {
                    if (isRecording) {
                        isRecording = false
                        val bytes = recorder.stopAndReadBytes()
                        if (bytes != null && bytes.isNotEmpty()) {
                            onAnalyzeVoice(bytes)
                        } else {
                            micError = "No se grabó audio. Intenta hablar más cerca o usa Texto IA."
                        }
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            micError = null
                            val started = recorder.startRecording()
                            if (started) isRecording = true
                            else micError = "No pudimos iniciar el micrófono."
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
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
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                } else {
                    Icon(
                        imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isRecording) "Detener grabación" else "Grabar nota de voz",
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
    onCancel: () -> Unit,
    onConfirmAll: (List<Pair<ParsedCaptureItem, Pocket>>) -> Unit
) {
    val ext = LocalExtendedColors.current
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
                                val parsedAmt = raw.toDoubleOrNull()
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
    onSaveManual: (String, Double, String, String, Pocket, Boolean, TxKind) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var useSecondary by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Comida") }
    var isAnt by remember { mutableStateOf(false) }
    var selectedPocket by remember(pockets) {
        mutableStateOf(pockets.firstOrNull { it.kindEnum == PocketKind.FREE } ?: pockets.firstOrNull())
    }

    val currency = if (useSecondary) settings.secondaryCurrency else settings.primaryCurrency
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
                val amt = amountText.toDoubleOrNull() ?: 0.0
                val pocket = selectedPocket
                if (title.isNotBlank() && amt > 0.0 && pocket != null) {
                    onSaveManual(title.trim(), amt, currency, category, pocket, isAnt, TxKind.EXPENSE)
                }
            },
            enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0.0 && selectedPocket != null,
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
