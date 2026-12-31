package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.AppState
import com.example.data.Casilla
import com.example.data.PARTIDOS
import com.example.data.Rol
import com.example.data.SeedData
import com.example.data.UiPrefs
import com.example.data.csvCelda
import com.example.data.enChihuahua
import com.example.data.formatoTel
import com.example.data.limpiaActa
import com.example.data.mapsPunto
import com.example.data.mensajeIncidencia
import com.example.data.parseCoord
import com.example.data.pinAleatorio
import com.example.data.telHref
import com.example.data.validaActa
import com.example.data.votaron
import com.example.data.waHref
import com.example.ui.SheetState
import com.example.ui.VotoViewModel
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.SecondaryBtn
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoCampo
import com.example.ui.components.openExternalUrl
import com.example.ui.components.shareFile
import com.example.ui.components.shareText
import com.example.ui.theme.VotoTheme
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VotoModalHost(
    sheet: SheetState?,
    db: AppState,
    currentUser: com.example.data.Usuario?,
    uiPrefs: UiPrefs,
    viewModel: VotoViewModel,
    onDismiss: () -> Unit
) {
    if (sheet == null) return
    val c = VotoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        contentColor = c.txt
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (sheet) {
                is SheetState.Votar -> VotarContent(sheet.casilla, sheet.elector.nombre, sheet.elector.folio, onPick = { partido ->
                    viewModel.registerVote(sheet.casilla, sheet.elector, partido)
                }, onCancel = onDismiss)

                is SheetState.Deshacer -> {
                    Text("Deshacer voto", style = MaterialTheme.typography.titleLarge, color = c.acc)
                    Text("¿Revertir el voto registrado de ${sheet.elector.nombre} (folio ${sheet.elector.folio})?", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
                        PrimaryBtn("Deshacer", containerColor = c.sello, onClick = { viewModel.undoVote(sheet.casilla, sheet.elector) }, modifier = Modifier.weight(1f))
                    }
                }

                is SheetState.Cerrar -> {
                    Text("Cerrar y firmar casilla", style = MaterialTheme.typography.titleLarge, color = c.sello)
                    Text(
                        "Se generará la firma SHA-256 con ${votaron(sheet.casilla)} votos de ${sheet.casilla.padron.size} electores. Ya no se podrán registrar votos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.txt
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
                        PrimaryBtn("Cerrar y firmar", containerColor = c.sello, onClick = { viewModel.closeCasilla(sheet.casilla) }, modifier = Modifier.weight(1f))
                    }
                }

                is SheetState.Reabrir -> {
                    Text("Reabrir casilla", style = MaterialTheme.typography.titleLarge, color = c.acc)
                    Text("¿Reabrir ${sheet.casilla.nombre}? Se eliminará la firma de cierre actual hasta volver a cerrar.", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
                        PrimaryBtn("Reabrir", containerColor = c.sello, onClick = { viewModel.reopenCasilla(sheet.casilla) }, modifier = Modifier.weight(1f))
                    }
                }

                is SheetState.Pin -> PinFormContent(viewModel, onDismiss)

                is SheetState.UsuarioForm -> UsuarioFormContent(sheet.usuario, currentUser, db, viewModel, onDismiss)

                is SheetState.CasillaForm -> CasillaFormContent(sheet.casilla, db, viewModel, onDismiss)

                is SheetState.MunicipioForm -> MunicipioFormContent(sheet.municipio, viewModel, onDismiss)

                is SheetState.ImportCasillas -> ImportCsvContent(
                    title = "Importar casillas",
                    hint = "Una por línea: Municipio, Zona, Sección, Casilla, Lugar, Ubicación",
                    placeholder = "Rosales, Centro, 2550, B, Esc. Primaria, Col. Centro",
                    onImport = { viewModel.importCasillas(it); onDismiss() },
                    onDismiss = onDismiss
                )

                is SheetState.PersonaForm -> PersonaFormContent(sheet.casilla, sheet.elector, viewModel, onDismiss)

                is SheetState.IncidenciaForm -> IncidenciaFormContent(sheet.casilla, viewModel, onDismiss)

                is SheetState.ActaForm -> ActaFormContent(sheet.casilla, db, viewModel, onDismiss)

                is SheetState.ImportMetas -> ImportCsvContent(
                    title = "Importar metas CSV",
                    hint = "Columnas: seccion, meta",
                    placeholder = "2528, 600\n2529, 250",
                    onImport = { viewModel.importMetasCsv(it); onDismiss() },
                    onDismiss = onDismiss
                )

                is SheetState.ImportHist -> ImportHistContent(viewModel, onDismiss)

                is SheetState.Creds -> CredsContent(sheet.titulo, sheet.lista, viewModel, onDismiss)

                is SheetState.Juridico -> JuridicoContent(sheet.casilla, sheet.incidencia, db, viewModel, onDismiss)

                is SheetState.PhotoView -> PhotoViewerContent(viewModel.getPhotoFile(sheet.key), onDismiss)

                is SheetState.Pantalla -> PantallaContent(
                    prefs = uiPrefs,
                    onUpdate = { viewModel.updateUiPrefs(it) },
                    onGuide = { viewModel.openSheet(SheetState.Guia) },
                    onDismiss = onDismiss
                )

                is SheetState.Guia -> GuiaContent(onDismiss)

                is SheetState.Confirm -> {
                    Text(sheet.titulo, style = MaterialTheme.typography.titleLarge, color = if (sheet.destructivo) c.sello else c.acc)
                    Text(sheet.mensaje, style = MaterialTheme.typography.bodyMedium, color = c.txt)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
                        PrimaryBtn(
                            sheet.textoConfirmar,
                            containerColor = if (sheet.destructivo) c.sello else c.pri,
                            onClick = { sheet.onConfirm(); onDismiss() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VotarContent(casilla: Casilla, nombre: String, folio: String, onPick: (String) -> Unit, onCancel: () -> Unit) {
    val c = VotoTheme.colors
    Text("Registrar voto", style = MaterialTheme.typography.titleLarge, color = c.acc)
    Text("$nombre · Folio $folio (${casilla.seccion}-${casilla.casilla})", style = MaterialTheme.typography.bodySmall, color = c.suave)
    val rows = PARTIDOS.chunked(2)
    rows.forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { p ->
                Surface(
                    color = p.color,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPick(p.id) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(p.id, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    SecondaryBtn("Cancelar", onClick = onCancel, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PinFormContent(viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val scope = rememberCoroutineScope()
    var viejo by remember { mutableStateOf("") }
    var nuevo by remember { mutableStateOf("") }
    var conf by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }

    Text("Cambiar mi PIN", style = MaterialTheme.typography.titleLarge, color = c.acc)
    VotoCampo("PIN actual (6 dígitos)", viejo, { viejo = it.filter(Char::isDigit).take(6) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = PasswordVisualTransformation())
    VotoCampo("Nuevo PIN (6 dígitos)", nuevo, { nuevo = it.filter(Char::isDigit).take(6) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = PasswordVisualTransformation())
    VotoCampo("Confirmar nuevo PIN", conf, { conf = it.filter(Char::isDigit).take(6) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), visualTransformation = PasswordVisualTransformation())
    if (err.isNotBlank()) Text(err, color = c.sello, style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar", onClick = {
            if (nuevo.length != 6) { err = "El nuevo PIN debe tener exactamente 6 dígitos."; return@PrimaryBtn }
            if (nuevo != conf) { err = "Los PIN nuevos no coinciden."; return@PrimaryBtn }
            scope.launch {
                val res = viewModel.changeOwnPin(viejo, nuevo)
                if (res != null) err = res else onDismiss()
            }
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun UsuarioFormContent(
    existing: com.example.data.Usuario?,
    currentUser: com.example.data.Usuario?,
    db: AppState,
    viewModel: VotoViewModel,
    onDismiss: () -> Unit
) {
    val c = VotoTheme.colors
    val scope = rememberCoroutineScope()
    val isMpioActor = currentUser?.rol == Rol.MPIO
    val allowedRoles = remember(isMpioActor) {
        if (isMpioActor) Rol.entries.filter { it != Rol.ADMIN && it != Rol.MPIO } else Rol.entries
    }
    var nombre by remember { mutableStateOf(existing?.nombre ?: "") }
    var usuario by remember { mutableStateOf(existing?.usuario ?: "") }
    var telefono by remember { mutableStateOf(existing?.telefono ?: "") }
    var pin by remember { mutableStateOf(if (existing == null) pinAleatorio() else "") }
    var rol by remember { mutableStateOf(existing?.rol?.takeIf { it in allowedRoles } ?: Rol.TITULAR) }
    var munId by remember {
        mutableStateOf(
            if (isMpioActor) currentUser?.municipioId
            else existing?.municipioId ?: db.municipios.firstOrNull()?.id
        )
    }
    var selectedCas by remember { mutableStateOf(existing?.casillas?.toSet() ?: emptySet()) }
    var err by remember { mutableStateOf("") }

    val availableCasillas = remember(db.casillas, isMpioActor, currentUser?.municipioId, munId) {
        when {
            isMpioActor -> db.casillas.filter { it.municipioId == currentUser?.municipioId }
            !munId.isNullOrBlank() && rol != Rol.ADMIN -> db.casillas.filter { it.municipioId == munId }
            else -> db.casillas
        }
    }

    Text(if (existing == null) "Nuevo usuario" else "Editar usuario", style = MaterialTheme.typography.titleLarge, color = c.acc)
    VotoCampo("Nombre completo", nombre, { nombre = it })
    if (existing == null) {
        VotoCampo("Usuario (sin espacios)", usuario, { usuario = it.replace(" ", "") })
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VotoCampo(
                label = "PIN generado (6 dígitos)",
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "usuario_pin_input"
            )
            SecondaryBtn(
                text = "Generar",
                icon = Icons.Default.Refresh,
                onClick = { pin = pinAleatorio() },
                testTag = "btn_generate_pin"
            )
        }
        Text(
            "El PIN no se guarda en la nube; al guardar se mostrará para compartirlo o exportarlo.",
            style = MaterialTheme.typography.bodySmall,
            color = c.suave
        )
    }
    VotoCampo("Teléfono (10 dígitos)", telefono, { telefono = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))

    Text("Rol", style = MaterialTheme.typography.labelMedium, color = c.suave)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        allowedRoles.forEach { r ->
            val on = rol == r
            Surface(
                color = if (on) r.color else c.chip,
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.height(40.dp).clip(RoundedCornerShape(99.dp)).clickable { rol = r }.padding(horizontal = 12.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(r.shortLabel, color = if (on) Color.White else c.txt, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (!isMpioActor && rol != Rol.ADMIN && db.municipios.isNotEmpty()) {
        Text("Municipio", style = MaterialTheme.typography.labelMedium, color = c.suave)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            db.municipios.forEach { m ->
                val on = munId == m.id
                Surface(
                    color = if (on) c.pri else c.chip,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(99.dp)).clickable { munId = m.id }.padding(horizontal = 12.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(m.nombre, color = if (on) c.onPri else c.txt, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (rol.needsCasillas && availableCasillas.isNotEmpty()) {
        Text("Casillas asignadas (${selectedCas.size})", style = MaterialTheme.typography.labelMedium, color = c.suave)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            availableCasillas.forEach { cas ->
                val on = cas.id in selectedCas
                Surface(
                    color = if (on) c.pri else c.chip,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(40.dp).clip(RoundedCornerShape(8.dp)).clickable {
                        selectedCas = if (on) selectedCas - cas.id else selectedCas + cas.id
                    }.padding(horizontal = 10.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${cas.seccion}-${cas.casilla}", color = if (on) c.onPri else c.txt, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (err.isNotBlank()) Text(err, color = c.sello, style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar", onClick = {
            if (nombre.isBlank()) { err = "Escribe el nombre."; return@PrimaryBtn }
            if (existing == null && (usuario.isBlank() || pin.length != 6)) { err = "Completa usuario y PIN de exactamente 6 dígitos."; return@PrimaryBtn }
            if (rol == Rol.MPIO && munId.isNullOrBlank()) { err = "Selecciona un municipio."; return@PrimaryBtn }
            val effectiveMun = if (rol == Rol.ADMIN) null else munId
            scope.launch {
                val res = viewModel.saveUsuario(
                    existing?.id,
                    nombre,
                    usuario,
                    telefono,
                    rol,
                    effectiveMun,
                    if (rol.needsCasillas) selectedCas.toList() else emptyList(),
                    pin
                )
                if (res != null) {
                    err = res
                } else if (existing != null) {
                    onDismiss()
                }
            }
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CasillaFormContent(existing: Casilla?, db: AppState, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    var seccion by remember { mutableStateOf(existing?.seccion ?: "") }
    var casilla by remember { mutableStateOf(existing?.casilla ?: "B") }
    var zona by remember { mutableStateOf(existing?.zona ?: "Centro") }
    var lugar by remember { mutableStateOf(existing?.nombre?.split(" · ")?.getOrNull(1) ?: "") }
    var ubicacion by remember { mutableStateOf(existing?.ubicacion ?: "") }
    var coordText by remember { mutableStateOf(if (existing?.lat != null && existing.lng != null) "${existing.lat}, ${existing.lng}" else "") }
    var err by remember { mutableStateOf("") }
    val munId = existing?.municipioId ?: db.municipios.firstOrNull()?.id ?: "rosales"

    Text(if (existing == null) "Nueva casilla" else "Editar casilla", style = MaterialTheme.typography.titleLarge, color = c.acc)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VotoCampo("Sección", seccion, { seccion = it }, modifier = Modifier.weight(1f))
        VotoCampo("Casilla", casilla, { casilla = it }, modifier = Modifier.weight(1f))
    }
    VotoCampo("Zona", zona, { zona = it })
    VotoCampo("Lugar / Escuela", lugar, { lugar = it })
    VotoCampo("Dirección", ubicacion, { ubicacion = it })
    VotoCampo("Coordenadas o enlace de Google Maps (opcional)", coordText, { coordText = it }, placeholder = "28.1885, -105.5572")
    if (coordText.isNotBlank()) {
        val parsed = parseCoord(coordText)
        if (parsed != null) {
            Text(
                if (enChihuahua(parsed)) "Coordenada válida en Chihuahua" else "Aviso: fuera del rango de Chihuahua",
                color = if (enChihuahua(parsed)) c.urna else c.ambar,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
    if (err.isNotBlank()) Text(err, color = c.sello, style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar", onClick = {
            if (seccion.isBlank() || casilla.isBlank() || zona.isBlank()) {
                err = "Sección, casilla y zona son obligatorios."; return@PrimaryBtn
            }
            val parsed = if (coordText.isNotBlank()) parseCoord(coordText) else null
            viewModel.saveCasilla(existing?.id, seccion.trim(), casilla.trim(), zona.trim(), munId, lugar.trim(), ubicacion.trim(), parsed?.lat, parsed?.lng)
            onDismiss()
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MunicipioFormContent(existing: com.example.data.Municipio?, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    var nombre by remember { mutableStateOf(existing?.nombre ?: "") }
    var err by remember { mutableStateOf("") }
    Text(if (existing == null) "Nuevo municipio" else "Editar municipio", style = MaterialTheme.typography.titleLarge, color = c.acc)
    VotoCampo("Nombre del municipio", nombre, { nombre = it })
    if (err.isNotBlank()) Text(err, color = c.sello, style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar", onClick = {
            val res = viewModel.saveMunicipio(existing?.id, nombre)
            if (res != null) err = res else onDismiss()
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PersonaFormContent(casilla: Casilla, existing: com.example.data.Elector?, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    var nombre by remember { mutableStateOf(existing?.nombre ?: "") }
    var folio by remember { mutableStateOf(existing?.folio ?: "") }
    Text(if (existing == null) "Nuevo elector" else "Editar elector", style = MaterialTheme.typography.titleLarge, color = c.acc)
    VotoCampo("Nombre completo", nombre, { nombre = it })
    VotoCampo("Folio", folio, { folio = it })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar", onClick = {
            if (nombre.isBlank() || folio.isBlank()) return@PrimaryBtn
            viewModel.savePersona(casilla, existing?.id, nombre, folio)
            onDismiss()
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ImportCsvContent(title: String, hint: String, placeholder: String, onImport: (String) -> Unit, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            text = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
        }
    }
    Text(title, style = MaterialTheme.typography.titleLarge, color = c.acc)
    Text(hint, style = MaterialTheme.typography.bodySmall, color = c.suave)
    SecondaryBtn("Elegir archivo CSV/TXT", onClick = { picker.launch(arrayOf("text/*", "text/csv", "*/*")) }, modifier = Modifier.fillMaxWidth())
    VotoCampo("O pega el contenido aquí", text, { text = it }, placeholder = placeholder, singleLine = false, minLines = 5)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Importar", onClick = { onImport(text) }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun ImportHistContent(viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    var anio by remember { mutableStateOf("2024") }
    var text by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            text = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (_: Exception) {
                ""
            }
        }
    }
    Text("Importar histórico electoral", style = MaterialTheme.typography.titleLarge, color = c.acc)
    VotoCampo("Año por defecto (si falta columna «anio»)", anio, { anio = it.filter(Char::isDigit).take(4) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    SecondaryBtn("Elegir CSV", onClick = { picker.launch(arrayOf("text/*", "text/csv", "*/*")) }, modifier = Modifier.fillMaxWidth())
    VotoCampo("Contenido CSV", text, { text = it }, singleLine = false, minLines = 4)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Importar", onClick = { viewModel.importHistoricoCsv(text, anio); onDismiss() }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PhotoPickerRow(photoUri: Uri?, onPhotoSelected: (Uri) -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    var tempUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok && tempUri != null) onPhotoSelected(tempUri!!)
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotoSelected(uri)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryBtn(
                text = "Tomar foto",
                icon = Icons.Default.CameraAlt,
                onClick = {
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, "cap_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    tempUri = uri
                    cameraLauncher.launch(uri)
                },
                modifier = Modifier.weight(1f)
            )
            SecondaryBtn(
                text = "Galería",
                icon = Icons.Default.PhotoLibrary,
                onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            )
        }
        if (photoUri != null) {
            StatusChip("Foto adjuntada lista para guardar", c.okBg, c.urna)
        }
    }
}

@Composable
private fun IncidenciaFormContent(casilla: Casilla, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    var tipo by remember { mutableStateOf(SeedData.TIPOS_INC.first()) }
    var urgencia by remember { mutableStateOf("normal") }
    var texto by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    Text("Reportar incidencia", style = MaterialTheme.typography.titleLarge, color = c.acc)
    Text(casilla.nombre, style = MaterialTheme.typography.bodySmall, color = c.suave)

    Text("Tipo", style = MaterialTheme.typography.labelMedium, color = c.suave)
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SeedData.TIPOS_INC.forEach { t ->
            val on = tipo == t
            Surface(
                color = if (on) c.pri else c.chip,
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier.height(40.dp).clip(RoundedCornerShape(99.dp)).clickable { tipo = t }.padding(horizontal = 12.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(t, color = if (on) c.onPri else c.txt, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    Text("Urgencia", style = MaterialTheme.typography.labelMedium, color = c.suave)
    SegmentedControl(
        options = SeedData.URGENCIAS,
        selectedKey = urgencia,
        onSelect = { urgencia = it }
    )

    VotoCampo("Descripción", texto, { texto = it }, placeholder = "Describe lo sucedido…", singleLine = false, minLines = 3)
    PhotoPickerRow(photoUri) { photoUri = it }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn(
            text = "Enviar",
            containerColor = if (urgencia != "normal") c.sello else c.pri,
            onClick = {
                if (texto.isBlank()) { viewModel.toast("Describe brevemente la incidencia", true); return@PrimaryBtn }
                viewModel.reportIncidencia(casilla, tipo, urgencia, texto, photoUri)
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ActaFormContent(casilla: Casilla, db: AppState, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val cols = db.config.columnasActa
    var vals by remember {
        mutableStateOf(cols.associateWith { col -> casilla.acta?.partidos?.get(col)?.toString() ?: "" })
    }
    var nulos by remember { mutableStateOf(casilla.acta?.nulos?.toString() ?: "") }
    var noReg by remember { mutableStateOf(casilla.acta?.noReg?.toString() ?: "") }
    var nota by remember { mutableStateOf(casilla.acta?.nota ?: "") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var err by remember { mutableStateOf("") }

    val preview = remember(vals, nulos, noReg) { limpiaActa(vals, nulos, noReg, cols) }
    val avisos = remember(preview, casilla) {
        preview.acta?.let { validaActa(it, casilla.padron.size, votaron(casilla)) } ?: emptyList()
    }

    Text(if (casilla.acta != null) "Editar acta oficial (nueva versión)" else "Capturar acta oficial", style = MaterialTheme.typography.titleLarge, color = c.acc)
    cols.chunked(2).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { col ->
                VotoCampo(
                    label = col,
                    value = vals[col] ?: "",
                    onValueChange = { s -> vals = vals + (col to s.filter(Char::isDigit)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VotoCampo("Nulos", nulos, { nulos = it.filter(Char::isDigit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        VotoCampo("No reg.", noReg, { noReg = it.filter(Char::isDigit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
    }

    preview.acta?.let { a ->
        StatusChip("Suma del acta: ${a.total} votos", c.okBg, c.urna)
    }
    avisos.forEach { av ->
        Text("Aviso: $av", color = c.ambar, style = MaterialTheme.typography.labelSmall)
    }

    VotoCampo("Nota (opcional)", nota, { nota = it })
    PhotoPickerRow(photoUri) { photoUri = it }
    if (err.isNotBlank()) Text(err, color = c.sello, style = MaterialTheme.typography.labelMedium)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        PrimaryBtn("Guardar y firmar", onClick = {
            val res = viewModel.saveActaOficial(casilla, vals, nulos, noReg, nota, photoUri)
            if (res != null) err = res
        }, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CredsContent(titulo: String, lista: List<com.example.data.CredencialItem>, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            val csv = buildString {
                appendLine("Usuario,Nombre,Rol,PIN")
                lista.forEach { appendLine("${csvCelda(it.usuario)},${csvCelda(it.nombre)},${csvCelda(it.rol.label)},${csvCelda(it.pin)}") }
            }
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(("\uFEFF" + csv).toByteArray(Charsets.UTF_8)) }
                viewModel.toast("Credenciales CSV guardadas")
            } catch (_: Exception) {
                viewModel.toast("No se pudo guardar", true)
            }
        }
    }

    Text(titulo, style = MaterialTheme.typography.titleLarge, color = c.acc)
    Text("Guarda o entrega estos PIN ahora: por seguridad no se vuelven a mostrar.", style = MaterialTheme.typography.bodySmall, color = c.ambar)
    lista.forEach { item ->
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(c.chip.copy(alpha = 0.5f)).padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.nombre, style = MaterialTheme.typography.labelLarge, color = c.txt)
                Text("${item.usuario} · ${item.rol.shortLabel}", style = MaterialTheme.typography.bodySmall, color = c.suave)
            }
            Text(item.pin, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleMedium, color = c.acc)
        }
    }
    val shareSummary = remember(lista) {
        buildString {
            appendLine("Acceso a VotoControl")
            lista.forEach { appendLine("• ${it.nombre} (${it.rol.shortLabel}) — Usuario: ${it.usuario} | PIN: ${it.pin}") }
            append("Guarda este PIN en un lugar seguro.")
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn("Compartir", icon = Icons.Default.Share, onClick = { shareText(context, shareSummary) }, modifier = Modifier.weight(1f))
        SecondaryBtn("CSV", onClick = { csvLauncher.launch("credenciales_votocontrol.csv") }, modifier = Modifier.weight(1f))
    }
    PrimaryBtn("Listo", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun JuridicoContent(casilla: Casilla, inc: com.example.data.Incidencia, db: AppState, viewModel: VotoViewModel, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    val jur = db.config.juridico
    val msg = mensajeIncidencia(
        casilla.nombre, casilla.municipio, casilla.zona,
        inc.tipo, inc.urgencia, inc.texto, inc.por, inc.ts,
        if (casilla.lat != null && casilla.lng != null) mapsPunto(casilla.lat, casilla.lng) else ""
    )

    Text("Incidencia urgente registrada", style = MaterialTheme.typography.titleLarge, color = c.sello)
    Text(msg, style = MaterialTheme.typography.bodySmall, color = c.txt)

    if (jur.telefono.isNotBlank()) {
        Text("Jurídico: ${jur.nombre.ifBlank { "Equipo jurídico" }} (${formatoTel(jur.telefono)})", style = MaterialTheme.typography.labelLarge, color = c.acc)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryBtn("Llamar", icon = Icons.Default.Call, onClick = {
                telHref(jur.telefono)?.let { openExternalUrl(context, it) { e -> viewModel.toast(e, true) } }
            }, modifier = Modifier.weight(1f))
            PrimaryBtn("WhatsApp", containerColor = c.urna, onClick = {
                waHref(jur.telefono, msg)?.let { openExternalUrl(context, it) { e -> viewModel.toast(e, true) } }
            }, modifier = Modifier.weight(1f))
        }
    } else {
        Text("Aún no hay contacto jurídico configurado en Gestión → Ajustes.", style = MaterialTheme.typography.bodySmall, color = c.suave)
    }

    SecondaryBtn("Compartir reporte / foto", icon = Icons.Default.Share, onClick = {
        val f = inc.foto?.let { viewModel.getPhotoFile(it) }
        if (f != null) shareFile(context, f, "image/jpeg", msg) else shareText(context, msg)
    }, modifier = Modifier.fillMaxWidth())
    PrimaryBtn("Listo", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PhotoViewerContent(file: File?, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    val bmp = remember(file?.absolutePath) {
        file?.takeIf { it.exists() }?.let {
            try { android.graphics.BitmapFactory.decodeFile(it.absolutePath) } catch (_: Exception) { null }
        }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Foto adjunta", style = MaterialTheme.typography.titleLarge, color = c.acc)
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar foto", tint = c.acc)
        }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Foto ampliada",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).clip(RoundedCornerShape(12.dp))
        )
    } else {
        Text("No se encontró la foto en el dispositivo.", style = MaterialTheme.typography.bodyMedium, color = c.suave)
    }
    PrimaryBtn("Cerrar", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun PantallaContent(prefs: UiPrefs, onUpdate: (UiPrefs) -> Unit, onGuide: () -> Unit, onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    Text("Pantalla y ayuda", style = MaterialTheme.typography.titleLarge, color = c.acc)
    Text("Tema", style = MaterialTheme.typography.labelMedium, color = c.suave)
    SegmentedControl(
        options = listOf("claro" to "Claro", "oscuro" to "Oscuro"),
        selectedKey = if (prefs.oscuro) "oscuro" else "claro",
        onSelect = { onUpdate(prefs.copy(oscuro = it == "oscuro")) }
    )
    Text("Tamaño del texto", style = MaterialTheme.typography.labelMedium, color = c.suave)
    SegmentedControl(
        options = listOf("0" to "Normal", "1" to "Grande", "2" to "Muy grande"),
        selectedKey = prefs.texto.toString(),
        onSelect = { onUpdate(prefs.copy(texto = it.toIntOrNull() ?: 0)) }
    )
    Text("Alto contraste", style = MaterialTheme.typography.labelMedium, color = c.suave)
    SegmentedControl(
        options = listOf("no" to "No", "si" to "Sí"),
        selectedKey = if (prefs.contraste) "si" else "no",
        onSelect = { onUpdate(prefs.copy(contraste = it == "si")) }
    )
    SecondaryBtn("Ver la guía de uso", onClick = onGuide, modifier = Modifier.fillMaxWidth())
    PrimaryBtn("Listo", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun GuiaContent(onDismiss: () -> Unit) {
    val c = VotoTheme.colors
    var step by remember { mutableIntStateOf(0) }
    val g = SeedData.GUIA[step]
    val isLast = step == SeedData.GUIA.lastIndex
    Text("Guía de uso · paso ${step + 1} de ${SeedData.GUIA.size}", style = MaterialTheme.typography.labelMedium, color = c.suave)
    Text(g.titulo, style = MaterialTheme.typography.headlineSmall, color = c.acc)
    Text(g.texto, style = MaterialTheme.typography.bodyLarge, color = c.txt)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        SeedData.GUIA.indices.forEach { k ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (k == step) c.pri else c.linea)
                    .size(width = if (k == step) 24.dp else 8.dp, height = 8.dp)
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryBtn(if (step > 0) "Anterior" else "Omitir", onClick = { if (step > 0) step-- else onDismiss() }, modifier = Modifier.weight(1f))
        PrimaryBtn(if (isLast) "Listo" else "Siguiente", onClick = { if (isLast) onDismiss() else step++ }, modifier = Modifier.weight(1f))
    }
}
