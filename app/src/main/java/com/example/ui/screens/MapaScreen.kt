package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.AppState
import com.example.data.Casilla
import com.example.data.GeoBox
import com.example.data.GeoDataset
import com.example.data.GeoRepository
import com.example.data.GeoSection
import com.example.data.SeedData
import com.example.data.Usuario
import com.example.data.analiza
import com.example.data.analizaAnio
import com.example.data.aniosDe
import com.example.data.claseColor
import com.example.data.colorBloque
import com.example.data.gruposMaestros
import com.example.data.metaSeccion
import com.example.data.nf
import com.example.data.pct1
import com.example.data.pctDe
import com.example.data.propiosCas
import com.example.data.secClave
import com.example.data.signo
import com.example.data.ultimoAnio
import com.example.data.visibles
import com.example.ui.VotoViewModel
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoTopBar
import com.example.ui.theme.VotoTheme
import kotlin.math.min

private val COL_DIS = listOf(
    Color(0xFF6C8EBF), Color(0xFFE0A458), Color(0xFF7BB38B), Color(0xFFC97B84),
    Color(0xFF9A8BC7), Color(0xFF5FB0B7), Color(0xFFC9B458), Color(0xFFB07A52), Color(0xFF8A9AA8)
)
private val RAMPA_CLARO = listOf(Color(0xFFCFE9DD), Color(0xFF97D2B5), Color(0xFF57B78B), Color(0xFF26966B), Color(0xFF0B6B4E))
private val RAMPA_OSCURO = listOf(Color(0xFF1F4F45), Color(0xFF23725F), Color(0xFF2A9A7A), Color(0xFF44C79B), Color(0xFF8BE6C2))

@Composable
fun MapaScreen(
    db: AppState,
    user: Usuario,
    geoDataset: GeoDataset?,
    geoLoading: Boolean,
    viewModel: VotoViewModel,
    onOpenCasilla: (Casilla) -> Unit
) {
    val c = VotoTheme.colors
    LaunchedEffect(Unit) { viewModel.ensureGeoLoaded() }

    val mis = remember(user, db.casillas) { visibles(user, db.casillas) }
    val porSec = remember(mis) {
        mis.groupBy { it.seccion.toIntOrNull() ?: -1 }.filterKeys { it >= 0 }
    }

    var modo by remember { mutableStateOf("cob") }
    var anioSel by remember { mutableStateOf<String?>(null) }
    var searchSec by remember { mutableStateOf("") }
    var munFilter by remember { mutableStateOf(0) } // 0 = all
    var munMenuExp by remember { mutableStateOf(false) }
    var selectedSec by remember { mutableStateOf<GeoSection?>(null) }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var tx by remember { mutableFloatStateOf(0f) }
    var ty by remember { mutableFloatStateOf(0f) }
    var initializedView by remember { mutableStateOf(false) }

    fun fitBox(box: GeoBox) {
        if (canvasSize.width == 0 || canvasSize.height == 0) return
        val pad = 0.88f
        val sx = (canvasSize.width * pad) / box.width
        val sy = (canvasSize.height * pad) / box.height
        val s = min(sx, sy)
        scale = s
        tx = canvasSize.width / 2f - box.centerX * s
        ty = canvasSize.height / 2f - box.centerY * s
    }

    LaunchedEffect(geoDataset, canvasSize) {
        if (geoDataset != null && canvasSize.width > 0 && !initializedView) {
            val myGeo = geoDataset.items.filter { porSec.containsKey(it.sec) }
            val box = if (myGeo.isNotEmpty()) GeoRepository.cajaDe(myGeo, geoDataset.box) else geoDataset.box
            fitBox(box)
            initializedView = true
        }
    }

    val anios = remember(db.historico) { aniosDe(db.historico) }
    val activeAnio = anioSel?.takeIf { db.historico.containsKey(it) } ?: ultimoAnio(db.historico)
    val antAnio = remember(db.historico, activeAnio, db.config.meta) {
        if (activeAnio != null) analizaAnio(db.historico, activeAnio, db.config.meta.propios, db.config.meta.sumarCoaliciones) else emptyMap()
    }
    val groups = remember(db.config) { gruposMaestros(db.config) }

    val colorMap = remember(geoDataset, modo, c.isDark, porSec, antAnio, db.metas, db.config, db.historico, munFilter) {
        if (geoDataset == null) emptyMap()
        else {
            val neutral = if (c.isDark) Color(0xFF23204E) else Color(0xFFDCD9EA)
            val rampa = if (c.isDark) RAMPA_OSCURO else RAMPA_CLARO
            val propios = db.config.meta.propios
            val baseAnio = ultimoAnio(db.historico)
            geoDataset.items.associate { gs ->
                val cs = porSec[gs.sec]
                val dimmed = munFilter != 0 && gs.mun != munFilter
                val col = if (dimmed) neutral.copy(alpha = 0.25f) else when (modo) {
                    "cob" -> when {
                        cs == null -> neutral
                        cs.all { it.cerrada } -> c.urna
                        else -> c.pri
                    }
                    "part" -> {
                        if (cs == null) neutral else {
                            val pad = cs.sumOf { it.padron.size }
                            val vot = cs.sumOf { com.example.data.votaron(it) }
                            val pct = if (pad > 0) vot * 100.0 / pad else 0.0
                            val idx = (pct / 20.0).toInt().coerceIn(0, 4)
                            rampa[idx]
                        }
                    }
                    "meta" -> {
                        if (cs == null) neutral else {
                            val pad = cs.sumOf { it.padron.size }
                            val ms = metaSeccion(secClave(gs.sec.toString()), pad, db.historico, db.config.meta, db.metas, baseAnio)
                            val ours = cs.sumOf { propiosCas(it, propios, groups) }
                            if (ms.meta == null || ms.meta <= 0) neutral else {
                                val pct = ours * 100.0 / ms.meta
                                rampa[(pct / 25.0).toInt().coerceIn(0, 4)]
                            }
                        }
                    }
                    "his" -> {
                        val res = antAnio[secClave(gs.sec.toString())]
                        if (res == null) neutral
                        else claseColor(res.analisis.clase, c.isDark) ?: colorBloque(res.analisis.ganador?.etq ?: "")
                    }
                    "acta" -> {
                        val conActa = cs?.filter { it.acta != null }.orEmpty()
                        if (conActa.isEmpty()) neutral else {
                            val pm = mutableMapOf<String, Int>()
                            conActa.forEach { cas -> cas.acta?.partidos?.forEach { (k, v) -> pm[k] = (pm[k] ?: 0) + v } }
                            val an = analiza(pm, propios, groups)
                            claseColor(an.clase, c.isDark) ?: colorBloque(an.ganador?.etq ?: "")
                        }
                    }
                    "dtto" -> COL_DIS[(gs.dl - 1).coerceAtLeast(0) % COL_DIS.size]
                    "mun" -> COL_DIS[(gs.mun - 1).coerceAtLeast(0) % COL_DIS.size]
                    else -> neutral
                }
                gs.sec to col
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        VotoTopBar(title = "Mapa de Chihuahua (sin conexión)")

        // Controls header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = searchSec,
                    onValueChange = { s ->
                        searchSec = s.filter { it.isDigit() }.take(4)
                        val num = searchSec.toIntOrNull()
                        if (num != null && geoDataset != null) {
                            geoDataset.porSec[num]?.let { found ->
                                selectedSec = found
                                fitBox(GeoBox(found.box.x0 - 400f, found.box.y0 - 400f, found.box.x1 + 400f, found.box.y1 + 400f))
                            }
                        }
                    },
                    placeholder = { Text("Sección #", color = c.suave) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.suave) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.papel,
                        unfocusedContainerColor = c.papel,
                        focusedBorderColor = c.foco,
                        unfocusedBorderColor = c.linea
                    ),
                    modifier = Modifier.weight(1f)
                )

                Box {
                    Surface(
                        color = c.papel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.linea),
                        modifier = Modifier
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { munMenuExp = true }
                            .padding(horizontal = 12.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val label = if (munFilter == 0) "Todos (67)" else SeedData.MUNI_CHIH.getOrNull(munFilter) ?: "Mpio"
                            Text(label, style = MaterialTheme.typography.labelMedium, color = c.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    DropdownMenu(expanded = munMenuExp, onDismissRequest = { munMenuExp = false }) {
                        DropdownMenuItem(text = { Text("Todo Chihuahua") }, onClick = {
                            munFilter = 0; munMenuExp = false
                            geoDataset?.let { fitBox(it.box) }
                        })
                        SeedData.MUNI_CHIH.forEachIndexed { idx, name ->
                            if (name != null) {
                                DropdownMenuItem(text = { Text(name) }, onClick = {
                                    munFilter = idx; munMenuExp = false
                                    geoDataset?.let { ds ->
                                        val its = ds.items.filter { it.mun == idx }
                                        if (its.isNotEmpty()) fitBox(GeoRepository.cajaDe(its, ds.box))
                                    }
                                })
                            }
                        }
                    }
                }
            }

            // Mode chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "cob" to "Casillas",
                    "part" to "Particip.",
                    "meta" to "Meta",
                    "his" to "Histórico",
                    "acta" to "Actas",
                    "dtto" to "Distrito",
                    "mun" to "Municipio"
                ).forEach { (k, label) ->
                    val on = modo == k
                    Surface(
                        color = if (on) c.pri else c.chip,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { modo = k }
                            .padding(horizontal = 14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(label, color = if (on) c.onPri else c.txt, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (modo == "his" && anios.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    anios.forEach { a ->
                        val on = activeAnio == a
                        StatusChip(
                            text = a,
                            bg = if (on) c.urna else c.chip,
                            fg = if (on) Color.White else c.txt,
                            modifier = Modifier.clickable { anioSel = a }
                        )
                    }
                }
            }
        }

        // Map viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (c.isDark) Color(0xFF0A081A) else Color(0xFFEAE8F4))
                .clipToBounds()
                .onSizeChanged { canvasSize = it }
        ) {
            if (geoLoading || geoDataset == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = c.pri)
                    Text("Cargando 3,348 secciones de Chihuahua…", style = MaterialTheme.typography.bodySmall, color = c.suave)
                }
            } else {
                val strokeColor = if (c.isDark) Color(0xFF0E0C24) else Color.White
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(geoDataset) {
                            detectTransformGestures { centroid, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(0.008f, 3.0f)
                                val ratio = newScale / scale
                                tx = centroid.x - (centroid.x - tx) * ratio + pan.x
                                ty = centroid.y - (centroid.y - ty) * ratio + pan.y
                                scale = newScale
                            }
                        }
                        .pointerInput(geoDataset, scale, tx, ty) {
                            detectTapGestures { offset ->
                                val wx = (offset.x - tx) / scale
                                val wy = (offset.y - ty) / scale
                                val hit = geoDataset.items.lastOrNull { it.contains(wx, wy) }
                                selectedSec = hit
                            }
                        }
                ) {
                    val strokeW = (1.1f / scale).coerceIn(0.6f, 60f)
                    val selStrokeW = (2.8f / scale).coerceIn(1.5f, 120f)
                    withTransform({
                        translate(left = tx, top = ty)
                        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                    }) {
                        for (gs in geoDataset.items) {
                            val col = colorMap[gs.sec] ?: c.chip
                            drawPath(path = gs.path, color = col)
                            drawPath(path = gs.path, color = strokeColor, style = Stroke(width = strokeW))
                        }
                        selectedSec?.let { s ->
                            drawPath(path = s.path, color = Color(0xFFFFC107), style = Stroke(width = selStrokeW))
                        }
                    }
                }

                // Floating map controls
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MapControlButton(Icons.Default.Add, "Acercar mapa") {
                        val cx = canvasSize.width / 2f; val cy = canvasSize.height / 2f
                        val ns = (scale * 1.45f).coerceAtMost(3.0f)
                        val r = ns / scale
                        tx = cx - (cx - tx) * r; ty = cy - (cy - ty) * r; scale = ns
                    }
                    MapControlButton(Icons.Default.Remove, "Alejar mapa") {
                        val cx = canvasSize.width / 2f; val cy = canvasSize.height / 2f
                        val ns = (scale / 1.45f).coerceAtLeast(0.008f)
                        val r = ns / scale
                        tx = cx - (cx - tx) * r; ty = cy - (cy - ty) * r; scale = ns
                    }
                    MapControlButton(Icons.Default.MyLocation, "Centrar en mis casillas") {
                        val mine = geoDataset.items.filter { porSec.containsKey(it.sec) }
                        if (mine.isNotEmpty()) fitBox(GeoRepository.cajaDe(mine, geoDataset.box))
                    }
                    MapControlButton(Icons.Default.Public, "Ver todo Chihuahua") {
                        fitBox(geoDataset.box)
                    }
                }

                // Selected section bottom card
                selectedSec?.let { s ->
                    val munName = SeedData.MUNI_CHIH.getOrNull(s.mun) ?: "Municipio ${s.mun}"
                    val tipoName = SeedData.TIPO_SEC[s.tipo] ?: "Sección"
                    val casHere = porSec[s.sec].orEmpty()
                    val histInfo = activeAnio?.let { antAnio[secClave(s.sec.toString())] }

                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, c.linea),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Sección ${s.sec} · $munName", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                IconButton(onClick = { selectedSec = null }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Cerrar ficha", tint = c.suave)
                                }
                            }
                            Text(
                                "$tipoName · Dtto. Federal ${s.df} · Dtto. Local ${s.dl}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.suave
                            )
                            if (histInfo != null) {
                                Text(
                                    "Histórico $activeAnio: ganó ${histInfo.analisis.ganador?.etq ?: "—"} (${pct1(histInfo.analisis.ganador?.pct ?: 0.0)}) · part. ${pct1(histInfo.part)}" +
                                        (histInfo.analisis.margen?.let { " · margen ${signo(it)} pts" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.txt
                                )
                            }
                            if (casHere.isNotEmpty()) {
                                Spacer(Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    casHere.forEach { cas ->
                                        PrimaryBtn(
                                            text = "${cas.seccion}-${cas.casilla} (${pct1(pctDe(cas))})",
                                            onClick = { onOpenCasilla(cas) },
                                            containerColor = if (cas.cerrada) c.urna else c.pri
                                        )
                                    }
                                }
                            } else {
                                Text("Sin casillas asignadas en esta sección.", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val c = VotoTheme.colors
    Surface(
        color = c.card,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.linea),
        shadowElevation = 3.dp,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = c.acc, modifier = Modifier.size(22.dp))
        }
    }
}
