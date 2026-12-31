package com.example.data

import androidx.compose.ui.graphics.Color

enum class Rol(
    val id: String,
    val firestoreId: String,
    val label: String,
    val shortLabel: String,
    val color: Color,
    val needsCasillas: Boolean
) {
    ADMIN("admin", "ADMIN", "Administrador", "Admin", Color(0xFF7C3AED), false),
    MPIO("coord_municipio", "COORD_MUNICIPIO", "Coord. de Municipio", "C. Mpio", Color(0xFFBE185D), false),
    ZONA("coordinador", "COORDINADOR", "Coord. de Zona", "C. Zona", Color(0xFF0F766E), true),
    TITULAR("titular", "TITULAR", "Titular de casilla", "Titular", Color(0xFF1D4ED8), true),
    CAPT("capturista", "CAPTURISTA", "Capturista", "Capturista", Color(0xFFB45309), true),
    SUP("supervisor", "SUPERVISOR", "Supervisor", "Supervisor", Color(0xFF475569), true);

    companion object {
        fun fromId(id: String?): Rol {
            if (id.isNullOrBlank()) return SUP
            return entries.firstOrNull {
                it.firestoreId.equals(id, ignoreCase = true) || it.id.equals(id, ignoreCase = true)
            } ?: SUP
        }
    }
}

enum class SyncStatus(val label: String) {
    SINCRONIZADO("Sincronizado"),
    PENDIENTE("Pendiente de subir"),
    SIN_CONEXION("Sin conexión")
}

enum class SetupStatus {
    CARGANDO,
    NO_CONFIGURADO,
    PRIMER_USO,
    LISTO
}

data class PartidoDef(val id: String, val color: Color)

val PARTIDOS = listOf(
    PartidoDef("PAN", Color(0xFF0A4FA0)),
    PartidoDef("PRI", Color(0xFFC8102E)),
    PartidoDef("PT", Color(0xFFCC0000)),
    PartidoDef("PVEM", Color(0xFF2E7D32)),
    PartidoDef("MC", Color(0xFFFF6600)),
    PartidoDef("MORENA", Color(0xFF8B0000)),
    PartidoDef("UDC", Color(0xFF6A0DAD)),
    PartidoDef("NULO", Color(0xFF607D8B))
)

fun emptyVotos(): Map<String, Int> = PARTIDOS.associate { it.id to 0 }

data class Elector(
    val id: String,
    val nombre: String,
    val folio: String,
    val votoEmitido: Boolean = false,
    val voto: String? = null,
    val ts: String? = null,
    val por: String? = null
)

data class Jornada(
    val presente: String? = null,
    val instalada: String? = null,
    val abierta: String? = null
)

data class Incidencia(
    val id: String,
    val ts: String,
    val tipo: String,
    val texto: String,
    val por: String,
    val resuelta: Boolean = false,
    val urgencia: String = "normal", // normal, alta, critica
    val foto: String? = null,
    val fotoHash: String? = null
)

data class ActaOficial(
    val version: Int = 1,
    val partidos: Map<String, Int> = emptyMap(),
    val nulos: Int = 0,
    val noReg: Int = 0,
    val total: Int = 0,
    val por: String = "",
    val ts: String = "",
    val hash: String = "",
    val foto: String? = null,
    val fotoHash: String? = null,
    val nota: String = "",
    val porId: String = ""
)

data class Casilla(
    val id: Long,
    val seccion: String,
    val casilla: String,
    val zona: String,
    val municipioId: String,
    val municipio: String,
    val nombre: String,
    val ubicacion: String,
    val cerrada: Boolean = false,
    val cierreEn: String? = null,
    val firma: String? = null,
    val votos: Map<String, Int> = emptyVotos(),
    val padron: List<Elector> = emptyList(),
    val jornada: Jornada = Jornada(),
    val ultimoEn: String? = null,
    val acta: ActaOficial? = null,
    val actas: List<ActaOficial> = emptyList(),
    val incidencias: List<Incidencia> = emptyList(),
    val lat: Double? = null,
    val lng: Double? = null,
    val titularId: String? = null,
    val ultimoHash: String = SeedData.GENESIS,
    val votaronDoc: Int = 0,
    val empadronadosDoc: Int = 0
)

data class Usuario(
    val id: String,
    val nombre: String,
    val usuario: String,
    val hash: String,
    val rol: Rol,
    val casillas: List<Long> = emptyList(),
    val municipioId: String? = null,
    val activo: Boolean = true,
    val telefono: String = "",
    val creadoEn: String? = null
)

data class Municipio(
    val id: String,
    val nombre: String
)

data class BitacoraEntry(
    val id: String,
    val casillaId: Long,
    val ts: String,
    val usuario: String,
    val nombre: String,
    val accion: String,
    val detalle: String,
    val prev: String,
    val hash: String,
    val usuarioId: String = ""
)

data class MetaConfig(
    val propios: List<String> = emptyList(),
    val pctObj: Double = 45.0,
    val partEsp: Double? = null,
    val sumarCoaliciones: Boolean = true
)

data class JornadaConfig(
    val inicio: String = "08:00",
    val cierre: String = "18:00",
    val alertaHoras: Int = 2,
    val fecha: String = ""
)

data class JuridicoConfig(
    val nombre: String = "",
    val telefono: String = ""
)

val COLUMNAS_ACTA_DEFAULT = listOf("PAN", "PRI", "PT", "PVEM", "MC", "MORENA", "UDC")

data class AppConfig(
    val secreto: Boolean = true,
    val meta: MetaConfig = MetaConfig(),
    val jornada: JornadaConfig = JornadaConfig(),
    val juridico: JuridicoConfig = JuridicoConfig(),
    val columnasActa: List<String> = COLUMNAS_ACTA_DEFAULT,
    val simulacro: Boolean = true
)

data class HistoricoCasilla(
    val ln: Int = 0,
    val total: Int = 0,
    val nulos: Int = 0,
    val noReg: Int = 0,
    val partidos: Map<String, Int> = emptyMap()
)

data class HistoricoSeccion(
    val ln: Int = 0,
    val total: Int = 0,
    val nulos: Int = 0,
    val noReg: Int = 0,
    val partidos: Map<String, Int> = emptyMap(),
    val casillas: Map<String, HistoricoCasilla> = emptyMap()
)

data class AppState(
    val casillas: List<Casilla> = emptyList(),
    val usuarios: List<Usuario> = emptyList(),
    val municipios: List<Municipio> = emptyList(),
    val bitacora: List<BitacoraEntry> = emptyList(),
    val config: AppConfig = AppConfig(),
    val historico: Map<String, Map<String, HistoricoSeccion>> = emptyMap(),
    val metas: Map<String, Int> = emptyMap(),
    val simulacro: Boolean = false,
    val simInicio: Long? = null
)

data class UiPrefs(
    val oscuro: Boolean = false,
    val texto: Int = 0, // 0=Normal, 1=Grande, 2=Muy grande
    val contraste: Boolean = false
)

data class AlertaInfo(
    val nivel: String = "ok", // ok, aviso, alerta
    val codigo: String = "",
    val texto: String = ""
)

data class EtapaInfo(
    val n: Int,
    val texto: String,
    val tono: String // verde, azul, gris
)

data class EtapaDef(
    val id: String,
    val texto: String,
    val accion: String
)

data class CredencialItem(
    val usuario: String,
    val nombre: String,
    val rol: Rol,
    val pin: String
)

data class RecentVote(
    val partido: String,
    val expMs: Long
)

data class LatLng(
    val lat: Double,
    val lng: Double
)

data class MetaSeccionResult(
    val meta: Int?,
    val auto: Int?,
    val manual: Boolean,
    val ln: Int?,
    val part: Double?,
    val lnFuente: String? // app, hist, hist_parcial
)

data class BloqueGrupo(
    val id: String,
    val etq: String,
    val claves: List<String>
)

data class BloqueResult(
    val etq: String,
    val votos: Int,
    val pct: Double,
    val propio: Boolean
)

data class AnalisisResult(
    val validos: Int,
    val propios: Int,
    val pPropios: Double,
    val rival: BloqueResult?,
    val ganador: BloqueResult?,
    val margen: Double?,
    val clase: String?,
    val bloques: List<BloqueResult>
)

data class AnalisisSeccionAnio(
    val analisis: AnalisisResult,
    val ln: Int,
    val total: Int,
    val nulos: Int,
    val part: Double
)

data class TotalesAnio(
    val ln: Int,
    val total: Int,
    val nulos: Int,
    val partidos: Map<String, Int>,
    val part: Double
)

data class ConteoRapidoFila(
    val clave: String,
    val etiqueta: String,
    val casillas: Int,
    val conActa: Int,
    val votos: Int,
    val propios: Int,
    val pPropios: Double,
    val ganador: String,
    val margen: Double?,
    val clase: String?
)

data class ConteoRapidoResult(
    val casillas: Int,
    val conActa: Int,
    val pctActas: Double,
    val votos: Int,
    val nulos: Int,
    val noReg: Int,
    val padronConActa: Int,
    val columnas: Map<String, Int>,
    val analisis: AnalisisResult,
    val porSeccion: List<ConteoRapidoFila>,
    val porMunicipio: List<ConteoRapidoFila>
)
