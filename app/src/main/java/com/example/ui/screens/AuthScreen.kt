package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LocalProfile
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalExtendedColors

@Composable
fun AuthScreen(
    existingProfile: LocalProfile,
    onResumeExisting: () -> Unit,
    onRegisterLocal: (
        displayName: String,
        email: String,
        primaryCurrency: String,
        exchangeRate: Double,
        dailyLimit: Double,
        goalTitle: String,
        goalTarget: Double
    ) -> Unit
) {
    val ext = LocalExtendedColors.current
    var creatingNew by remember(existingProfile.isRegistered) {
        mutableStateOf(!existingProfile.isRegistered)
    }

    var nameText by remember { mutableStateOf(existingProfile.displayName) }
    var emailText by remember { mutableStateOf(existingProfile.email) }
    var primaryCurrency by remember { mutableStateOf(existingProfile.preferredPrimaryCurrency.ifBlank { "USD" }) }
    var exchangeRateText by remember { mutableStateOf(existingProfile.initialExchangeRate.toString()) }
    var dailyLimitText by remember { mutableStateOf(existingProfile.initialDailyLimit.toString()) }
    var goalTitleText by remember { mutableStateOf(existingProfile.initialGoalTitle.ifBlank { "Fondo de Emergencia" }) }
    var goalTargetText by remember { mutableStateOf(existingProfile.initialGoalTarget.toInt().toString()) }
    var formError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        ext.emeraldSoft.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Image(
                painter = painterResource(id = R.drawable.metaclara_icon_1797229720405),
                contentDescription = "Escudo MetaClara",
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "MetaClara",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Tu espacio personal de ahorro, bolsillos y anti-impulsos 100% en tu dispositivo.",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (existingProfile.isRegistered && !creatingNew) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(ext.emeraldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Text(
                            text = "¡Hola de nuevo, ${existingProfile.displayName}!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        if (existingProfile.email.isNotBlank()) {
                            Text(
                                text = existingProfile.email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.textSecondary
                            )
                        }

                        Button(
                            onClick = onResumeExisting,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("resume_local_profile_button")
                        ) {
                            Text(
                                text = "Entrar a mi cuenta local",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TextButton(
                            onClick = { creatingNew = true },
                            modifier = Modifier.testTag("switch_to_new_profile_button")
                        ) {
                            Text("Crear un nuevo registro local", color = EmeraldPrimary)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Registro local rápido",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        OutlinedTextField(
                            value = nameText,
                            onValueChange = {
                                nameText = it
                                formError = null
                            },
                            label = { Text("Tu nombre o apodo *") },
                            placeholder = { Text("Ej. Diego") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_name_input")
                        )

                        OutlinedTextField(
                            value = emailText,
                            onValueChange = { emailText = it },
                            label = { Text("Correo o nota personal (opcional)") },
                            placeholder = { Text("ejemplo@correo.com") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("register_email_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Moneda principal (secundaria: VES / Bs.)",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.textSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("USD", "USDT").forEach { code ->
                                    FilterChip(
                                        selected = primaryCurrency == code,
                                        onClick = { primaryCurrency = code },
                                        label = { Text(code) }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = exchangeRateText,
                                onValueChange = { exchangeRateText = it },
                                label = { Text("Tasa (1 $primaryCurrency = Bs.)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = dailyLimitText,
                                onValueChange = { dailyLimitText = it },
                                label = { Text("Límite diario ($primaryCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = goalTitleText,
                                onValueChange = { goalTitleText = it },
                                label = { Text("Meta inicial") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = goalTargetText,
                                onValueChange = { goalTargetText = it },
                                label = { Text("Monto ($primaryCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (formError != null) {
                            Text(
                                text = formError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoralDanger
                            )
                        }

                        Button(
                            onClick = {
                                if (nameText.isBlank()) {
                                    formError = "Por favor escribe tu nombre o apodo para continuar."
                                    return@Button
                                }
                                val rate = exchangeRateText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 48.50
                                val daily = dailyLimitText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 40.0
                                val goalTarget = goalTargetText.toDoubleOrNull()?.takeIf { it >= 10.0 } ?: 2000.0
                                onRegisterLocal(
                                    nameText.trim(),
                                    emailText.trim(),
                                    primaryCurrency,
                                    rate,
                                    daily,
                                    goalTitleText.trim().ifBlank { "Fondo de Emergencia" },
                                    goalTarget
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("local_register_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Guardar registro y entrar",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (existingProfile.isRegistered) {
                            TextButton(
                                onClick = { creatingNew = false },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text("Volver a mi perfil guardado (${existingProfile.displayName})", color = ext.textSecondary)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Tus datos se guardan localmente en tu dispositivo, sin cuentas externas.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
