package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Entity(tableName = "kv_state")
data class AppStateEntity(
    @PrimaryKey val key: String,
    val json: String,
    val updatedAt: Long
)

@Dao
interface AppStateDao {
    @Query("SELECT json FROM kv_state WHERE `key` = :key LIMIT 1")
    suspend fun getJson(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: AppStateEntity)

    @Query("DELETE FROM kv_state WHERE `key` = :key")
    suspend fun delete(key: String)
}

@Database(entities = [AppStateEntity::class], version = 1, exportSchema = false)
abstract class VotoDatabase : RoomDatabase() {
    abstract fun appStateDao(): AppStateDao

    companion object {
        @Volatile
        private var INSTANCE: VotoDatabase? = null

        fun getInstance(context: Context): VotoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VotoDatabase::class.java,
                    "votocontrol.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object PhotoStore {
    private fun dir(context: Context): File = File(context.filesDir, "photos").apply { mkdirs() }

    suspend fun saveFromUri(
        context: Context,
        uri: Uri,
        key: String,
        maxSide: Int = 1600,
        quality: Int = 70
    ): Pair<File, String>? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext null

            val ratio = min(1f, maxSide.toFloat() / max(decoded.width, decoded.height))
            val scaled = if (ratio < 1f) {
                val w = max(1, (decoded.width * ratio).roundToInt())
                val h = max(1, (decoded.height * ratio).roundToInt())
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else decoded

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            scaled.recycle()
            val bytes = baos.toByteArray()

            val file = File(dir(context), "$key.jpg")
            FileOutputStream(file).use { it.write(bytes) }
            val hash = sha256(android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
            file to hash
        } catch (_: Exception) {
            null
        }
    }

    fun getFile(context: Context, key: String): File? {
        val f = File(dir(context), "$key.jpg")
        return if (f.exists()) f else null
    }

    suspend fun deleteByPrefix(context: Context, prefix: String) = withContext(Dispatchers.IO) {
        dir(context).listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) file.delete()
        }
    }

    suspend fun clearAll(context: Context) = withContext(Dispatchers.IO) {
        dir(context).listFiles()?.forEach { it.delete() }
    }

    data class CompressedPhoto(
        val file: File,
        val base64: String,
        val hash: String,
        val bytesCount: Int
    )

    suspend fun saveCompressedForSync(
        context: Context,
        uri: Uri,
        key: String,
        maxBase64Chars: Int = 590_000
    ): CompressedPhoto? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val attempts = listOf(
                1400 to 72,
                1200 to 62,
                1024 to 52,
                900 to 44,
                768 to 38,
                640 to 32,
                512 to 28
            )
            var chosenBytes: ByteArray? = null
            var chosenBase64: String? = null
            for ((maxSide, quality) in attempts) {
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    ?: return@withContext null
                val ratio = min(1f, maxSide.toFloat() / max(decoded.width, decoded.height))
                val scaled = if (ratio < 1f) {
                    val w = max(1, (decoded.width * ratio).roundToInt())
                    val h = max(1, (decoded.height * ratio).roundToInt())
                    Bitmap.createScaledBitmap(decoded, w, h, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else decoded
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                scaled.recycle()
                val bytes = baos.toByteArray()
                val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                chosenBytes = bytes
                chosenBase64 = b64
                if (b64.length < maxBase64Chars) break
            }
            val bytes = chosenBytes ?: return@withContext null
            val b64 = chosenBase64 ?: return@withContext null
            if (b64.length >= 600_000) return@withContext null

            val file = File(dir(context), "$key.jpg")
            FileOutputStream(file).use { it.write(bytes) }
            CompressedPhoto(
                file = file,
                base64 = b64,
                hash = sha256(b64),
                bytesCount = bytes.size
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveFromBase64(context: Context, key: String, base64Data: String): File? =
        withContext(Dispatchers.IO) {
            try {
                val target = File(dir(context), "$key.jpg")
                if (target.exists()) return@withContext target
                val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                FileOutputStream(target).use { it.write(bytes) }
                target
            } catch (_: Exception) {
                null
            }
        }
}

object StateJsonCodec {
    fun encode(state: AppState): String {
        val root = JSONObject()
        root.put("casillas", JSONArray().apply {
            state.casillas.forEach { c -> put(encodeCasilla(c)) }
        })
        root.put("usuarios", JSONArray().apply {
            state.usuarios.forEach { u -> put(encodeUsuario(u)) }
        })
        root.put("municipios", JSONArray().apply {
            state.municipios.forEach { m ->
                put(JSONObject().put("id", m.id).put("nombre", m.nombre))
            }
        })
        root.put("bitacora", JSONArray().apply {
            state.bitacora.forEach { b ->
                put(
                    JSONObject()
                        .put("id", b.id)
                        .put("casillaId", b.casillaId)
                        .put("ts", b.ts)
                        .put("usuario", b.usuario)
                        .put("nombre", b.nombre)
                        .put("accion", b.accion)
                        .put("detalle", b.detalle)
                        .put("prev", b.prev)
                        .put("hash", b.hash)
                )
            }
        })
        root.put("config", encodeConfig(state.config))
        root.put("historico", encodeHistorico(state.historico))
        root.put("metas", JSONObject().apply {
            state.metas.forEach { (k, v) -> put(k, v) }
        })
        root.put("simulacro", state.simulacro)
        if (state.simInicio != null) root.put("simInicio", state.simInicio)
        return root.toString()
    }

    fun decode(json: String): AppState? {
        return try {
            val root = JSONObject(json)
            if (!root.has("casillas") || !root.has("usuarios") || !root.has("bitacora")) return null
            val casArr = root.getJSONArray("casillas")
            val casillas = List(casArr.length()) { i -> decodeCasilla(casArr.getJSONObject(i)) }
            val usrArr = root.getJSONArray("usuarios")
            val usuarios = List(usrArr.length()) { i -> decodeUsuario(usrArr.getJSONObject(i)) }
            val munArr = root.optJSONArray("municipios")
            val municipios = if (munArr != null) {
                List(munArr.length()) { i ->
                    val o = munArr.getJSONObject(i)
                    Municipio(o.optString("id"), o.optString("nombre"))
                }
            } else emptyList()
            val bitArr = root.getJSONArray("bitacora")
            val bitacora = List(bitArr.length()) { i ->
                val o = bitArr.getJSONObject(i)
                BitacoraEntry(
                    id = o.optString("id"),
                    casillaId = o.optLong("casillaId"),
                    ts = o.optString("ts"),
                    usuario = o.optString("usuario"),
                    nombre = o.optString("nombre"),
                    accion = o.optString("accion"),
                    detalle = o.optString("detalle"),
                    prev = o.optString("prev"),
                    hash = o.optString("hash")
                )
            }
            val config = root.optJSONObject("config")?.let { decodeConfig(it) } ?: AppConfig()
            val historico = root.optJSONObject("historico")?.let { decodeHistorico(it) } ?: emptyMap()
            val metasObj = root.optJSONObject("metas")
            val metas = mutableMapOf<String, Int>()
            metasObj?.keys()?.forEach { k -> metas[k] = metasObj.optInt(k, 0) }
            AppState(
                casillas = casillas,
                usuarios = usuarios,
                municipios = municipios,
                bitacora = bitacora,
                config = config,
                historico = historico,
                metas = metas,
                simulacro = root.optBoolean("simulacro", false),
                simInicio = if (root.has("simInicio") && !root.isNull("simInicio")) root.getLong("simInicio") else null
            )
        } catch (_: Exception) {
            null
        }
    }

    fun decodeHistoricoJson(json: String): Map<String, Map<String, HistoricoSeccion>> {
        return try {
            decodeHistorico(JSONObject(json))
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun encodeIntMap(map: Map<String, Int>): JSONObject =
        JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }

    private fun decodeIntMap(obj: JSONObject?): Map<String, Int> {
        if (obj == null) return emptyMap()
        val m = linkedMapOf<String, Int>()
        obj.keys().forEach { k -> m[k] = obj.optInt(k, 0) }
        return m
    }

    private fun encodeActa(a: ActaOficial): JSONObject = JSONObject()
        .put("version", a.version)
        .put("partidos", encodeIntMap(a.partidos))
        .put("nulos", a.nulos)
        .put("noReg", a.noReg)
        .put("total", a.total)
        .put("por", a.por)
        .put("ts", a.ts)
        .put("hash", a.hash)
        .put("foto", a.foto ?: JSONObject.NULL)
        .put("fotoHash", a.fotoHash ?: JSONObject.NULL)
        .put("nota", a.nota)

    private fun decodeActa(o: JSONObject): ActaOficial = ActaOficial(
        version = o.optInt("version", 1),
        partidos = decodeIntMap(o.optJSONObject("partidos")),
        nulos = o.optInt("nulos", 0),
        noReg = o.optInt("noReg", 0),
        total = o.optInt("total", 0),
        por = o.optString("por"),
        ts = o.optString("ts"),
        hash = o.optString("hash"),
        foto = o.optString("foto").takeIf { it.isNotEmpty() && !o.isNull("foto") },
        fotoHash = o.optString("fotoHash").takeIf { it.isNotEmpty() && !o.isNull("fotoHash") },
        nota = o.optString("nota")
    )

    private fun encodeCasilla(c: Casilla): JSONObject = JSONObject()
        .put("id", c.id)
        .put("seccion", c.seccion)
        .put("casilla", c.casilla)
        .put("zona", c.zona)
        .put("municipioId", c.municipioId)
        .put("municipio", c.municipio)
        .put("nombre", c.nombre)
        .put("ubicacion", c.ubicacion)
        .put("cerrada", c.cerrada)
        .put("cierreEn", c.cierreEn ?: JSONObject.NULL)
        .put("firma", c.firma ?: JSONObject.NULL)
        .put("votos", encodeIntMap(c.votos))
        .put("padron", JSONArray().apply {
            c.padron.forEach { e ->
                put(
                    JSONObject()
                        .put("id", e.id)
                        .put("nombre", e.nombre)
                        .put("folio", e.folio)
                        .put("votoEmitido", e.votoEmitido)
                        .put("voto", e.voto ?: JSONObject.NULL)
                        .put("ts", e.ts ?: JSONObject.NULL)
                        .put("por", e.por ?: JSONObject.NULL)
                )
            }
        })
        .put(
            "jornada",
            JSONObject()
                .put("presente", c.jornada.presente ?: JSONObject.NULL)
                .put("instalada", c.jornada.instalada ?: JSONObject.NULL)
                .put("abierta", c.jornada.abierta ?: JSONObject.NULL)
        )
        .put("ultimoEn", c.ultimoEn ?: JSONObject.NULL)
        .put("acta", c.acta?.let { encodeActa(it) } ?: JSONObject.NULL)
        .put("actas", JSONArray().apply { c.actas.forEach { put(encodeActa(it)) } })
        .put("incidencias", JSONArray().apply {
            c.incidencias.forEach { i ->
                put(
                    JSONObject()
                        .put("id", i.id)
                        .put("ts", i.ts)
                        .put("tipo", i.tipo)
                        .put("texto", i.texto)
                        .put("por", i.por)
                        .put("resuelta", i.resuelta)
                        .put("urgencia", i.urgencia)
                        .put("foto", i.foto ?: JSONObject.NULL)
                        .put("fotoHash", i.fotoHash ?: JSONObject.NULL)
                )
            }
        })
        .put("lat", c.lat ?: JSONObject.NULL)
        .put("lng", c.lng ?: JSONObject.NULL)

    private fun decodeCasilla(o: JSONObject): Casilla {
        val padArr = o.optJSONArray("padron")
        val padron = if (padArr != null) List(padArr.length()) { i ->
            val p = padArr.getJSONObject(i)
            Elector(
                id = p.optString("id"),
                nombre = p.optString("nombre"),
                folio = p.optString("folio"),
                votoEmitido = p.optBoolean("votoEmitido", false),
                voto = p.optString("voto").takeIf { it.isNotEmpty() && !p.isNull("voto") },
                ts = p.optString("ts").takeIf { it.isNotEmpty() && !p.isNull("ts") },
                por = p.optString("por").takeIf { it.isNotEmpty() && !p.isNull("por") }
            )
        } else emptyList()

        val jObj = o.optJSONObject("jornada")
        val jornada = Jornada(
            presente = jObj?.optString("presente")?.takeIf { it.isNotEmpty() && !jObj.isNull("presente") },
            instalada = jObj?.optString("instalada")?.takeIf { it.isNotEmpty() && !jObj.isNull("instalada") },
            abierta = jObj?.optString("abierta")?.takeIf { it.isNotEmpty() && !jObj.isNull("abierta") }
        )

        val actasArr = o.optJSONArray("actas")
        val actas = if (actasArr != null) List(actasArr.length()) { i -> decodeActa(actasArr.getJSONObject(i)) } else emptyList()

        val incArr = o.optJSONArray("incidencias")
        val incs = if (incArr != null) List(incArr.length()) { i ->
            val x = incArr.getJSONObject(i)
            Incidencia(
                id = x.optString("id"),
                ts = x.optString("ts"),
                tipo = x.optString("tipo"),
                texto = x.optString("texto"),
                por = x.optString("por"),
                resuelta = x.optBoolean("resuelta", false),
                urgencia = x.optString("urgencia", "normal"),
                foto = x.optString("foto").takeIf { it.isNotEmpty() && !x.isNull("foto") },
                fotoHash = x.optString("fotoHash").takeIf { it.isNotEmpty() && !x.isNull("fotoHash") }
            )
        } else emptyList()

        val votes = emptyVotos().toMutableMap()
        decodeIntMap(o.optJSONObject("votos")).forEach { (k, v) -> votes[k] = v }

        return Casilla(
            id = o.optLong("id"),
            seccion = o.optString("seccion"),
            casilla = o.optString("casilla"),
            zona = o.optString("zona"),
            municipioId = o.optString("municipioId"),
            municipio = o.optString("municipio"),
            nombre = o.optString("nombre"),
            ubicacion = o.optString("ubicacion"),
            cerrada = o.optBoolean("cerrada", false),
            cierreEn = o.optString("cierreEn").takeIf { it.isNotEmpty() && !o.isNull("cierreEn") },
            firma = o.optString("firma").takeIf { it.isNotEmpty() && !o.isNull("firma") },
            votos = votes,
            padron = padron,
            jornada = jornada,
            ultimoEn = o.optString("ultimoEn").takeIf { it.isNotEmpty() && !o.isNull("ultimoEn") },
            acta = o.optJSONObject("acta")?.let { decodeActa(it) },
            actas = actas,
            incidencias = incs,
            lat = if (o.has("lat") && !o.isNull("lat")) o.optDouble("lat") else null,
            lng = if (o.has("lng") && !o.isNull("lng")) o.optDouble("lng") else null
        )
    }

    private fun encodeUsuario(u: Usuario): JSONObject = JSONObject()
        .put("id", u.id)
        .put("nombre", u.nombre)
        .put("usuario", u.usuario)
        .put("hash", u.hash)
        .put("rol", u.rol.id)
        .put("casillas", JSONArray().apply { u.casillas.forEach { put(it) } })
        .put("municipioId", u.municipioId ?: JSONObject.NULL)
        .put("activo", u.activo)
        .put("telefono", u.telefono)

    private fun decodeUsuario(o: JSONObject): Usuario {
        val cArr = o.optJSONArray("casillas")
        val cList = if (cArr != null) List(cArr.length()) { i -> cArr.optLong(i) } else emptyList()
        return Usuario(
            id = o.optString("id"),
            nombre = o.optString("nombre"),
            usuario = o.optString("usuario"),
            hash = o.optString("hash"),
            rol = Rol.fromId(o.optString("rol")),
            casillas = cList,
            municipioId = o.optString("municipioId").takeIf { it.isNotEmpty() && !o.isNull("municipioId") },
            activo = o.optBoolean("activo", true),
            telefono = o.optString("telefono")
        )
    }

    private fun encodeConfig(c: AppConfig): JSONObject = JSONObject()
        .put("secreto", c.secreto)
        .put(
            "meta",
            JSONObject()
                .put("propios", JSONArray(c.meta.propios))
                .put("pctObj", c.meta.pctObj)
                .put("partEsp", c.meta.partEsp ?: JSONObject.NULL)
                .put("sumarCoaliciones", c.meta.sumarCoaliciones)
        )
        .put(
            "jornada",
            JSONObject()
                .put("inicio", c.jornada.inicio)
                .put("cierre", c.jornada.cierre)
                .put("alertaHoras", c.jornada.alertaHoras)
                .put("fecha", c.jornada.fecha)
        )
        .put(
            "juridico",
            JSONObject()
                .put("nombre", c.juridico.nombre)
                .put("telefono", c.juridico.telefono)
        )
        .put("columnasActa", JSONArray(c.columnasActa))
        .put("simulacro", c.simulacro)

    private fun decodeConfig(o: JSONObject): AppConfig {
        val mObj = o.optJSONObject("meta")
        val pArr = mObj?.optJSONArray("propios")
        val propios = if (pArr != null) List(pArr.length()) { i -> pArr.optString(i) }.filter { it.isNotBlank() } else emptyList()
        val jObj = o.optJSONObject("jornada")
        val jurObj = o.optJSONObject("juridico")
        val colsArr = o.optJSONArray("columnasActa")
        val cols = if (colsArr != null && colsArr.length() > 0) {
            List(colsArr.length()) { i -> colsArr.optString(i) }.filter { it.isNotBlank() }
        } else COLUMNAS_ACTA_DEFAULT
        return AppConfig(
            secreto = o.optBoolean("secreto", true),
            meta = MetaConfig(
                propios = propios,
                pctObj = mObj?.optDouble("pctObj", 45.0) ?: 45.0,
                partEsp = if (mObj != null && mObj.has("partEsp") && !mObj.isNull("partEsp")) mObj.optDouble("partEsp") else null,
                sumarCoaliciones = mObj?.optBoolean("sumarCoaliciones", true) ?: true
            ),
            jornada = JornadaConfig(
                inicio = jObj?.optString("inicio", "08:00") ?: "08:00",
                cierre = jObj?.optString("cierre", "18:00") ?: "18:00",
                alertaHoras = jObj?.optInt("alertaHoras", 2) ?: 2,
                fecha = jObj?.optString("fecha", "") ?: ""
            ),
            juridico = JuridicoConfig(
                nombre = jurObj?.optString("nombre", "") ?: "",
                telefono = jurObj?.optString("telefono", "") ?: ""
            ),
            columnasActa = cols.ifEmpty { COLUMNAS_ACTA_DEFAULT },
            simulacro = o.optBoolean("simulacro", true)
        )
    }

    private fun encodeHistorico(h: Map<String, Map<String, HistoricoSeccion>>): JSONObject =
        JSONObject().apply {
            h.forEach { (anio, secs) ->
                put(anio, JSONObject().apply {
                    secs.forEach { (sec, r) ->
                        put(
                            sec,
                            JSONObject()
                                .put("ln", r.ln)
                                .put("total", r.total)
                                .put("nulos", r.nulos)
                                .put("noReg", r.noReg)
                                .put("partidos", encodeIntMap(r.partidos))
                                .put("casillas", JSONObject().apply {
                                    r.casillas.forEach { (ck, cv) ->
                                        put(
                                            ck,
                                            JSONObject()
                                                .put("ln", cv.ln)
                                                .put("total", cv.total)
                                                .put("nulos", cv.nulos)
                                                .put("noReg", cv.noReg)
                                                .put("partidos", encodeIntMap(cv.partidos))
                                        )
                                    }
                                })
                        )
                    }
                })
            }
        }

    private fun decodeHistorico(root: JSONObject): Map<String, Map<String, HistoricoSeccion>> {
        val out = linkedMapOf<String, Map<String, HistoricoSeccion>>()
        root.keys().forEach { anio ->
            val secsObj = root.optJSONObject(anio) ?: return@forEach
            val secs = linkedMapOf<String, HistoricoSeccion>()
            secsObj.keys().forEach { sec ->
                val o = secsObj.optJSONObject(sec) ?: return@forEach
                val casObj = o.optJSONObject("casillas")
                val casMap = linkedMapOf<String, HistoricoCasilla>()
                casObj?.keys()?.forEach { ck ->
                    val co = casObj.optJSONObject(ck) ?: return@forEach
                    casMap[ck] = HistoricoCasilla(
                        ln = co.optInt("ln", 0),
                        total = co.optInt("total", 0),
                        nulos = co.optInt("nulos", 0),
                        noReg = co.optInt("noReg", 0),
                        partidos = decodeIntMap(co.optJSONObject("partidos"))
                    )
                }
                secs[sec] = HistoricoSeccion(
                    ln = o.optInt("ln", 0),
                    total = o.optInt("total", 0),
                    nulos = o.optInt("nulos", 0),
                    noReg = o.optInt("noReg", 0),
                    partidos = decodeIntMap(o.optJSONObject("partidos")),
                    casillas = casMap
                )
            }
            out[anio] = secs
        }
        return out
    }
}
