package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Rol
import com.example.data.SetupStatus
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.RoundIconButton
import com.example.ui.components.VotoCampo
import com.example.ui.theme.VotoTheme

@Composable
fun LoginScreen(
    errorText: String,
    busy: Boolean,
    setupStatus: SetupStatus,
    showSimulacro: Boolean,
    onLogin: (String, String) -> Unit,
    onFirstTimeSetup: (String, String, String, String) -> Unit,
    onEnterSimulacro: (Rol) -> Unit,
    onOpenPantalla: () -> Unit
) {
    val c = VotoTheme.colors
    var nombre by rememberSaveable { mutableStateOf("") }
    var usuario by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var showPin by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.papel)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                RoundIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.cd_display_help),
                    onClick = onOpenPantalla,
                    testTag = "btn_login_pantalla"
                )
            }

            // Brand emblem
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(listOf(c.pri, Color(0xFF3B33B0)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.HowToVote,
                    contentDescription = stringResource(R.string.cd_app_logo),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "VotoControl",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.acc
                )
                Text(
                    text = when (setupStatus) {
                        SetupStatus.PRIMER_USO -> "Primer uso · Crear administrador"
                        SetupStatus.NO_CONFIGURADO -> "Sincronización pendiente de configuración"
                        else -> stringResource(R.string.login_subtitle)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.suave
                )
            }

            Spacer(Modifier.height(4.dp))

            when (setupStatus) {
                SetupStatus.CARGANDO -> {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, c.linea),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = c.pri)
                            Text(
                                text = "Conectando con el servidor…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.suave
                            )
                        }
                    }
                }

                SetupStatus.NO_CONFIGURADO -> {
                    Surface(
                        color = c.erBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, c.sello.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Firebase no está configurado",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.erTx
                            )
                            Text(
                                text = if (errorText.isNotBlank()) errorText else "Falta el archivo app/google-services.json en esta compilación. Asegúrate de instalar la versión más reciente del APK.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.erTx
                            )
                            Text(
                                text = "Mientras tanto puedes practicar en el modo simulacro local.",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.erTx
                            )
                        }
                    }
                }

                SetupStatus.PRIMER_USO -> {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, c.linea),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                color = c.azBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Configura la cuenta principal de administrador. Después se crearán municipios, casillas y ajustes iniciales.",
                                    color = c.azTx,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }

                            VotoCampo(
                                label = "Nombre completo",
                                value = nombre,
                                onValueChange = { nombre = it },
                                placeholder = "Administrador",
                                testTag = "setup_nombre_input"
                            )

                            VotoCampo(
                                label = "Usuario (sin espacios)",
                                value = usuario,
                                onValueChange = { usuario = it.replace(" ", "") },
                                placeholder = "admin",
                                testTag = "setup_user_input"
                            )

                            VotoCampo(
                                label = "PIN de 6 dígitos",
                                value = pin,
                                onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                                placeholder = "••••••",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPin = !showPin },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = stringResource(R.string.cd_toggle_pin_visibility),
                                            tint = c.suave
                                        )
                                    }
                                },
                                testTag = "setup_pin_input"
                            )

                            VotoCampo(
                                label = "Confirmar PIN de 6 dígitos",
                                value = confirmPin,
                                onValueChange = { confirmPin = it.filter(Char::isDigit).take(6) },
                                placeholder = "••••••",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                testTag = "setup_confirm_pin_input"
                            )

                            if (errorText.isNotBlank()) {
                                Surface(
                                    color = c.erBg,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorText,
                                        color = c.erTx,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            PrimaryBtn(
                                text = if (busy) "Creando cuenta…" else "Completar primer uso",
                                onClick = { onFirstTimeSetup(nombre, usuario, pin, confirmPin) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "setup_submit_button"
                            )
                        }
                    }
                }

                SetupStatus.LISTO -> {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, c.linea),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            VotoCampo(
                                label = "Usuario",
                                value = usuario,
                                onValueChange = { usuario = it },
                                placeholder = "Tu usuario",
                                testTag = "login_user_input"
                            )

                            VotoCampo(
                                label = "PIN de acceso (6 dígitos)",
                                value = pin,
                                onValueChange = { pin = it.filter { ch -> ch.isDigit() }.take(6) },
                                placeholder = "••••••",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPin = !showPin },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = stringResource(R.string.cd_toggle_pin_visibility),
                                            tint = c.suave
                                        )
                                    }
                                },
                                testTag = "login_pin_input"
                            )

                            if (errorText.isNotBlank()) {
                                Surface(
                                    color = c.erBg,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorText,
                                        color = c.erTx,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            PrimaryBtn(
                                text = if (busy) "Verificando…" else "Entrar",
                                onClick = { onLogin(usuario, pin) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "login_submit_button"
                            )
                        }
                    }
                }
            }

            if (showSimulacro) {
                Surface(
                    color = c.avBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, c.ambar.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = c.avTx, modifier = Modifier.size(20.dp))
                            Text(
                                text = "Modo simulacro (práctica)",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.avTx
                            )
                        }
                        Text(
                            text = "Practica localmente con datos ficticios separados de la nube:",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.avTx
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Rol.TITULAR to "Titular",
                                Rol.ZONA to "Coord.",
                                Rol.ADMIN to "Admin"
                            ).forEach { (rol, label) ->
                                Surface(
                                    color = c.card,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, c.ambar.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onEnterSimulacro(rol) }
                                        .testTag("sim_${rol.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            color = c.txt,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Voto secreto · Bitácora SHA-256 · v${com.example.BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = c.suave,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
