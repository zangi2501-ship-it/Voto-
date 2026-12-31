package com.example.data

import androidx.compose.ui.graphics.Color
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

// ── Permisos ──
fun veTodo(u: Usuario): Boolean = u.rol == Rol.ADMIN || u.rol == Rol.MPIO
fun asignada(u: Usuario, c: Casilla): Boolean = u.casillas.contains(c.id)
fun enAlcance(u: Usuario, c: Casilla): Boolean =
    u.rol == Rol.ADMIN || (u.rol == Rol.MPIO && c.municipioId == u.municipioId)

fun visibles(u: Usuario, cs: List<Casilla>): List<Casilla> = when (u.rol) {
    Rol.ADMIN -> cs
    Rol.MPIO -> cs.filter { it.municipioId == u.municipioId }
    else -> cs.filter { asignada(u, it) }
}

fun esOperador(u: Usuario): Boolean = u.rol == Rol.TITULAR || u.rol == Rol.CAPT
fun puedeCapturar(u: Usuario, c: Casilla): Boolean =
    !c.cerrada && (enAlcance(u, c) || (esOperador(u) && asignada(u, c)))

fun puedeCerrar(u: Usuario, c: Casilla): Boolean =
    !c.cerrada && (enAlcance(u, c) || (u.rol == Rol.TITULAR && asignada(u, c)))

fun puedeReabrir(u: Usuario, c: Casilla): Boolean = c.cerrada && enAlcance(u, c)
fun puedeExportar(u: Usuario): Boolean = !esOperador(u)
fun puedeEtapa(u: Usuario, c: Casilla): Boolean =
    !c.cerrada && (enAlcance(u, c) || ((esOperador(u) || u.rol == Rol.ZONA) && asignada(u, c)))

fun puedeActa(u: Usuario, c: Casilla): Boolean =
    c.cerrada && (enAlcance(u, c) || ((esOperador(u) || u.rol == Rol.ZONA) && asignada(u, c)))

fun puedeUbicar(u: Usuario, c: Casilla): Boolean =
    enAlcance(u, c) || ((esOperador(u) || u.rol == Rol.ZONA) && asignada(u, c))

fun contactosDe(u: Usuario, c: Casilla, usuarios: List<Usuario>): List<Usuario> =
    usuarios.filter { x ->
        x.activo && x.id != u.id && telNacional(x.telefono) != null && when (x.rol) {
            Rol.TITULAR, Rol.CAPT -> (veTodo(u) || u.rol == Rol.ZONA) && asignada(x, c)
            Rol.ZONA -> asignada(x, c)
            Rol.MPIO -> x.municipioId == c.municipioId
            else -> false
        }
    }

// ── CSV Parser ──
fun detectaDelim(linea: String): Char {
    val cuenta = mutableMapOf('\t' to 0, ';' to 0, ',' to 0)
    var dentro = false
    for (ch in linea) {
        if (ch == '"') dentro = !dentro
        else if (!dentro && ch in cuenta) cuenta[ch] = (cuenta[ch] ?: 0) + 1
    }
    var mejor = ','
    var n = 0
    for (d in listOf('\t', ';', ',')) {
        val c = cuenta[d] ?: 0
        if (c > n) {
            mejor = d
            n = c
        }
    }
    return mejor
}

fun parseCSV(texto: String?, delim: Char? = null): List<List<String>> {
    val t = (texto ?: "").replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
    val primera = t.lineSequence().firstOrNull { it.isNotBlank() } ?: ""
    val d = delim ?: detectaDelim(primera)
    val filas = mutableListOf<List<String>>()
    val fila = mutableListOf<String>()
    val cel = StringBuilder()
    var q = false

    fun cierra() {
        fila.add(cel.toString())
        cel.clear()
        if (fila.any { it.isNotBlank() }) {
            filas.add(fila.map { it.trim() })
        }
        fila.clear()
    }

    var i = 0
    while (i < t.length) {
        val ch = t[i]
        if (q) {
            if (ch == '"') {
                if (i + 1 < t.length && t[i + 1] == '"') {
                    cel.append('"')
                    i++
                } else {
                    q = false
                }
            } else {
                cel.append(ch)
            }
        } else {
            when (ch) {
                '"' -> q = true
                d -> {
                    fila.add(cel.toString())
                    cel.clear()
                }
                '\n' -> cierra()
                else -> cel.append(ch)
            }
        }
        i++
    }
    if (cel.isNotEmpty() || fila.isNotEmpty()) cierra()
    return filas
}

fun numero(x: String?): Double? {
    var s = (x ?: "").trim().replace(Regex("[\\s$%]"), "")
    if (s.isEmpty()) return null
    s = when {
        Regex("^-?\\d{1,3}(,\\d{3})+(\\.\\d+)?$").matches(s) -> s.replace(",", "")
        Regex("^-?\\d{1,3}(\\.\\d{3})+(,\\d+)?$").matches(s) -> s.replace(".", "").replace(",", ".")
        else -> s.replace(",", ".")
    }
    if (!Regex("^-?\\d+(\\.\\d+)?$").matches(s)) return null
    return s.toDoubleOrNull()?.takeIf { it.isFinite() }
}

// ── Objetivos y Coaliciones ──
val COLOR_PARTIDO: Map<String, Color> = mapOf(
    "PAN" to Color(0xFF0B4F9E),
    "PRI" to Color(0xFF0E7A3D),
    "PRD" to Color(0xFFD9A800),
    "PT" to Color(0xFFD7263D),
    "MC" to Color(0xFFF4793A),
    "MORENA" to Color(0xFF7A2048),
    "PVEM" to Color(0xFF4C9F4C),
    "ES" to Color(0xFF5A3E8E),
    "PES" to Color(0xFF5A3E8E),
    "NA" to Color(0xFF00A99D),
    "RSP" to Color(0xFF8E3E3E),
    "FPM" to Color(0xFF3E6E8E),
    "MRCH" to Color(0xFFB95E9C),
    "PUEBLO" to Color(0xFFC99A3E),
    "UDC" to Color(0xFF6A0DAD)
)

data class ClaseInfo(val texto: String, val claro: Color, val oscuro: Color)

val CLASES_MARGEN: Map<String, ClaseInfo> = mapOf(
    "holgada" to ClaseInfo("Ganada con holgura (+10 pts o más)", Color(0xFF0B6B4E), Color(0xFF34D399)),
    "poca" to ClaseInfo("Ganada por poco (0 a +10 pts)", Color(0xFF8FD3B0), Color(0xFF1F7A5C)),
    "perdida_poca" to ClaseInfo("Perdida por poco (0 a −10 pts)", Color(0xFFF2C46B), Color(0xFFB7791F)),
    "perdida_lejos" to ClaseInfo("Perdida por más de 10 pts", Color(0xFFC8414F), Color(0xFFE0566A))
)

fun claseDe(margen: Double): String = when {
    margen >= 10.0 -> "holgada"
    margen >= 0.0 -> "poca"
    margen >= -10.0 -> "perdida_poca"
    else -> "perdida_lejos"
}

fun claseColor(clase: String?, oscuro: Boolean): Color? {
    val info = clase?.let { CLASES_MARGEN[it] } ?: return null
    return if (oscuro) info.oscuro else info.claro
}

fun normCas(x: String?): String {
    val s = sinAcentos(x).uppercase(Locale.ROOT).replace(Regex("\\s+"), "")
    if (Regex("^B0*1?$").matches(s)) return "B"
    val m = Regex("^([A-Z])0*(\\d+)$").find(s)
    return if (m != null) m.groupValues[1] + m.groupValues[2].toInt() else s
}

private val IGNORA_TOKENS = setOf("COAL", "COALICION", "CC", "CI", "CAND", "COMUN", "CANDIDATURA")

fun tokensDe(clave: String): List<String> =
    sinAcentos(clave).uppercase(Locale.ROOT)
        .split(Regex("[^A-Z0-9]+"))
        .filter { it.isNotEmpty() && it !in IGNORA_TOKENS }

private fun pareceCoalicion(clave: String): Boolean =
    Regex("^\\s*(COAL|CC)\\b|[_\\-+/]", RegexOption.IGNORE_CASE).containsMatchIn(clave)

fun colorBloque(etq: String): Color {
    val tok = tokensDe(etq).firstOrNull() ?: return Color(0xFF6B6B80)
    return COLOR_PARTIDO[tok] ?: Color(0xFF6B6B80)
}

fun esPropioClave(clave: String, propios: List<String>): Boolean {
    if (propios.isEmpty()) return false
    val pSet = propios.flatMap { tokensDe(it) }.toSet()
    return tokensDe(clave).any { it in pSet }
}

fun gruposDe(claves: Collection<String>, unir: Boolean = true): Map<String, BloqueGrupo> {
    val unicas = claves.distinct()
    val padre = mutableMapOf<String, String>()
    fun alta(x: String) {
        if (!padre.containsKey(x)) padre[x] = x
    }
    fun raiz(x: String): String {
        var r = x
        while (padre[r] != r) r = padre[r] ?: r
        return r
    }
    fun une(a: String, b: String) {
        alta(a); alta(b)
        val ra = raiz(a); val rb = raiz(b)
        if (ra != rb) {
            if (ra < rb) padre[rb] = ra else padre[ra] = rb
        }
    }

    val nodoDe = mutableMapOf<String, String>()
    for (k in unicas) {
        val toks = if (unir) tokensDe(k) else emptyList()
        if (toks.isEmpty()) {
            nodoDe[k] = "K:$k"
            alta("K:$k")
        } else {
            toks.forEach { alta("T:$it") }
            for (i in 1 until toks.size) une("T:${toks[0]}", "T:${toks[i]}")
            nodoDe[k] = "T:${toks[0]}"
        }
    }

    val porRaiz = mutableMapOf<String, MutableList<String>>()
    for (k in unicas) {
        val r = raiz(nodoDe[k] ?: "K:$k")
        porRaiz.getOrPut(r) { mutableListOf() }.add(k)
    }

    val salida = mutableMapOf<String, BloqueGrupo>()
    for ((r, ks) in porRaiz) {
        val etq = if (ks.size == 1 && !pareceCoalicion(ks[0])) {
            ks[0]
        } else {
            val solos = ks.filter { tokensDe(it).size == 1 }.flatMap { tokensDe(it) }
            val merged = (solos + ks.flatMap { tokensDe(it) }).distinct()
            merged.joinToString("+").ifEmpty { ks[0] }
        }
        val g = BloqueGrupo(r, etq, ks)
        ks.forEach { salida[it] = g }
    }
    return salida
}

fun analiza(
    partidos: Map<String, Int>,
    propios: List<String>,
    grupos: Map<String, BloqueGrupo>? = null
): AnalisisResult {
    val gMap = grupos ?: gruposDe(partidos.keys)
    val acc = mutableMapOf<String, Pair<String, Pair<Int, Boolean>>>() // id -> (etq, (votos, propio))
    for ((k, v) in partidos) {
        if (v <= 0) continue
        val g = gMap[k] ?: BloqueGrupo("K:$k", k, listOf(k))
        val prev = acc[g.id]
        if (prev == null) {
            val isPropio = g.claves.any { esPropioClave(it, propios) } || esPropioClave(k, propios)
            acc[g.id] = g.etq to (v to isPropio)
        } else {
            acc[g.id] = prev.first to ((prev.second.first + v) to prev.second.second)
        }
    }
    val rawList = acc.values.sortedWith(compareByDescending<Pair<String, Pair<Int, Boolean>>> { it.second.first }.thenBy { it.first })
    val validos = rawList.sumOf { it.second.first }
    val bloques = rawList.map { (etq, pair) ->
        BloqueResult(
            etq = etq,
            votos = pair.first,
            pct = if (validos > 0) pair.first * 100.0 / validos else 0.0,
            propio = pair.second
        )
    }
    val propiosV = bloques.filter { it.propio }.sumOf { it.votos }
    val pPropios = if (validos > 0) propiosV * 100.0 / validos else 0.0
    val rival = bloques.firstOrNull { !it.propio }
    val ganador = bloques.firstOrNull()
    val margen = if (propios.isNotEmpty() && validos > 0) pPropios - (rival?.pct ?: 0.0) else null
    return AnalisisResult(
        validos = validos,
        propios = propiosV,
        pPropios = pPropios,
        rival = rival,
        ganador = ganador,
        margen = margen,
        clase = margen?.let { claseDe(it) },
        bloques = bloques
    )
}

fun aniosDe(h: Map<String, Map<String, HistoricoSeccion>>): List<String> =
    h.filter { it.value.isNotEmpty() }.keys.sorted()

fun ultimoAnio(h: Map<String, Map<String, HistoricoSeccion>>): String? =
    aniosDe(h).lastOrNull()

fun clavesDeAnio(h: Map<String, Map<String, HistoricoSeccion>>, anio: String): List<String> {
    val t = mutableMapOf<String, Int>()
    h[anio]?.values?.forEach { r ->
        r.partidos.forEach { (k, v) -> t[k] = (t[k] ?: 0) + v }
    }
    return t.keys.sortedByDescending { t[it] ?: 0 }
}

fun analizaAnio(
    h: Map<String, Map<String, HistoricoSeccion>>,
    anio: String,
    propios: List<String>,
    unir: Boolean = true
): Map<String, AnalisisSeccionAnio> {
    val grupos = gruposDe(clavesDeAnio(h, anio), unir)
    val salida = mutableMapOf<String, AnalisisSeccionAnio>()
    h[anio]?.forEach { (sec, r) ->
        salida[sec] = AnalisisSeccionAnio(
            analisis = analiza(r.partidos, propios, grupos),
            ln = r.ln,
            total = r.total,
            nulos = r.nulos,
            part = if (r.ln > 0) r.total * 100.0 / r.ln else 0.0
        )
    }
    return salida
}

fun totalesAnio(
    h: Map<String, Map<String, HistoricoSeccion>>,
    anio: String,
    secciones: Set<String>? = null
): TotalesAnio {
    var ln = 0; var total = 0; var nulos = 0
    val partidos = mutableMapOf<String, Int>()
    h[anio]?.forEach { (s, r) ->
        if (secciones != null && s !in secciones) return@forEach
        ln += r.ln; total += r.total; nulos += r.nulos
        r.partidos.forEach { (k, v) -> partidos[k] = (partidos[k] ?: 0) + v }
    }
    return TotalesAnio(ln, total, nulos, partidos, if (ln > 0) total * 100.0 / ln else 0.0)
}

fun secClave(x: String?): String =
    (x ?: "").replace(Regex("\\D"), "").replace(Regex("^0+(?=\\d)"), "")

fun partEsperada(
    sec: String,
    h: Map<String, Map<String, HistoricoSeccion>>,
    cfg: MetaConfig,
    anioBase: String?
): Double? {
    if (cfg.partEsp != null && cfg.partEsp > 0.0) return cfg.partEsp
    val r = if (anioBase != null) h[anioBase]?.get(sec) else null
    return if (r != null && r.ln > 0) r.total * 100.0 / r.ln else null
}

fun metaAuto(ln: Int?, part: Double?, pctObj: Double): Int? {
    if (ln == null || ln <= 0 || part == null || pctObj <= 0.0) return null
    return (ln * (part / 100.0) * (pctObj / 100.0)).roundToInt()
}

fun metaSeccion(
    sec: String,
    padronApp: Int,
    h: Map<String, Map<String, HistoricoSeccion>>,
    cfg: MetaConfig,
    manual: Map<String, Int>,
    anioBase: String? = ultimoAnio(h)
): MetaSeccionResult {
    val lnHist = anioBase?.let { h[it]?.get(sec)?.ln } ?: 0
    val usaApp = padronApp > 0 && !(lnHist > 0 && padronApp < lnHist * 0.7)
    val ln = when {
        usaApp -> padronApp
        lnHist > 0 -> lnHist
        else -> null
    }
    val lnFuente = when {
        usaApp -> "app"
        lnHist > 0 -> if (padronApp > 0) "hist_parcial" else "hist"
        else -> null
    }
    val part = partEsperada(sec, h, cfg, anioBase)
    val auto = metaAuto(ln, part, cfg.pctObj)
    val m = manual[sec]
    val isManual = m != null && m >= 0
    return MetaSeccionResult(
        meta = if (isManual) m else auto,
        auto = auto,
        manual = isManual,
        ln = ln,
        part = part,
        lnFuente = lnFuente
    )
}

fun metaCasilla(metaSec: Int?, padronCas: Int, padronSec: Int, nCasSec: Int): Int? {
    if (metaSec == null) return null
    if (padronSec > 0 && padronCas > 0) return (metaSec.toDouble() * padronCas / padronSec).roundToInt()
    return if (nCasSec > 0) (metaSec.toDouble() / nCasSec).roundToInt() else null
}

fun sinNulo(v: Map<String, Int>): Map<String, Int> = v.filterKeys { it != "NULO" }

fun colsMaestras(cfg: AppConfig): List<String> =
    (PARTIDOS.filter { it.id != "NULO" }.map { it.id } + cfg.columnasActa).distinct()

fun gruposMaestros(cfg: AppConfig): Map<String, BloqueGrupo> =
    gruposDe(colsMaestras(cfg), cfg.meta.sumarCoaliciones)

fun propiosCas(c: Casilla, propios: List<String>, grupos: Map<String, BloqueGrupo>): Int {
    if (propios.isEmpty()) return 0
    val src = c.acta?.partidos ?: sinNulo(votosDe(c))
    return analiza(src, propios, grupos).propios
}

// ── Importar metas e históricos ──
private val COL_SEC = listOf("seccion", "sec", "seccion_electoral")
private val COL_ANIO = listOf("anio", "ano", "year", "eleccion")
private val COL_CAS = listOf("casilla", "cas", "tipo_casilla")
private val COL_LN = listOf("ln", "lista_nominal", "listanominal", "lista", "padron")
private val COL_NUL = listOf("nulos", "votos_nulos", "nulo")
private val COL_NOREG = listOf("no_registrados", "noregistrados", "noreg", "no_reg", "candidatos_no_registrados")
private val COL_TOT = listOf("total", "votos_totales", "votacion_total", "total_votos", "votacion_total_emitida")
private val COL_PART = listOf("partido", "party", "candidato", "siglas", "partido_coalicion")
private val COL_VOT = listOf("votos", "votos_partido", "votos_obtenidos")
private val COL_META = listOf("meta", "meta_2027", "meta_votos", "objetivo")

private fun colIdx(cab: List<String>, nombres: List<String>): Int = cab.indexOfFirst { it in nombres }

data class ImportMetasResult(val metas: Map<String, Int>, val omitidas: Int)

fun importaMetas(texto: String): ImportMetasResult {
    val filas = parseCSV(texto)
    val metas = mutableMapOf<String, Int>()
    var omitidas = 0
    if (filas.isEmpty()) return ImportMetasResult(metas, 0)
    val cab = filas[0].map { claveCol(it) }
    var iS = colIdx(cab, COL_SEC)
    var iM = colIdx(cab, COL_META)
    var ini = 1
    if (iS < 0 || iM < 0) {
        iS = 0; iM = 1
        ini = if (Regex("\\d").containsMatchIn(filas[0].getOrNull(0) ?: "") && numero(filas[0].getOrNull(1)) != null) 0 else 1
    }
    for (i in ini until filas.size) {
        val s = secClave(filas[i].getOrNull(iS))
        val m = numero(filas[i].getOrNull(iM))
        if (s.isEmpty() || m == null || m < 0) {
            omitidas++
            continue
        }
        metas[s] = m.roundToInt()
    }
    return ImportMetasResult(metas, omitidas)
}

data class ImportHistResult(
    val datos: Map<String, Map<String, HistoricoSeccion>>,
    val filas: Int,
    val errores: List<String>
)

fun importaHistorico(texto: String, anioPorDefecto: String = ""): ImportHistResult {
    val filas = parseCSV(texto)
    val errores = mutableListOf<String>()
    if (filas.size < 2) return ImportHistResult(emptyMap(), 0, listOf("El archivo no tiene filas de datos."))
    val cab = filas[0].map { claveCol(it) }
    val iS = colIdx(cab, COL_SEC)
    val iA = colIdx(cab, COL_ANIO)
    val iC = colIdx(cab, COL_CAS)
    val iL = colIdx(cab, COL_LN)
    val iN = colIdx(cab, COL_NUL)
    val iR = colIdx(cab, COL_NOREG)
    val iT = colIdx(cab, COL_TOT)
    val iP = colIdx(cab, COL_PART)
    val iV = colIdx(cab, COL_VOT)
    if (iS < 0) return ImportHistResult(emptyMap(), 0, listOf("Falta la columna «seccion»."))
    if (iA < 0 && anioPorDefecto.isBlank()) return ImportHistResult(emptyMap(), 0, listOf("Falta la columna «anio» (o indica el año)."))

    val largo = iP >= 0 && iV >= 0
    val fijas = setOf(iS, iA, iC, iL, iN, iR, iT).filter { it >= 0 }.toSet()
    val conCas = iC >= 0 && filas.drop(1).any { it.getOrNull(iC)?.isNotBlank() == true }

    class Acum(
        val anio: String,
        val sec: String,
        val cas: String,
        var ln: Int = 0,
        var nulos: Int = 0,
        var noReg: Int = 0,
        var totalDado: Int? = null,
        val partidos: MutableMap<String, Int> = mutableMapOf()
    )

    val acum = linkedMapOf<String, Acum>()
    var n = 0
    for (i in 1 until filas.size) {
        val f = filas[i]
        val sec = secClave(f.getOrNull(iS))
        val anio = (if (iA >= 0) (f.getOrNull(iA) ?: "").replace(Regex("\\D"), "") else "").ifBlank { anioPorDefecto }
        if (sec.isEmpty() || anio.isEmpty()) {
            errores.add("Fila ${i + 1}: falta sección o año.")
            continue
        }
        val cas = if (conCas) normCas(f.getOrNull(iC)) else ""
        val k = "$anio|$sec|$cas"
        val a = acum.getOrPut(k) { Acum(anio, sec, cas) }
        if (iL >= 0) numero(f.getOrNull(iL))?.let { a.ln = max(a.ln, it.roundToInt()) }
        if (iN >= 0) numero(f.getOrNull(iN))?.let { a.nulos = max(a.nulos, it.roundToInt()) }
        if (iR >= 0) numero(f.getOrNull(iR))?.let { a.noReg = max(a.noReg, it.roundToInt()) }
        if (iT >= 0) numero(f.getOrNull(iT))?.let { a.totalDado = max(a.totalDado ?: 0, it.roundToInt()) }
        if (largo) {
            val p = f.getOrNull(iP)?.trim() ?: ""
            val v = numero(f.getOrNull(iV))
            if (p.isEmpty()) {
                errores.add("Fila ${i + 1}: partido vacío.")
                continue
            }
            if (v == null || v < 0) {
                errores.add("Fila ${i + 1}: votos no válidos para $p.")
                continue
            }
            a.partidos[p] = (a.partidos[p] ?: 0) + v.roundToInt()
        } else {
            cab.forEachIndexed { j, c ->
                if (j in fijas || c.isEmpty()) return@forEachIndexed
                val v = numero(f.getOrNull(j)) ?: return@forEachIndexed
                val nombre = filas[0].getOrNull(j)?.trim() ?: return@forEachIndexed
                a.partidos[nombre] = (a.partidos[nombre] ?: 0) + v.roundToInt()
            }
        }
        n++
    }

    val datos = mutableMapOf<String, MutableMap<String, HistoricoSeccion>>()
    acum.values.forEach { a ->
        val sum = a.partidos.values.sum() + a.nulos + a.noReg
        val tot = if (a.totalDado != null && a.totalDado!! >= sum) a.totalDado!! else sum
        val mAnio = datos.getOrPut(a.anio) { mutableMapOf() }
        if (conCas) {
            val prev = mAnio[a.sec] ?: HistoricoSeccion()
            val cKey = a.cas.ifEmpty { "B" }
            val newCas = prev.casillas + (cKey to HistoricoCasilla(a.ln, tot, a.nulos, a.noReg, a.partidos.toMap()))
            mAnio[a.sec] = prev.copy(casillas = newCas)
        } else {
            mAnio[a.sec] = HistoricoSeccion(a.ln, tot, a.nulos, a.noReg, a.partidos.toMap())
        }
    }

    if (conCas) {
        datos.values.forEach { secs ->
            secs.keys.toList().forEach { sec ->
                val s = secs[sec] ?: return@forEach
                var ln = 0; var tot = 0; var nul = 0; var nr = 0
                val pm = mutableMapOf<String, Int>()
                s.casillas.values.forEach { c ->
                    ln += c.ln; tot += c.total; nul += c.nulos; nr += c.noReg
                    c.partidos.forEach { (p, v) -> pm[p] = (pm[p] ?: 0) + v }
                }
                secs[sec] = s.copy(ln = ln, total = tot, nulos = nul, noReg = nr, partidos = pm)
            }
        }
    }

    return ImportHistResult(datos, n, errores.take(20))
}

fun mezclaHistorico(
    base: Map<String, Map<String, HistoricoSeccion>>,
    nuevo: Map<String, Map<String, HistoricoSeccion>>
): Map<String, Map<String, HistoricoSeccion>> {
    val r = base.toMutableMap()
    nuevo.forEach { (a, secs) ->
        r[a] = (r[a] ?: emptyMap()) + secs
    }
    return r
}

// ── Jornada y Alertas ──
fun esUrgente(i: Incidencia): Boolean = !i.resuelta && (i.urgencia == "alta" || i.urgencia == "critica")

fun abreJornada(j: Jornada, ts: String): Jornada = Jornada(
    presente = j.presente ?: ts,
    instalada = j.instalada ?: ts,
    abierta = j.abierta ?: ts
)

fun etapaDe(c: Casilla): EtapaInfo {
    val j = c.jornada
    val abierta = j.abierta != null || c.ultimoEn != null
    val instalada = j.instalada != null || abierta
    val presente = j.presente != null || instalada
    return when {
        c.cerrada && c.acta != null -> EtapaInfo(5, "Acta capturada", "verde")
        c.cerrada -> EtapaInfo(4, "Cerrada", "verde")
        abierta -> EtapaInfo(3, "Votación abierta", "verde")
        instalada -> EtapaInfo(2, "Instalada", "azul")
        presente -> EtapaInfo(1, "Presente", "azul")
        else -> EtapaInfo(0, "Sin reporte", "gris")
    }
}

fun evaluaAlerta(c: Casilla, ahoraMs: Long, cfg: JornadaConfig, forzar: Boolean = false): AlertaInfo {
    val urg = c.incidencias.filter { esUrgente(it) }
    if (urg.isNotEmpty()) {
        val crit = urg.any { it.urgencia == "critica" }
        return AlertaInfo(
            nivel = "alerta",
            codigo = if (crit) "inc_critica" else "inc_alta",
            texto = if (crit) "Incidencia crítica sin resolver" else "Incidencia urgente sin resolver"
        )
    }
    val activo = forzar || cfg.fecha.isBlank() || cfg.fecha == fechaLocal(ahoraMs)
    if (!activo) return AlertaInfo()
    val cal = Calendar.getInstance().apply { timeInMillis = ahoraMs }
    val minDia = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    val ini = aMinutos(cfg.inicio)
    val fin = aMinutos(cfg.cierre)
    val et = etapaDe(c)

    if (c.cerrada) {
        val cierreMs = parseIsoMillis(c.cierreEn)
        if (c.acta == null && cierreMs != null) {
            val m = (ahoraMs - cierreMs) / 60_000.0
            if (m >= 60.0) return AlertaInfo("aviso", "acta_pendiente", "Acta pendiente desde hace ${duracion(m)}")
        }
        return AlertaInfo()
    }
    if (minDia < ini) return AlertaInfo()
    if (minDia >= fin + 30) return AlertaInfo("aviso", "hora_cierre", "Pasó la hora de cierre y la casilla sigue abierta")
    if (et.n < 2 && minDia >= ini + 30) {
        return AlertaInfo(
            "alerta",
            "sin_instalar",
            if (et.n == 0) "Sin reporte de llegada ni instalación" else "Sin reporte de instalación"
        )
    }
    if (et.n == 2 && minDia >= ini + 60) return AlertaInfo("aviso", "sin_abrir", "Instalada, pero sin abrir la votación")
    if (et.n == 3) {
        val ref = c.ultimoEn ?: c.jornada.abierta
        val refMs = parseIsoMillis(ref)
        if (refMs != null) {
            val m = (ahoraMs - refMs) / 60_000.0
            if (m > cfg.alertaHoras * 60.0) return AlertaInfo("aviso", "sin_reporte", "Sin votos registrados desde hace ${duracion(m)}")
        }
    }
    return AlertaInfo()
}

fun ordenAlerta(a: AlertaInfo): Int = when (a.nivel) {
    "alerta" -> 0
    "aviso" -> 1
    else -> 2
}

// ── Acta y Conteo Rápido ──
fun enteroActa(x: String): Int? {
    val s = x.trim()
    if (s.isEmpty()) return 0
    return if (Regex("^\\d+$").matches(s)) s.toIntOrNull() else null
}

data class LimpiaActaResult(val acta: ActaOficial?, val malos: List<String>)

fun limpiaActa(
    partidosRaw: Map<String, String>,
    nulosRaw: String,
    noRegRaw: String,
    cols: List<String>
): LimpiaActaResult {
    val malos = mutableListOf<String>()
    val partidos = mutableMapOf<String, Int>()
    for (c in cols) {
        val v = enteroActa(partidosRaw[c] ?: "")
        if (v == null) malos.add(c) else partidos[c] = v
    }
    val nulos = enteroActa(nulosRaw)
    val noReg = enteroActa(noRegRaw)
    if (nulos == null) malos.add("Nulos")
    if (noReg == null) malos.add("No registrados")
    if (malos.isNotEmpty() || nulos == null || noReg == null) return LimpiaActaResult(null, malos)
    val total = partidos.values.sum() + nulos + noReg
    return LimpiaActaResult(
        ActaOficial(partidos = partidos, nulos = nulos, noReg = noReg, total = total),
        emptyList()
    )
}

fun validaActa(a: ActaOficial, padron: Int, votaronCount: Int): List<String> {
    val av = mutableListOf<String>()
    if (a.total == 0) av.add("El acta suma 0 votos. Confirma que no falta capturar nada.")
    if (padron > 0 && a.total > padron) av.add("El acta suma ${a.total} votos y el padrón de la casilla tiene $padron.")
    if (votaronCount > 0 && a.total != votaronCount) av.add("El acta suma ${a.total}, pero en la app están marcados $votaronCount electores como votantes.")
    return av
}

fun conteoRapido(
    items: List<Casilla>,
    propios: List<String>,
    cols: List<String>,
    unir: Boolean = true
): ConteoRapidoResult {
    val grupos = gruposDe(cols, unir)
    val columnas = cols.associateWith { 0 }.toMutableMap()

    fun fila(clave: String, etiqueta: String, lista: List<Casilla>): ConteoRapidoFila {
        val con = lista.filter { it.acta != null }
        val p = mutableMapOf<String, Int>()
        con.forEach { cas ->
            cas.acta?.partidos?.forEach { (k, v) -> p[k] = (p[k] ?: 0) + v }
        }
        val a = analiza(p, propios, grupos)
        return ConteoRapidoFila(
            clave = clave,
            etiqueta = etiqueta,
            casillas = lista.size,
            conActa = con.size,
            votos = con.sumOf { it.acta?.total ?: 0 },
            propios = a.propios,
            pPropios = a.pPropios,
            ganador = a.ganador?.etq ?: "",
            margen = a.margen,
            clase = a.clase
        )
    }

    var votos = 0; var nulos = 0; var noReg = 0; var conActa = 0; var padronConActa = 0
    val todos = mutableMapOf<String, Int>()
    for (i in items) {
        val act = i.acta ?: continue
        conActa++
        votos += act.total
        nulos += act.nulos
        noReg += act.noReg
        padronConActa += i.padron.size
        act.partidos.forEach { (k, v) ->
            columnas[k] = (columnas[k] ?: 0) + v
            todos[k] = (todos[k] ?: 0) + v
        }
    }

    val porSec = items.groupBy { "${it.municipioId}|${it.seccion}" }
        .map { (k, l) ->
            val first = l.first()
            fila(k, (if (first.municipio.isNotBlank()) "${first.municipio} · " else "") + "Sección ${first.seccion}", l)
        }
        .sortedBy { it.etiqueta }

    val porMun = items.groupBy { it.municipioId }
        .map { (k, l) -> fila(k, l.first().municipio, l) }
        .sortedBy { it.etiqueta }

    return ConteoRapidoResult(
        casillas = items.size,
        conActa = conActa,
        pctActas = if (items.isNotEmpty()) conActa * 100.0 / items.size else 0.0,
        votos = votos,
        nulos = nulos,
        noReg = noReg,
        padronConActa = padronConActa,
        columnas = columnas,
        analisis = analiza(todos, propios, grupos),
        porSeccion = porSec,
        porMunicipio = porMun
    )
}

// ── Exportadores CSV ──
fun csvConcentrado(items: List<Casilla>, cols: List<String>): String {
    val sb = StringBuilder()
    val cab = listOf("Municipio", "Sección", "Casilla", "Zona") + cols +
        listOf("No registrados", "Nulos", "Total", "Lista nominal", "Participación", "Capturada", "Firma SHA-256")
    sb.appendLine(cab.joinToString(",") { csvCelda(it) })
    val tot = mutableMapOf<String, Int>()
    var tNul = 0; var tNr = 0; var tAll = 0; var tLn = 0
    for (i in items) {
        val a = i.acta
        if (a != null) {
            cols.forEach { c -> tot[c] = (tot[c] ?: 0) + (a.partidos[c] ?: 0) }
            tNul += a.nulos; tNr += a.noReg; tAll += a.total; tLn += i.padron.size
        }
        val row = listOf<Any>(
            i.municipio, i.seccion, i.casilla, i.zona
        ) + cols.map { c -> if (a != null) (a.partidos[c] ?: 0) else "" } + listOf(
            a?.noReg ?: "",
            a?.nulos ?: "",
            a?.total ?: "",
            if (i.padron.isNotEmpty()) i.padron.size else "",
            if (a != null && i.padron.isNotEmpty()) String.format(Locale.US, "%.1f%%", a.total * 100.0 / i.padron.size) else "",
            if (a != null) fmtFecha(a.ts) else "Sin acta",
            a?.hash ?: ""
        )
        sb.appendLine(row.joinToString(",") { csvCelda(it) })
    }
    val totRow = listOf<Any>("TOTAL", "", "", "") + cols.map { tot[it] ?: 0 } + listOf(
        tNr, tNul, tAll, tLn,
        if (tLn > 0) String.format(Locale.US, "%.1f%%", tAll * 100.0 / tLn) else "",
        "", ""
    )
    sb.appendLine(totRow.joinToString(",") { csvCelda(it) })
    return sb.toString()
}

fun csvGeneral(lista: List<Casilla>, etiqueta: String): String {
    val n = lista.sumOf { votaron(it) }
    val tot = PARTIDOS.associate { p -> p.id to lista.sumOf { votosDe(it)[p.id] ?: 0 } }
    val sb = StringBuilder()
    sb.appendLine("REPORTE GENERAL,${csvCelda(etiqueta)}")
    sb.appendLine("Generado,${fmtFecha(formatIsoUtc(System.currentTimeMillis()))}")
    sb.appendLine("Casillas,${lista.size}")
    sb.appendLine("Votos,$n\n")
    sb.appendLine("Partido,Votos,Porcentaje")
    PARTIDOS.sortedByDescending { tot[it.id] ?: 0 }.forEach { p ->
        val v = tot[p.id] ?: 0
        val pct = if (n > 0) String.format(Locale.US, "%.1f%%", v * 100.0 / n) else "0.0%"
        sb.appendLine("${p.id},$v,$pct")
    }
    sb.appendLine("\nMunicipio,Sección,Casilla,Zona,Estado,Padrón,Votaron,Participación,${PARTIDOS.joinToString(",") { it.id }}")
    lista.forEach { c ->
        val v = votosDe(c)
        sb.appendLine(
            "${csvCelda(c.municipio)},${c.seccion},${c.casilla},${csvCelda(c.zona)}," +
                "${if (c.cerrada) "Cerrada" else "Abierta"},${c.padron.size},${votaron(c)}," +
                "${String.format(Locale.US, "%.1f%%", pctDe(c))},${PARTIDOS.joinToString(",") { (v[it.id] ?: 0).toString() }}"
        )
    }
    return sb.toString()
}

fun csvCasilla(c: Casilla): String {
    val v = votosDe(c)
    val n = votaron(c)
    val sb = StringBuilder()
    sb.appendLine("REPORTE DE CASILLA")
    sb.appendLine("Casilla,${csvCelda(c.nombre)}")
    sb.appendLine("Municipio,${csvCelda(c.municipio)}")
    sb.appendLine("Zona,${csvCelda(c.zona)}")
    sb.appendLine("Estado,${if (c.cerrada) "Cerrada" else "Abierta"}")
    sb.appendLine("Generado,${fmtFecha(formatIsoUtc(System.currentTimeMillis()))}\n")
    sb.appendLine("Partido,Votos,Porcentaje")
    PARTIDOS.sortedByDescending { v[it.id] ?: 0 }.forEach { p ->
        val vp = v[p.id] ?: 0
        val pct = if (n > 0) String.format(Locale.US, "%.1f%%", vp * 100.0 / n) else "0.0%"
        sb.appendLine("${p.id},$vp,$pct")
    }
    val j = c.jornada
    if (j.presente != null || j.instalada != null || j.abierta != null) {
        sb.appendLine("\nETAPAS DE LA JORNADA")
        sb.appendLine("Etapa,Hora")
        j.presente?.let { sb.appendLine("Presente,${fmtFecha(it)}") }
        j.instalada?.let { sb.appendLine("Instalada,${fmtFecha(it)}") }
        j.abierta?.let { sb.appendLine("Votación abierta,${fmtFecha(it)}") }
    }
    c.acta?.let { a ->
        sb.appendLine("\nACTA OFICIAL (versión ${a.version})")
        sb.appendLine("Columna,Votos")
        a.partidos.forEach { (k, vp) -> sb.appendLine("${csvCelda(k)},$vp") }
        sb.appendLine("No registrados,${a.noReg}")
        sb.appendLine("Nulos,${a.nulos}")
        sb.appendLine("Total,${a.total}")
        sb.appendLine("Capturada por,${csvCelda(a.por)}")
        sb.appendLine("Fecha,${fmtFecha(a.ts)}")
        sb.appendLine("Firma SHA-256,${a.hash}")
    }
    if (c.incidencias.isNotEmpty()) {
        sb.appendLine("\nINCIDENCIAS")
        sb.appendLine("Fecha,Tipo,Urgencia,Detalle,Reportó,Estado")
        c.incidencias.forEach { i ->
            sb.appendLine("${fmtFecha(i.ts)},${csvCelda(i.tipo)},${i.urgencia},${csvCelda(i.texto)},${csvCelda(i.por)},${if (i.resuelta) "Resuelta" else "Abierta"}")
        }
    }
    sb.appendLine("\nPARTICIPACIÓN (sin indicar por quién votó)")
    sb.appendLine("Nombre,Folio,Votó,Hora")
    c.padron.forEach { p ->
        sb.appendLine("${csvCelda(p.nombre)},${csvCelda(p.folio)},${if (p.votoEmitido) "Sí" else "No"},${if (p.ts != null) fmtFecha(p.ts) else ""}")
    }
    return sb.toString()
}

fun actaTxtCasilla(c: Casilla): String {
    val v = votosDe(c)
    val sb = StringBuilder()
    sb.appendLine("ACTA DE CIERRE · ${c.nombre}")
    sb.appendLine("Municipio: ${c.municipio} · Zona: ${c.zona}")
    sb.appendLine("Cerrada: ${fmtFecha(c.cierreEn)}")
    sb.appendLine("Padrón: ${c.padron.size} · Votaron: ${votaron(c)} (${String.format(Locale.US, "%.1f%%", pctDe(c))})\n")
    PARTIDOS.forEach { p -> sb.appendLine("${p.id}: ${v[p.id] ?: 0}") }
    sb.append("\nFirma SHA-256: ${c.firma ?: ""}")
    return sb.toString()
}
