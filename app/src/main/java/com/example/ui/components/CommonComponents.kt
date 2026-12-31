package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.AlertaInfo
import com.example.data.Casilla
import com.example.data.PARTIDOS
import com.example.data.Rol
import com.example.data.etapaDe
import com.example.data.pctDe
import com.example.data.votaron
import com.example.data.votosDe
import com.example.ui.AppRoute
import com.example.ui.ToastMsg
import com.example.ui.theme.VotoTheme
import java.io.File
import kotlin.math.roundToInt

fun openExternalUrl(context: Context, url: String, onError: (String) -> Unit = {}) {
    try {
        val intent = if (url.startsWith("tel:")) {
            Intent(Intent.ACTION_DIAL, Uri.parse(url))
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError("No hay una aplicación disponible para abrir este enlace.")
    } catch (_: Exception) {
        onError("No se pudo abrir el enlace.")
    }
}

fun shareText(context: Context, texto: String, title: String = "Compartir") {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

fun shareFile(context: Context, file: File, mimeType: String, texto: String = "") {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (texto.isNotBlank()) putExtra(Intent.EXTRA_TEXT, texto)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}

@Composable
fun VotoTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    val c = VotoTheme.colors
    Surface(
        color = c.card,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        onClick = onBack,
                        testTag = "btn_back"
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.acc,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                actions()
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.linea))
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val c = VotoTheme.colors
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.dp, c.linea, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = c.acc,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun VotoBarra(
    valor: Double,
    modifier: Modifier = Modifier,
    color: Color? = null,
    height: Dp = 8.dp
) {
    val c = VotoTheme.colors
    val target = (valor.toFloat() / 100f).coerceIn(0f, 1f)
    val anim by animateFloatAsState(targetValue = target, animationSpec = tween(420), label = "barra")
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(c.chip)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(anim)
                .fillMaxHeight()
                .clip(RoundedCornerShape(99.dp))
                .background(color ?: c.pri)
        )
    }
}

@Composable
fun RolChip(rol: Rol, short: Boolean = true, modifier: Modifier = Modifier) {
    Surface(
        color = rol.color,
        shape = RoundedCornerShape(99.dp),
        modifier = modifier
    ) {
        Text(
            text = if (short) rol.shortLabel else rol.label,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StatusChip(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(99.dp),
        modifier = modifier
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun VotoCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val c = VotoTheme.colors
    Surface(
        color = c.card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.linea),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun VotoCampo(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    val c = VotoTheme.colors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = c.suave)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotEmpty()) ({ Text(placeholder, color = c.suave.copy(alpha = 0.7f)) }) else null,
            singleLine = singleLine,
            minLines = minLines,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = c.card,
                unfocusedContainerColor = c.card,
                focusedBorderColor = c.foco,
                unfocusedBorderColor = c.linea,
                focusedTextColor = c.txt,
                unfocusedTextColor = c.txt
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (testTag != null) it.testTag(testTag) else it }
        )
    }
}

@Composable
fun PrimaryBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val c = VotoTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor ?: c.pri,
            contentColor = contentColor ?: c.onPri
        ),
        modifier = modifier
            .height(48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SecondaryBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color? = null,
    textColor: Color? = null,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val c = VotoTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, borderColor ?: c.linea),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = textColor ?: c.acc),
        modifier = modifier
            .height(48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun SimulacroBanner(onExit: () -> Unit) {
    val c = VotoTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFB45309))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Text(
            text = "SIMULACRO: datos de práctica, no son reales",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            color = Color.White.copy(alpha = 0.22f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onExit)
                .testTag("btn_exit_simulacro")
        ) {
            Text(
                text = "Salir",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun UrgentBanner(count: Int, onClick: () -> Unit) {
    val c = VotoTheme.colors
    val inf = rememberInfiniteTransition(label = "urgPulse")
    val alpha by inf.animateFloat(
        initialValue = 1f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulseAlpha"
    )
    Surface(
        color = c.sello,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("urgent_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(
                text = if (count == 1) "1 incidencia urgente sin resolver — Toca para ver" else "$count incidencias urgentes sin resolver — Toca para ver",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun AlertaInline(alerta: AlertaInfo, modifier: Modifier = Modifier) {
    if (alerta.nivel == "ok") return
    val c = VotoTheme.colors
    val isErr = alerta.nivel == "alerta"
    Surface(
        color = if (isErr) c.erBg else c.avBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (isErr) c.sello.copy(alpha = 0.4f) else c.ambar.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = if (isErr) c.erTx else c.avTx,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = alerta.texto,
                color = if (isErr) c.erTx else c.avTx,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun BoletaCard(
    casilla: Casilla,
    alerta: AlertaInfo,
    showMunicipio: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = VotoTheme.colors
    val vot = votaron(casilla)
    val pad = casilla.padron.size
    val pct = pctDe(casilla)
    val votos = votosDe(casilla)
    val leader = PARTIDOS.map { it to (votos[it.id] ?: 0) }.maxByOrNull { it.second }?.takeIf { it.second > 0 }
    val etapa = etapaDe(casilla)
    val openInc = casilla.incidencias.count { !it.resuelta }
    val barColor = if (casilla.cerrada) c.urna else leader?.first?.color ?: c.pri

    Surface(
        color = c.card,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.linea),
        modifier = modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(12.dp), ambientColor = c.pri.copy(alpha = 0.08f))
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("boleta_${casilla.id}")
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                // Stub (Talón)
                Column(
                    modifier = Modifier
                        .width(82.dp)
                        .fillMaxHeight()
                        .background(if (casilla.cerrada) c.okBg else c.chip.copy(alpha = 0.55f))
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = casilla.seccion,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (casilla.cerrada) c.urna else c.acc
                    )
                    Text(
                        text = casilla.casilla,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.suave
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${pct.roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (casilla.cerrada) c.urna else c.txt
                    )
                }

                // Perforated dashed vertical divider with semicircular notches
                val bgNotch = c.papel
                val dashColor = c.linea
                Canvas(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                ) {
                    val cx = size.width / 2f
                    drawLine(
                        color = dashColor,
                        start = Offset(cx, 8f),
                        end = Offset(cx, size.height - 8f),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                    drawCircle(color = bgNotch, radius = 10f, center = Offset(cx, 0f))
                    drawCircle(color = bgNotch, radius = 10f, center = Offset(cx, size.height))
                }

                // Ticket body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = casilla.nombre.split(" · ").getOrNull(1) ?: casilla.nombre,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.txt,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            if (showMunicipio) casilla.municipio else null,
                            "Zona ${casilla.zona}",
                            if (pad > 0) "$vot / $pad votos" else "Sin padrón"
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.suave,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    VotoBarra(valor = pct, color = barColor, height = 7.dp)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val (etBg, etFg) = when (etapa.tono) {
                            "verde" -> c.okBg to c.urna
                            "azul" -> c.azBg to c.azTx
                            else -> c.chip to c.suave
                        }
                        StatusChip(etapa.texto, etBg, etFg)
                        if (leader != null) {
                            StatusChip(
                                "${leader.first.id} ${leader.second}",
                                leader.first.color.copy(alpha = 0.14f),
                                if (c.isDark) c.txt else leader.first.color
                            )
                        }
                        if (alerta.nivel != "ok") {
                            val isErr = alerta.nivel == "alerta"
                            StatusChip(
                                text = com.example.data.SeedData.ALERTA_CORTA[alerta.codigo] ?: "Atención",
                                bg = if (isErr) c.erBg else c.avBg,
                                fg = if (isErr) c.erTx else c.avTx
                            )
                        } else if (openInc > 0) {
                            StatusChip("$openInc inc.", c.avBg, c.avTx)
                        }
                    }
                }
            }

            if (casilla.cerrada) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .rotate(-10f)
                        .border(2.dp, c.sello, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "CERRADA",
                        color = c.sello,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

data class NavTab(val route: AppRoute, val label: String, val icon: ImageVector, val tag: String)

fun navTabsFor(rol: Rol): List<NavTab> {
    val list = mutableListOf(
        NavTab(AppRoute.Home, "Casillas", Icons.AutoMirrored.Filled.FormatListBulleted, "nav_home")
    )
    if (rol == Rol.ADMIN || rol == Rol.MPIO || rol == Rol.TITULAR || rol == Rol.CAPT) {
        list.add(NavTab(AppRoute.Capture(), "Capturar", Icons.Default.HowToVote, "nav_capture"))
    }
    if (rol != Rol.TITULAR && rol != Rol.CAPT) {
        list.add(NavTab(AppRoute.Panel, "Panel", Icons.Default.BarChart, "nav_panel"))
        list.add(NavTab(AppRoute.Mapa, "Mapa", Icons.Default.Map, "nav_mapa"))
    }
    if (rol == Rol.ADMIN || rol == Rol.MPIO) {
        list.add(NavTab(AppRoute.Gestion, "Gestión", Icons.Default.Settings, "nav_gestion"))
    }
    return list
}

@Composable
fun VotoBottomNav(
    current: AppRoute,
    rol: Rol,
    onSelect: (AppRoute) -> Unit
) {
    val c = VotoTheme.colors
    val tabs = navTabsFor(rol)
    Surface(
        color = c.card,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.linea))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(64.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.route::class == current::class
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelect(tab.route) }
                            .testTag(tab.tag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(if (selected) c.chip else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) c.acc else c.suave,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) c.acc else c.suave,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyPlaceholder(title: String, subtitle: String = "", modifier: Modifier = Modifier) {
    val c = VotoTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = c.txt)
        if (subtitle.isNotBlank()) {
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = c.suave)
        }
    }
}

@Composable
fun ToastOverlay(toast: ToastMsg?, modifier: Modifier = Modifier) {
    val c = VotoTheme.colors
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        if (toast != null) {
            Surface(
                color = if (toast.esError) c.sello else c.txt,
                shape = RoundedCornerShape(12.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Text(
                    text = toast.texto,
                    color = if (toast.esError) Color.White else c.card,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
fun SegmentedControl(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = VotoTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.chip)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (key, label) ->
            val on = key == selectedKey
            Surface(
                color = if (on) c.card else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
                shadowElevation = if (on) 1.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { onSelect(key) }
                    .testTag("seg_$key")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (on) c.acc else c.suave,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
