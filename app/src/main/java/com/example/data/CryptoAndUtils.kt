package com.example.data

import android.net.Uri
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.Normalizer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val secureRandom = SecureRandom()
private val localeEsMx = Locale.forLanguageTag("es-MX")

fun sha256(msg: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest(msg.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

fun hashPin(usuario: String, pin: String): String =
    sha256("${usuario.lowercase(Locale.ROOT)}:$pin:VC27")

fun pinAleatorio(): String =
    (secureRandom.nextInt(900000) + 100000).toString()

fun uid(): String {
    val t = System.currentTimeMillis().toString(36)
    val r = (secureRandom.nextInt(Int.MAX_VALUE)).toString(36).take(5)
    return t + r
}

fun sinAcentos(t: String?): String {
    if (t.isNullOrEmpty()) return ""
    val normalized = Normalizer.normalize(t, Normalizer.Form.NFD)
    return normalized.replace(Regex("[\\u0300-\\u036f]"), "")
}

fun norm(t: String?): String = sinAcentos(t).lowercase(Locale.ROOT)

fun claveCol(t: String?): String =
    sinAcentos(t).lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')

fun slug(t: String): String = norm(t).replace(Regex("[^a-z0-9]"), "")

fun limpioArchivo(t: String): String =
    sinAcentos(t).replace(Regex("[^a-zA-Z0-9]+"), "_").take(40)

fun formatIsoUtc(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date(millis))
}

fun parseIsoMillis(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX"
    )
    for (p in patterns) {
        try {
            val sdf = SimpleDateFormat(p, Locale.US)
            if (p.endsWith("'Z'")) sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.parse(iso)?.time
        } catch (_: Exception) {
        }
    }
    return null
}

fun fmtFecha(iso: String?): String {
    val ms = parseIsoMillis(iso) ?: return ""
    return SimpleDateFormat("dd/MM/yy HH:mm", localeEsMx).format(Date(ms))
}

fun fmtHora(iso: String?): String {
    val ms = parseIsoMillis(iso) ?: return ""
    return SimpleDateFormat("HH:mm", localeEsMx).format(Date(ms))
}

fun fechaLocal(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date(millis))
}

fun duracion(minVal: Double): String {
    val m = max(0, minVal.roundToInt())
    return if (m < 60) "$m min" else "${m / 60} h" + if (m % 60 != 0) " ${m % 60} min" else ""
}

fun nf(n: Number?): String =
    NumberFormat.getIntegerInstance(localeEsMx).format((n?.toDouble() ?: 0.0).roundToInt())

fun pct1(x: Double?): String {
    val v = (((x ?: 0.0) * 10.0).roundToInt()) / 10.0
    val formatted = if (v % 1.0 == 0.0) String.format(localeEsMx, "%.0f", v) else String.format(localeEsMx, "%.1f", v)
    return "$formatted%"
}

fun signo(x: Double): String {
    val prefix = when {
        x > 0.049 -> "+"
        x < -0.049 -> "−"
        else -> ""
    }
    val absV = abs((x * 10.0).roundToInt()) / 10.0
    val numStr = if (absV % 1.0 == 0.0) String.format(localeEsMx, "%.0f", absV) else String.format(localeEsMx, "%.1f", absV)
    return "$prefix$numStr"
}

fun csvCelda(v: Any?): String = "\"" + (v?.toString() ?: "").replace("\"", "\"\"") + "\""

fun telNacional(t: String?): String? {
    var d = (t ?: "").replace(Regex("\\D"), "")
    if (d.length == 13 && (d.startsWith("044") || d.startsWith("045"))) d = d.substring(3)
    else if (d.length == 13 && d.startsWith("521")) d = d.substring(3)
    else if (d.length == 12 && d.startsWith("52")) d = d.substring(2)
    return if (d.length == 10) d else null
}

fun formatoTel(t: String?): String {
    val n = telNacional(t) ?: return t ?: ""
    return "${n.substring(0, 3)} ${n.substring(3, 6)} ${n.substring(6)}"
}

fun telHref(t: String?): String? = telNacional(t)?.let { "tel:+52$it" }

fun waHref(t: String?, texto: String = ""): String? {
    val n = telNacional(t) ?: return null
    val base = "https://wa.me/52$n"
    return if (texto.isNotBlank()) "$base?text=${Uri.encode(texto)}" else base
}

fun waTexto(texto: String): String = "https://wa.me/?text=${Uri.encode(texto)}"

fun coordValida(lat: Double, lng: Double): Boolean =
    lat.isFinite() && lng.isFinite() && abs(lat) <= 90.0 && abs(lng) <= 180.0 && !(lat == 0.0 && lng == 0.0)

fun enChihuahua(p: LatLng): Boolean =
    p.lat in 25.5..32.0 && p.lng in -109.2..-103.2

fun parseCoord(txt: String?): LatLng? {
    if (txt.isNullOrBlank()) return null
    val safe = txt.replace(Regex("%(?![0-9a-fA-F]{2})"), "%25")
    val t = try {
        Uri.decode(safe).trim()
    } catch (_: Exception) {
        txt.trim()
    }
    if (t.isEmpty()) return null
    val n = "(-?\\d{1,3}(?:\\.\\d+)?)"
    val pruebas = listOf(
        Regex("@$n,$n"),
        Regex("!3d$n!4d$n"),
        Regex("[?&](?:q|ll|query|destination|center|daddr)=$n[,+ ]+\\s*$n")
    )
    for (re in pruebas) {
        val m = re.find(t)
        if (m != null) {
            val lat = m.groupValues[1].toDoubleOrNull()
            val lng = m.groupValues[2].toDoubleOrNull()
            if (lat != null && lng != null && coordValida(lat, lng)) return LatLng(lat, lng)
        }
    }
    val h = Regex("^$n\\s*°?\\s*([NS])?\\s*[,; ]\\s*$n\\s*°?\\s*([EOW])?$", RegexOption.IGNORE_CASE).find(t)
    if (h != null) {
        var lat = h.groupValues[1].toDoubleOrNull() ?: return null
        var lng = h.groupValues[3].toDoubleOrNull() ?: return null
        val ns = h.groupValues[2].uppercase(Locale.ROOT)
        val ew = h.groupValues[4].uppercase(Locale.ROOT)
        if (ns == "S") lat = -abs(lat)
        if (ew == "O" || ew == "W") lng = -abs(lng)
        else if (ew.isEmpty() && lng > 0 && lng >= 90 && lat > 0 && lat < 40) lng = -lng
        return if (coordValida(lat, lng)) LatLng(lat, lng) else null
    }
    return null
}

fun lugarTexto(c: Casilla): String {
    val nom = c.ubicacion.ifBlank { c.nombre.split(" · ").getOrNull(1) ?: "" }
    return listOf(nom, c.municipio, "Chihuahua", "México").filter { it.isNotBlank() }.joinToString(", ")
}

fun mapsHref(c: Casilla): String {
    val lat = c.lat
    val lng = c.lng
    if (lat != null && lng != null && coordValida(lat, lng)) {
        return "https://www.google.com/maps/dir/?api=1&destination=${String.format(Locale.US, "%.6f", lat)},${String.format(Locale.US, "%.6f", lng)}&travelmode=driving"
    }
    return "https://www.google.com/maps/search/?api=1&query=${Uri.encode(lugarTexto(c))}"
}

fun mapsPunto(lat: Double, lng: Double): String =
    "https://www.google.com/maps/search/?api=1&query=${String.format(Locale.US, "%.6f", lat)},${String.format(Locale.US, "%.6f", lng)}"

fun mensajeIncidencia(
    casillaNombre: String,
    municipio: String,
    zona: String,
    tipo: String,
    urgencia: String,
    texto: String,
    por: String,
    ts: String,
    mapa: String
): String {
    val u = when (urgencia) {
        "critica" -> "CRÍTICA"
        "alta" -> "ALTA"
        else -> "NORMAL"
    }
    return listOf(
        "INCIDENCIA $u",
        "Casilla $casillaNombre · $municipio · Zona $zona",
        "Tipo: $tipo",
        texto,
        "Reportó: $por (${fmtFecha(ts)})",
        if (mapa.isNotBlank()) "Ubicación: $mapa" else ""
    ).filter { it.isNotBlank() }.joinToString("\n")
}

fun votosDe(c: Casilla): Map<String, Int> {
    val v = emptyVotos().toMutableMap()
    c.votos.forEach { (k, count) -> v[k] = count }
    c.padron.forEach { p -> if (!p.voto.isNullOrBlank()) v[p.voto] = (v[p.voto] ?: 0) + 1 }
    return v
}

fun votaron(c: Casilla): Int =
    if (c.padron.isNotEmpty()) c.padron.count { it.votoEmitido } else c.votaronDoc

fun pctDe(c: Casilla): Double {
    val total = if (c.padron.isNotEmpty()) c.padron.size else c.empadronadosDoc
    return if (total > 0) votaron(c) * 100.0 / total else 0.0
}

fun corto(c: Casilla): String = c.nombre.split(" · ").getOrNull(1) ?: c.nombre

fun resumenTexto(lista: List<Casilla>, etiqueta: String): String {
    val pad = lista.sumOf { it.padron.size }
    val vot = lista.sumOf { votaron(it) }
    val ab = lista.count { !it.cerrada }
    val totals = PARTIDOS.map { p -> p.id to lista.sumOf { votosDe(it)[p.id] ?: 0 } }
        .sortedByDescending { it.second }
        .filter { it.second > 0 }
        .joinToString(" · ") { "${it.first} ${it.second}" }
    val pct = if (pad > 0) (vot * 100.0 / pad).roundToInt() else 0
    return buildString {
        appendLine("VotoControl. $etiqueta")
        appendLine("Participación: $pct% ($vot de $pad)")
        appendLine("Casillas: $ab abiertas, ${lista.size - ab} cerradas")
        if (totals.isNotEmpty()) appendLine(totals)
        append("Corte: ${fmtFecha(formatIsoUtc(System.currentTimeMillis()))}")
    }
}

fun aMinutos(hm: String?): Int {
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(hm?.trim() ?: "") ?: return 0
    val h = min(23, m.groupValues[1].toIntOrNull() ?: 0)
    val min = min(59, m.groupValues[2].toIntOrNull() ?: 0)
    return h * 60 + min
}

fun esHoraValida(hm: String): Boolean = Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(hm.trim())
fun horaDelDia(iso: String?): Int? {
    val ms = parseIsoMillis(iso) ?: return null
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    return cal.get(java.util.Calendar.HOUR_OF_DAY)
}
