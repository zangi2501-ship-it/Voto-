package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AppState
import com.example.data.Casilla
import com.example.data.PARTIDOS
import com.example.data.Rol
import com.example.data.SeedData
import com.example.data.Usuario
import com.example.data.actaTxtCasilla
import com.example.data.analizaAnio
import com.example.data.aniosDe
import com.example.data.contactosDe
import com.example.data.csvCasilla
import com.example.data.esUrgente
import com.example.data.evaluaAlerta
import com.example.data.fmtFecha
import com.example.data.fmtHora
import com.example.data.formatoTel
import com.example.data.gruposMaestros
import com.example.data.limpioArchivo
import com.example.data.mapsHref
import com.example.data.mapsPunto
import com.example.data.mensajeIncidencia
import com.example.data.metaCasilla
import com.example.data.metaSeccion
import com.example.data.nf
import com.example.data.pct1
import com.example.data.pctDe
import com.example.data.propiosCas
import com.example.data.puedeActa
import com.example.data.puedeCapturar
import com.example.data.puedeCerrar
import com.example.data.puedeEtapa
import com.example.data.puedeExportar
import com.example.data.puedeReabrir
import com.example.data.puedeUbicar
import com.example.data.resumenTexto
import com.example.data.secClave
import com.example.data.signo
import com.example.data.telHref
import com.example.data.ultimoAnio
import com.example.data.votaron
import com.example.data.votosDe
import com.example.data.waHref
import com.example.ui.VotoViewModel
import com.example.ui.components.AlertaInline
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.SecondaryBtn
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoBarra
import com.example.ui.components.VotoCard
import com.example.ui.components.VotoTopBar
import com.example.ui.components.openExternalUrl
import com.example.ui.components.shareFile
import com.example.ui.components.shareText
import com.example.ui.theme.VotoTheme
import java.io.File
import java.util.Locale

@Composable
fun DetailScreen(
    db: AppState,
    user: Usuario,
    casilla: Casilla,
    ahoraMs: Long,
    simMode: Boolean,
    viewModel: VotoViewModel,
    onBack: () -> Unit,
    onCapture: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = VotoTheme.colors
    val context = LocalContext.current
    var showBitacora by remember { mutableStateOf(false) }

    val alerta = remember(casilla, ahoraMs, db.config.jornada, simMode) {
        evaluaAlerta(casilla, ahoraMs, db.config.jornada, simMode)
    }
    val votos = remember(casilla) { votosDe(casilla) }
    val vot = votaron(casilla)
    val pad = casilla.padron.size
    val pct = pctDe(casilla)
    val contactos = remember(user, casilla, db.usuarios) { contactosDe(user, casilla, db.usuarios) }
    val bitacora = remember(db.bitacora, casilla.id) { db.bitacora.filter { it.casillaId == casilla.id }.reversed() }

    val groups = remember(db.config) { gruposMaestros(db.config) }
    val secKey = secClave(casilla.seccion)
    val hermanas = remember(db.casillas, casilla) {
        db.casillas.filter { it.municipioId == casilla.municipioId && secClave(it.seccion) == secKey }
    }
    val padSec = hermanas.sumOf { it.padron.size }
    val baseAnio = ultimoAnio(db.historico)
    val ms = metaSeccion(secKey, padSec, db.historico, db.config.meta, db.metas, baseAnio)
    val mCas = metaCasilla(ms.meta, pad, padSec, hermanas.size)
    val ours = propiosCas(casilla, db.config.meta.propios, groups)

    // SAF exports
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(("\uFEFF" + csvCasilla(casilla)).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Reporte CSV guardado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo guardar el CSV", true)
            }
        }
    }
    val exportTxtLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(actaTxtCasilla(casilla).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Acta TXT guardada")
            } catch (_: Exception) {
                viewModel.toast("No se pudo guardar el TXT", true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun captureGpsLocation() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            viewModel.toast("GPS no disponible", true)
            return
        }
        val best = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { prov ->
                try {
                    if (lm.isProviderEnabled(prov)) lm.getLastKnownLocation(prov) else null
                } catch (_: Exception) {
                    null
                }
            }
            .maxByOrNull { it.time }
        if (best != null) {
            viewModel.setCasillaLocation(casilla, best.latitude, best.longitude)
        } else {
            viewModel.toast("Activa el GPS o intenta en un lugar abierto", true)
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            captureGpsLocation()
        } else {
            viewModel.toast("Permiso de ubicación denegado", true)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        VotoTopBar(title = "${casilla.seccion}-${casilla.casilla}", onBack = onBack)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Participation Card
            item {
                Surface(
                    color = if (casilla.cerrada) c.urna else c.pri,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = casilla.nombre,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${casilla.municipio} · Zona ${casilla.zona}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(pct1(pct), color = Color.White, style = MaterialTheme.typography.displaySmall)
                            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                                Text("$vot de $pad votos", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (casilla.cerrada) "Cerrada ${fmtHora(casilla.cierreEn)}" else "Abierta",
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            if (alerta.nivel != "ok") {
                item { AlertaInline(alerta) }
            }

            // Etapas de la jornada
            item {
                val j = casilla.jornada
                val canStage = puedeEtapa(user, casilla)
                val canUndoStage = (user.rol == Rol.ADMIN || user.rol == Rol.MPIO) && !casilla.cerrada &&
                    ((j.abierta != null && casilla.ultimoEn == null) || j.instalada != null || j.presente != null)
                VotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Etapas de la jornada", style = MaterialTheme.typography.titleMedium, color = c.acc)
                            if (canUndoStage) {
                                Surface(
                                    color = c.chip,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.undoLastStage(casilla) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Default.Undo, contentDescription = "Deshacer última etapa", modifier = Modifier.size(14.dp), tint = c.acc)
                                        Text("Deshacer", style = MaterialTheme.typography.labelSmall, color = c.acc)
                                    }
                                }
                            }
                        }
                        SeedData.ETAPAS.forEach { et ->
                            val ts = when (et.id) {
                                "presente" -> j.presente
                                "instalada" -> j.instalada
                                "abierta" -> j.abierta
                                else -> null
                            }
                            if (ts != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = c.urna, modifier = Modifier.size(20.dp))
                                    Text(et.texto, style = MaterialTheme.typography.bodyMedium, color = c.txt, modifier = Modifier.weight(1f))
                                    Text(fmtHora(ts), style = MaterialTheme.typography.labelMedium, color = c.urna)
                                }
                            } else if (canStage) {
                                PrimaryBtn(
                                    text = et.accion,
                                    onClick = { viewModel.markStage(casilla, et.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = c.chip,
                                    contentColor = c.acc,
                                    testTag = "btn_stage_${et.id}"
                                )
                            } else {
                                Text("• ${et.texto}: pendiente", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            }
                        }
                    }
                }
            }

            // Primary action buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (puedeCapturar(user, casilla)) {
                        PrimaryBtn(
                            text = "Capturar votos",
                            icon = Icons.Default.HowToVote,
                            onClick = onCapture,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "detail_capture_btn"
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            text = "Incidencia",
                            icon = Icons.Default.Warning,
                            onClick = { viewModel.openSheet(com.example.ui.SheetState.IncidenciaForm(casilla)) },
                            modifier = Modifier.weight(1f),
                            testTag = "detail_inc_btn"
                        )
                        SecondaryBtn(
                            text = "Compartir",
                            icon = Icons.Default.Share,
                            onClick = { shareText(context, resumenTexto(listOf(casilla), casilla.nombre)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (puedeActa(user, casilla)) {
                        PrimaryBtn(
                            text = if (casilla.acta != null) "Editar acta oficial (nueva versión)" else "Capturar acta oficial",
                            icon = Icons.Default.Description,
                            onClick = { viewModel.openSheet(com.example.ui.SheetState.ActaForm(casilla)) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "detail_acta_btn"
                        )
                    }
                    if (puedeCerrar(user, casilla)) {
                        PrimaryBtn(
                            text = "Cerrar y firmar casilla",
                            icon = Icons.Default.Lock,
                            containerColor = c.sello,
                            onClick = { viewModel.openSheet(com.example.ui.SheetState.Cerrar(casilla)) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "detail_close_btn"
                        )
                    }
                    if (puedeReabrir(user, casilla)) {
                        SecondaryBtn(
                            text = "Reabrir casilla",
                            icon = Icons.Default.LockOpen,
                            borderColor = c.sello,
                            textColor = c.sello,
                            onClick = { viewModel.openSheet(com.example.ui.SheetState.Reabrir(casilla)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Location Card
            item {
                VotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ubicación", style = MaterialTheme.typography.titleMedium, color = c.acc)
                        Text(casilla.ubicacion.ifBlank { "Sin dirección registrada" }, style = MaterialTheme.typography.bodyMedium, color = c.txt)
                        if (casilla.lat != null && casilla.lng != null) {
                            Text(
                                "GPS: ${String.format(Locale.US, "%.5f", casilla.lat)}, ${String.format(Locale.US, "%.5f", casilla.lng)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.suave,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBtn(
                                text = "Cómo llegar",
                                icon = Icons.Default.Directions,
                                onClick = { openExternalUrl(context, mapsHref(casilla)) { viewModel.toast(it, true) } },
                                modifier = Modifier.weight(1f)
                            )
                            if (puedeUbicar(user, casilla)) {
                                SecondaryBtn(
                                    text = "Fijar aquí",
                                    icon = Icons.Default.MyLocation,
                                    onClick = {
                                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                        if (fine || coarse) captureGpsLocation()
                                        else locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Contacts & Jurídico
            if (contactos.isNotEmpty() || db.config.juridico.telefono.isNotBlank()) {
                item {
                    VotoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Contactos de esta casilla", style = MaterialTheme.typography.titleMedium, color = c.acc)
                            if (db.config.juridico.telefono.isNotBlank()) {
                                ContactRow(
                                    name = db.config.juridico.nombre.ifBlank { "Jurídico" },
                                    role = "Jurídico · Urgencias",
                                    phone = db.config.juridico.telefono,
                                    onError = { viewModel.toast(it, true) }
                                )
                            }
                            contactos.forEach { ct ->
                                ContactRow(
                                    name = ct.nombre,
                                    role = ct.rol.label,
                                    phone = ct.telefono,
                                    onError = { viewModel.toast(it, true) }
                                )
                            }
                        }
                    }
                }
            }

            // Results by party
            item {
                VotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Resultados parciales", style = MaterialTheme.typography.titleMedium, color = c.acc)
                        val totalV = votos.values.sum()
                        PARTIDOS.sortedByDescending { votos[it.id] ?: 0 }.forEach { p ->
                            val count = votos[p.id] ?: 0
                            val pctP = if (totalV > 0) count * 100.0 / totalV else 0.0
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(p.id, style = MaterialTheme.typography.labelMedium, color = c.txt)
                                    Text("${nf(count)} (${pct1(pctP)})", style = MaterialTheme.typography.labelMedium, color = c.suave)
                                }
                                VotoBarra(valor = pctP, color = p.color, height = 8.dp)
                            }
                        }
                    }
                }
            }

            // Meta y antecedentes
            if (mCas != null || db.historico.isNotEmpty()) {
                item {
                    VotoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Meta y antecedentes", style = MaterialTheme.typography.titleMedium, color = c.acc)
                            if (mCas != null) {
                                val avance = if (mCas > 0) ours * 100.0 / mCas else 0.0
                                Text(
                                    "Meta casilla: ${nf(mCas)} votos · Actual bloque propio: ${nf(ours)} (${pct1(avance)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.txt
                                )
                                VotoBarra(valor = avance, color = c.urna, height = 8.dp)
                            } else {
                                Text("Define tu bloque propio y metas en Gestión → Metas.", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            }
                            aniosDe(db.historico).forEach { anio ->
                                val an = remember(db.historico, anio, db.config.meta) {
                                    analizaAnio(db.historico, anio, db.config.meta.propios, db.config.meta.sumarCoaliciones)
                                }
                                val secRes = an[secKey]
                                if (secRes != null) {
                                    val gan = secRes.analisis.ganador?.etq ?: "—"
                                    val mTxt = secRes.analisis.margen?.let { " · margen ${signo(it)} pts" } ?: ""
                                    Text(
                                        "$anio: ganó $gan (${pct1(secRes.analisis.ganador?.pct ?: 0.0)}) · part. ${pct1(secRes.part)}$mTxt",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.suave
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Signed Acta & Official Acta
            if (casilla.cerrada && casilla.firma != null) {
                item {
                    VotoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = c.urna, modifier = Modifier.size(18.dp))
                                Text("Acta firmada (SHA-256)", style = MaterialTheme.typography.titleMedium, color = c.urna)
                            }
                            Text("Cerrada: ${fmtFecha(casilla.cierreEn)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            Text(
                                casilla.firma,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = c.txt
                            )
                        }
                    }
                }
            }

            casilla.acta?.let { acta ->
                item {
                    VotoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Acta oficial · v${acta.version}", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                StatusChip("Total ${nf(acta.total)}", c.okBg, c.urna)
                            }
                            Text("Por ${acta.por} · ${fmtFecha(acta.ts)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            acta.partidos.forEach { (k, v) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(k, style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                    Text(nf(v), style = MaterialTheme.typography.labelLarge, color = c.txt)
                                }
                            }
                            Text("No registrados: ${nf(acta.noReg)} · Nulos: ${nf(acta.nulos)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            if (acta.nota.isNotBlank()) Text("Nota: ${acta.nota}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            acta.foto?.let { key ->
                                PhotoThumbnail(viewModel.getPhotoFile(key)) {
                                    viewModel.openSheet(com.example.ui.SheetState.PhotoView(key))
                                }
                            }
                            Text("SHA-256: ${acta.hash.take(24)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = c.suave)
                        }
                    }
                }
            }

            // Incidencias
            if (casilla.incidencias.isNotEmpty()) {
                item {
                    VotoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Incidencias (${casilla.incidencias.size})", style = MaterialTheme.typography.titleMedium, color = c.acc)
                            casilla.incidencias.reversed().forEach { inc ->
                                val urg = esUrgente(inc)
                                Surface(
                                    color = if (urg) c.erBg else c.chip.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(inc.tipo, style = MaterialTheme.typography.labelLarge, color = if (urg) c.erTx else c.txt)
                                            StatusChip(
                                                if (inc.resuelta) "Resuelta" else inc.urgencia.uppercase(Locale.ROOT),
                                                if (inc.resuelta) c.okBg else if (urg) c.sello else c.avBg,
                                                if (inc.resuelta) c.urna else if (urg) Color.White else c.avTx
                                            )
                                        }
                                        Text(inc.texto, style = MaterialTheme.typography.bodySmall, color = if (urg) c.erTx else c.txt)
                                        Text("${inc.por} · ${fmtFecha(inc.ts)}", style = MaterialTheme.typography.labelSmall, color = c.suave)
                                        inc.foto?.let { key ->
                                            PhotoThumbnail(viewModel.getPhotoFile(key)) {
                                                viewModel.openSheet(com.example.ui.SheetState.PhotoView(key))
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SecondaryBtn(
                                                text = if (inc.resuelta) "Reabrir" else "Resolver",
                                                onClick = { viewModel.toggleIncidenciaResuelta(casilla, inc) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (urg) {
                                                SecondaryBtn(
                                                    text = "Jurídico",
                                                    icon = Icons.Default.Share,
                                                    onClick = {
                                                        val msg = mensajeIncidencia(
                                                            casilla.nombre, casilla.municipio, casilla.zona,
                                                            inc.tipo, inc.urgencia, inc.texto, inc.por, inc.ts,
                                                            if (casilla.lat != null && casilla.lng != null) mapsPunto(casilla.lat, casilla.lng) else ""
                                                        )
                                                        val pFile = inc.foto?.let { viewModel.getPhotoFile(it) }
                                                        if (pFile != null) shareFile(context, pFile, "image/jpeg", msg)
                                                        else shareText(context, msg)
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Exports (if allowed)
            if (puedeExportar(user)) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(
                            text = "Reporte CSV",
                            icon = Icons.Default.Download,
                            onClick = {
                                val prefix = if (simMode) "SIMULACRO_" else ""
                                exportCsvLauncher.launch("${prefix}casilla_${limpioArchivo(casilla.seccion + "_" + casilla.casilla)}.csv")
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (casilla.cerrada) {
                            SecondaryBtn(
                                text = "Acta TXT",
                                icon = Icons.Default.Description,
                                onClick = {
                                    val prefix = if (simMode) "SIMULACRO_" else ""
                                    exportTxtLauncher.launch("${prefix}acta_${limpioArchivo(casilla.seccion + "_" + casilla.casilla)}.txt")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Audit Bitácora
            item {
                VotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bitácora (${bitacora.size})", style = MaterialTheme.typography.titleMedium, color = c.acc)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = c.okBg,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { viewModel.verifyBitacora(casilla) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Verificar SHA", style = MaterialTheme.typography.labelSmall, color = c.urna)
                                }
                                Surface(
                                    color = c.chip,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showBitacora = !showBitacora }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(if (showBitacora) "Ocultar" else "Ver", style = MaterialTheme.typography.labelSmall, color = c.acc)
                                }
                            }
                        }
                        if (showBitacora) {
                            if (bitacora.isEmpty()) {
                                Text("Sin movimientos registrados todavía.", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            } else {
                                bitacora.take(40).forEach { b ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(c.chip.copy(alpha = 0.4f))
                                            .padding(8.dp)
                                    ) {
                                        Text("${b.accion.uppercase(Locale.ROOT)} · ${b.nombre} (${fmtHora(b.ts)})", style = MaterialTheme.typography.labelSmall, color = c.acc)
                                        Text(b.detalle, style = MaterialTheme.typography.bodySmall, color = c.txt)
                                        Text(b.hash.take(20) + "…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = c.suave)
                                    }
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

@Composable
private fun ContactRow(name: String, role: String, phone: String, onError: (String) -> Unit) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.chip.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = c.txt)
            Text("$role · ${formatoTel(phone)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
        }
        Surface(
            color = c.pri,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { telHref(phone)?.let { openExternalUrl(context, it, onError) } }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Call, contentDescription = "Llamar a $name", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Surface(
            color = c.urna,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { waHref(phone, "Hola $name, te contacto desde VotoControl.")?.let { openExternalUrl(context, it, onError) } }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("WA", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun PhotoThumbnail(file: File?, onClick: () -> Unit) {
    val c = VotoTheme.colors
    val bitmap = remember(file?.absolutePath) {
        file?.takeIf { it.exists() }?.let {
            try {
                android.graphics.BitmapFactory.decodeFile(it.absolutePath)
            } catch (_: Exception) {
                null
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.cd_fullscreen_photo),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
        )
    } else {
        Text("La foto no está disponible en este dispositivo.", style = MaterialTheme.typography.bodySmall, color = c.suave)
    }
}
