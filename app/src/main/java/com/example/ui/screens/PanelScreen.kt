package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.AppState
import com.example.data.Casilla
import com.example.data.PARTIDOS
import com.example.data.SeedData
import com.example.data.Usuario
import com.example.data.analiza
import com.example.data.analizaAnio
import com.example.data.aniosDe
import com.example.data.claseColor
import com.example.data.colorBloque
import com.example.data.conteoRapido
import com.example.data.csvConcentrado
import com.example.data.csvGeneral
import com.example.data.evaluaAlerta
import com.example.data.gruposMaestros
import com.example.data.horaDelDia
import com.example.data.limpioArchivo
import com.example.data.metaSeccion
import com.example.data.nf
import com.example.data.pct1
import com.example.data.pctDe
import com.example.data.propiosCas
import com.example.data.resumenTexto
import com.example.data.secClave
import com.example.data.signo
import com.example.data.totalesAnio
import com.example.data.ultimoAnio
import com.example.data.visibles
import com.example.data.votaron
import com.example.data.votosDe
import com.example.ui.VotoViewModel
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.SecondaryBtn
import com.example.ui.components.SegmentedControl
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoBarra
import com.example.ui.components.VotoCard
import com.example.ui.components.VotoTopBar
import com.example.ui.components.shareText
import com.example.ui.theme.VotoTheme
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun PanelScreen(
    db: AppState,
    user: Usuario,
    ahoraMs: Long,
    simMode: Boolean,
    viewModel: VotoViewModel,
    onOpenCasilla: (Casilla) -> Unit
) {
    val c = VotoTheme.colors
    val context = LocalContext.current
    var ptab by rememberSaveable { mutableStateOf("vivo") }
    var nivel by rememberSaveable { mutableStateOf("municipio") }
    var valor by rememberSaveable { mutableStateOf("") }
    var menuExp by remember { mutableStateOf(false) }

    val mis = remember(user, db.casillas) { visibles(user, db.casillas) }
    val muns = remember(mis) { mis.map { it.municipioId to it.municipio }.distinctBy { it.first } }
    val zonas = remember(mis) { mis.map { it.zona }.distinct().sorted() }

    val filterOptions = remember(nivel, mis, muns, zonas) {
        when (nivel) {
            "municipio" -> muns
            "zona" -> zonas.map { it to "Zona $it" }
            else -> mis.map { it.id.toString() to it.nombre }
        }
    }

    val scope = remember(mis, nivel, valor) {
        if (valor.isBlank()) mis else when (nivel) {
            "municipio" -> mis.filter { it.municipioId == valor }
            "zona" -> mis.filter { it.zona == valor }
            else -> mis.filter { it.id.toString() == valor }
        }
    }.ifEmpty { mis }

    val scopeLabel = remember(nivel, valor, filterOptions) {
        filterOptions.firstOrNull { it.first == valor }?.second ?: "Todo tu alcance"
    }
    val groups = remember(db.config) { gruposMaestros(db.config) }
    val baseAnio = remember(db.historico) { ultimoAnio(db.historico) }
    val cr = remember(scope, db.config) {
        conteoRapido(scope, db.config.meta.propios, db.config.columnasActa, db.config.meta.sumarCoaliciones)
    }

    val exportGeneralLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(("\uFEFF" + csvGeneral(scope, scopeLabel)).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Reporte general CSV guardado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo exportar", true)
            }
        }
    }

    val exportConcLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(("\uFEFF" + csvConcentrado(scope, db.config.columnasActa)).toByteArray(Charsets.UTF_8))
                }
                viewModel.toast("Concentrado CSV guardado")
            } catch (_: Exception) {
                viewModel.toast("No se pudo exportar", true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        VotoTopBar(title = "Panel de control")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SegmentedControl(
                    options = listOf("vivo" to "En vivo", "metas" to "Metas", "actas" to "Actas"),
                    selectedKey = ptab,
                    onSelect = { ptab = it }
                )
            }

            // Level selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SegmentedControl(
                        options = listOf("municipio" to "Municipio", "zona" to "Zona", "casilla" to "Casilla"),
                        selectedKey = nivel,
                        onSelect = { nivel = it; valor = "" }
                    )
                    if (filterOptions.size > 1 || nivel != "municipio") {
                        Box {
                            Surface(
                                color = c.card,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, c.linea),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { menuExp = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(scopeLabel, style = MaterialTheme.typography.bodyMedium, color = c.txt, modifier = Modifier.weight(1f))
                                    Text("▾", color = c.suave)
                                }
                            }
                            DropdownMenu(expanded = menuExp, onDismissRequest = { menuExp = false }) {
                                DropdownMenuItem(text = { Text("Todo tu alcance") }, onClick = { valor = ""; menuExp = false })
                                filterOptions.forEach { (k, label) ->
                                    DropdownMenuItem(text = { Text(label) }, onClick = { valor = k; menuExp = false })
                                }
                            }
                        }
                    }
                }
            }

            when (ptab) {
                "vivo" -> {
                    val pad = scope.sumOf { it.padron.size }
                    val vot = scope.sumOf { votaron(it) }
                    val pct = if (pad > 0) vot * 100.0 / pad else 0.0
                    val cerradas = scope.count { it.cerrada }

                    // Hero
                    item {
                        Surface(color = c.pri, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(scopeLabel, color = c.onPri.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                                Text(pct1(pct), color = c.onPri, style = MaterialTheme.typography.displaySmall)
                                Text(
                                    "${nf(vot)} de ${nf(pad)} electores · $cerradas de ${scope.size} cerradas",
                                    color = c.onPri.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    // Votes by hour bar chart
                    item {
                        val hourBuckets = remember(scope) {
                            val map = mutableMapOf<Int, Int>()
                            scope.forEach { cas ->
                                cas.padron.forEach { p ->
                                    if (p.votoEmitido && p.ts != null) {
                                        horaDelDia(p.ts)?.let { h -> map[h] = (map[h] ?: 0) + 1 }
                                    }
                                }
                            }
                            (8..18).map { h -> h to (map[h] ?: 0) }
                        }
                        val maxH = max(1, hourBuckets.maxOfOrNull { it.second } ?: 1)
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Votos por hora", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    hourBuckets.forEach { (h, cnt) ->
                                        val frac = (cnt.toFloat() / maxH).coerceIn(0f, 1f)
                                        Column(
                                            modifier = Modifier.weight(1f).fillMaxHeight(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom
                                        ) {
                                            if (cnt > 0) {
                                                Text("$cnt", style = MaterialTheme.typography.labelSmall, color = c.suave)
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((frac * 72f).coerceAtLeast(if (cnt > 0) 6f else 2f).dp)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(if (cnt > 0) c.pri else c.chip)
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text("$h", style = MaterialTheme.typography.labelSmall, color = c.suave)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Votes by party
                    item {
                        val totMap = remember(scope) {
                            PARTIDOS.associate { p -> p.id to scope.sumOf { votosDe(it)[p.id] ?: 0 } }
                        }
                        val sumAll = totMap.values.sum()
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Votos por partido", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                PARTIDOS.sortedByDescending { totMap[it.id] ?: 0 }.forEach { p ->
                                    val v = totMap[p.id] ?: 0
                                    val vp = if (sumAll > 0) v * 100.0 / sumAll else 0.0
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(p.id, style = MaterialTheme.typography.labelMedium, color = c.txt)
                                            Text("${nf(v)} (${pct1(vp)})", style = MaterialTheme.typography.labelMedium, color = c.suave)
                                        }
                                        VotoBarra(valor = vp, color = p.color, height = 8.dp)
                                    }
                                }
                            }
                        }
                    }

                    // Requieren atención
                    item {
                        val avgPct = pct
                        val alerts = scope.map { it to evaluaAlerta(it, ahoraMs, db.config.jornada, simMode) }.filter { it.second.nivel != "ok" }
                        val lagging = scope.filter { !it.cerrada && it.padron.isNotEmpty() && avgPct - pctDe(it) > 15.0 }
                        if (alerts.isNotEmpty() || lagging.isNotEmpty()) {
                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Requieren atención", style = MaterialTheme.typography.titleMedium, color = c.sello)
                                    alerts.forEach { (cas, al) ->
                                        Surface(
                                            color = if (al.nivel == "alerta") c.erBg else c.avBg,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().clickable { onOpenCasilla(cas) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("${cas.seccion}-${cas.casilla} · ${al.texto}", style = MaterialTheme.typography.labelMedium, color = if (al.nivel == "alerta") c.erTx else c.avTx, modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                    lagging.forEach { cas ->
                                        Surface(
                                            color = c.chip.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().clickable { onOpenCasilla(cas) }
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${cas.seccion}-${cas.casilla} · Rezagada", style = MaterialTheme.typography.labelMedium, color = c.txt)
                                                Text(pct1(pctDe(cas)), style = MaterialTheme.typography.labelMedium, color = c.ambar)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Actions
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBtn(
                                text = "Compartir",
                                icon = Icons.Default.Share,
                                onClick = { shareText(context, resumenTexto(scope, scopeLabel)) },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryBtn(
                                text = "Exportar CSV",
                                icon = Icons.Default.Download,
                                onClick = {
                                    val prefix = if (simMode) "SIMULACRO_" else ""
                                    exportGeneralLauncher.launch("${prefix}reporte_${limpioArchivo(scopeLabel)}.csv")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                "metas" -> {
                    val propios = db.config.meta.propios

                    if (propios.isEmpty()) {
                        item {
                            EmptyPlaceholder(
                                title = "Bloque propio no configurado",
                                subtitle = "Ve a Gestión → Metas para elegir tus partidos o coalición y calcular metas por sección."
                            )
                        }
                    } else {
                        val secGroups = scope.groupBy { secClave(it.seccion) }
                        var totalMeta = 0
                        var totalOurs = 0
                        val rows = secGroups.map { (sec, cs) ->
                            val padSec = cs.sumOf { it.padron.size }
                            val ms = metaSeccion(sec, padSec, db.historico, db.config.meta, db.metas, baseAnio)
                            val ours = cs.sumOf { propiosCas(it, propios, groups) }
                            val meta = ms.meta ?: 0
                            totalMeta += meta
                            totalOurs += ours
                            Triple(sec, meta, ours)
                        }.sortedByDescending { it.second - it.third }

                        val pctGoal = if (totalMeta > 0) totalOurs * 100.0 / totalMeta else 0.0
                        item {
                            Surface(color = c.urna, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Bloque: ${propios.joinToString("+")}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
                                    Text(pct1(pctGoal), color = Color.White, style = MaterialTheme.typography.displaySmall)
                                    Text("${nf(totalOurs)} de ${nf(totalMeta)} votos meta", color = Color.White, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        // Historical comparison
                        if (baseAnio != null) {
                            item {
                                val secSet = secGroups.keys
                                val tot = remember(db.historico, baseAnio, secSet) { totalesAnio(db.historico, baseAnio, secSet) }
                                val an = remember(tot, propios) { analiza(tot.partidos, propios) }
                                VotoCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Comparativo histórico ($baseAnio)", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                        Text("Lista nominal: ${nf(tot.ln)} · Participación: ${pct1(tot.part)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                        an.bloques.take(5).forEach { b ->
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(b.etq + if (b.propio) " (tuyo)" else "", style = MaterialTheme.typography.labelMedium, color = c.txt)
                                                    Text("${nf(b.votos)} (${pct1(b.pct)})", style = MaterialTheme.typography.labelMedium, color = c.suave)
                                                }
                                                VotoBarra(valor = b.pct, color = colorBloque(b.etq), height = 7.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            VotoCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Secciones (ordenadas por faltante)", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                    rows.forEach { (sec, meta, ours) ->
                                        val p = if (meta > 0) ours * 100.0 / meta else 0.0
                                        val faltan = max(0, meta - ours)
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Sección $sec", style = MaterialTheme.typography.labelMedium, color = c.txt)
                                                Text("${nf(ours)} / ${nf(meta)}" + if (faltan > 0) " · faltan ${nf(faltan)}" else " · ✓", style = MaterialTheme.typography.labelSmall, color = if (faltan == 0 && meta > 0) c.urna else c.suave)
                                            }
                                            VotoBarra(valor = p, color = if (p >= 100.0) c.urna else c.pri, height = 7.dp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "actas" -> {
                    item {
                        Surface(color = c.pri, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Conteo rápido de actas", color = c.onPri.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                                Text("${cr.conActa} / ${cr.casillas}", color = c.onPri, style = MaterialTheme.typography.displaySmall)
                                Text(
                                    "${pct1(cr.pctActas)} capturadas · ${nf(cr.votos)} votos en actas",
                                    color = c.onPri.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                cr.analisis.margen?.let { m ->
                                    Spacer(Modifier.height(4.dp))
                                    StatusChip(
                                        "Tu bloque ${pct1(cr.analisis.pPropios)} · margen ${signo(m)} pts",
                                        claseColor(cr.analisis.clase, true) ?: c.urna,
                                        Color(0xFF0E0C24)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Resultados en actas", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                if (cr.conActa == 0) {
                                    Text("Aún no se capturan actas oficiales.", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                } else {
                                    cr.analisis.bloques.forEach { b ->
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(b.etq + if (b.propio) " ★" else "", style = MaterialTheme.typography.labelMedium, color = c.txt)
                                                Text("${nf(b.votos)} (${pct1(b.pct)})", style = MaterialTheme.typography.labelMedium, color = c.suave)
                                            }
                                            VotoBarra(valor = b.pct, color = colorBloque(b.etq), height = 8.dp)
                                        }
                                    }
                                    Text("Nulos: ${nf(cr.nulos)} · No registrados: ${nf(cr.noReg)}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                }
                            }
                        }
                    }

                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryBtn(
                                text = "Compartir",
                                icon = Icons.Default.Share,
                                onClick = {
                                    val txt = buildString {
                                        appendLine("Conteo rápido VotoControl · $scopeLabel")
                                        appendLine("Actas: ${cr.conActa}/${cr.casillas} (${pct1(cr.pctActas)})")
                                        cr.analisis.bloques.take(5).forEach { appendLine("${it.etq}: ${nf(it.votos)} (${pct1(it.pct)})") }
                                    }
                                    shareText(context, txt)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            SecondaryBtn(
                                text = "Concentrado CSV",
                                icon = Icons.Default.Download,
                                onClick = {
                                    val prefix = if (simMode) "SIMULACRO_" else ""
                                    exportConcLauncher.launch("${prefix}concentrado_actas.csv")
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    item {
                        VotoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Por sección", style = MaterialTheme.typography.titleMedium, color = c.acc)
                                cr.porSeccion.forEach { row ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(row.etiqueta, style = MaterialTheme.typography.labelMedium, color = c.txt)
                                            Text("${row.conActa}/${row.casillas} actas · ${nf(row.votos)} votos", style = MaterialTheme.typography.bodySmall, color = c.suave)
                                        }
                                        if (row.ganador.isNotBlank()) {
                                            StatusChip(
                                                row.ganador + (row.margen?.let { " ${signo(it)}" } ?: ""),
                                                claseColor(row.clase, c.isDark) ?: c.chip,
                                                if (row.clase != null) Color.White else c.txt
                                            )
                                        }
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
