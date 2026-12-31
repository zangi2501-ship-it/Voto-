package com.example.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }

object FirebaseSyncMappers {
    const val COL_USUARIOS = "usuarios"
    const val COL_MUNICIPIOS = "municipios"
    const val COL_CASILLAS = "casillas"
    const val COL_DIRECTORIO = "directorio"
    const val COL_DIRECTORIO_CAMPO = "directorioCampo"
    const val COL_CONFIG = "config"
    const val DOC_SETUP = "setup"
    const val DOC_AJUSTES = "ajustes"
    const val COL_HISTORICO = "historico"
    const val COL_METAS = "metas"

    const val SUB_ELECTORES = "electores"
    const val SUB_BITACORA = "bitacora"
    const val SUB_ACTAS = "actas"
    const val SUB_ACTAS_OFICIALES = "actasOficiales"
    const val SUB_FOTOS = "fotos"

    private const val SECONDARY_APP_NAME = "secondary_user_creator"

    fun ensureFirebaseInitialized(context: Context): String? {
        return try {
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                return null
            }
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized != null) {
                return null
            }
            // Fallback using generated resources from app/google-services.json
            val pkg = context.packageName
            val res = context.resources
            fun str(name: String): String? {
                val id = res.getIdentifier(name, "string", pkg)
                return if (id != 0) res.getString(id).takeIf { it.isNotBlank() } else null
            }
            val appId = str("google_app_id")
            val apiKey = str("google_api_key")
            val projectId = str("project_id")
            if (appId == null || apiKey == null || projectId == null) {
                return "No se encontraron los recursos de Firebase (google_app_id / google_api_key / project_id). Recompila con app/google-services.json."
            }
            val opts = FirebaseOptions.Builder()
                .setApplicationId(appId)
                .setApiKey(apiKey)
                .setProjectId(projectId)
                .apply {
                    str("gcm_defaultSenderId")?.let { setGcmSenderId(it) }
                    str("google_storage_bucket")?.let { setStorageBucket(it) }
                }
                .build()
            FirebaseApp.initializeApp(context, opts)
            null
        } catch (e: Exception) {
            e.localizedMessage ?: "No se pudo inicializar Firebase."
        }
    }

    fun isFirebaseAvailable(context: Context): Boolean = ensureFirebaseInitialized(context) == null

    fun authEmail(usuario: String): String =
        "${usuario.trim().lowercase(Locale.ROOT)}@votocontrol.invalid"

    fun authPassword(pin: String): String =
        "${pin.trim()}-VC27"

    fun historicoDocId(anio: String, seccion: String): String =
        "${anio.trim()}_${seccion.trim()}"

    fun getSecondaryAuth(context: Context): FirebaseAuth {
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == SECONDARY_APP_NAME }
        val app = existing ?: FirebaseApp.initializeApp(
            context,
            FirebaseApp.getInstance().options,
            SECONDARY_APP_NAME
        )
        return FirebaseAuth.getInstance(app)
    }

    fun formatError(error: Throwable, fallback: String = "Error al sincronizar con Firebase."): String {
        return when (error) {
            is FirebaseFirestoreException -> when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Permiso denegado por las reglas de seguridad de Firestore."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Sin conexión con el servidor. El cambio quedó pendiente o no pudo completarse."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Tu sesión expiró. Vuelve a iniciar sesión."
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    "No se cumplió una condición requerida en Firestore."
                FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                    "Datos inválidos para guardar en Firestore."
                else -> error.localizedMessage ?: fallback
            }
            is FirebaseAuthException -> when (error.errorCode) {
                "ERROR_INVALID_CREDENTIAL",
                "ERROR_WRONG_PASSWORD",
                "ERROR_USER_NOT_FOUND" -> "Usuario o PIN incorrecto."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "Ya existe una cuenta con ese usuario."
                "ERROR_WEAK_PASSWORD" -> "El PIN debe tener 6 dígitos."
                "ERROR_USER_DISABLED" -> "Tu cuenta está desactivada. Habla con el administrador."
                "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera un momento."
                "ERROR_INVALID_EMAIL" -> "El nombre de usuario no es válido (usa letras o números sin espacios)."
                "ERROR_REQUIRES_RECENT_LOGIN" -> "Vuelve a iniciar sesión para cambiar tu PIN."
                else -> error.localizedMessage ?: fallback
            }
            else -> error.localizedMessage ?: fallback
        }
    }

    // ── To Firestore Maps (1:1 with firestore.rules) ──

    fun usuarioToMap(
        nombre: String,
        usuario: String,
        rol: Rol,
        casillasIds: List<Long>,
        municipioId: String?,
        activo: Boolean,
        creadoEn: String,
        telefono: String
    ): Map<String, Any?> = mapOf(
        "nombre" to nombre.trim(),
        "usuario" to usuario.trim().lowercase(Locale.ROOT),
        "rol" to rol.firestoreId,
        "casillasIds" to casillasIds,
        "municipioId" to municipioId,
        "activo" to activo,
        "creadoEn" to creadoEn,
        "telefono" to telefono.trim()
    )

    /** EXACTLY the 6 keys allowed by camposContacto() in firestore.rules */
    fun contactoToMap(
        nombre: String,
        rol: Rol,
        telefono: String,
        casillasIds: List<Long>,
        municipioId: String?,
        activo: Boolean
    ): Map<String, Any?> = mapOf(
        "nombre" to nombre.trim(),
        "rol" to rol.firestoreId,
        "telefono" to telefono.trim(),
        "casillasIds" to casillasIds,
        "municipioId" to municipioId,
        "activo" to activo
    )

    fun jornadaToMap(j: Jornada): Map<String, Any?> = mapOf(
        "presente" to j.presente,
        "instalada" to j.instalada,
        "abierta" to j.abierta
    )

    fun incidenciaToMap(i: Incidencia): Map<String, Any?> = mapOf(
        "id" to i.id,
        "ts" to i.ts,
        "tipo" to i.tipo,
        "texto" to i.texto,
        "por" to i.por,
        "resuelta" to i.resuelta,
        "urgencia" to i.urgencia,
        "foto" to i.foto,
        "fotoHash" to i.fotoHash
    )

    fun actaOficialToMap(a: ActaOficial, porId: String): Map<String, Any?> = mapOf(
        "version" to a.version,
        "partidos" to a.partidos.mapValues { it.value.toLong() },
        "nulos" to a.nulos.toLong(),
        "noReg" to a.noReg.toLong(),
        "total" to a.total.toLong(),
        "por" to a.por,
        "porId" to porId,
        "ts" to a.ts,
        "hash" to a.hash,
        "foto" to a.foto,
        "fotoHash" to a.fotoHash,
        "nota" to a.nota
    )

    fun actaCierreToMap(
        id: String,
        casillaId: Long,
        cierreEn: String,
        cerradoPorUid: String,
        porNombre: String,
        votaron: Int,
        empadronados: Int,
        votos: Map<String, Int>,
        ultimoHash: String,
        firmaCierre: String
    ): Map<String, Any?> = mapOf(
        "id" to id,
        "casillaId" to casillaId,
        "cierreEn" to cierreEn,
        "cerradoPor" to cerradoPorUid,
        "porNombre" to porNombre,
        "votaron" to votaron.toLong(),
        "empadronados" to empadronados.toLong(),
        "votos" to votos.mapValues { it.value.toLong() },
        "ultimoHash" to ultimoHash,
        "firmaCierre" to firmaCierre
    )

    fun casillaToMap(c: Casilla): Map<String, Any?> {
        val incMap = linkedMapOf<String, Any?>()
        c.incidencias.forEach { inc -> incMap[inc.id] = incidenciaToMap(inc) }
        val votosLong = emptyVotos().toMutableMap().apply {
            votosDe(c).forEach { (k, v) -> this[k] = v }
        }.mapValues { it.value.toLong() }
        return mapOf(
            "id" to c.id,
            "seccion" to c.seccion,
            "casilla" to c.casilla,
            "zona" to c.zona,
            "municipioId" to c.municipioId,
            "municipio" to c.municipio,
            "nombre" to c.nombre,
            "ubicacion" to c.ubicacion,
            "titularId" to c.titularId,
            "cerrada" to c.cerrada,
            "cierreEn" to c.cierreEn,
            "firmaCierre" to c.firma,
            "votos" to votosLong,
            "votaron" to votaron(c).toLong(),
            "empadronados" to (if (c.padron.isNotEmpty()) c.padron.size else c.empadronadosDoc).toLong(),
            "ultimoHash" to c.ultimoHash,
            "ultimoEn" to c.ultimoEn,
            "jornada" to jornadaToMap(c.jornada),
            "incidencias" to incMap,
            "actaOficial" to c.acta?.let { actaOficialToMap(it, it.porId) },
            "lat" to c.lat,
            "lng" to c.lng
        )
    }

    /** VOTO SECRETO: partidoVotado is ALWAYS null */
    fun electorToCreateMap(
        id: String,
        nombre: String,
        folio: String,
        votoEmitido: Boolean,
        registradoPor: String?,
        actualizadoEn: String?
    ): Map<String, Any?> = mapOf(
        "id" to id,
        "nombre" to nombre.trim(),
        "folio" to folio.trim(),
        "votoEmitido" to votoEmitido,
        "partidoVotado" to null,
        "registradoPor" to registradoPor,
        "actualizadoEn" to actualizadoEn
    )

    fun bitacoraToMap(entry: BitacoraEntry, usuarioId: String): Map<String, Any?> = mapOf(
        "id" to entry.id,
        "casillaId" to entry.casillaId,
        "ts" to entry.ts,
        "usuario" to entry.usuario,
        "usuarioId" to usuarioId,
        "nombre" to entry.nombre,
        "accion" to entry.accion,
        "detalle" to entry.detalle,
        "prevHash" to entry.prev,
        "hash" to entry.hash
    )

    /** EXACTLY the 8 keys allowed by fotos rules */
    fun fotoToMap(
        tipo: String,
        refId: String,
        data: String,
        hash: String,
        bytes: Int,
        por: String,
        porId: String,
        en: String
    ): Map<String, Any?> = mapOf(
        "tipo" to tipo,
        "refId" to refId,
        "data" to data,
        "hash" to hash,
        "bytes" to bytes.toLong(),
        "por" to por,
        "porId" to porId,
        "en" to en
    )

    fun ajustesToMap(cfg: AppConfig, actualizadoEn: String): Map<String, Any?> = mapOf(
        "secreto" to true,
        "meta" to mapOf(
            "propios" to cfg.meta.propios,
            "pctObj" to cfg.meta.pctObj,
            "partEsp" to cfg.meta.partEsp,
            "sumarCoaliciones" to cfg.meta.sumarCoaliciones
        ),
        "jornada" to mapOf(
            "inicio" to cfg.jornada.inicio,
            "cierre" to cfg.jornada.cierre,
            "alertaHoras" to cfg.jornada.alertaHoras.toLong(),
            "fecha" to cfg.jornada.fecha
        ),
        "juridico" to mapOf(
            "nombre" to cfg.juridico.nombre,
            "telefono" to cfg.juridico.telefono
        ),
        "columnasActa" to cfg.columnasActa,
        "simulacro" to cfg.simulacro,
        "actualizadoEn" to actualizadoEn
    )

    fun historicoToMap(anio: String, seccion: String, h: HistoricoSeccion): Map<String, Any?> {
        val casMap = h.casillas.mapValues { (_, cv) ->
            mapOf(
                "ln" to cv.ln.toLong(),
                "total" to cv.total.toLong(),
                "nulos" to cv.nulos.toLong(),
                "noReg" to cv.noReg.toLong(),
                "partidos" to cv.partidos.mapValues { it.value.toLong() }
            )
        }
        return mapOf(
            "anio" to anio,
            "seccion" to seccion,
            "ln" to h.ln.toLong(),
            "total" to h.total.toLong(),
            "nulos" to h.nulos.toLong(),
            "noReg" to h.noReg.toLong(),
            "partidos" to h.partidos.mapValues { it.value.toLong() },
            "casillas" to casMap
        )
    }

    // ── From Firestore DocumentSnapshots ──

    private fun Any?.asInt(default: Int = 0): Int = (this as? Number)?.toInt() ?: default
    private fun Any?.asLong(default: Long = 0L): Long = (this as? Number)?.toLong() ?: default
    private fun Any?.asDoubleOrNull(): Double? = (this as? Number)?.toDouble()
    @Suppress("UNCHECKED_CAST")
    private fun Any?.asMap(): Map<String, Any?>? = this as? Map<String, Any?>
    private fun Any?.asIntMap(): Map<String, Int> {
        val m = this.asMap() ?: return emptyMap()
        val out = linkedMapOf<String, Int>()
        m.forEach { (k, v) -> out[k] = v.asInt(0) }
        return out
    }
    private fun Any?.asStringList(): List<String> =
        (this as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    private fun Any?.asLongList(): List<Long> =
        (this as? List<*>)?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList()

    fun usuarioFromDoc(doc: DocumentSnapshot): Usuario? {
        val data = doc.data ?: return null
        return Usuario(
            id = doc.id,
            nombre = data["nombre"] as? String ?: "",
            usuario = data["usuario"] as? String ?: "",
            hash = "",
            rol = Rol.fromId(data["rol"] as? String),
            casillas = data["casillasIds"].asLongList(),
            municipioId = data["municipioId"] as? String,
            activo = data["activo"] as? Boolean ?: true,
            telefono = data["telefono"] as? String ?: "",
            creadoEn = data["creadoEn"] as? String
        )
    }

    fun contactoFromDoc(doc: DocumentSnapshot): Usuario? {
        val data = doc.data ?: return null
        return Usuario(
            id = doc.id,
            nombre = data["nombre"] as? String ?: "",
            usuario = "",
            hash = "",
            rol = Rol.fromId(data["rol"] as? String),
            casillas = data["casillasIds"].asLongList(),
            municipioId = data["municipioId"] as? String,
            activo = data["activo"] as? Boolean ?: true,
            telefono = data["telefono"] as? String ?: ""
        )
    }

    fun municipioFromDoc(doc: DocumentSnapshot): Municipio? {
        val data = doc.data ?: return null
        return Municipio(
            id = doc.id,
            nombre = data["nombre"] as? String ?: doc.id
        )
    }

    fun actaFromMap(m: Map<String, Any?>): ActaOficial = ActaOficial(
        version = m["version"].asInt(1),
        partidos = m["partidos"].asIntMap(),
        nulos = m["nulos"].asInt(0),
        noReg = m["noReg"].asInt(0),
        total = m["total"].asInt(0),
        por = m["por"] as? String ?: "",
        ts = m["ts"] as? String ?: "",
        hash = m["hash"] as? String ?: "",
        foto = m["foto"] as? String,
        fotoHash = m["fotoHash"] as? String,
        nota = m["nota"] as? String ?: "",
        porId = m["porId"] as? String ?: ""
    )

    fun casillaFromDoc(doc: DocumentSnapshot): Casilla? {
        val data = doc.data ?: return null
        val id = data["id"]?.asLong() ?: doc.id.toLongOrNull() ?: return null
        val votes = emptyVotos().toMutableMap()
        data["votos"].asIntMap().forEach { (k, v) -> votes[k] = maxOf(0, v) }
        val jMap = data["jornada"].asMap()
        val jornada = Jornada(
            presente = jMap?.get("presente") as? String,
            instalada = jMap?.get("instalada") as? String,
            abierta = jMap?.get("abierta") as? String
        )
        val incMap = data["incidencias"].asMap()
        val incidencias = incMap?.entries?.mapNotNull { (k, v) ->
            val im = v.asMap() ?: return@mapNotNull null
            Incidencia(
                id = im["id"] as? String ?: k,
                ts = im["ts"] as? String ?: "",
                tipo = im["tipo"] as? String ?: "",
                texto = im["texto"] as? String ?: "",
                por = im["por"] as? String ?: "",
                resuelta = im["resuelta"] as? Boolean ?: false,
                urgencia = im["urgencia"] as? String ?: "normal",
                foto = im["foto"] as? String,
                fotoHash = im["fotoHash"] as? String
            )
        }?.sortedBy { it.ts } ?: emptyList()

        val acta = data["actaOficial"].asMap()?.let { actaFromMap(it) }
        return Casilla(
            id = id,
            seccion = data["seccion"] as? String ?: "",
            casilla = data["casilla"] as? String ?: "",
            zona = data["zona"] as? String ?: "",
            municipioId = data["municipioId"] as? String ?: "",
            municipio = data["municipio"] as? String ?: "",
            nombre = data["nombre"] as? String ?: "",
            ubicacion = data["ubicacion"] as? String ?: "",
            cerrada = data["cerrada"] as? Boolean ?: false,
            cierreEn = data["cierreEn"] as? String,
            firma = data["firmaCierre"] as? String,
            votos = votes,
            padron = emptyList(),
            jornada = jornada,
            ultimoEn = data["ultimoEn"] as? String,
            acta = acta,
            actas = if (acta != null) listOf(acta) else emptyList(),
            incidencias = incidencias,
            lat = data["lat"].asDoubleOrNull(),
            lng = data["lng"].asDoubleOrNull(),
            titularId = data["titularId"] as? String,
            ultimoHash = data["ultimoHash"] as? String ?: SeedData.GENESIS,
            votaronDoc = data["votaron"].asInt(0),
            empadronadosDoc = data["empadronados"].asInt(0)
        )
    }

    fun electorFromDoc(doc: DocumentSnapshot): Elector? {
        val data = doc.data ?: return null
        return Elector(
            id = doc.id,
            nombre = data["nombre"] as? String ?: "",
            folio = data["folio"] as? String ?: "",
            votoEmitido = data["votoEmitido"] as? Boolean ?: false,
            voto = null, // VOTO SECRETO: always null
            ts = data["actualizadoEn"] as? String,
            por = data["registradoPor"] as? String
        )
    }

    fun bitacoraFromDoc(doc: DocumentSnapshot, fallbackCasillaId: Long): BitacoraEntry? {
        val data = doc.data ?: return null
        return BitacoraEntry(
            id = data["id"] as? String ?: doc.id,
            casillaId = data["casillaId"]?.asLong(fallbackCasillaId) ?: fallbackCasillaId,
            ts = data["ts"] as? String ?: "",
            usuario = data["usuario"] as? String ?: "",
            nombre = data["nombre"] as? String ?: "",
            accion = data["accion"] as? String ?: "",
            detalle = data["detalle"] as? String ?: "",
            prev = data["prevHash"] as? String ?: SeedData.GENESIS,
            hash = data["hash"] as? String ?: "",
            usuarioId = data["usuarioId"] as? String ?: ""
        )
    }

    fun ajustesFromDoc(doc: DocumentSnapshot): AppConfig? {
        val data = doc.data ?: return null
        val mMap = data["meta"].asMap()
        val jMap = data["jornada"].asMap()
        val jurMap = data["juridico"].asMap()
        val cols = data["columnasActa"].asStringList().ifEmpty { COLUMNAS_ACTA_DEFAULT }
        return AppConfig(
            secreto = true,
            meta = MetaConfig(
                propios = mMap?.get("propios").asStringList(),
                pctObj = mMap?.get("pctObj").asDoubleOrNull() ?: 45.0,
                partEsp = mMap?.get("partEsp").asDoubleOrNull(),
                sumarCoaliciones = mMap?.get("sumarCoaliciones") as? Boolean ?: true
            ),
            jornada = JornadaConfig(
                inicio = jMap?.get("inicio") as? String ?: "08:00",
                cierre = jMap?.get("cierre") as? String ?: "18:00",
                alertaHoras = jMap?.get("alertaHoras").asInt(2),
                fecha = jMap?.get("fecha") as? String ?: ""
            ),
            juridico = JuridicoConfig(
                nombre = jurMap?.get("nombre") as? String ?: "",
                telefono = jurMap?.get("telefono") as? String ?: ""
            ),
            columnasActa = cols,
            simulacro = data["simulacro"] as? Boolean ?: true
        )
    }

    fun historicoFromDoc(doc: DocumentSnapshot): Triple<String, String, HistoricoSeccion>? {
        val data = doc.data ?: return null
        val parts = doc.id.split("_", limit = 2)
        val anio = (data["anio"] as? String)?.ifBlank { null } ?: parts.getOrNull(0) ?: return null
        val seccion = (data["seccion"] as? String)?.ifBlank { null } ?: parts.getOrNull(1) ?: return null
        val casRaw = data["casillas"].asMap()
        val casMap = linkedMapOf<String, HistoricoCasilla>()
        casRaw?.forEach { (ck, cv) ->
            val cm = cv.asMap() ?: return@forEach
            casMap[ck] = HistoricoCasilla(
                ln = cm["ln"].asInt(0),
                total = cm["total"].asInt(0),
                nulos = cm["nulos"].asInt(0),
                noReg = cm["noReg"].asInt(0),
                partidos = cm["partidos"].asIntMap()
            )
        }
        return Triple(
            anio,
            seccion,
            HistoricoSeccion(
                ln = data["ln"].asInt(0),
                total = data["total"].asInt(0),
                nulos = data["nulos"].asInt(0),
                noReg = data["noReg"].asInt(0),
                partidos = data["partidos"].asIntMap(),
                casillas = casMap
            )
        )
    }
}
