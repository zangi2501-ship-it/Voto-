package com.example.data

import android.content.Context
import com.example.R
import com.example.data.FirebaseSyncMappers.COL_CASILLAS
import com.example.data.FirebaseSyncMappers.COL_CONFIG
import com.example.data.FirebaseSyncMappers.COL_DIRECTORIO
import com.example.data.FirebaseSyncMappers.COL_DIRECTORIO_CAMPO
import com.example.data.FirebaseSyncMappers.COL_HISTORICO
import com.example.data.FirebaseSyncMappers.COL_METAS
import com.example.data.FirebaseSyncMappers.COL_MUNICIPIOS
import com.example.data.FirebaseSyncMappers.COL_USUARIOS
import com.example.data.FirebaseSyncMappers.DOC_AJUSTES
import com.example.data.FirebaseSyncMappers.DOC_SETUP
import com.example.data.FirebaseSyncMappers.SUB_ACTAS
import com.example.data.FirebaseSyncMappers.SUB_ACTAS_OFICIALES
import com.example.data.FirebaseSyncMappers.SUB_BITACORA
import com.example.data.FirebaseSyncMappers.SUB_ELECTORES
import com.example.data.FirebaseSyncMappers.SUB_FOTOS
import com.example.data.FirebaseSyncMappers.actaCierreToMap
import com.example.data.FirebaseSyncMappers.actaFromMap
import com.example.data.FirebaseSyncMappers.actaOficialToMap
import com.example.data.FirebaseSyncMappers.ajustesFromDoc
import com.example.data.FirebaseSyncMappers.ajustesToMap
import com.example.data.FirebaseSyncMappers.authEmail
import com.example.data.FirebaseSyncMappers.authPassword
import com.example.data.FirebaseSyncMappers.bitacoraFromDoc
import com.example.data.FirebaseSyncMappers.bitacoraToMap
import com.example.data.FirebaseSyncMappers.casillaFromDoc
import com.example.data.FirebaseSyncMappers.casillaToMap
import com.example.data.FirebaseSyncMappers.contactoFromDoc
import com.example.data.FirebaseSyncMappers.contactoToMap
import com.example.data.FirebaseSyncMappers.electorFromDoc
import com.example.data.FirebaseSyncMappers.electorToCreateMap
import com.example.data.FirebaseSyncMappers.formatError
import com.example.data.FirebaseSyncMappers.fotoToMap
import com.example.data.FirebaseSyncMappers.getSecondaryAuth
import com.example.data.FirebaseSyncMappers.ensureFirebaseInitialized
import com.example.data.FirebaseSyncMappers.historicoDocId
import com.example.data.FirebaseSyncMappers.historicoFromDoc
import com.example.data.FirebaseSyncMappers.historicoToMap
import com.example.data.FirebaseSyncMappers.jornadaToMap
import com.example.data.FirebaseSyncMappers.municipioFromDoc
import com.example.data.FirebaseSyncMappers.usuarioFromDoc
import com.example.data.FirebaseSyncMappers.usuarioToMap
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class FirebaseSnapshotBundle(
    val casillas: List<Casilla> = emptyList(),
    val usuarios: List<Usuario> = emptyList(),
    val municipios: List<Municipio> = emptyList(),
    val bitacora: List<BitacoraEntry> = emptyList(),
    val config: AppConfig = AppConfig(),
    val historico: Map<String, Map<String, HistoricoSeccion>> = emptyMap(),
    val metas: Map<String, Int> = emptyMap(),
    val hasPendingWrites: Boolean = false
)

class FirebaseSyncRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onError: (String) -> Unit,
    private val onPendingChanged: (Boolean) -> Unit,
    private val onStateMerged: (FirebaseSnapshotBundle) -> Unit
) {
    private val _initError: String?
    private val auth: FirebaseAuth?
    private val firestore: FirebaseFirestore?

    val initError: String? get() = _initError
    val available: Boolean get() = _initError == null && auth != null && firestore != null

    init {
        var error = ensureFirebaseInitialized(context)
        var fa: FirebaseAuth? = null
        var db: FirebaseFirestore? = null

        if (error == null) {
            try {
                fa = FirebaseAuth.getInstance()
            } catch (e: Exception) {
                error = "Error al inicializar Firebase Auth: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }

        if (error == null) {
            try {
                val dbId = runCatching { context.getString(R.string.firestore_database_id) }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                val instance = if (dbId != null) {
                    FirebaseFirestore.getInstance(dbId)
                } else {
                    FirebaseFirestore.getInstance()
                }
                try {
                    instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                        .build()
                } catch (_: IllegalStateException) {
                    // Settings already configured for this process.
                }
                db = instance
            } catch (e: Exception) {
                error = "Error al inicializar Firestore: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
        }

        _initError = error
        auth = fa
        firestore = db
    }

    private var setupListener: ListenerRegistration? = null
    private val dataListeners = mutableListOf<ListenerRegistration>()
    private val subListeners = mutableMapOf<Long, List<ListenerRegistration>>()
    private val pendingByKey = mutableMapOf<String, Boolean>()

    // Latest snapshot caches used to merge cleanly without losing subcollection data
    private var latestCasillas = listOf<Casilla>()
    private val electoresByCasilla = mutableMapOf<Long, List<Elector>>()
    private val bitacoraByCasilla = mutableMapOf<Long, List<BitacoraEntry>>()
    private val actasOfByCasilla = mutableMapOf<Long, List<ActaOficial>>()
    private var latestUsuarios = listOf<Usuario>()
    private var latestDirectorio = listOf<Usuario>()
    private var latestDirectorioCampo = listOf<Usuario>()
    private var latestMunicipios = listOf<Municipio>()
    private var latestConfig = AppConfig()
    private var latestHistorico = mapOf<String, Map<String, HistoricoSeccion>>()
    private var latestMetas = mapOf<String, Int>()
    private var activeUser: Usuario? = null

    fun currentUid(): String? = auth?.currentUser?.uid

    fun observeSetup(onResult: (exists: Boolean, simulacroAllowed: Boolean?) -> Unit) {
        val db = firestore ?: return
        setupListener?.remove()
        setupListener = db.collection(COL_CONFIG).document(DOC_SETUP)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(formatError(err, "No se pudo verificar la configuración inicial."))
                    return@addSnapshotListener
                }
                val exists = snap != null && snap.exists()
                val sim = snap?.getBoolean("simulacro")
                onResult(exists, sim)
            }
    }

    suspend fun signIn(usuario: String, pin: String): Result<Usuario> {
        val fa = auth ?: return Result.failure(IllegalStateException(_initError ?: "Firebase no está configurado."))
        val db = firestore ?: return Result.failure(IllegalStateException(_initError ?: "Firestore no está configurado."))
        return try {
            val res = fa.signInWithEmailAndPassword(authEmail(usuario), authPassword(pin)).awaitTask()
            val uid = res.user?.uid ?: return Result.failure(IllegalStateException("No se obtuvo el usuario."))
            val profileDoc = db.collection(COL_USUARIOS).document(uid).get().awaitTask()
            val profile = usuarioFromDoc(profileDoc)
                ?: run {
                    fa.signOut()
                    return Result.failure(IllegalStateException("Tu perfil no existe en Firestore."))
                }
            if (!profile.activo) {
                fa.signOut()
                return Result.failure(IllegalStateException("Tu cuenta está desactivada. Habla con el administrador."))
            }
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e, "No se pudo iniciar sesión.")))
        }
    }

    suspend fun loadCurrentSessionProfile(): Usuario? {
        val fa = auth ?: return null
        val db = firestore ?: return null
        val uid = fa.currentUser?.uid ?: return null
        return try {
            val doc = db.collection(COL_USUARIOS).document(uid).get().awaitTask()
            val profile = usuarioFromDoc(doc)
            if (profile != null && profile.activo) profile else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Primer uso (cuando config/setup no existe):
     * 1) Crea la cuenta Auth
     * 2) Crea usuarios/{uid} con rol ADMIN
     * 3) Sube municipios y casillas iniciales
     * 4) Finalmente crea config/setup
     */
    suspend fun completeFirstTimeSetup(
        nombre: String,
        usuario: String,
        pin: String,
        seedState: AppState,
        creadoEn: String
    ): Result<Usuario> {
        val fa = auth ?: return Result.failure(IllegalStateException(_initError ?: "Firebase no está configurado."))
        val db = firestore ?: return Result.failure(IllegalStateException(_initError ?: "Firestore no está configurado."))
        return try {
            val authRes = fa.createUserWithEmailAndPassword(authEmail(usuario), authPassword(pin)).awaitTask()
            val uid = authRes.user?.uid ?: return Result.failure(IllegalStateException("No se pudo crear el administrador."))
            val adminMap = usuarioToMap(
                nombre = nombre,
                usuario = usuario,
                rol = Rol.ADMIN,
                casillasIds = emptyList(),
                municipioId = null,
                activo = true,
                creadoEn = creadoEn,
                telefono = ""
            )
            db.collection(COL_USUARIOS).document(uid).set(adminMap).awaitTask()

            // Initial municipios & casillas
            val batch = db.batch()
            seedState.municipios.forEach { m ->
                batch.set(db.collection(COL_MUNICIPIOS).document(m.id), mapOf("id" to m.id, "nombre" to m.nombre))
            }
            seedState.casillas.forEach { c ->
                batch.set(db.collection(COL_CASILLAS).document(c.id.toString()), casillaToMap(c))
            }
            batch.set(db.collection(COL_CONFIG).document(DOC_AJUSTES), ajustesToMap(seedState.config, creadoEn))
            batch.commit().awaitTask()

            // Create config/setup LAST
            db.collection(COL_CONFIG).document(DOC_SETUP).set(
                mapOf(
                    "listo" to true,
                    "creadoEn" to creadoEn,
                    "creadoPor" to uid,
                    "simulacro" to true
                )
            ).awaitTask()

            val adminUser = Usuario(
                id = uid,
                nombre = nombre.trim(),
                usuario = usuario.trim().lowercase(),
                hash = "",
                rol = Rol.ADMIN,
                casillas = emptyList(),
                municipioId = null,
                activo = true,
                telefono = "",
                creadoEn = creadoEn
            )
            Result.success(adminUser)
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e, "No se pudo completar el primer uso.")))
        }
    }

    fun signOut() {
        stopDataListeners()
        auth?.signOut()
    }

    private fun markPending(key: String, pending: Boolean) {
        pendingByKey[key] = pending
        onPendingChanged(pendingByKey.values.any { it })
    }

    private fun emitMerged() {
        val mergedCasillas = latestCasillas.map { c ->
            val el = electoresByCasilla[c.id] ?: c.padron
            val actas = actasOfByCasilla[c.id] ?: c.actas
            val latestActa = c.acta ?: actas.maxByOrNull { it.version }
            c.copy(
                padron = el,
                empadronadosDoc = if (el.isNotEmpty()) el.size else c.empadronadosDoc,
                acta = latestActa,
                actas = actas
            )
        }
        val mergedBitacora = bitacoraByCasilla.values.flatten().sortedBy { it.ts }

        val userById = linkedMapOf<String, Usuario>()
        latestUsuarios.forEach { userById[it.id] = it }
        (latestDirectorio + latestDirectorioCampo).forEach { contact ->
            if (!userById.containsKey(contact.id)) {
                userById[contact.id] = contact
            }
        }
        onStateMerged(
            FirebaseSnapshotBundle(
                casillas = mergedCasillas,
                usuarios = userById.values.toList(),
                municipios = latestMunicipios,
                bitacora = mergedBitacora,
                config = latestConfig,
                historico = latestHistorico,
                metas = latestMetas,
                hasPendingWrites = pendingByKey.values.any { it }
            )
        )
    }

    fun startDataListeners(user: Usuario) {
        val db = firestore ?: return
        stopDataListeners()
        activeUser = user
        pendingByKey.clear()

        // 1. config/ajustes (activo())
        dataListeners += db.collection(COL_CONFIG).document(DOC_AJUSTES)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(formatError(err))
                    return@addSnapshotListener
                }
                if (snap != null) {
                    markPending("ajustes", snap.metadata.hasPendingWrites())
                    ajustesFromDoc(snap)?.let { latestConfig = it }
                    emitMerged()
                }
            }

        // 2. municipios (activo())
        dataListeners += db.collection(COL_MUNICIPIOS)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(formatError(err))
                    return@addSnapshotListener
                }
                if (snap != null) {
                    markPending("municipios", snap.metadata.hasPendingWrites())
                    latestMunicipios = snap.documents.mapNotNull { municipioFromDoc(it) }
                    emitMerged()
                }
            }

        // 3. usuarios (strictly filtered to match firestore.rules!)
        val usersReg = when (user.rol) {
            Rol.ADMIN -> db.collection(COL_USUARIOS).addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(formatError(err))
                    return@addSnapshotListener
                }
                if (snap != null) {
                    markPending("usuarios", snap.metadata.hasPendingWrites())
                    latestUsuarios = snap.documents.mapNotNull { usuarioFromDoc(it) }
                    emitMerged()
                }
            }
            Rol.MPIO -> db.collection(COL_USUARIOS)
                .whereEqualTo("municipioId", user.municipioId)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        onError(formatError(err))
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        markPending("usuarios", snap.metadata.hasPendingWrites())
                        latestUsuarios = snap.documents.mapNotNull { usuarioFromDoc(it) }
                        emitMerged()
                    }
                }
            else -> db.collection(COL_USUARIOS).document(user.id)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        onError(formatError(err))
                        return@addSnapshotListener
                    }
                    if (snap != null) {
                        markPending("usuarios", snap.metadata.hasPendingWrites())
                        val self = usuarioFromDoc(snap)
                        latestUsuarios = if (self != null) listOf(self) else emptyList()
                        if (self != null) {
                            activeUser = self
                            syncSubcollectionListeners(self, latestCasillas)
                        }
                        emitMerged()
                    }
                }
        }
        dataListeners += usersReg

        // 4. directorio (activo())
        dataListeners += db.collection(COL_DIRECTORIO)
            .addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap != null) {
                    latestDirectorio = snap.documents.mapNotNull { contactoFromDoc(it) }
                    emitMerged()
                }
            }

        // 5. directorioCampo (ADMIN, COORDINADOR, or COORD_MUNICIPIO filtered by municipioId)
        when (user.rol) {
            Rol.ADMIN, Rol.ZONA -> {
                dataListeners += db.collection(COL_DIRECTORIO_CAMPO)
                    .addSnapshotListener { snap, err ->
                        if (err != null) return@addSnapshotListener
                        if (snap != null) {
                            latestDirectorioCampo = snap.documents.mapNotNull { contactoFromDoc(it) }
                            emitMerged()
                        }
                    }
            }
            Rol.MPIO -> {
                dataListeners += db.collection(COL_DIRECTORIO_CAMPO)
                    .whereEqualTo("municipioId", user.municipioId)
                    .addSnapshotListener { snap, err ->
                        if (err != null) return@addSnapshotListener
                        if (snap != null) {
                            latestDirectorioCampo = snap.documents.mapNotNull { contactoFromDoc(it) }
                            emitMerged()
                        }
                    }
            }
            else -> Unit
        }

        // 6. historico & metas (ONLY mando(): ADMIN, COORD_MUNICIPIO, COORDINADOR)
        if (user.rol == Rol.ADMIN || user.rol == Rol.MPIO || user.rol == Rol.ZONA) {
            dataListeners += db.collection(COL_HISTORICO)
                .addSnapshotListener { snap, err ->
                    if (err != null) return@addSnapshotListener
                    if (snap != null) {
                        markPending("historico", snap.metadata.hasPendingWrites())
                        val out = linkedMapOf<String, MutableMap<String, HistoricoSeccion>>()
                        snap.documents.forEach { d ->
                            val parsed = historicoFromDoc(d) ?: return@forEach
                            out.getOrPut(parsed.first) { linkedMapOf() }[parsed.second] = parsed.third
                        }
                        latestHistorico = out
                        emitMerged()
                    }
                }
            dataListeners += db.collection(COL_METAS)
                .addSnapshotListener { snap, err ->
                    if (err != null) return@addSnapshotListener
                    if (snap != null) {
                        markPending("metas", snap.metadata.hasPendingWrites())
                        val map = linkedMapOf<String, Int>()
                        snap.documents.forEach { d ->
                            val v = (d.get("meta") as? Number)?.toInt()
                            if (v != null) map[d.id] = v
                        }
                        latestMetas = map
                        emitMerged()
                    }
                }
        }

        // 7. casillas (activo()) -> triggers scoped subcollection listeners
        dataListeners += db.collection(COL_CASILLAS)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    onError(formatError(err))
                    return@addSnapshotListener
                }
                if (snap != null) {
                    markPending("casillas", snap.metadata.hasPendingWrites())
                    latestCasillas = snap.documents.mapNotNull { casillaFromDoc(it) }
                    val curUser = activeUser ?: user
                    syncSubcollectionListeners(curUser, latestCasillas)
                    emitMerged()
                }
            }
    }

    private fun canReadSubcollections(user: Usuario, casilla: Casilla): Boolean =
        user.rol == Rol.ADMIN ||
            (user.rol == Rol.MPIO && casilla.municipioId == user.municipioId) ||
            user.casillas.contains(casilla.id)

    private fun syncSubcollectionListeners(user: Usuario, casillas: List<Casilla>) {
        val db = firestore ?: return
        val allowedIds = casillas.filter { canReadSubcollections(user, it) }.map { it.id }.toSet()

        // Remove listeners for casillas no longer readable
        val toRemove = subListeners.keys.filter { it !in allowedIds }
        toRemove.forEach { cid ->
            subListeners.remove(cid)?.forEach { it.remove() }
            electoresByCasilla.remove(cid)
            bitacoraByCasilla.remove(cid)
            actasOfByCasilla.remove(cid)
            pendingByKey.remove("el_$cid")
            pendingByKey.remove("bit_$cid")
        }

        // Attach listeners for newly readable casillas
        allowedIds.filter { !subListeners.containsKey(it) }.forEach { cid ->
            val cRef = db.collection(COL_CASILLAS).document(cid.toString())
            val regs = mutableListOf<ListenerRegistration>()

            regs += cRef.collection(SUB_ELECTORES).addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap != null) {
                    markPending("el_$cid", snap.metadata.hasPendingWrites())
                    electoresByCasilla[cid] = snap.documents.mapNotNull { electorFromDoc(it) }
                    emitMerged()
                }
            }
            regs += cRef.collection(SUB_BITACORA).addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap != null) {
                    markPending("bit_$cid", snap.metadata.hasPendingWrites())
                    bitacoraByCasilla[cid] = snap.documents.mapNotNull { bitacoraFromDoc(it, cid) }.sortedBy { it.ts }
                    emitMerged()
                }
            }
            regs += cRef.collection(SUB_ACTAS_OFICIALES).addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                if (snap != null) {
                    actasOfByCasilla[cid] = snap.documents.mapNotNull { d -> d.data?.let { actaFromMap(it) } }
                        .sortedBy { it.version }
                    emitMerged()
                }
            }
            regs += cRef.collection(SUB_FOTOS).addSnapshotListener { snap, err ->
                if (err != null) return@addSnapshotListener
                snap?.documents?.forEach { d ->
                    val b64 = d.getString("data") ?: return@forEach
                    val fid = d.id
                    scope.launch(Dispatchers.IO) {
                        PhotoStore.saveFromBase64(context, fid, b64)
                    }
                }
            }
            subListeners[cid] = regs
        }
    }

    fun stopDataListeners() {
        dataListeners.forEach { it.remove() }
        dataListeners.clear()
        subListeners.values.forEach { regs -> regs.forEach { it.remove() } }
        subListeners.clear()
        pendingByKey.clear()
        latestCasillas = emptyList()
        electoresByCasilla.clear()
        bitacoraByCasilla.clear()
        actasOfByCasilla.clear()
        latestUsuarios = emptyList()
        latestDirectorio = emptyList()
        latestDirectorioCampo = emptyList()
        latestMunicipios = emptyList()
        latestHistorico = emptyMap()
        latestMetas = emptyMap()
        activeUser = null
        onPendingChanged(false)
    }

    fun release() {
        setupListener?.remove()
        setupListener = null
        stopDataListeners()
    }

    private fun casillaRef(casillaId: Long): DocumentReference? =
        firestore?.collection(COL_CASILLAS)?.document(casillaId.toString())

    // ── WriteBatch Vote / Undo (VOTO SECRETO: partidoVotado ALWAYS null!) ──

    fun commitVoteBatch(
        casillaId: Long,
        electorId: String,
        partido: String,
        ts: String,
        jornada: Jornada,
        bitacoraEntry: BitacoraEntry,
        actorUid: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val elRef = cRef.collection(SUB_ELECTORES).document(electorId)
        val bRef = cRef.collection(SUB_BITACORA).document(bitacoraEntry.id)
        val batch = db.batch()
        batch.update(
            elRef,
            mapOf(
                "votoEmitido" to true,
                "partidoVotado" to null,
                "registradoPor" to actorUid,
                "actualizadoEn" to ts
            )
        )
        batch.update(
            cRef,
            mapOf(
                "votaron" to FieldValue.increment(1L),
                "votos.$partido" to FieldValue.increment(1L),
                "ultimoHash" to bitacoraEntry.hash,
                "ultimoEn" to ts,
                "jornada" to jornadaToMap(jornada)
            )
        )
        batch.set(bRef, bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar el voto.")) }
    }

    fun commitUndoVoteBatch(
        casillaId: Long,
        electorId: String,
        partidoEnMemoria: String,
        ts: String,
        bitacoraEntry: BitacoraEntry,
        actorUid: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val elRef = cRef.collection(SUB_ELECTORES).document(electorId)
        val bRef = cRef.collection(SUB_BITACORA).document(bitacoraEntry.id)
        val batch = db.batch()
        batch.update(
            elRef,
            mapOf(
                "votoEmitido" to false,
                "partidoVotado" to null,
                "registradoPor" to null,
                "actualizadoEn" to ts
            )
        )
        batch.update(
            cRef,
            mapOf(
                "votaron" to FieldValue.increment(-1L),
                "votos.$partidoEnMemoria" to FieldValue.increment(-1L),
                "ultimoHash" to bitacoraEntry.hash,
                "ultimoEn" to ts
            )
        )
        batch.set(bRef, bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo deshacer el voto.")) }
    }

    fun commitCloseCasillaBatch(
        casilla: Casilla,
        cierreEn: String,
        firmaCierre: String,
        bitacoraEntry: BitacoraEntry,
        actorUid: String,
        actorNombre: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casilla.id) ?: return
        val votosCur = votosDe(casilla)
        val votCount = votaron(casilla)
        val empCount = if (casilla.padron.isNotEmpty()) casilla.padron.size else casilla.empadronadosDoc
        val actaId = "cierre_${uid()}"
        val batch = db.batch()
        // Only keys allowed for TITULAR closing a casilla!
        batch.update(
            cRef,
            mapOf(
                "votos" to votosCur.mapValues { it.value.toLong() },
                "votaron" to votCount.toLong(),
                "ultimoHash" to bitacoraEntry.hash,
                "cerrada" to true,
                "cierreEn" to cierreEn,
                "firmaCierre" to firmaCierre
            )
        )
        batch.set(
            cRef.collection(SUB_ACTAS).document(actaId),
            actaCierreToMap(
                id = actaId,
                casillaId = casilla.id,
                cierreEn = cierreEn,
                cerradoPorUid = actorUid,
                porNombre = actorNombre,
                votaron = votCount,
                empadronados = empCount,
                votos = votosCur,
                ultimoHash = bitacoraEntry.hash,
                firmaCierre = firmaCierre
            )
        )
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo cerrar la casilla.")) }
    }

    fun commitReopenCasillaBatch(casillaId: Long, bitacoraEntry: BitacoraEntry, actorUid: String) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.update(
            cRef,
            mapOf(
                "cerrada" to false,
                "cierreEn" to null,
                "firmaCierre" to null,
                "ultimoHash" to bitacoraEntry.hash
            )
        )
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo reabrir la casilla.")) }
    }

    fun commitStageBatch(casillaId: Long, jornada: Jornada, bitacoraEntry: BitacoraEntry, actorUid: String) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.update(
            cRef,
            mapOf(
                "jornada" to jornadaToMap(jornada),
                "ultimoHash" to bitacoraEntry.hash
            )
        )
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo actualizar la etapa.")) }
    }

    fun commitLocationBatch(casillaId: Long, lat: Double, lng: Double, bitacoraEntry: BitacoraEntry, actorUid: String) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.update(
            cRef,
            mapOf(
                "lat" to lat,
                "lng" to lng,
                "ultimoHash" to bitacoraEntry.hash
            )
        )
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar la ubicación.")) }
    }

    fun commitIncidenciaBatch(
        casillaId: Long,
        inc: Incidencia,
        photo: PhotoStore.CompressedPhoto?,
        bitacoraEntry: BitacoraEntry,
        actorUid: String,
        actorNombre: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.update(
            cRef,
            mapOf(
                "incidencias.${inc.id}" to FirebaseSyncMappers.incidenciaToMap(inc),
                "ultimoHash" to bitacoraEntry.hash
            )
        )
        if (photo != null && inc.foto != null) {
            batch.set(
                cRef.collection(SUB_FOTOS).document(inc.foto),
                fotoToMap(
                    tipo = "incidencia",
                    refId = inc.id,
                    data = photo.base64,
                    hash = photo.hash,
                    bytes = photo.bytesCount,
                    por = actorNombre,
                    porId = actorUid,
                    en = inc.ts
                )
            )
        }
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo registrar la incidencia.")) }
    }

    fun commitActaOficialBatch(
        casillaId: Long,
        acta: ActaOficial,
        photo: PhotoStore.CompressedPhoto?,
        bitacoraEntry: BitacoraEntry,
        actorUid: String,
        actorNombre: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val actaMap = actaOficialToMap(acta, actorUid)
        val batch = db.batch()
        batch.update(
            cRef,
            mapOf(
                "actaOficial" to actaMap,
                "ultimoHash" to bitacoraEntry.hash
            )
        )
        batch.set(cRef.collection(SUB_ACTAS_OFICIALES).document("v${acta.version}"), actaMap)
        if (photo != null && acta.foto != null) {
            batch.set(
                cRef.collection(SUB_FOTOS).document(acta.foto),
                fotoToMap(
                    tipo = "acta",
                    refId = "v${acta.version}",
                    data = photo.base64,
                    hash = photo.hash,
                    bytes = photo.bytesCount,
                    por = actorNombre,
                    porId = actorUid,
                    en = acta.ts
                )
            )
        }
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar el acta oficial.")) }
    }

    // ── Usuarios (second FirebaseApp so ADMIN is never signed out!) ──

    suspend fun createUsuarioWithSecondaryApp(
        nombre: String,
        usuario: String,
        telefono: String,
        rol: Rol,
        municipioId: String?,
        casillasIds: List<Long>,
        pin: String,
        creadoEn: String
    ): Result<String> {
        val db = firestore ?: return Result.failure(IllegalStateException(_initError ?: "Firestore no está configurado."))
        if (pin.length != 6 || !pin.all(Char::isDigit)) {
            return Result.failure(IllegalArgumentException("El PIN debe ser de 6 dígitos."))
        }
        val secondaryAuth = try {
            getSecondaryAuth(context)
        } catch (e: Exception) {
            return Result.failure(Exception(formatError(e, "No se pudo inicializar Auth secundario.")))
        }
        return try {
            val res = secondaryAuth.createUserWithEmailAndPassword(authEmail(usuario), authPassword(pin)).awaitTask()
            val newUid = res.user?.uid ?: return Result.failure(IllegalStateException("No se obtuvo UID."))
            val batch = db.batch()
            batch.set(
                db.collection(COL_USUARIOS).document(newUid),
                usuarioToMap(nombre, usuario, rol, casillasIds, municipioId, true, creadoEn, telefono)
            )
            val contactMap = contactoToMap(nombre, rol, telefono, casillasIds, municipioId, true)
            when (rol) {
                Rol.ZONA, Rol.MPIO -> batch.set(db.collection(COL_DIRECTORIO).document(newUid), contactMap)
                Rol.TITULAR, Rol.CAPT, Rol.SUP -> batch.set(db.collection(COL_DIRECTORIO_CAMPO).document(newUid), contactMap)
                Rol.ADMIN -> Unit
            }
            batch.commit().awaitTask()
            Result.success(newUid)
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e, "No se pudo crear el usuario.")))
        } finally {
            try {
                secondaryAuth.signOut()
            } catch (_: Exception) {
            }
        }
    }

    fun updateUsuario(
        uid: String,
        nombre: String,
        telefono: String,
        rol: Rol,
        municipioId: String?,
        casillasIds: List<Long>,
        activo: Boolean
    ) {
        val db = firestore ?: return
        val batch = db.batch()
        batch.update(
            db.collection(COL_USUARIOS).document(uid),
            mapOf(
                "nombre" to nombre.trim(),
                "telefono" to telefono.trim(),
                "rol" to rol.firestoreId,
                "municipioId" to municipioId,
                "casillasIds" to casillasIds,
                "activo" to activo
            )
        )
        val contactMap = contactoToMap(nombre, rol, telefono, casillasIds, municipioId, activo)
        when (rol) {
            Rol.ZONA, Rol.MPIO -> batch.set(db.collection(COL_DIRECTORIO).document(uid), contactMap)
            Rol.TITULAR, Rol.CAPT, Rol.SUP -> batch.set(db.collection(COL_DIRECTORIO_CAMPO).document(uid), contactMap)
            Rol.ADMIN -> Unit
        }
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo actualizar el usuario.")) }
    }

    suspend fun changeOwnPin(usuario: String, oldPin: String, newPin: String): String? {
        val user = auth?.currentUser ?: return "Sesión no iniciada."
        if (newPin.length != 6 || !newPin.all(Char::isDigit)) {
            return "El nuevo PIN debe tener exactamente 6 dígitos."
        }
        return try {
            val cred = EmailAuthProvider.getCredential(authEmail(usuario), authPassword(oldPin))
            user.reauthenticate(cred).awaitTask()
            user.updatePassword(authPassword(newPin)).awaitTask()
            null
        } catch (e: Exception) {
            formatError(e, "No se pudo cambiar el PIN.")
        }
    }

    // ── Municipios, Casillas, Padrón, Metas, Histórico, Ajustes ──

    fun saveMunicipio(m: Municipio, renameCasillas: List<Casilla> = emptyList()) {
        val db = firestore ?: return
        val batch = db.batch()
        batch.set(db.collection(COL_MUNICIPIOS).document(m.id), mapOf("id" to m.id, "nombre" to m.nombre))
        renameCasillas.forEach { c ->
            batch.update(db.collection(COL_CASILLAS).document(c.id.toString()), mapOf("municipio" to m.nombre))
        }
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar el municipio.")) }
    }

    fun deleteMunicipio(id: String) {
        val db = firestore ?: return
        db.collection(COL_MUNICIPIOS).document(id).delete()
            .addOnFailureListener { e -> onError(formatError(e, "No se pudo eliminar el municipio.")) }
    }

    fun saveCasillaFull(c: Casilla, isCreate: Boolean) {
        val db = firestore ?: return
        val ref = db.collection(COL_CASILLAS).document(c.id.toString())
        val task = if (isCreate) {
            ref.set(casillaToMap(c))
        } else {
            ref.update(
                mapOf(
                    "seccion" to c.seccion,
                    "casilla" to c.casilla,
                    "zona" to c.zona,
                    "municipioId" to c.municipioId,
                    "municipio" to c.municipio,
                    "nombre" to c.nombre,
                    "ubicacion" to c.ubicacion,
                    "lat" to c.lat,
                    "lng" to c.lng
                )
            )
        }
        task.addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar la casilla.")) }
    }

    fun deleteCasilla(id: Long) {
        val db = firestore ?: return
        db.collection(COL_CASILLAS).document(id.toString()).delete()
            .addOnFailureListener { e -> onError(formatError(e, "No se pudo eliminar la casilla.")) }
    }

    fun importCasillas(municipiosNuevos: List<Municipio>, casillasNuevas: List<Casilla>) {
        val db = firestore ?: return
        val batch = db.batch()
        municipiosNuevos.forEach { m ->
            batch.set(db.collection(COL_MUNICIPIOS).document(m.id), mapOf("id" to m.id, "nombre" to m.nombre))
        }
        casillasNuevas.forEach { c ->
            batch.set(db.collection(COL_CASILLAS).document(c.id.toString()), casillaToMap(c))
        }
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudieron importar las casillas.")) }
    }

    fun saveElector(
        casillaId: Long,
        elector: Elector,
        newPadronCount: Int,
        bitacoraEntry: BitacoraEntry,
        actorUid: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.set(
            cRef.collection(SUB_ELECTORES).document(elector.id),
            electorToCreateMap(elector.id, elector.nombre, elector.folio, elector.votoEmitido, elector.por, elector.ts)
        )
        batch.update(cRef, mapOf("empadronados" to newPadronCount.toLong(), "ultimoHash" to bitacoraEntry.hash))
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar el elector.")) }
    }

    fun deleteElector(
        casillaId: Long,
        electorId: String,
        newPadronCount: Int,
        bitacoraEntry: BitacoraEntry,
        actorUid: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        val batch = db.batch()
        batch.delete(cRef.collection(SUB_ELECTORES).document(electorId))
        batch.update(cRef, mapOf("empadronados" to newPadronCount.toLong(), "ultimoHash" to bitacoraEntry.hash))
        batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo eliminar el elector.")) }
    }

    fun importPadron(
        casillaId: Long,
        nuevos: List<Elector>,
        newPadronCount: Int,
        bitacoraEntry: BitacoraEntry,
        actorUid: String
    ) {
        val db = firestore ?: return
        val cRef = casillaRef(casillaId) ?: return
        nuevos.chunked(400).forEachIndexed { idx, chunk ->
            val batch = db.batch()
            chunk.forEach { el ->
                batch.set(
                    cRef.collection(SUB_ELECTORES).document(el.id),
                    electorToCreateMap(el.id, el.nombre, el.folio, false, null, null)
                )
            }
            if (idx == 0) {
                batch.update(cRef, mapOf("empadronados" to newPadronCount.toLong(), "ultimoHash" to bitacoraEntry.hash))
                batch.set(cRef.collection(SUB_BITACORA).document(bitacoraEntry.id), bitacoraToMap(bitacoraEntry, actorUid))
            }
            batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo importar el padrón.")) }
        }
    }

    fun saveAjustes(cfg: AppConfig, actualizadoEn: String, updateSetupSimulacro: Boolean) {
        val db = firestore ?: return
        val batch = db.batch()
        batch.set(db.collection(COL_CONFIG).document(DOC_AJUSTES), ajustesToMap(cfg, actualizadoEn))
        if (updateSetupSimulacro) {
            batch.update(db.collection(COL_CONFIG).document(DOC_SETUP), mapOf("simulacro" to cfg.simulacro))
        }
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudieron guardar los ajustes.")) }
    }

    fun saveMeta(sec: String, value: Int?) {
        val db = firestore ?: return
        val ref = db.collection(COL_METAS).document(sec)
        val task = if (value == null) ref.delete() else ref.set(mapOf("seccion" to sec, "meta" to value.toLong()))
        task.addOnFailureListener { e -> onError(formatError(e, "No se pudo guardar la meta.")) }
    }

    fun importMetas(metas: Map<String, Int>) {
        val db = firestore ?: return
        val batch = db.batch()
        metas.forEach { (sec, v) ->
            batch.set(db.collection(COL_METAS).document(sec), mapOf("seccion" to sec, "meta" to v.toLong()))
        }
        batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudieron importar las metas.")) }
    }

    fun importHistorico(datos: Map<String, Map<String, HistoricoSeccion>>) {
        val db = firestore ?: return
        val entries = mutableListOf<Triple<String, String, HistoricoSeccion>>()
        datos.forEach { (anio, secs) ->
            secs.forEach { (sec, hs) -> entries.add(Triple(anio, sec, hs)) }
        }
        entries.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (anio, sec, hs) ->
                batch.set(
                    db.collection(COL_HISTORICO).document(historicoDocId(anio, sec)),
                    historicoToMap(anio, sec, hs)
                )
            }
            batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo subir el histórico.")) }
        }
    }

    fun deleteHistoricoAnio(anio: String, secciones: Set<String>) {
        val db = firestore ?: return
        secciones.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { sec ->
                batch.delete(db.collection(COL_HISTORICO).document(historicoDocId(anio, sec)))
            }
            batch.commit().addOnFailureListener { e -> onError(formatError(e, "No se pudo eliminar el histórico.")) }
        }
    }

    // ── Idempotent Migration: Room -> Firestore (never deletes Room, never sends partidoVotado!) ──

    suspend fun migrateRoomToFirestore(
        roomState: AppState,
        actualizadoEn: String
    ): Result<String> {
        val db = firestore ?: return Result.failure(IllegalStateException(_initError ?: "Firestore no está configurado."))
        return try {
            val existingMun = db.collection(COL_MUNICIPIOS).get().awaitTask().documents.map { it.id }.toSet()
            val existingCas = db.collection(COL_CASILLAS).get().awaitTask().documents.map { it.id }.toSet()
            val existingMetas = db.collection(COL_METAS).get().awaitTask().documents.map { it.id }.toSet()
            val existingHist = db.collection(COL_HISTORICO).get().awaitTask().documents.map { it.id }.toSet()

            var uploadedMun = 0
            var uploadedCas = 0
            var uploadedEl = 0
            var uploadedMetas = 0
            var uploadedHist = 0

            val munBatch = db.batch()
            roomState.municipios.filter { it.id !in existingMun }.forEach { m ->
                munBatch.set(db.collection(COL_MUNICIPIOS).document(m.id), mapOf("id" to m.id, "nombre" to m.nombre))
                uploadedMun++
            }
            if (uploadedMun > 0) munBatch.commit().awaitTask()

            for (c in roomState.casillas) {
                val cIdStr = c.id.toString()
                val cRef = db.collection(COL_CASILLAS).document(cIdStr)
                if (cIdStr !in existingCas) {
                    cRef.set(casillaToMap(c)).awaitTask()
                    uploadedCas++
                }
                if (c.padron.isNotEmpty()) {
                    val existingEl = cRef.collection(SUB_ELECTORES).get().awaitTask().documents.map { it.id }.toSet()
                    val pendingEl = c.padron.filter { it.id !in existingEl }
                    pendingEl.chunked(400).forEach { chunk ->
                        val b = db.batch()
                        chunk.forEach { el ->
                            // VOTO SECRETO: NEVER upload who the elector voted for!
                            b.set(
                                cRef.collection(SUB_ELECTORES).document(el.id),
                                electorToCreateMap(el.id, el.nombre, el.folio, el.votoEmitido, el.por, el.ts)
                            )
                        }
                        b.commit().awaitTask()
                        uploadedEl += chunk.size
                    }
                }
            }

            val metaBatch = db.batch()
            roomState.metas.filter { it.key !in existingMetas }.forEach { (sec, v) ->
                metaBatch.set(db.collection(COL_METAS).document(sec), mapOf("seccion" to sec, "meta" to v.toLong()))
                uploadedMetas++
            }
            if (uploadedMetas > 0) metaBatch.commit().awaitTask()

            val histEntries = mutableListOf<Triple<String, String, HistoricoSeccion>>()
            roomState.historico.forEach { (anio, secs) ->
                secs.forEach { (sec, hs) ->
                    val hid = historicoDocId(anio, sec)
                    if (hid !in existingHist) histEntries.add(Triple(anio, sec, hs))
                }
            }
            histEntries.chunked(400).forEach { chunk ->
                val hb = db.batch()
                chunk.forEach { (anio, sec, hs) ->
                    hb.set(db.collection(COL_HISTORICO).document(historicoDocId(anio, sec)), historicoToMap(anio, sec, hs))
                }
                hb.commit().awaitTask()
                uploadedHist += chunk.size
            }

            val ajustesSnap = db.collection(COL_CONFIG).document(DOC_AJUSTES).get().awaitTask()
            if (!ajustesSnap.exists()) {
                db.collection(COL_CONFIG).document(DOC_AJUSTES)
                    .set(ajustesToMap(roomState.config, actualizadoEn)).awaitTask()
            }

            Result.success(
                "Subida completa sin duplicar: $uploadedMun municipios, $uploadedCas casillas, $uploadedEl electores (sin voto secreto), $uploadedMetas metas y $uploadedHist históricos. Room sigue intacto. Crea los usuarios con nuevo PIN."
            )
        } catch (e: Exception) {
            Result.failure(Exception(formatError(e, "No se pudieron subir los datos locales.")))
        }
    }
}
