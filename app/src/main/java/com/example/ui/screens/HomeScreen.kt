package com.example.ui.screens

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppState
import com.example.data.Casilla
import com.example.data.Rol
import com.example.data.SyncStatus
import com.example.data.Usuario
import com.example.data.esUrgente
import com.example.data.evaluaAlerta
import com.example.data.norm
import com.example.data.ordenAlerta
import com.example.data.visibles
import com.example.data.votaron
import com.example.ui.components.BoletaCard
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.RolChip
import com.example.ui.components.RoundIconButton
import com.example.ui.components.UrgentBanner
import com.example.ui.theme.VotoTheme

@Composable
fun HomeScreen(
    db: AppState,
    user: Usuario,
    ahoraMs: Long,
    simMode: Boolean,
    online: Boolean,
    syncStatus: SyncStatus,
    onOpenCasilla: (Casilla) -> Unit,
    onOpenPantalla: () -> Unit,
    onOpenPin: () -> Unit,
    onLogout: () -> Unit
) {
    val c = VotoTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf("todas") }
    var fMun by rememberSaveable { mutableStateOf("") }
    var munMenuExpanded by remember { mutableStateOf(false) }

    val mis = remember(user, db.casillas) { visibles(user, db.casillas) }
    val munsVis = remember(mis) {
        mis.map { it.municipioId to it.municipio }.distinctBy { it.first }
    }
    val multi = munsVis.size > 1
    val alertas = remember(mis, ahoraMs, db.config.jornada, simMode) {
        mis.associate { it.id to evaluaAlerta(it, ahoraMs, db.config.jornada, simMode) }
    }
    val urgentesCount = remember(mis) {
        mis.sumOf { cas -> cas.incidencias.count { esUrgente(it) } }
    }
    val attentionCount = remember(alertas) {
        alertas.values.count { it.nivel != "ok" }
    }

    val filtered = remember(mis, query, filtro, fMun, alertas) {
        val qNorm = norm(query.trim())
        mis.filter { cas ->
            val okMun = fMun.isBlank() || cas.municipioId == fMun
            val okQ = qNorm.isEmpty() ||
                norm(cas.nombre).contains(qNorm) ||
                norm(cas.seccion).contains(qNorm) ||
                norm(cas.zona).contains(qNorm) ||
                norm(cas.municipio).contains(qNorm)
            val al = alertas[cas.id]
            val okFiltro = when (filtro) {
                "abiertas" -> !cas.cerrada
                "cerradas" -> cas.cerrada
                "atencion" -> al != null && al.nivel != "ok"
                else -> true
            }
            okMun && okQ && okFiltro
        }.sortedWith(compareBy({ ordenAlerta(alertas[it.id] ?: com.example.data.AlertaInfo()) }, { it.seccion }, { it.casilla }))
    }

    val totalVotos = remember(mis) { mis.sumOf { votaron(it) } }
    val totalPadron = remember(mis) { mis.sumOf { if (it.padron.isNotEmpty()) it.padron.size else it.empadronadosDoc } }
    val cerradas = remember(mis) { mis.count { it.cerrada } }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        // Header bar
        Surface(color = c.card, modifier = Modifier.fillMaxWidth()) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .let { if (!simMode) it.windowInsetsPadding(WindowInsets.statusBars) else it }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "VotoControl",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.acc
                            )
                            RolChip(user.rol)
                        }
                        Text(
                            text = user.nombre,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.suave,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    RoundIconButton(
                        icon = Icons.Default.Tune,
                        contentDescription = stringResource(R.string.cd_display_help),
                        onClick = onOpenPantalla,
                        testTag = "btn_home_pantalla"
                    )
                    RoundIconButton(
                        icon = Icons.Default.Key,
                        contentDescription = stringResource(R.string.cd_change_pin),
                        onClick = onOpenPin,
                        testTag = "btn_home_pin"
                    )
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(R.string.cd_logout),
                        onClick = onLogout,
                        testTag = "btn_home_logout"
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.linea))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!simMode) {
                item {
                    val (bg, fg, icon, msg) = when (syncStatus) {
                        SyncStatus.SIN_CONEXION -> Quad(
                            c.avBg,
                            c.avTx,
                            Icons.Default.CloudOff,
                            "Sin conexión — los cambios se guardan en caché y subirán al reconectar."
                        )
                        SyncStatus.PENDIENTE -> Quad(
                            c.azBg,
                            c.azTx,
                            Icons.Default.CloudUpload,
                            "Pendiente de subir — sincronizando cambios con el servidor…"
                        )
                        SyncStatus.SINCRONIZADO -> Quad(
                            c.okBg,
                            c.urna,
                            Icons.Default.CloudDone,
                            "Sincronizado en tiempo real"
                        )
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("sync_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                            Text(
                                text = msg,
                                color = fg,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            } else if (!online) {
                item {
                    Surface(
                        color = c.avBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = c.avTx, modifier = Modifier.size(18.dp))
                            Text(
                                "Sin conexión — modo simulacro local.",
                                color = c.avTx,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            if (urgentesCount > 0) {
                item {
                    UrgentBanner(count = urgentesCount) {
                        filtro = "atencion"
                    }
                }
            }

            if (user.rol == Rol.ADMIN && db.config.jornada.fecha.isBlank() && !simMode) {
                item {
                    Surface(
                        color = c.azBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = c.azTx, modifier = Modifier.size(18.dp))
                            Text(
                                "Sin fecha de elección configurada: las alertas de horario están activas hoy. Configúrala en Gestión → Ajustes.",
                                color = c.azTx,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Summary hero card
            item {
                Surface(
                    color = c.pri,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Casillas", color = c.onPri.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium)
                            Text("${mis.size}", color = c.onPri, style = MaterialTheme.typography.headlineMedium)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Votos", color = c.onPri.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium)
                            Text("$totalVotos / $totalPadron", color = c.onPri, style = MaterialTheme.typography.titleLarge)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Cerradas", color = c.onPri.copy(alpha = 0.78f), style = MaterialTheme.typography.labelMedium)
                            Text("$cerradas", color = c.onPri, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Buscar sección, escuela o zona…", color = c.suave) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.suave) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.card,
                        unfocusedContainerColor = c.card,
                        focusedBorderColor = c.foco,
                        unfocusedBorderColor = c.linea
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("home_search_input")
                )
            }

            // Municipality selector if multiple
            if (multi) {
                item {
                    Box {
                        Surface(
                            color = c.card,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.linea),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { munMenuExpanded = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val label = munsVis.firstOrNull { it.first == fMun }?.second ?: "Todos los municipios"
                                Text("Municipio: $label", style = MaterialTheme.typography.bodyMedium, color = c.txt)
                                Text("▾", color = c.suave)
                            }
                        }
                        DropdownMenu(expanded = munMenuExpanded, onDismissRequest = { munMenuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Todos los municipios") }, onClick = { fMun = ""; munMenuExpanded = false })
                            munsVis.forEach { (id, name) ->
                                DropdownMenuItem(text = { Text(name) }, onClick = { fMun = id; munMenuExpanded = false })
                            }
                        }
                    }
                }
            }

            // Filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        "todas" to "Todas (${mis.size})",
                        "abiertas" to "Abiertas (${mis.size - cerradas})",
                        "cerradas" to "Cerradas ($cerradas)",
                        "atencion" to "Atención ($attentionCount)"
                    )
                    chips.forEach { (key, label) ->
                        val active = filtro == key
                        Surface(
                            color = when {
                                active && key == "atencion" -> c.sello
                                active -> c.pri
                                else -> c.card
                            },
                            shape = RoundedCornerShape(99.dp),
                            border = if (active) null else BorderStroke(1.dp, c.linea),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { filtro = key }
                                .testTag("filter_$key")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else c.txt,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyPlaceholder(
                        title = "No hay casillas con este filtro",
                        subtitle = "Cambia la búsqueda o selecciona «Todas»."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { cas ->
                    BoletaCard(
                        casilla = cas,
                        alerta = alertas[cas.id] ?: com.example.data.AlertaInfo(),
                        showMunicipio = multi,
                        onClick = { onOpenCasilla(cas) }
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
