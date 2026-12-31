package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppState
import com.example.data.SeedData
import com.example.data.Usuario
import com.example.data.fmtHora
import com.example.data.norm
import com.example.data.pct1
import com.example.data.pctDe
import com.example.data.puedeCapturar
import com.example.data.puedeCerrar
import com.example.data.puedeEtapa
import com.example.data.visibles
import com.example.data.votaron
import com.example.ui.SheetState
import com.example.ui.VotoViewModel
import com.example.ui.components.EmptyPlaceholder
import com.example.ui.components.PrimaryBtn
import com.example.ui.components.SecondaryBtn
import com.example.ui.components.StatusChip
import com.example.ui.components.VotoBarra
import com.example.ui.components.VotoCard
import com.example.ui.components.VotoTopBar
import com.example.ui.theme.VotoTheme

@Composable
fun CaptureScreen(
    db: AppState,
    user: Usuario,
    initialCasillaId: Long?,
    viewModel: VotoViewModel,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val c = VotoTheme.colors
    val mis = remember(user, db.casillas) { visibles(user, db.casillas) }
    var selectedId by rememberSaveable(initialCasillaId) {
        mutableLongStateOf(initialCasillaId ?: mis.firstOrNull { !it.cerrada }?.id ?: mis.firstOrNull()?.id ?: -1L)
    }
    val active = mis.firstOrNull { it.id == selectedId } ?: mis.firstOrNull()
    var query by rememberSaveable { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var limit by remember { mutableIntStateOf(60) }

    Column(modifier = Modifier.fillMaxSize().background(c.papel)) {
        VotoTopBar(title = "Capturar votos", onBack = onBack)

        if (active == null) {
            EmptyPlaceholder("No tienes casillas asignadas", "Habla con el administrador.")
            return@Column
        }

        val qNorm = norm(query.trim())
        val pending = remember(active.padron, qNorm) {
            active.padron.filter { !it.votoEmitido && (qNorm.isEmpty() || norm(it.nombre).contains(qNorm) || norm(it.folio).contains(qNorm)) }
        }
        val voted = remember(active.padron, qNorm) {
            active.padron.filter { it.votoEmitido && (qNorm.isEmpty() || norm(it.nombre).contains(qNorm) || norm(it.folio).contains(qNorm)) }
                .sortedByDescending { it.ts ?: "" }
        }
        val canVote = puedeCapturar(user, active)
        val vot = votaron(active)
        val pad = active.padron.size

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Casilla selector dropdown
            item {
                Box {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, c.pri.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { menuExpanded = true }
                            .testTag("capture_casilla_dropdown")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = active.nombre,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.acc,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("▾", color = c.acc)
                        }
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        mis.forEach { cas ->
                            DropdownMenuItem(
                                text = { Text("${cas.seccion}-${cas.casilla} · ${cas.zona}" + if (cas.cerrada) " (Cerrada)" else "") },
                                onClick = {
                                    selectedId = cas.id
                                    limit = 60
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Progress card
            item {
                VotoCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Avance de participación", style = MaterialTheme.typography.labelLarge, color = c.txt)
                            Text("$vot / $pad (${pct1(pctDe(active))})", style = MaterialTheme.typography.labelLarge, color = c.acc)
                        }
                        VotoBarra(valor = pctDe(active), color = if (active.cerrada) c.urna else c.pri, height = 10.dp)
                        if (db.config.secreto) {
                            Surface(color = c.okBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = c.urna, modifier = Modifier.size(16.dp))
                                    Text(
                                        "Voto secreto activo: no se guarda qué partido eligió cada persona.",
                                        color = c.urna,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pending stages prompt
            if (puedeEtapa(user, active) && active.jornada.abierta == null) {
                val nextStage = when {
                    active.jornada.presente == null -> SeedData.ETAPAS[0]
                    active.jornada.instalada == null -> SeedData.ETAPAS[1]
                    else -> SeedData.ETAPAS[2]
                }
                item {
                    Surface(
                        color = c.azBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Etapa pendiente: ${nextStage.texto}",
                                color = c.azTx,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryBtn(
                                text = "Marcar",
                                onClick = { viewModel.markStage(active, nextStage.id) },
                                containerColor = c.pri
                            )
                        }
                    }
                }
            }

            if (active.cerrada) {
                item {
                    Surface(color = c.erBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Esta casilla está cerrada. No se pueden registrar más votos.",
                            color = c.erTx,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // Search
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; limit = 60 },
                    placeholder = { Text("Buscar elector por nombre o folio…", color = c.suave) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = c.suave) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = c.card,
                        unfocusedContainerColor = c.card,
                        focusedBorderColor = c.foco,
                        unfocusedBorderColor = c.linea
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("capture_search_input")
                )
            }

            if (active.padron.isEmpty()) {
                item {
                    EmptyPlaceholder(
                        title = "Esta casilla aún no tiene padrón",
                        subtitle = "Cárgalo desde Gestión → Padrón o prueba con datos de muestra."
                    )
                }
            } else {
                // Pendientes
                item {
                    Text(
                        "Pendientes (${pending.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.acc
                    )
                }
                items(pending.take(limit), key = { "p_${it.id}" }) { el ->
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, c.linea),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(el.nombre, style = MaterialTheme.typography.bodyMedium, color = c.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Folio: ${el.folio}", style = MaterialTheme.typography.bodySmall, color = c.suave)
                            }
                            if (canVote) {
                                PrimaryBtn(
                                    text = "Votar",
                                    onClick = { viewModel.openSheet(SheetState.Votar(active, el)) },
                                    testTag = "vote_btn_${el.id}"
                                )
                            }
                        }
                    }
                }
                if (pending.size > limit) {
                    item {
                        SecondaryBtn(
                            text = "Mostrar más (${pending.size - limit} restantes)",
                            onClick = { limit += 60 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Ya votaron
                if (voted.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Ya votaron (${voted.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.urna
                        )
                    }
                    items(voted.take(40), key = { "v_${it.id}" }) { el ->
                        val canUndo = !active.cerrada && viewModel.canUndoVote(el)
                        Surface(
                            color = c.card,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, c.linea),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(el.nombre, style = MaterialTheme.typography.bodyMedium, color = c.txt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Folio: ${el.folio}" + (if (el.ts != null) " · ${fmtHora(el.ts)}" else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.suave
                                    )
                                }
                                if (!el.voto.isNullOrBlank()) {
                                    StatusChip(el.voto, c.chip, c.acc)
                                }
                                if (canUndo) {
                                    SecondaryBtn(
                                        text = "Deshacer",
                                        icon = Icons.Default.Undo,
                                        onClick = { viewModel.openSheet(SheetState.Deshacer(active, el)) }
                                    )
                                } else {
                                    StatusChip("Votó", c.okBg, c.urna)
                                }
                            }
                        }
                    }
                }
            }

            if (puedeCerrar(user, active)) {
                item {
                    Spacer(Modifier.height(8.dp))
                    PrimaryBtn(
                        text = "Cerrar y firmar casilla",
                        icon = Icons.Default.Lock,
                        containerColor = c.sello,
                        onClick = { viewModel.openSheet(SheetState.Cerrar(active)) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "capture_close_btn"
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
