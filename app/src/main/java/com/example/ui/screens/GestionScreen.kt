package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppState
import com.example.data.COLUMNAS_ACTA_DEFAULT
import com.example.data.PARTIDOS
import com.example.data.Rol
import com.example.data.SeedData
import com.example.data.Usuario
import com.example.data.aniosDe
import com.example.data.csvConcentrado
import com.example.data.csvGeneral
import com.example.data.esHoraValida
import com.example.data.limpioArchivo
import com.example.data.metaSeccion
import com.example.data.nf
import com.example.data.norm
import com.example.data.secClave
import com.example.data.telNacional
import com.example.data.ultimoAnio
import com.example.data.visibles
import com.example.ui.SheetState
import com.example.ui.VotoViewModel
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.RolChip
import com.example.ui.components.SecondaryBtn
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoCampo
import com.example.ui.components.VotoCard
import com.example.ui.components.VotoTopBar
import com.example.ui.theme.VotoTheme

@Composable
fun GestionScreen(
    db: AppState,
    user: Usuario,
    simMode: Boolean,
    migrando: Boolean,
    viewModel: VotoViewModel
) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    val isAdmin = user.rol == Rol.ADMIN
    var tab by rememberSaveable { mutableStateOf("usuarios") }

    val gcas = remember(user, db.casillas) { visibles(user, db.casillas) }
    val munsGest = remember(user, db.municipios) {
        if (isAdmin) db.municipios else db.municipios.filter { it.id == user.municipioId }
    }

    // SAF launchers
    val exportGeneralLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(("\uFEFF" + csvGeneral(gcas, "General")).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Reporte CSV exportado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo exportar", true)
            }
        }
    }
    val exportConcLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(("\uFEFF" + csvConcentrado(gcas, db.config.columnasActa)).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Concentrado CSV exportado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo exportar", true)
            }
        }
    }
    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(viewModel.exportBackupJson().toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Respaldo JSON guardado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo exportar el respaldo", true)
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val err = viewModel.restoreBackupJson(json)
                if (err != null) viewModel.toast(err, true)
            } catch (_: Exception) {
                viewModel.toast("No se pudo leer el respaldo", true)
            }
        }
    }
    val exportMetaTemplateLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                val secs = gcas.map { secClave(it.seccion) }.distinct().sorted()
                val csv = buildString {
                    appendLine("seccion,meta")
                    secs.forEach { appendLine("$it,${db.metas[it] ?: ""}") }
                }
                context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                viewModel.toast("Plantilla de metas guardada")
            } catch (_: Exception) {
                viewModel.toast("No se pudo guardar", true)
            }
        }
    }

    val tabs = remember(isAdmin, simMode) {
        buildList {
            add("usuarios" to "Usuarios")
            if (isAdmin) add("municipios" to "Municipios")
            add("casillas" to "Casillas")
            add("padron" to "Padrón")
            add("metas" to "Metas")
            add("reportes" to "Reportes")
            if (isAdmin) add("ajustes" to "Ajustes")
            if (isAdmin && !simMode) add("sistema" to "Sistema")
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        VotoTopBar(title = "Gestión")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEach { (k, label) ->
                val on = tab == k
                Surface(
                    color = if (on) c.pri else c.chip,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .clickable { tab = k }
                        .padding(horizontal = 14.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(label, color = if (on) c.onPri else c.txt, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (tab) {
                "usuarios" -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn(
                                text = "Nuevo usuario",
                                icon = Icons.Default.Add,
                                onClick = { viewModel.openSheet(SheetState.UsuarioForm(null)) },
                                modifier = Modifier.weight(1f)
                            )
                            if (isAdmin) {
                                SecondaryBtn(
                                    text = "Cuentas iniciales",
                                    onClick = { viewModel.createInitialAccounts() },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    items(db.usuarios, key = { it.id }) { u ->
                        val canManage = isAdmin || (user.rol == Rol.MPIO && u.municipioId == user.municipioId && u.rol != Rol.ADMIN && u.rol != Rol.MPIO)
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.nombre, style = MaterialTheme.typography.titleMedium, color = c.txt)
                                        Text("@${u.usuario}" + if (u.telefono.isNotBlank()) " · ${u.telefono}" else "", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                    }
                                    RolChip(u.rol)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusChip(if (u.activo) "Activo" else "Inactivo", if (u.activo) c.okBg else c.erBg, if (u.activo) c.urna else c.erTx)
                                    Spacer(Modifier.weight(1f))
                                    if (canManage) {
                                        if (simMode) {
                                            IconButton(onClick = { viewModel.resetUsuarioPin(u) }, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Key, contentDescription = "Restablecer PIN", tint = c.acc)
                                            }
                                        }
                                        IconButton(onClick = { viewModel.openSheet(SheetState.UsuarioForm(u)) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Edit, contentDescription = "Editar usuario", tint = c.acc)
                                        }
                                        if (u.id != user.id) {
                                            SecondaryBtn(
                                                text = if (u.activo) "Desactivar" else "Activar",
                                                onClick = { viewModel.toggleUsuarioActivo(u) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "municipios" -> {
                    item {
                        PrimaryBtn(
                            text = "Agregar municipio",
                            icon = Icons.Default.Add,
                            onClick = { viewModel.openSheet(SheetState.MunicipioForm(null)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(munsGest, key = { it.id }) { m ->
                        val cnt = db.casillas.count { it.municipioId == m.id }
                        VotoCard {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.nombre, style = MaterialTheme.typography.titleMedium, color = c.txt)
                                    Text("$cnt casillas", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                }
                                IconButton(onClick = { viewModel.openSheet(SheetState.MunicipioForm(m)) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar municipio", tint = c.acc)
                                }
                                IconButton(onClick = {
                                    viewModel.openSheet(
                                        SheetState.Confirm(
                                            "Eliminar municipio",
                                            "¿Eliminar «${m.nombre}»? Solo se permite si no tiene casillas.",
                                            "Eliminar",
                                            destructivo = true
                                        ) { viewModel.deleteMunicipio(m) }
                                    )
                                }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar municipio", tint = c.sello)
                                }
                            }
                        }
                    }
                }

                "casillas" -> {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryBtn(
                                text = "Nueva casilla",
                                icon = Icons.Default.Add,
                                onClick = { viewModel.openSheet(SheetState.CasillaForm(null)) },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryBtn(
                                text = "Importar CSV",
                                icon = Icons.Default.Upload,
                                onClick = { viewModel.openSheet(SheetState.ImportCasillas) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    items(gcas, key = { it.id }) { cas ->
                        VotoCard {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cas.nombre, style = MaterialTheme.typography.titleMedium, color = c.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${cas.municipio} · Zona ${cas.zona} · Padrón ${cas.padron.size}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                }
                                IconButton(onClick = { viewModel.openSheet(SheetState.CasillaForm(cas)) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Editar casilla", tint = c.acc)
                                }
                                IconButton(onClick = {
                                    viewModel.openSheet(
                                        SheetState.Confirm(
                                            "Eliminar casilla",
                                            "¿Eliminar ${cas.nombre} y su padrón local?",
                                            "Eliminar",
                                            destructivo = true
                                        ) { viewModel.deleteCasilla(cas) }
                                    )
                                }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar casilla", tint = c.sello)
                                }
                            }
                        }
                    }
                }

                "padron" -> {
                    item {
                        var selectedCid by rememberSaveable { mutableLongStateOf(gcas.firstOrNull()?.id ?: -1L) }
                        var menuExp by remember { mutableStateOf(false) }
                        var pasteText by remember { mutableStateOf("") }
                        val selCas = gcas.firstOrNull { it.id == selectedCid } ?: gcas.firstOrNull()

                        if (selCas == null) {
                            Text("No hay casillas disponibles.", style = MaterialTheme.typography.bodyMedium, color = c.suave)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box {
                                    Surface(
                                        color = c.card,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, c.linea),
                                        modifier = Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)).clickable { menuExp = true }
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(selCas.nombre, style = MaterialTheme.typography.bodyMedium, color = c.txt, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            Text("▾", color = c.suave)
                                        }
                                    }
                                    DropdownMenu(expanded = menuExp, onDismissRequest = { menuExp = false }) {
                                        gcas.forEach { cas ->
                                            DropdownMenuItem(text = { Text("${cas.seccion}-${cas.casilla} (${cas.padron.size})") }, onClick = { selectedCid = cas.id; menuExp = false })
                                        }
                                    }
                                }
                                VotoCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Cargar padrón (máx. ${SeedData.MAX_PADRON}/casilla)", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                        Text("Pega una persona por línea: Nombre, Folio", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                        VotoCampo(
                                            label = "Lista de electores",
                                            value = pasteText,
                                            onValueChange = { pasteText = it },
                                            placeholder = "María Hernández, 100201\nJosé Ramírez, 100202",
                                            singleLine = false,
                                            minLines = 4
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            PrimaryBtn(
                                                text = "Agregar lista",
                                                onClick = { viewModel.importPadron(selCas, pasteText); pasteText = "" },
                                                modifier = Modifier.weight(1f)
                                            )
                                            SecondaryBtn(
                                                text = "Uno nuevo",
                                                icon = Icons.Default.Add,
                                                onClick = { viewModel.openSheet(SheetState.PersonaForm(selCas, null)) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                Text("Electores registrados (${selCas.padron.size})", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                selCas.padron.take(80).forEach { el ->
                                    Surface(
                                        color = c.card,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, c.linea),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(el.nombre, style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                                Text("Folio: ${el.folio}" + if (el.votoEmitido) " · Ya votó" else "", style = MaterialTheme.typography.bodySmall, color = if (el.votoEmitido) c.urna else c.suave)
                                            }
                                            IconButton(onClick = { viewModel.openSheet(SheetState.PersonaForm(selCas, el)) }, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Edit, contentDescription = "Editar elector", tint = c.acc)
                                            }
                                            IconButton(onClick = { viewModel.deletePersona(selCas, el) }, modifier = Modifier.size(48.dp)) {
                                                Icon(Icons.Default.Delete, contentDescription = "Eliminar elector", tint = c.sello)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "metas" -> {
                    item {
                        val m = db.config.meta
                        var pctText by remember(m.pctObj) { mutableStateOf(m.pctObj.toString()) }
                        var partText by remember(m.partEsp) { mutableStateOf(m.partEsp?.toString() ?: "") }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Bloque propio", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    Text("Toca los partidos que forman tu candidatura o coalición:", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PARTIDOS.filter { it.id != "NULO" }.forEach { p ->
                                            val sel = p.id in m.propios
                                            Surface(
                                                color = if (sel) p.color else c.chip,
                                                shape = RoundedCornerShape(99.dp),
                                                modifier = Modifier
                                                    .height(44.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                                    .clickable {
                                                        val next = if (sel) m.propios - p.id else m.propios + p.id
                                                        viewModel.updateConfig { cfg -> cfg.copy(meta = cfg.meta.copy(propios = next)) }
                                                    }
                                                    .padding(horizontal = 14.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(p.id, color = if (sel) Color.White else c.txt, style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Sumar votos en coalición", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                        Switch(
                                            checked = m.sumarCoaliciones,
                                            onCheckedChange = { checked -> viewModel.updateConfig { it.copy(meta = it.meta.copy(sumarCoaliciones = checked)) } }
                                        )
                                    }
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Calculadora automática", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    VotoCampo("Objetivo de votación (%)", pctText, { pctText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                                    VotoCampo("Participación esperada % (vacío = usar histórico)", partText, { partText = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                                    PrimaryBtn(
                                        text = "Guardar parámetros",
                                        onClick = {
                                            val pObj = pctText.toDoubleOrNull()?.coerceIn(1.0, 100.0) ?: 45.0
                                            val pEsp = partText.toDoubleOrNull()?.takeIf { it > 0.0 && it <= 100.0 }
                                            viewModel.updateConfig { it.copy(meta = it.meta.copy(pctObj = pObj, partEsp = pEsp)) }
                                            viewModel.toast("Parámetros de meta guardados")
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Metas por sección e histórico", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SecondaryBtn(text = "Plantilla CSV", onClick = { exportMetaTemplateLauncher.launch("plantilla_metas.csv") }, modifier = Modifier.weight(1f))
                                        SecondaryBtn(text = "Importar metas", onClick = { viewModel.openSheet(SheetState.ImportMetas) }, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SecondaryBtn(text = "Cargar histórico", onClick = { viewModel.openSheet(SheetState.ImportHist) }, modifier = Modifier.weight(1f))
                                        SecondaryBtn(text = "Rosales 18–24", onClick = { viewModel.restoreRosalesHist() }, modifier = Modifier.weight(1f))
                                    }
                                    val anios = aniosDe(db.historico)
                                    if (anios.isNotEmpty()) {
                                        Text("Años cargados: ${anios.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                        anios.forEach { a ->
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text("$a (${db.historico[a]?.size ?: 0} secciones)", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                                IconButton(onClick = { viewModel.deleteHistoricoAnio(a) }, modifier = Modifier.size(48.dp)) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Borrar histórico $a", tint = c.sello)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "reportes" -> {
                    item {
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Exportar reportes CSV", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                PrimaryBtn(
                                    text = "Reporte general (todas las casillas)",
                                    icon = Icons.Default.Download,
                                    onClick = {
                                        val prefix = if (simMode) "SIMULACRO_" else ""
                                        exportGeneralLauncher.launch("${prefix}reporte_general.csv")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                SecondaryBtn(
                                    text = "Concentrado de actas oficiales",
                                    icon = Icons.Default.Download,
                                    onClick = {
                                        val prefix = if (simMode) "SIMULACRO_" else ""
                                        exportConcLauncher.launch("${prefix}concentrado_actas.csv")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                "ajustes" -> {
                    item {
                        val cfg = db.config
                        var fecha by remember(cfg.jornada.fecha) { mutableStateOf(cfg.jornada.fecha) }
                        var inicio by remember(cfg.jornada.inicio) { mutableStateOf(cfg.jornada.inicio) }
                        var cierre by remember(cfg.jornada.cierre) { mutableStateOf(cfg.jornada.cierre) }
                        var jn by remember(cfg.juridico.nombre) { mutableStateOf(cfg.juridico.nombre) }
                        var jt by remember(cfg.juridico.telefono) { mutableStateOf(cfg.juridico.telefono) }
                        var newCol by remember { mutableStateOf("") }

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Jornada electoral", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    VotoCampo("Fecha (AAAA-MM-DD, vacío = siempre activo)", fecha, { fecha = it }, placeholder = "2027-06-06")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        VotoCampo("Inicio (HH:MM)", inicio, { inicio = it }, modifier = Modifier.weight(1f))
                                        VotoCampo("Cierre (HH:MM)", cierre, { cierre = it }, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PrimaryBtn(
                                            text = "Guardar horario",
                                            onClick = {
                                                if (!esHoraValida(inicio) || !esHoraValida(cierre)) {
                                                    viewModel.toast("Usa formato HH:MM válido", true)
                                                } else {
                                                    viewModel.updateConfig { it.copy(jornada = it.jornada.copy(fecha = fecha.trim(), inicio = inicio.trim(), cierre = cierre.trim())) }
                                                    viewModel.toast("Horario guardado")
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SecondaryBtn(text = "Quitar fecha", onClick = { fecha = ""; viewModel.updateConfig { it.copy(jornada = it.jornada.copy(fecha = "")) } })
                                    }
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Contacto jurídico", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    VotoCampo("Nombre", jn, { jn = it }, placeholder = "Lic. Nombre Apellido")
                                    VotoCampo("Teléfono (10 dígitos)", jt, { jt = it }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), placeholder = "614 123 4567")
                                    PrimaryBtn(
                                        text = "Guardar contacto",
                                        onClick = {
                                            if (jt.isNotBlank() && telNacional(jt) == null) {
                                                viewModel.toast("El teléfono debe tener 10 dígitos", true)
                                            } else {
                                                viewModel.updateConfig { it.copy(juridico = it.juridico.copy(nombre = jn.trim(), telefono = jt.trim())) }
                                                viewModel.toast("Contacto jurídico guardado")
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Columnas del acta (${cfg.columnasActa.size}/14)", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        cfg.columnasActa.forEach { col ->
                                            Surface(color = c.chip, shape = RoundedCornerShape(99.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 10.dp, end = 4.dp)) {
                                                    Text(col, style = MaterialTheme.typography.labelSmall, color = c.acc)
                                                    IconButton(
                                                        onClick = {
                                                            if (cfg.columnasActa.size > 1) {
                                                                viewModel.updateConfig { it.copy(columnasActa = it.columnasActa - col) }
                                                            }
                                                        },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Text("×", color = c.suave)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                        VotoCampo("Nueva columna (ej. PT-MORENA)", newCol, { newCol = it.uppercase() }, modifier = Modifier.weight(1f))
                                        PrimaryBtn(text = "Agregar", onClick = {
                                            val k = newCol.trim().replace(Regex("\\s+"), " ")
                                            if (k.length in 2..24 && cfg.columnasActa.size < 14 && cfg.columnasActa.none { norm(it) == norm(k) }) {
                                                viewModel.updateConfig { it.copy(columnasActa = it.columnasActa + k) }
                                                newCol = ""
                                            }
                                        })
                                    }
                                    SecondaryBtn(
                                        text = "Restablecer columnas",
                                        onClick = { viewModel.updateConfig { it.copy(columnasActa = COLUMNAS_ACTA_DEFAULT) } },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Modo simulacro en login", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                        Switch(
                                            checked = cfg.simulacro,
                                            onCheckedChange = { checked -> viewModel.updateConfig { it.copy(simulacro = checked) } }
                                        )
                                    }
                                    SecondaryBtn(text = "Reiniciar datos de práctica", onClick = { viewModel.resetSimulacro() }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }

                "sistema" -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VotoCard {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Voto secreto obligatorio", style = MaterialTheme.typography.titleMedium, color = c.txt)
                                        Text("Siempre activo: nunca se guarda por quién votó un elector en Firestore, Room ni en la bitácora.", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                    }
                                    StatusChip("Activo", c.okBg, c.urna)
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Migración inicial a la nube", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    Text(
                                        "Sube municipios, casillas, padrón (sin revelar votos), metas, histórico, ajustes y bitácora guardados en Room en este teléfono. No borra tus datos locales ni duplica registros.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.suave
                                    )
                                    PrimaryBtn(
                                        text = if (migrando) "Subiendo datos…" else "Subir datos de este teléfono",
                                        icon = Icons.Default.Upload,
                                        enabled = !migrando,
                                        onClick = {
                                            viewModel.openSheet(
                                                SheetState.Confirm(
                                                    titulo = "Subir datos de este teléfono",
                                                    mensaje = "¿Subir los datos locales de Room a Firestore? Es seguro repetirlo (no duplica registros) y no se guarda por quién votó cada elector. Las cuentas de usuario deberán crearse de nuevo con PIN de 6 dígitos.",
                                                    textoConfirmar = "Subir ahora",
                                                    destructivo = false
                                                ) { viewModel.migrateRoomToFirestore() }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "btn_migrate_room"
                                    )
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Respaldo y restauración", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    PrimaryBtn(
                                        text = "Exportar respaldo JSON",
                                        icon = Icons.Default.Download,
                                        onClick = { exportBackupLauncher.launch("votocontrol_respaldo.json") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    SecondaryBtn(
                                        text = "Restaurar desde JSON (solo simulacro)",
                                        icon = Icons.Default.Upload,
                                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Zona peligrosa", style = MaterialTheme.typography.titleMedium, color = c.sello)
                                    PrimaryBtn(
                                        text = "Borrar todos los datos locales",
                                        containerColor = c.sello,
                                        onClick = {
                                            viewModel.openSheet(
                                                SheetState.Confirm(
                                                    "Borrar todo",
                                                    "Se eliminarán padrón, votos, actas, fotos y bitácora local. Esta acción no se puede deshacer.",
                                                    "Borrar todo",
                                                    destructivo = true
                                                ) { viewModel.wipeAllData() }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
