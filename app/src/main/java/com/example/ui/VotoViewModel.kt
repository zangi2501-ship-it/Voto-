package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActaOficial
import com.example.data.AppConfig
import com.example.data.AppState
import com.example.data.AppStateEntity
import com.example.data.BitacoraEntry
import com.example.data.Casilla
import com.example.data.CredencialItem
import com.example.data.Elector
import com.example.data.FirebaseSyncRepository
import com.example.data.GeoDataset
import com.example.data.GeoRepository
import com.example.data.HistoricoSeccion
import com.example.data.Incidencia
import com.example.data.Jornada
import com.example.data.Municipio
import com.example.data.PARTIDOS
import com.example.data.PhotoStore
import com.example.data.RecentVote
import com.example.data.Rol
import com.example.data.SeedData
import com.example.data.SetupStatus
import com.example.data.StateJsonCodec
import com.example.data.SyncStatus
import com.example.data.UiPrefs
import com.example.data.Usuario
import com.example.data.VotoDatabase
import com.example.data.abreJornada
import com.example.data.emptyVotos
import com.example.data.esUrgente
import com.example.data.evaluaAlerta
import com.example.data.fechaLocal
import com.example.data.formatIsoUtc
import com.example.data.hashPin
import com.example.data.importaHistorico
import com.example.data.importaMetas
import com.example.data.limpiaActa
import com.example.data.mezclaHistorico
import com.example.data.norm
import com.example.data.pinAleatorio
import com.example.data.sha256
import com.example.data.slug
import com.example.data.uid
import com.example.data.votaron
import com.example.data.votosDe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

sealed class AppRoute(val key: String) {
    data object Home : AppRoute("home")
    data class Detail(val casillaId: Long) : AppRoute("detail")
    data class Capture(val casillaId: Long? = null) : AppRoute("capture")
    data object Panel : AppRoute("panel")
    data object Mapa : AppRoute("mapa")
    data object Gestion : AppRoute("gestion")
}

data class ToastMsg(val texto: String, val esError: Boolean = false, val id: Long = System.nanoTime())

sealed class SheetState {
    data class Votar(val casilla: Casilla, val elector: Elector) : SheetState()
    data class Deshacer(val casilla: Casilla, val elector: Elector) : SheetState()
    data class Cerrar(val casilla: Casilla) : SheetState()
    data class Reabrir(val casilla: Casilla) : SheetState()
    data object Pin : SheetState()
    data class UsuarioForm(val usuario: Usuario?) : SheetState()
    data class CasillaForm(val casilla: Casilla?) : SheetState()
    data class MunicipioForm(val municipio: Municipio?) : SheetState()
    data object ImportCasillas : SheetState()
    data class PersonaForm(val casilla: Casilla, val elector: Elector?) : SheetState()
    data class IncidenciaForm(val casilla: Casilla) : SheetState()
    data class ActaForm(val casilla: Casilla) : SheetState()
    data object ImportMetas : SheetState()
    data object ImportHist : SheetState()
    data class Creds(val titulo: String, val lista: List<CredencialItem>) : SheetState()
    data class Juridico(val casilla: Casilla, val incidencia: Incidencia) : SheetState()
    data class PhotoView(val key: String) : SheetState()
    data object Pantalla : SheetState()
    data object Guia : SheetState()
    data class Confirm(
        val titulo: String,
        val mensaje: String,
        val textoConfirmar: String,
        val destructivo: Boolean = false,
        val onConfirm: () -> Unit
    ) : SheetState()
}

data class VotoUiState(
    val listo: Boolean = false,
    val db: AppState = SeedData.estadoInicial(),
    val user: Usuario? = null,
    val backstack: List<AppRoute> = listOf(AppRoute.Home),
    val simMode: Boolean = false,
    val ahoraMs: Long = System.currentTimeMillis(),
    val online: Boolean = true,
    val hasPendingWrites: Boolean = false,
    val setupStatus: SetupStatus = SetupStatus.CARGANDO,
    val setupSimulacroAllowed: Boolean = true,
    val firebaseAvailable: Boolean = false,
    val migrando: Boolean = false,
    val uiPrefs: UiPrefs = UiPrefs(),
    val toast: ToastMsg? = null,
    val sheet: SheetState? = null,
    val recientes: Map<String, RecentVote> = emptyMap(),
    val loginError: String = "",
    val loginBusy: Boolean = false,
    val geoDataset: GeoDataset? = null,
    val geoLoading: Boolean = false
) {
    val route: AppRoute get() = backstack.lastOrNull() ?: AppRoute.Home
    val syncStatus: SyncStatus
        get() = when {
            !online -> SyncStatus.SIN_CONEXION
            hasPendingWrites -> SyncStatus.PENDIENTE
            else -> SyncStatus.SINCRONIZADO
        }
}

class VotoViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = VotoDatabase.getInstance(application).appStateDao()
    private val prefs = application.getSharedPreferences("votocontrol_ui", Context.MODE_PRIVATE)
    private val writeMutex = Mutex()
    private var realSnapshot: AppState? = null
    private var rosalesHist: Map<String, Map<String, HistoricoSeccion>> = emptyMap()
    private var simRealStartMs: Long = 0L
    private var failCount = 0
    private var lockUntilMs = 0L
    private var toastJob: Job? = null
    private var inactivityJob: Job? = null
    private var prevUrgCount: Int? = null
    private var prevAlertCount: Int? = null
    private var ownUrgent = false

    private val _uiState = MutableStateFlow(
        VotoUiState(
            uiPrefs = UiPrefs(
                oscuro = prefs.getBoolean("oscuro", false),
                texto = prefs.getInt("texto", 0),
                contraste = prefs.getBoolean("contraste", false)
            ),
            online = checkOnline(application)
        )
    )
    val uiState: StateFlow<VotoUiState> = _uiState.asStateFlow()

    private val firebaseRepo = FirebaseSyncRepository(
        context = application,
        scope = viewModelScope,
        onError = { msg -> toast(msg, true) },
        onPendingChanged = { pending -> _uiState.update { it.copy(hasPendingWrites = pending) } },
        onStateMerged = { bundle ->
            if (!_uiState.value.simMode) {
                val merged = AppState(
                    casillas = bundle.casillas,
                    usuarios = bundle.usuarios,
                    municipios = bundle.municipios.ifEmpty { listOf(Municipio("rosales", "Rosales")) },
                    bitacora = bundle.bitacora,
                    config = bundle.config.copy(secreto = true),
                    historico = bundle.historico,
                    metas = bundle.metas,
                    simulacro = false,
                    simInicio = null
                )
                realSnapshot = merged
                _uiState.update { cur ->
                    val updatedUser = cur.user?.let { u -> bundle.usuarios.firstOrNull { it.id == u.id } ?: u }
                    cur.copy(
                        db = merged,
                        user = updatedUser,
                        hasPendingWrites = bundle.hasPendingWrites,
                        ahoraMs = System.currentTimeMillis()
                    )
                }
                evaluateAmbientAlerts()
            }
        }
    )

    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerNetworkMonitor()
        viewModelScope.launch {
            rosalesHist = GeoRepository.loadRosalesHist(getApplication())
            val savedJson = withContext(Dispatchers.IO) { dao.getJson("estado") }
            val loaded = savedJson?.let { StateJsonCodec.decode(it) }
                ?.let { SeedData.normalizar(it, rosalesHist) }
                ?: SeedData.estadoInicial(rosalesHist)
            realSnapshot = loaded

            if (!firebaseRepo.available) {
                _uiState.update {
                    it.copy(
                        db = loaded,
                        listo = true,
                        firebaseAvailable = false,
                        setupStatus = SetupStatus.NO_CONFIGURADO,
                        loginError = firebaseRepo.initError ?: "",
                        ahoraMs = System.currentTimeMillis()
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        db = loaded,
                        listo = true,
                        firebaseAvailable = true,
                        setupStatus = SetupStatus.CARGANDO,
                        ahoraMs = System.currentTimeMillis()
                    )
                }
                firebaseRepo.observeSetup { exists, simAllowed ->
                    _uiState.update { cur ->
                        cur.copy(
                            setupStatus = if (exists) SetupStatus.LISTO else SetupStatus.PRIMER_USO,
                            setupSimulacroAllowed = simAllowed ?: true
                        )
                    }
                }
                val sessionProfile = firebaseRepo.loadCurrentSessionProfile()
                if (sessionProfile != null && !_uiState.value.simMode) {
                    firebaseRepo.startDataListeners(sessionProfile)
                    _uiState.update {
                        it.copy(
                            user = sessionProfile,
                            backstack = listOf(AppRoute.Home)
                        )
                    }
                    touchActivity()
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val now = currentClockMs()
                _uiState.update { it.copy(ahoraMs = now) }
                evaluateAmbientAlerts()
            }
        }
    }

    private fun registerNetworkMonitor() {
        try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _uiState.update { it.copy(online = true) }
                }

                override fun onLost(network: Network) {
                    _uiState.update { it.copy(online = checkOnline(getApplication())) }
                }
            }
            connectivityCallback = cb
            cm.registerDefaultNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        firebaseRepo.release()
        try {
            val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            connectivityCallback?.let { cm?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {
        }
    }

    private fun checkOnline(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun currentClockMs(): Long {
        val s = _uiState.value
        val base = s.db.simInicio
        return if (s.simMode && base != null) {
            base + (System.currentTimeMillis() - simRealStartMs)
        } else {
            System.currentTimeMillis()
        }
    }

    fun currentIso(): String = formatIsoUtc(currentClockMs())

    fun ensureGeoLoaded() {
        val s = _uiState.value
        if (s.geoDataset != null || s.geoLoading) return
        _uiState.update { it.copy(geoLoading = true) }
        viewModelScope.launch {
            val ds = GeoRepository.loadChihuahuaGeo(getApplication())
            _uiState.update { it.copy(geoDataset = ds, geoLoading = false) }
        }
    }

    fun touchActivity() {
        if (_uiState.value.user == null) return
        inactivityJob?.cancel()
        inactivityJob = viewModelScope.launch {
            delay(10 * 60 * 1000L)
            logout()
        }
    }

    fun toast(texto: String, esError: Boolean = false) {
        val msg = ToastMsg(texto, esError)
        _uiState.update { it.copy(toast = msg) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(3200L)
            _uiState.update { if (it.toast?.id == msg.id) it.copy(toast = null) else it }
        }
    }

    fun vibrate(pattern: LongArray) {
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern, -1)
            }
        } catch (_: Exception) {
        }
    }

    private fun evaluateAmbientAlerts() {
        val s = _uiState.value
        val u = s.user ?: return
        val mis = com.example.data.visibles(u, s.db.casillas)
        val urgCount = mis.sumOf { c -> c.incidencias.count { esUrgente(it) } }
        val alertCount = mis.count { evaluaAlerta(it, s.ahoraMs, s.db.config.jornada, s.simMode).nivel == "alerta" }
        val pU = prevUrgCount
        val pA = prevAlertCount
        if (pU != null && urgCount > pU) {
            if (ownUrgent) ownUrgent = false
            else {
                vibrate(longArrayOf(0, 250, 120, 250, 120, 400))
                toast("Nueva incidencia urgente", true)
            }
        } else if (pA != null && alertCount > pA) {
            vibrate(longArrayOf(0, 120, 80, 120))
            toast("Hay casillas que requieren atención", true)
        }
        prevUrgCount = urgCount
        prevAlertCount = alertCount
    }

    // ── Navigation & Sheets ──
    fun navigate(route: AppRoute) {
        touchActivity()
        _uiState.update { it.copy(backstack = it.backstack + route) }
    }

    fun navigateRoot(route: AppRoute) {
        touchActivity()
        _uiState.update { it.copy(backstack = listOf(route)) }
    }

    fun navigateBack(): Boolean {
        touchActivity()
        val stack = _uiState.value.backstack
        return if (stack.size > 1) {
            _uiState.update { it.copy(backstack = stack.dropLast(1)) }
            true
        } else {
            false
        }
    }

    fun openSheet(sheet: SheetState?) {
        touchActivity()
        _uiState.update { it.copy(sheet = sheet) }
    }

    fun updateUiPrefs(newPrefs: UiPrefs) {
        prefs.edit()
            .putBoolean("oscuro", newPrefs.oscuro)
            .putInt("texto", newPrefs.texto)
            .putBoolean("contraste", newPrefs.contraste)
            .apply()
        _uiState.update { it.copy(uiPrefs = newPrefs) }
    }

    // ── Serialized persistence + hash-chained audit log ──
    private suspend fun persistState(state: AppState, key: String) {
        withContext(Dispatchers.IO) {
            val json = StateJsonCodec.encode(state)
            dao.put(AppStateEntity(key = key, json = json, updatedAt = System.currentTimeMillis()))
        }
    }

    fun mutate(
        casillaId: Long? = null,
        accion: String? = null,
        detalle: String = "",
        transform: (AppState) -> AppState
    ) {
        touchActivity()
        viewModelScope.launch {
            writeMutex.withLock {
                val cur = _uiState.value
                var next = transform(cur.db)
                val actor = cur.user
                if (casillaId != null && accion != null && actor != null) {
                    val prevHash = next.bitacora.lastOrNull { it.casillaId == casillaId }?.hash ?: SeedData.GENESIS
                    val ts = currentIso()
                    val hash = sha256(listOf(prevHash, casillaId, ts, actor.usuario, accion, detalle).joinToString("|"))
                    val entry = BitacoraEntry(
                        id = uid(),
                        casillaId = casillaId,
                        ts = ts,
                        usuario = actor.usuario,
                        nombre = actor.nombre,
                        accion = accion,
                        detalle = detalle,
                        prev = prevHash,
                        hash = hash
                    )
                    next = next.copy(bitacora = next.bitacora + entry)
                }
                val key = if (cur.simMode) "simulacro" else "estado"
                if (!cur.simMode) realSnapshot = next
                persistState(next, key)
                _uiState.update { it.copy(db = next, ahoraMs = currentClockMs()) }
                evaluateAmbientAlerts()
            }
        }
    }

    private fun patchCasilla(id: Long, fn: (Casilla) -> Casilla): (AppState) -> AppState = { d ->
        d.copy(casillas = d.casillas.map { if (it.id == id) fn(it) else it })
    }

    private fun useCloud(): Boolean = !_uiState.value.simMode && firebaseRepo.available

    private fun buildBitacoraEntry(
        casilla: Casilla,
        accion: String,
        detalle: String,
        actor: Usuario
    ): BitacoraEntry {
        val prevHash = _uiState.value.db.bitacora.lastOrNull { it.casillaId == casilla.id }?.hash
            ?: casilla.ultimoHash.ifBlank { SeedData.GENESIS }
        val ts = currentIso()
        val hash = sha256(listOf(prevHash, casilla.id, ts, actor.usuario, accion, detalle).joinToString("|"))
        return BitacoraEntry(
            id = uid(),
            casillaId = casilla.id,
            ts = ts,
            usuario = actor.usuario,
            nombre = actor.nombre,
            accion = accion,
            detalle = detalle,
            prev = prevHash,
            hash = hash,
            usuarioId = actor.id
        )
    }

    // ── Auth ──
    fun login(usuarioInput: String, pinInput: String) {
        val now = System.currentTimeMillis()
        if (now < lockUntilMs) {
            val sec = ((lockUntilMs - now) + 999) / 1000
            _uiState.update { it.copy(loginError = "Demasiados intentos. Espera $sec s.") }
            return
        }
        val uTrim = usuarioInput.trim()
        val pTrim = pinInput.trim()
        if (uTrim.isEmpty() || pTrim.isEmpty()) {
            _uiState.update { it.copy(loginError = "Escribe tu usuario y PIN.") }
            return
        }
        if (!firebaseRepo.available) {
            _uiState.update {
                it.copy(loginError = "Falta app/google-services.json para iniciar sesión en Firebase. Usa Modo simulacro para practicar.")
            }
            return
        }
        if (pTrim.length != 6 || !pTrim.all(Char::isDigit)) {
            _uiState.update { it.copy(loginError = "El PIN debe ser de 6 dígitos.") }
            return
        }
        _uiState.update { it.copy(loginBusy = true, loginError = "") }
        viewModelScope.launch {
            val result = firebaseRepo.signIn(uTrim, pTrim)
            result.onFailure { err ->
                failCount++
                val msg = if (failCount >= 5) {
                    failCount = 0
                    lockUntilMs = System.currentTimeMillis() + 30_000L
                    "Demasiados intentos. Espera 30 s."
                } else {
                    err.message ?: "Usuario o PIN incorrecto."
                }
                _uiState.update { it.copy(loginBusy = false, loginError = msg) }
            }.onSuccess { u ->
                failCount = 0
                lockUntilMs = 0L
                prevUrgCount = null
                prevAlertCount = null
                firebaseRepo.startDataListeners(u)
                val seenGuide = prefs.getBoolean("guia_vista_${u.rol.id}", false)
                val showGuide = !seenGuide && (u.rol == Rol.TITULAR || u.rol == Rol.CAPT)
                if (showGuide) prefs.edit().putBoolean("guia_vista_${u.rol.id}", true).apply()
                _uiState.update {
                    it.copy(
                        loginBusy = false,
                        loginError = "",
                        user = u,
                        backstack = listOf(AppRoute.Home),
                        sheet = if (showGuide) SheetState.Guia else null
                    )
                }
                touchActivity()
            }
        }
    }

    fun completeFirstTimeSetup(nombre: String, usuario: String, pin: String, confirmPin: String) {
        val nTrim = nombre.trim()
        val uTrim = usuario.trim().lowercase(Locale.ROOT)
        val pTrim = pin.trim()
        if (nTrim.isEmpty() || uTrim.isEmpty()) {
            _uiState.update { it.copy(loginError = "Escribe tu nombre y usuario.") }
            return
        }
        if (uTrim.contains(" ")) {
            _uiState.update { it.copy(loginError = "El usuario no debe tener espacios.") }
            return
        }
        if (pTrim.length != 6 || !pTrim.all(Char::isDigit)) {
            _uiState.update { it.copy(loginError = "El PIN debe tener exactamente 6 dígitos.") }
            return
        }
        if (pTrim != confirmPin.trim()) {
            _uiState.update { it.copy(loginError = "Los PIN no coinciden.") }
            return
        }
        _uiState.update { it.copy(loginBusy = true, loginError = "") }
        viewModelScope.launch {
            val seed = SeedData.estadoInicial(rosalesHist)
            val result = firebaseRepo.completeFirstTimeSetup(nTrim, uTrim, pTrim, seed, currentIso())
            result.onFailure { err ->
                _uiState.update { it.copy(loginBusy = false, loginError = err.message ?: "No se pudo completar el primer uso.") }
            }.onSuccess { admin ->
                firebaseRepo.startDataListeners(admin)
                _uiState.update {
                    it.copy(
                        loginBusy = false,
                        loginError = "",
                        user = admin,
                        setupStatus = SetupStatus.LISTO,
                        backstack = listOf(AppRoute.Home),
                        sheet = null
                    )
                }
                toast("Configuración inicial completada")
                touchActivity()
            }
        }
    }

    fun logout() {
        inactivityJob?.cancel()
        if (_uiState.value.simMode) {
            exitSimulacro()
            return
        }
        firebaseRepo.signOut()
        prevUrgCount = null
        prevAlertCount = null
        _uiState.update {
            it.copy(
                user = null,
                backstack = listOf(AppRoute.Home),
                sheet = null,
                loginError = "",
                recientes = emptyMap(),
                hasPendingWrites = false
            )
        }
    }

    // ── Modo Simulacro ──
    fun canShowSimulacro(): Boolean {
        if (!firebaseRepo.available) return true
        val db = _uiState.value.db
        if (!_uiState.value.setupSimulacroAllowed || !db.config.simulacro) return false
        val fecha = db.config.jornada.fecha
        return fecha.isBlank() || fecha != fechaLocal(System.currentTimeMillis())
    }

    fun enterSimulacro(rol: Rol) {
        viewModelScope.launch {
            if (!_uiState.value.simMode) {
                realSnapshot = _uiState.value.db
            }
            val savedSim = withContext(Dispatchers.IO) { dao.getJson("simulacro") }
            val simDb = savedSim?.let { StateJsonCodec.decode(it) } ?: SeedData.estadoSimulacro().also {
                persistState(it, "simulacro")
            }
            simRealStartMs = System.currentTimeMillis()
            val simUser = simDb.usuarios.firstOrNull { it.rol == rol } ?: simDb.usuarios.first()
            prevUrgCount = null
            prevAlertCount = null
            _uiState.update {
                it.copy(
                    simMode = true,
                    db = simDb,
                    user = simUser,
                    backstack = listOf(AppRoute.Home),
                    ahoraMs = simDb.simInicio ?: System.currentTimeMillis(),
                    sheet = SheetState.Guia,
                    loginError = ""
                )
            }
            toast("Entraste al modo simulacro")
        }
    }

    fun exitSimulacro() {
        inactivityJob?.cancel()
        viewModelScope.launch {
            val real = realSnapshot ?: withContext(Dispatchers.IO) { dao.getJson("estado") }
                ?.let { StateJsonCodec.decode(it) }
                ?.let { SeedData.normalizar(it, rosalesHist) }
                ?: SeedData.estadoInicial(rosalesHist)
            prevUrgCount = null
            prevAlertCount = null
            _uiState.update {
                it.copy(
                    simMode = false,
                    db = real,
                    user = null,
                    backstack = listOf(AppRoute.Home),
                    ahoraMs = System.currentTimeMillis(),
                    sheet = null,
                    recientes = emptyMap()
                )
            }
            toast("Saliste del simulacro. Tus datos reales siguen intactos.")
        }
    }

    fun resetSimulacro() {
        viewModelScope.launch {
            writeMutex.withLock {
                dao.delete("simulacro")
                PhotoStore.deleteByPrefix(getApplication(), "s-")
            }
            toast("Datos de práctica reiniciados")
        }
    }

    // ── Votos & Deshacer (VOTO SECRETO siempre; partido en memoria solo 2 min) ──
    fun registerVote(casilla: Casilla, elector: Elector, partido: String) {
        val fresh = _uiState.value.db.casillas.firstOrNull { it.id == casilla.id } ?: return
        val freshEl = fresh.padron.firstOrNull { it.id == elector.id } ?: return
        if (fresh.cerrada || freshEl.votoEmitido) {
            toast("Ese elector ya votó o la casilla está cerrada", true)
            return
        }
        val actor = _uiState.value.user ?: return
        val ts0 = currentIso()
        val nextJornada = abreJornada(fresh.jornada, ts0)
        if (useCloud()) {
            // NEVER store partido on elector, bitácora, Room, or logs!
            val entry = buildBitacoraEntry(fresh, "captura", "Folio ${freshEl.folio}", actor)
            firebaseRepo.commitVoteBatch(
                casillaId = fresh.id,
                electorId = freshEl.id,
                partido = partido,
                ts = ts0,
                jornada = nextJornada,
                bitacoraEntry = entry,
                actorUid = actor.id
            )
        } else {
            mutate(
                casillaId = fresh.id,
                accion = "captura",
                detalle = "Folio ${freshEl.folio}"
            ) { d ->
                patchCasilla(fresh.id) { c ->
                    val newVotes = c.votos + (partido to ((c.votos[partido] ?: 0) + 1))
                    val newPadron = c.padron.map { p ->
                        if (p.id == freshEl.id) p.copy(
                            votoEmitido = true,
                            voto = null,
                            ts = ts0,
                            por = actor.nombre
                        ) else p
                    }
                    c.copy(
                        ultimoEn = ts0,
                        jornada = nextJornada,
                        votos = newVotes,
                        padron = newPadron
                    )
                }(d)
            }
        }
        val exp = System.currentTimeMillis() + 120_000L
        _uiState.update { it.copy(recientes = it.recientes + (freshEl.id to RecentVote(partido, exp))) }
        vibrate(longArrayOf(0, 30))
        openSheet(null)
        toast("Voto registrado")
    }

    fun canUndoVote(elector: Elector): Boolean {
        val r = _uiState.value.recientes[elector.id] ?: return false
        return r.expMs > System.currentTimeMillis()
    }

    fun undoVote(casilla: Casilla, elector: Elector) {
        val r = _uiState.value.recientes[elector.id]
        if (r == null || r.expMs <= System.currentTimeMillis()) {
            toast("Con voto secreto solo se puede deshacer durante 2 minutos en el mismo teléfono", true)
            return
        }
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "deshacer", "Folio ${elector.folio}", actor)
            firebaseRepo.commitUndoVoteBatch(
                casillaId = casilla.id,
                electorId = elector.id,
                partidoEnMemoria = r.partido,
                ts = entry.ts,
                bitacoraEntry = entry,
                actorUid = actor.id
            )
        } else {
            mutate(
                casillaId = casilla.id,
                accion = "deshacer",
                detalle = "Folio ${elector.folio}"
            ) { d ->
                patchCasilla(casilla.id) { c ->
                    val curVal = c.votos[r.partido] ?: 0
                    val newVotes = c.votos + (r.partido to maxOf(0, curVal - 1))
                    val newPadron = c.padron.map { p ->
                        if (p.id == elector.id) p.copy(votoEmitido = false, voto = null, ts = null, por = null) else p
                    }
                    c.copy(votos = newVotes, padron = newPadron)
                }(d)
            }
        }
        _uiState.update { it.copy(recientes = it.recientes - elector.id) }
        openSheet(null)
        toast("Voto deshecho")
    }

    // ── Cierre, Reapertura & Verificación SHA-256 ──
    fun closeCasilla(casilla: Casilla) {
        viewModelScope.launch {
            val cur = _uiState.value.db.casillas.firstOrNull { it.id == casilla.id } ?: return@launch
            val actor = _uiState.value.user ?: return@launch
            val ultimo = _uiState.value.db.bitacora.lastOrNull { it.casillaId == casilla.id }?.hash
                ?: cur.ultimoHash.ifBlank { SeedData.GENESIS }
            val cierreEn = currentIso()
            val vObj = JSONObject().apply { votosDe(cur).forEach { (k, v) -> put(k, v) } }
            val payload = JSONObject()
                .put("id", cur.id)
                .put("votos", vObj)
                .put("votaron", votaron(cur))
                .put("padron", if (cur.padron.isNotEmpty()) cur.padron.size else cur.empadronadosDoc)
                .put("ultimo", ultimo)
                .put("cierreEn", cierreEn)
                .toString()
            val firma = withContext(Dispatchers.Default) { sha256(payload) }
            if (useCloud()) {
                val entry = buildBitacoraEntry(cur, "cierre", "Cierre y firma del acta", actor)
                firebaseRepo.commitCloseCasillaBatch(cur, cierreEn, firma, entry, actor.id, actor.nombre)
            } else {
                mutate(casillaId = casilla.id, accion = "cierre", detalle = "Cierre y firma del acta") { d ->
                    patchCasilla(casilla.id) { c -> c.copy(cerrada = true, cierreEn = cierreEn, firma = firma) }(d)
                }
            }
            vibrate(longArrayOf(0, 50, 50, 80))
            openSheet(null)
            toast("Casilla cerrada y firmada")
        }
    }

    fun reopenCasilla(casilla: Casilla) {
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "reapertura", "Casilla reabierta", actor)
            firebaseRepo.commitReopenCasillaBatch(casilla.id, entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "reapertura", detalle = "Casilla reabierta") { d ->
                patchCasilla(casilla.id) { c -> c.copy(cerrada = false, cierreEn = null, firma = null) }(d)
            }
        }
        openSheet(null)
        toast("Casilla reabierta")
    }

    fun verifyBitacora(casilla: Casilla) {
        viewModelScope.launch {
            val lista = _uiState.value.db.bitacora.filter { it.casillaId == casilla.id }
            val result = withContext(Dispatchers.Default) {
                var prev = SeedData.GENESIS
                for (i in lista.indices) {
                    val b = lista[i]
                    val h = sha256(listOf(prev, b.casillaId, b.ts, b.usuario, b.accion, b.detalle).joinToString("|"))
                    if (b.prev != prev || b.hash != h) {
                        return@withContext "Alteración detectada en el registro ${i + 1}" to true
                    }
                    prev = h
                }
                "Bitácora íntegra: ${lista.size} registros verificados" to false
            }
            toast(result.first, result.second)
        }
    }

    // ── Etapas de la Jornada ──
    fun markStage(casilla: Casilla, stageId: String) {
        val ts = currentIso()
        val label = SeedData.ETAPAS.firstOrNull { it.id == stageId }?.texto ?: stageId
        val j = casilla.jornada
        val nextJ = when (stageId) {
            "presente" -> j.copy(presente = j.presente ?: ts)
            "instalada" -> j.copy(presente = j.presente ?: ts, instalada = j.instalada ?: ts)
            "abierta" -> abreJornada(j, ts)
            else -> j
        }
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "etapa", label, actor)
            firebaseRepo.commitStageBatch(casilla.id, nextJ, entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "etapa", detalle = label) { d ->
                patchCasilla(casilla.id) { c -> c.copy(jornada = nextJ) }(d)
            }
        }
        vibrate(longArrayOf(0, 25))
        toast("Etapa marcada: $label")
    }

    fun undoLastStage(casilla: Casilla) {
        val j = casilla.jornada
        val nextJ = when {
            j.abierta != null && casilla.ultimoEn == null -> j.copy(abierta = null)
            j.instalada != null && j.abierta == null -> j.copy(instalada = null)
            j.presente != null && j.instalada == null -> j.copy(presente = null)
            else -> return
        }
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "deshacer_etapa", "Se revirtió la última etapa", actor)
            firebaseRepo.commitStageBatch(casilla.id, nextJ, entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "deshacer_etapa", detalle = "Se revirtió la última etapa") { d ->
                patchCasilla(casilla.id) { c -> c.copy(jornada = nextJ) }(d)
            }
        }
        toast("Última etapa deshecha")
    }

    // ── Ubicación GPS ──
    fun setCasillaLocation(casilla: Casilla, lat: Double, lng: Double) {
        val actor = _uiState.value.user ?: return
        val det = "${String.format(Locale.US, "%.5f", lat)}, ${String.format(Locale.US, "%.5f", lng)}"
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "ubicacion", det, actor)
            firebaseRepo.commitLocationBatch(casilla.id, lat, lng, entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "ubicacion", detalle = det) { d ->
                patchCasilla(casilla.id) { c -> c.copy(lat = lat, lng = lng) }(d)
            }
        }
        toast("Ubicación guardada")
    }

    // ── Incidencias ──
    fun reportIncidencia(casilla: Casilla, tipo: String, urgencia: String, texto: String, fotoUri: Uri?) {
        val actor = _uiState.value.user ?: return
        viewModelScope.launch {
            var fotoKey: String? = null
            var fotoHash: String? = null
            var compressed: PhotoStore.CompressedPhoto? = null
            if (fotoUri != null) {
                val key = (if (_uiState.value.simMode) "s-" else "") + uid()
                if (useCloud()) {
                    compressed = PhotoStore.saveCompressedForSync(getApplication(), fotoUri, key)
                    if (compressed != null) {
                        fotoKey = key
                        fotoHash = compressed.hash
                    } else {
                        toast("La foto no pudo comprimirse por debajo de 600 KB", true)
                    }
                } else {
                    val saved = PhotoStore.saveFromUri(getApplication(), fotoUri, key)
                    if (saved != null) {
                        fotoKey = key
                        fotoHash = saved.second
                    } else {
                        toast("La foto no se pudo guardar en este dispositivo", true)
                    }
                }
            }
            val inc = Incidencia(
                id = uid(),
                ts = currentIso(),
                tipo = tipo,
                texto = texto.trim(),
                por = actor.nombre,
                resuelta = false,
                urgencia = urgencia,
                foto = fotoKey,
                fotoHash = fotoHash
            )
            if (esUrgente(inc)) {
                ownUrgent = true
                viewModelScope.launch {
                    delay(2500L)
                    ownUrgent = false
                }
            }
            val det = "$tipo · $urgencia" + (if (fotoHash != null) " · foto ${fotoHash.take(12)}" else "")
            if (useCloud()) {
                val entry = buildBitacoraEntry(casilla, "incidencia", det, actor)
                firebaseRepo.commitIncidenciaBatch(casilla.id, inc, compressed, entry, actor.id, actor.nombre)
            } else {
                mutate(casillaId = casilla.id, accion = "incidencia", detalle = det) { d ->
                    patchCasilla(casilla.id) { c -> c.copy(incidencias = c.incidencias + inc) }(d)
                }
            }
            openSheet(if (esUrgente(inc)) SheetState.Juridico(casilla, inc) else null)
            toast(if (esUrgente(inc)) "Incidencia urgente registrada" else "Incidencia registrada")
        }
    }

    fun toggleIncidenciaResuelta(casilla: Casilla, inc: Incidencia) {
        val nextRes = !inc.resuelta
        val updated = inc.copy(resuelta = nextRes)
        val det = "${inc.tipo} → ${if (nextRes) "Resuelta" else "Reabierta"}"
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "incidencia_estado", det, actor)
            firebaseRepo.commitIncidenciaBatch(casilla.id, updated, null, entry, actor.id, actor.nombre)
        } else {
            mutate(casillaId = casilla.id, accion = "incidencia_estado", detalle = det) { d ->
                patchCasilla(casilla.id) { c ->
                    c.copy(incidencias = c.incidencias.map { if (it.id == inc.id) updated else it })
                }(d)
            }
        }
        toast(if (nextRes) "Incidencia marcada como resuelta" else "Incidencia reabierta")
    }

    // ── Acta Oficial ──
    fun saveActaOficial(
        casilla: Casilla,
        partidosRaw: Map<String, String>,
        nulosRaw: String,
        noRegRaw: String,
        nota: String,
        fotoUri: Uri?
    ): String? {
        val cols = _uiState.value.db.config.columnasActa
        val clean = limpiaActa(partidosRaw, nulosRaw, noRegRaw, cols)
        if (clean.malos.isNotEmpty() || clean.acta == null) {
            return "Revisa estos campos (solo enteros positivos): ${clean.malos.joinToString(", ")}"
        }
        val actor = _uiState.value.user ?: return "Sesión no iniciada."
        val baseActa = clean.acta
        viewModelScope.launch {
            var fotoKey = casilla.acta?.foto
            var fotoHash = casilla.acta?.fotoHash
            var compressed: PhotoStore.CompressedPhoto? = null
            if (fotoUri != null) {
                val key = (if (_uiState.value.simMode) "s-" else "") + uid()
                if (useCloud()) {
                    compressed = PhotoStore.saveCompressedForSync(getApplication(), fotoUri, key)
                    if (compressed != null) {
                        fotoKey = key
                        fotoHash = compressed.hash
                    } else {
                        toast("La foto no pudo comprimirse por debajo de 600 KB", true)
                    }
                } else {
                    val saved = PhotoStore.saveFromUri(getApplication(), fotoUri, key)
                    if (saved != null) {
                        fotoKey = key
                        fotoHash = saved.second
                    } else {
                        toast("La foto no se pudo guardar en este dispositivo", true)
                    }
                }
            }
            val ts = currentIso()
            val version = (casilla.actas.maxOfOrNull { it.version } ?: 0) + 1
            val payload = JSONObject()
                .put("casillaId", casilla.id)
                .put("version", version)
                .put("partidos", JSONObject().apply { baseActa.partidos.forEach { (k, v) -> put(k, v) } })
                .put("nulos", baseActa.nulos)
                .put("noReg", baseActa.noReg)
                .put("total", baseActa.total)
                .put("fotoHash", fotoHash ?: "")
                .put("ts", ts)
                .put("por", actor.nombre)
                .toString()
            val hash = withContext(Dispatchers.Default) { sha256(payload) }
            val finalActa = baseActa.copy(
                version = version,
                por = actor.nombre,
                porId = actor.id,
                ts = ts,
                hash = hash,
                foto = fotoKey,
                fotoHash = fotoHash,
                nota = nota.trim()
            )
            if (useCloud()) {
                val entry = buildBitacoraEntry(casilla, "acta", "Acta v$version · Total ${finalActa.total}", actor)
                firebaseRepo.commitActaOficialBatch(casilla.id, finalActa, compressed, entry, actor.id, actor.nombre)
            } else {
                mutate(
                    casillaId = casilla.id,
                    accion = "acta",
                    detalle = "Acta v$version · Total ${finalActa.total}"
                ) { d ->
                    patchCasilla(casilla.id) { c ->
                        c.copy(acta = finalActa, actas = c.actas + finalActa)
                    }(d)
                }
            }
            openSheet(null)
            toast("Acta oficial v$version guardada y firmada")
        }
        return null
    }

    fun getPhotoFile(key: String): File? = PhotoStore.getFile(getApplication(), key)

    // ── Gestión: Usuarios ──
    suspend fun changeOwnPin(viejo: String, nuevo: String): String? {
        val u = _uiState.value.user ?: return "Sesión no iniciada."
        if (nuevo.length != 6 || !nuevo.all(Char::isDigit)) return "El nuevo PIN debe tener exactamente 6 dígitos."
        if (useCloud()) {
            val err = firebaseRepo.changeOwnPin(u.usuario, viejo, nuevo)
            if (err == null) toast("PIN actualizado")
            return err
        }
        val oldHash = hashPin(u.usuario, viejo)
        if (oldHash != u.hash) return "El PIN actual no es correcto."
        val newHash = hashPin(u.usuario, nuevo)
        val updated = u.copy(hash = newHash)
        mutate { d -> d.copy(usuarios = d.usuarios.map { if (it.id == u.id) updated else it }) }
        _uiState.update { it.copy(user = updated) }
        toast("PIN actualizado")
        return null
    }

    suspend fun saveUsuario(
        id: String?,
        nombre: String,
        usuario: String,
        telefono: String,
        rol: Rol,
        municipioId: String?,
        casillas: List<Long>,
        pin: String
    ): String? {
        val actor = _uiState.value.user ?: return "Sesión no iniciada."
        val d = _uiState.value.db
        val uName = usuario.trim().lowercase(Locale.ROOT)
        if (id == null && d.usuarios.any { it.usuario.equals(uName, ignoreCase = true) }) {
            return "Ya existe un usuario con ese nombre."
        }
        val effectiveMunId = if (actor.rol == Rol.MPIO) actor.municipioId else municipioId
        val cleanPin = pin.trim()
        val cleanName = nombre.trim()
        if (useCloud()) {
            if (id != null) {
                val existing = d.usuarios.firstOrNull { it.id == id } ?: return "Usuario no encontrado."
                firebaseRepo.updateUsuario(id, cleanName, telefono, rol, effectiveMunId, casillas, existing.activo)
                toast("Usuario actualizado")
                return null
            } else {
                val res = firebaseRepo.createUsuarioWithSecondaryApp(
                    nombre = cleanName,
                    usuario = uName,
                    telefono = telefono,
                    rol = rol,
                    municipioId = effectiveMunId,
                    casillasIds = casillas,
                    pin = cleanPin,
                    creadoEn = currentIso()
                )
                return res.fold(
                    onSuccess = {
                        openSheet(
                            SheetState.Creds(
                                "PIN generado",
                                listOf(CredencialItem(uName, cleanName, rol, cleanPin))
                            )
                        )
                        toast("Usuario creado")
                        null
                    },
                    onFailure = { it.message ?: "No se pudo crear el usuario." }
                )
            }
        }
        if (id != null) {
            mutate { s ->
                s.copy(usuarios = s.usuarios.map { u ->
                    if (u.id == id) u.copy(
                        nombre = cleanName,
                        telefono = telefono.trim(),
                        rol = rol,
                        municipioId = effectiveMunId,
                        casillas = casillas
                    ) else u
                })
            }
            toast("Usuario actualizado")
        } else {
            val h = hashPin(uName, cleanPin)
            val newUser = Usuario(
                id = uid(),
                nombre = cleanName,
                usuario = uName,
                hash = h,
                rol = rol,
                casillas = casillas,
                municipioId = effectiveMunId,
                activo = true,
                telefono = telefono.trim(),
                creadoEn = currentIso()
            )
            mutate { s -> s.copy(usuarios = s.usuarios + newUser) }
            openSheet(
                SheetState.Creds(
                    "PIN generado",
                    listOf(CredencialItem(uName, cleanName, rol, cleanPin))
                )
            )
            toast("Usuario creado")
        }
        return null
    }

    fun toggleUsuarioActivo(u: Usuario) {
        if (useCloud()) {
            firebaseRepo.updateUsuario(
                uid = u.id,
                nombre = u.nombre,
                telefono = u.telefono,
                rol = u.rol,
                municipioId = u.municipioId,
                casillasIds = u.casillas,
                activo = !u.activo
            )
        } else {
            mutate { d -> d.copy(usuarios = d.usuarios.map { if (it.id == u.id) it.copy(activo = !it.activo) else it }) }
        }
        toast(if (u.activo) "Cuenta desactivada" else "Cuenta reactivada")
    }

    fun resetUsuarioPin(u: Usuario) {
        if (useCloud()) {
            toast("En Firebase, cada usuario cambia su PIN con su PIN actual o el administrador lo restablece desde la Consola de Firebase.", true)
            return
        }
        viewModelScope.launch {
            val pin = pinAleatorio()
            val h = hashPin(u.usuario, pin)
            mutate { d -> d.copy(usuarios = d.usuarios.map { if (it.id == u.id) it.copy(hash = h) else it }) }
            openSheet(SheetState.Creds("Nuevo PIN", listOf(CredencialItem(u.usuario, u.nombre, u.rol, pin))))
        }
    }

    fun createInitialAccounts() {
        viewModelScope.launch {
            val cur = _uiState.value.db
            val lista = mutableListOf<CredencialItem>()
            val nuevos = mutableListOf<Usuario>()
            val usados = cur.usuarios.map { it.usuario.lowercase(Locale.ROOT) }.toMutableSet()
            val cloud = useCloud()

            fun libre(base: String, alt: String = ""): String {
                var n = base
                if (n in usados && alt.isNotEmpty()) n = base + alt
                var k = 2
                var m = n
                while (m in usados) m = "$n${k++}"
                return m
            }

            fun mismo(a: List<Long>, b: List<Long>): Boolean =
                a.size == b.size && a.all { it in b }

            suspend fun agregar(baseUser: String, alt: String, nombre: String, rol: Rol, casIds: List<Long>, munId: String?, existe: Boolean) {
                if (existe) {
                    lista.add(CredencialItem(baseUser, nombre, rol, "(ya existía)"))
                    return
                }
                val uName = libre(baseUser, alt)
                val pin = pinAleatorio()
                usados.add(uName)
                if (cloud) {
                    val res = firebaseRepo.createUsuarioWithSecondaryApp(
                        nombre = nombre,
                        usuario = uName,
                        telefono = "",
                        rol = rol,
                        municipioId = munId,
                        casillasIds = casIds,
                        pin = pin,
                        creadoEn = currentIso()
                    )
                    if (res.isSuccess) {
                        lista.add(CredencialItem(uName, nombre, rol, pin))
                    } else {
                        lista.add(CredencialItem(uName, nombre, rol, "Error"))
                    }
                } else {
                    nuevos.add(
                        Usuario(
                            id = uid(),
                            nombre = nombre,
                            usuario = uName,
                            hash = hashPin(uName, pin),
                            rol = rol,
                            casillas = casIds,
                            municipioId = munId,
                            activo = true
                        )
                    )
                    lista.add(CredencialItem(uName, nombre, rol, pin))
                }
            }

            for (m in cur.municipios) {
                val cs = cur.casillas.filter { it.municipioId == m.id }
                if (cs.isEmpty()) continue
                agregar(
                    "cm${slug(m.nombre)}", "", "Coord. de Municipio ${m.nombre}",
                    Rol.MPIO, emptyList(), m.id,
                    cur.usuarios.any { it.rol == Rol.MPIO && it.municipioId == m.id }
                )
                for (z in cs.map { it.zona }.distinct()) {
                    val ids = cs.filter { it.zona == z }.map { it.id }
                    agregar(
                        "cz${slug(z)}", slug(m.nombre), "Coord. Zona $z (${m.nombre})",
                        Rol.ZONA, ids, m.id,
                        cur.usuarios.any { it.rol == Rol.ZONA && mismo(it.casillas, ids) }
                    )
                }
                for (sc in cs.map { it.seccion }.distinct()) {
                    val ids = cs.filter { it.seccion == sc }.map { it.id }
                    agregar(
                        "t$sc", "", "Titular sección $sc",
                        Rol.TITULAR, ids, m.id,
                        cur.usuarios.any { it.rol == Rol.TITULAR && mismo(it.casillas, ids) }
                    )
                }
            }
            if (lista.isEmpty()) {
                toast("Agrega casillas antes de crear cuentas", true)
                return@launch
            }
            if (!cloud) mutate { d -> d.copy(usuarios = d.usuarios + nuevos) }
            openSheet(SheetState.Creds("Credenciales generadas", lista))
        }
    }

    // ── Gestión: Municipios, Casillas, Padrón ──
    fun saveMunicipio(id: String?, nombreInput: String): String? {
        val nombre = nombreInput.trim()
        if (nombre.isEmpty()) return "Escribe el nombre del municipio."
        if (_uiState.value.db.municipios.any { it.id != id && norm(it.nombre) == norm(nombre) }) {
            return "Ya existe un municipio con ese nombre."
        }
        if (useCloud()) {
            val mun = Municipio(id ?: uid(), nombre)
            val affected = if (id != null) _uiState.value.db.casillas.filter { it.municipioId == id } else emptyList()
            firebaseRepo.saveMunicipio(mun, affected)
            toast(if (id != null) "Municipio actualizado" else "Municipio agregado")
            return null
        }
        if (id != null) {
            mutate { d ->
                d.copy(
                    municipios = d.municipios.map { if (it.id == id) it.copy(nombre = nombre) else it },
                    casillas = d.casillas.map { if (it.municipioId == id) it.copy(municipio = nombre) else it }
                )
            }
            toast("Municipio actualizado")
        } else {
            mutate { d -> d.copy(municipios = d.municipios + Municipio(uid(), nombre)) }
            toast("Municipio agregado")
        }
        return null
    }

    fun deleteMunicipio(m: Municipio) {
        if (_uiState.value.db.casillas.any { it.municipioId == m.id }) {
            toast("Primero elimina o mueve sus casillas", true)
            return
        }
        if (useCloud()) {
            firebaseRepo.deleteMunicipio(m.id)
        } else {
            mutate { d ->
                d.copy(
                    municipios = d.municipios.filterNot { it.id == m.id },
                    usuarios = d.usuarios.map { if (it.municipioId == m.id) it.copy(activo = false) else it }
                )
            }
        }
        toast("Municipio eliminado")
    }

    fun saveCasilla(
        id: Long?,
        seccion: String,
        casilla: String,
        zona: String,
        municipioId: String,
        lugar: String,
        ubicacion: String,
        lat: Double?,
        lng: Double?
    ) {
        val m = _uiState.value.db.municipios.firstOrNull { it.id == municipioId }
        val nombre = "$seccion-$casilla" + if (lugar.isNotBlank()) " · $lugar" else ""
        if (useCloud()) {
            if (id != null) {
                val existing = _uiState.value.db.casillas.firstOrNull { it.id == id } ?: return
                firebaseRepo.saveCasillaFull(
                    existing.copy(
                        seccion = seccion,
                        casilla = casilla,
                        zona = zona,
                        municipioId = municipioId,
                        municipio = m?.nombre ?: existing.municipio,
                        nombre = nombre,
                        ubicacion = ubicacion,
                        lat = lat,
                        lng = lng
                    ),
                    isCreate = false
                )
            } else {
                val newCas = Casilla(
                    id = System.currentTimeMillis(),
                    seccion = seccion,
                    casilla = casilla,
                    zona = zona,
                    municipioId = municipioId,
                    municipio = m?.nombre ?: "",
                    nombre = nombre,
                    ubicacion = ubicacion,
                    lat = lat,
                    lng = lng
                )
                firebaseRepo.saveCasillaFull(newCas, isCreate = true)
            }
            toast("Casilla guardada")
            return
        }
        if (id != null) {
            mutate { d ->
                d.copy(casillas = d.casillas.map { c ->
                    if (c.id == id) c.copy(
                        seccion = seccion,
                        casilla = casilla,
                        zona = zona,
                        municipioId = municipioId,
                        municipio = m?.nombre ?: c.municipio,
                        nombre = nombre,
                        ubicacion = ubicacion,
                        lat = lat,
                        lng = lng
                    ) else c
                })
            }
        } else {
            val newCas = Casilla(
                id = System.currentTimeMillis(),
                seccion = seccion,
                casilla = casilla,
                zona = zona,
                municipioId = municipioId,
                municipio = m?.nombre ?: "",
                nombre = nombre,
                ubicacion = ubicacion,
                lat = lat,
                lng = lng
            )
            mutate { d -> d.copy(casillas = d.casillas + newCas) }
        }
        toast("Casilla guardada")
    }

    fun deleteCasilla(c: Casilla) {
        if (useCloud()) {
            if (c.cerrada || votaron(c) > 0) {
                toast("Solo se pueden eliminar casillas abiertas y sin votos", true)
                return
            }
            firebaseRepo.deleteCasilla(c.id)
        } else {
            mutate { d ->
                d.copy(
                    casillas = d.casillas.filterNot { it.id == c.id },
                    usuarios = d.usuarios.map { u -> u.copy(casillas = u.casillas.filterNot { it == c.id }) }
                )
            }
        }
        toast("Casilla eliminada")
    }

    fun importCasillas(texto: String) {
        val actor = _uiState.value.user ?: return
        val cur = _uiState.value.db
        val muns = cur.municipios.toMutableList()
        val munsNuevos = mutableListOf<Municipio>()
        val nuevas = mutableListOf<Casilla>()
        var omit = 0
        fun llave(mid: String, a: String, b: String) = "$mid|$a|$b".lowercase(Locale.ROOT)
        val vistas = cur.casillas.map { llave(it.municipioId, it.seccion, it.casilla) }.toMutableSet()

        texto.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { idx, line ->
            val parts = line.split(Regex("[,;\\t]")).map { it.trim() }
            val mn = parts.getOrNull(0) ?: ""
            val zona = parts.getOrNull(1) ?: ""
            val sec = parts.getOrNull(2) ?: ""
            val cas = parts.getOrNull(3) ?: ""
            val lugar = parts.getOrNull(4) ?: ""
            val ubic = parts.getOrNull(5) ?: ""
            if (norm(mn) == "municipio") return@forEachIndexed
            if (mn.isEmpty() || zona.isEmpty() || sec.isEmpty() || cas.isEmpty()) {
                omit++; return@forEachIndexed
            }
            var m = muns.firstOrNull { norm(it.nombre) == norm(mn) }
            if (m == null) {
                if (actor.rol != Rol.ADMIN) { omit++; return@forEachIndexed }
                m = Municipio(uid(), mn)
                muns.add(m)
                munsNuevos.add(m)
            }
            if (actor.rol == Rol.MPIO && m.id != actor.municipioId) { omit++; return@forEachIndexed }
            val k = llave(m.id, sec, cas)
            if (!vistas.add(k)) { omit++; return@forEachIndexed }
            nuevas.add(
                Casilla(
                    id = System.currentTimeMillis() + idx,
                    seccion = sec,
                    casilla = cas,
                    zona = zona,
                    municipioId = m.id,
                    municipio = m.nombre,
                    nombre = "$sec-$cas" + if (lugar.isNotEmpty()) " · $lugar" else "",
                    ubicacion = ubic
                )
            )
        }
        if (nuevas.isEmpty()) {
            toast("No hay casillas nuevas que importar", true)
            return
        }
        if (useCloud()) {
            firebaseRepo.importCasillas(munsNuevos, nuevas)
        } else {
            mutate { d -> d.copy(municipios = muns, casillas = d.casillas + nuevas) }
        }
        toast("${nuevas.size} casillas importadas" + if (omit > 0) ", $omit omitidas por duplicado o incompletas" else "")
    }

    fun savePersona(casilla: Casilla, electorId: String?, nombre: String, folio: String) {
        val actor = _uiState.value.user ?: return
        if (electorId == null && casilla.padron.size >= SeedData.MAX_PADRON) {
            toast("La casilla ya tiene el máximo de ${SeedData.MAX_PADRON} electores", true)
            return
        }
        if (useCloud()) {
            if (electorId != null) {
                toast("Por las reglas de seguridad, para cambiar nombre o folio elimina y vuelve a agregar al elector.", true)
                return
            }
            val newEl = Elector(uid(), nombre.trim(), folio.trim())
            val entry = buildBitacoraEntry(casilla, "alta_padron", "Folio $folio", actor)
            firebaseRepo.saveElector(casilla.id, newEl, casilla.padron.size + 1, entry, actor.id)
            toast("Elector agregado")
            return
        }
        mutate(
            casillaId = casilla.id,
            accion = if (electorId != null) "edicion_padron" else "alta_padron",
            detalle = "Folio $folio"
        ) { d ->
            patchCasilla(casilla.id) { c ->
                val newPad = if (electorId != null) {
                    c.padron.map { p -> if (p.id == electorId) p.copy(nombre = nombre.trim(), folio = folio.trim()) else p }
                } else {
                    c.padron + Elector(uid(), nombre.trim(), folio.trim())
                }
                c.copy(padron = newPad)
            }(d)
        }
        toast(if (electorId != null) "Elector actualizado" else "Elector agregado")
    }

    fun deletePersona(casilla: Casilla, elector: Elector) {
        val actor = _uiState.value.user ?: return
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "baja_padron", "Folio ${elector.folio}", actor)
            firebaseRepo.deleteElector(casilla.id, elector.id, maxOf(0, casilla.padron.size - 1), entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "baja_padron", detalle = "Folio ${elector.folio}") { d ->
                patchCasilla(casilla.id) { c ->
                    c.copy(padron = c.padron.filterNot { it.id == elector.id })
                }(d)
            }
        }
        toast("Elector eliminado")
    }

    fun importPadron(casilla: Casilla, texto: String) {
        val actor = _uiState.value.user ?: return
        val vistos = casilla.padron.map { it.folio.lowercase(Locale.ROOT) }.toMutableSet()
        val nuevos = mutableListOf<Elector>()
        var omit = 0
        var exceso = 0
        val cupo = SeedData.MAX_PADRON - casilla.padron.size
        texto.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEachIndexed { idx, line ->
            val parts = line.split(Regex("[,;\\t]"))
            val nombre = parts.getOrNull(0)?.trim() ?: ""
            val folio = parts.getOrNull(1)?.trim()?.ifEmpty { null } ?: "S/F-${casilla.padron.size + idx + 1}"
            if (nombre.isEmpty() || !vistos.add(folio.lowercase(Locale.ROOT))) {
                omit++; return@forEachIndexed
            }
            if (nuevos.size >= cupo) {
                exceso++; return@forEachIndexed
            }
            nuevos.add(Elector(uid(), nombre, folio))
        }
        if (nuevos.isEmpty()) {
            toast(
                if (exceso > 0) "La casilla ya tiene el máximo de ${SeedData.MAX_PADRON} electores"
                else "No hay electores nuevos que agregar",
                true
            )
            return
        }
        if (useCloud()) {
            val entry = buildBitacoraEntry(casilla, "alta_padron", "${nuevos.size} electores", actor)
            firebaseRepo.importPadron(casilla.id, nuevos, casilla.padron.size + nuevos.size, entry, actor.id)
        } else {
            mutate(casillaId = casilla.id, accion = "alta_padron", detalle = "${nuevos.size} electores") { d ->
                patchCasilla(casilla.id) { c -> c.copy(padron = c.padron + nuevos) }(d)
            }
        }
        toast(
            "${nuevos.size} agregados" +
                (if (omit > 0) ", $omit omitidos" else "") +
                (if (exceso > 0) ", $exceso fuera del máximo" else "")
        )
    }

    // ── Gestión: Metas, Histórico, Ajustes, Sistema ──
    fun updateConfig(transform: (AppConfig) -> AppConfig) {
        if (useCloud()) {
            val prev = _uiState.value.db.config
            val next = transform(prev).copy(secreto = true)
            firebaseRepo.saveAjustes(next, currentIso(), updateSetupSimulacro = next.simulacro != prev.simulacro)
        } else {
            mutate { d -> d.copy(config = transform(d.config)) }
        }
    }

    fun setMetaManual(sec: String, value: Int?) {
        if (useCloud()) {
            firebaseRepo.saveMeta(sec, value)
        } else {
            mutate { d ->
                val m = if (value == null) d.metas - sec else d.metas + (sec to value)
                d.copy(metas = m)
            }
        }
    }

    fun importMetasCsv(texto: String) {
        val res = importaMetas(texto)
        if (res.metas.isEmpty()) {
            toast("No se encontraron metas válidas", true)
            return
        }
        if (useCloud()) {
            firebaseRepo.importMetas(res.metas)
        } else {
            mutate { d -> d.copy(metas = d.metas + res.metas) }
        }
        toast("${res.metas.size} metas importadas" + if (res.omitidas > 0) ", ${res.omitidas} omitidas" else "")
    }

    fun importHistoricoCsv(texto: String, anioDefecto: String) {
        val res = importaHistorico(texto, anioDefecto.trim())
        if (res.datos.isEmpty()) {
            toast(res.errores.firstOrNull() ?: "No se pudo leer el archivo histórico", true)
            return
        }
        if (useCloud()) {
            firebaseRepo.importHistorico(res.datos)
        } else {
            mutate { d -> d.copy(historico = mezclaHistorico(d.historico, res.datos)) }
        }
        toast("Histórico importado: ${res.filas} filas" + if (res.errores.isNotEmpty()) " (${res.errores.size} avisos)" else "")
    }

    fun deleteHistoricoAnio(anio: String) {
        if (useCloud()) {
            val secs = _uiState.value.db.historico[anio]?.keys ?: emptySet()
            firebaseRepo.deleteHistoricoAnio(anio, secs)
        } else {
            mutate { d -> d.copy(historico = d.historico - anio) }
        }
        toast("Histórico $anio eliminado")
    }

    fun restoreRosalesHist() {
        if (useCloud()) {
            firebaseRepo.importHistorico(rosalesHist)
        } else {
            mutate { d -> d.copy(historico = mezclaHistorico(d.historico, rosalesHist)) }
        }
        toast("Histórico de Rosales (2018–2024) restablecido")
    }

    fun migrateRoomToFirestore() {
        if (_uiState.value.migrando || !useCloud()) return
        if (_uiState.value.user?.rol != Rol.ADMIN) {
            toast("Solo el administrador puede subir datos locales.", true)
            return
        }
        _uiState.update { it.copy(migrando = true) }
        viewModelScope.launch {
            val savedJson = withContext(Dispatchers.IO) { dao.getJson("estado") }
            if (savedJson.isNullOrBlank()) {
                _uiState.update { it.copy(migrando = false) }
                toast("No hay datos previos en Room en este teléfono.")
                return@launch
            }
            val roomState = StateJsonCodec.decode(savedJson)?.let { SeedData.normalizar(it, rosalesHist) }
            if (roomState == null) {
                _uiState.update { it.copy(migrando = false) }
                toast("No se pudieron leer los datos de Room.", true)
                return@launch
            }
            val res = firebaseRepo.migrateRoomToFirestore(roomState, currentIso())
            _uiState.update { it.copy(migrando = false) }
            res.onSuccess { msg -> toast(msg) }
                .onFailure { err -> toast(err.message ?: "Error al subir datos locales.", true) }
        }
    }

    fun restoreBackupJson(json: String): String? {
        if (useCloud()) {
            toast("La restauración JSON es solo local. Usa «Subir datos de este teléfono» para migrar datos de Room a la nube.", true)
            return "No disponible en modo nube."
        }
        val decoded = StateJsonCodec.decode(json) ?: return "El archivo de respaldo no es válido."
        val normDb = SeedData.normalizar(decoded, rosalesHist)
        mutate { normDb }
        toast("Respaldo restaurado correctamente")
        return null
    }

    fun exportBackupJson(): String = StateJsonCodec.encode(_uiState.value.db)

    fun loadSampleData(porCasilla: Int) {
        if (useCloud()) {
            toast("Los datos de prueba solo se cargan en modo simulacro.", true)
            return
        }
        val cap = minOf(SeedData.MAX_PADRON, porCasilla)
        mutate { d ->
            val updated = d.casillas.mapIndexed { ci, c ->
                if (c.padron.isNotEmpty()) return@mapIndexed c
                val votes = emptyVotos().toMutableMap()
                val emits = (cap * (0.42 + (ci % 4) * 0.08)).toInt()
                val ts = currentIso()
                val pad = List(cap) { k ->
                    val voted = k < emits
                    val p = PARTIDOS[(k * 3 + ci) % 7].id
                    if (voted) votes[p] = (votes[p] ?: 0) + 1
                    Elector(
                        id = uid(),
                        nombre = "${SeedData.NOMBRES[(k + ci) % SeedData.NOMBRES.size]} ${SeedData.APELLIDOS[(k * 3 + ci) % SeedData.APELLIDOS.size]} ${SeedData.APELLIDOS[(k + 5 * ci) % SeedData.APELLIDOS.size]}",
                        folio = "${100000 + ci * 1000 + k + 1}",
                        votoEmitido = voted,
                        voto = null,
                        ts = if (voted) ts else null
                    )
                }
                c.copy(
                    padron = pad,
                    votos = votes,
                    jornada = abreJornada(c.jornada, ts),
                    ultimoEn = if (emits > 0) ts else c.ultimoEn
                )
            }
            d.copy(casillas = updated)
        }
        toast("Datos de prueba cargados ($cap electores/casilla vacía)")
    }

    fun wipeAllData() {
        viewModelScope.launch {
            val fresh = SeedData.estadoInicial(rosalesHist)
            writeMutex.withLock {
                PhotoStore.clearAll(getApplication())
                persistState(fresh, "estado")
                realSnapshot = fresh
            }
            _uiState.update {
                it.copy(
                    db = fresh,
                    user = null,
                    backstack = listOf(AppRoute.Home),
                    sheet = null,
                    recientes = emptyMap()
                )
            }
            toast("Datos locales restablecidos")
        }
    }
}
