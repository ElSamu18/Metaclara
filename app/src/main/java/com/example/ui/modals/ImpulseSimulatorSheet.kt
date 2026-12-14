package com.example.ui.modals

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ImpulseAnalysisResult
import com.example.data.model.NeedLevel
import com.example.data.model.UserSettings
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.ImpulseAiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImpulseSimulatorSheet(
    settings: UserSettings,
    impulseState: ImpulseAiState,
    extractedTag: Triple<String, Double, String>?,
    onScanTagPhoto: (Bitmap) -> Unit,
    onSimulate: (String, Double, String, NeedLevel) -> Unit,
    onStartCooling48h: (ImpulseAnalysisResult, NeedLevel) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var productName by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var useSecondaryCurrency by remember { mutableStateOf(false) }
    var needLevel by remember { mutableStateOf(NeedLevel.LOW) }
    var showPythonCode by remember { mutableStateOf(false) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(extractedTag) {
        if (extractedTag != null) {
            productName = extractedTag.first
            priceText = extractedTag.second.toString()
            useSecondaryCurrency = extractedTag.third.equals(settings.secondaryCurrency, ignoreCase = true)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let(onScanTagPhoto)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = cameraUri
        if (ok && uri != null) {
            decodeBitmapFromUri(context, uri)?.let(onScanTagPhoto)
        }
    }

    val activeCurrency = if (useSecondaryCurrency) settings.secondaryCurrency else settings.primaryCurrency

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = AmberAlert,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "¿Me lo compro?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "Calcula el Costo de Oportunidad Real sobre tu meta antes de gastar.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )

            // Tag photo OCR shortcut
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val uri = createTempImageUri(context)
                        cameraUri = uri
                        takePictureLauncher.launch(uri)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Foto etiqueta")
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Subir foto")
                }
            }

            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("¿Qué quieres comprar?") },
                placeholder = { Text("Ej. Tenis deportivos, Consola, Chaqueta") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("impulse_product_input")
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Precio ($activeCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("impulse_price_input")
                )
                FilterChip(
                    selected = !useSecondaryCurrency,
                    onClick = { useSecondaryCurrency = false },
                    label = { Text(settings.primaryCurrency) }
                )
                FilterChip(
                    selected = useSecondaryCurrency,
                    onClick = { useSecondaryCurrency = true },
                    label = { Text(settings.secondaryCurrency) }
                )
            }

            Column {
                Text(
                    text = "Nivel de necesidad",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeedLevel.entries.forEach { level ->
                        FilterChip(
                            selected = needLevel == level,
                            onClick = { needLevel = level },
                            label = { Text(level.labelEs) }
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    if (productName.isNotBlank() && price > 0.0) {
                        onSimulate(productName.trim(), price, activeCurrency, needLevel)
                    }
                },
                enabled = productName.isNotBlank() && (priceText.toDoubleOrNull() ?: 0.0) > 0.0 && impulseState !is ImpulseAiState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberAlert),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("impulse_simulate_button")
            ) {
                if (impulseState is ImpulseAiState.Loading) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Calculando impacto real...", color = Color.Black, fontWeight = FontWeight.Bold)
                } else {
                    Text("Calcular impacto real", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            when (impulseState) {
                is ImpulseAiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.coralSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = impulseState.message,
                            color = CoralDanger,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is ImpulseAiState.Success -> {
                    val res = impulseState.result
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Costo de Oportunidad Real",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmberAlert,
                                fontWeight = FontWeight.Bold
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ImpactStatBox(
                                    label = "Retrasa tu meta",
                                    value = "+${res.delayDays} días",
                                    color = CoralDanger,
                                    modifier = Modifier.weight(1f)
                                )
                                ImpactStatBox(
                                    label = "Presupuesto sem.",
                                    value = "${res.weeklyBudgetPercent}%",
                                    color = AmberAlert,
                                    modifier = Modifier.weight(1f)
                                )
                                ImpactStatBox(
                                    label = "Si lo ahorras (2a)",
                                    value = formatCurrency(res.futureValuePrimary, settings.primaryCurrency),
                                    color = EmeraldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = res.verdict,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (res.pythonCodeUsed.isNotBlank()) {
                                TextButton(
                                    onClick = { showPythonCode = !showPythonCode },
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (showPythonCode) "Ocultar detalle del cálculo" else "Ver detalle del cálculo")
                                }
                                if (showPythonCode) {
                                    Text(
                                        text = res.pythonCodeUsed,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ext.textSecondary
                                    )
                                }
                            }

                            Button(
                                onClick = { onStartCooling48h(res, impulseState.needLevel) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_cooling_48h_button")
                            ) {
                                Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Iniciar Reto de Enfriamiento 48h",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                else -> Unit
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ImpactStatBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val ext = LocalExtendedColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.textSecondary
            )
        }
    }
}
