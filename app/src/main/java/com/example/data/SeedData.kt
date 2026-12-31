package com.example.data

import java.util.Calendar

object SeedData {
    val GENESIS: String = "0".repeat(64)
    const val MAX_PADRON = 1000

    private data class SeedRow(
        val id: Long,
        val seccion: String,
        val casilla: String,
        val zona: String,
        val nombre: String,
        val ubicacion: String
    )

    private val SEED = listOf(
        SeedRow(1, "2528", "B", "Centro", "2528-B · Niños Héroes (Rosales)", "Escuela Primaria Niños Héroes, Col. Víctor Rosales"),
        SeedRow(2, "2528", "C01", "Centro", "2528-C01 · Niños Héroes (Rosales)", "Escuela Primaria Niños Héroes, Col. Víctor Rosales"),
        SeedRow(3, "2528", "C02", "Centro", "2528-C02 · Niños Héroes (Rosales)", "Escuela Primaria Niños Héroes, Col. Víctor Rosales"),
        SeedRow(4, "2529", "B", "Centro", "2529-B · M. Aguilar Sáenz (Rosales)", "Escuela Primaria Profr. Manuel Aguilar Sáenz, Col. Centro"),
        SeedRow(5, "2529", "C01", "Centro", "2529-C01 · M. Aguilar Sáenz (Rosales)", "Escuela Primaria Profr. Manuel Aguilar Sáenz, Col. Centro"),
        SeedRow(6, "2530", "B", "Centro", "2530-B · Rarajipame (Rosales)", "Escuela Primaria Federal Rarajipame, Col. Primero de Mayo"),
        SeedRow(7, "2530", "C01", "Centro", "2530-C01 · Rarajipame (Rosales)", "Escuela Primaria Federal Rarajipame, Col. Primero de Mayo"),
        SeedRow(8, "2531", "B", "Centro", "2531-B · Benito Juárez (Rosales)", "Escuela Primaria Benito Juárez, Col. Centro"),
        SeedRow(9, "2531", "C01", "Centro", "2531-C01 · Benito Juárez (Rosales)", "Escuela Primaria Benito Juárez, Col. Centro"),
        SeedRow(10, "2531", "C02", "Centro", "2531-C02 · Benito Juárez (Rosales)", "Escuela Primaria Benito Juárez, Col. Centro"),
        SeedRow(11, "2532", "B", "Centro", "2532-B · Melchor Ocampo (Sta. Rita)", "Escuela Primaria Melchor Ocampo, Santa Rita de Casia"),
        SeedRow(12, "2533", "B", "Centro", "2533-B · Telebachillerato (San José)", "Telebachillerato Núm. 86107 Juan Álvarez"),
        SeedRow(13, "2542", "B", "Centro", "2542-B · Miguel Hidalgo (El Molino)", "Escuela Primaria Federal Miguel Hidalgo, El Molino"),
        SeedRow(14, "2542", "C01", "Centro", "2542-C01 · Miguel Hidalgo (El Molino)", "Escuela Primaria Federal Miguel Hidalgo, El Molino"),
        SeedRow(15, "2542", "C02", "Centro", "2542-C02 · Miguel Hidalgo (El Molino)", "Escuela Primaria Federal Miguel Hidalgo, El Molino"),
        SeedRow(16, "2543", "B", "Centro", "2543-B · Miguel Hidalgo (La Garita)", "Escuela Primaria Miguel Hidalgo, La Garita"),
        SeedRow(17, "2534", "B", "Norte", "2534-B · Benito Juárez (Barranco Blanco)", "Escuela Primaria Benito Juárez, Ejido Barranco Blanco"),
        SeedRow(18, "2535", "B", "Norte", "2535-B · A. López Mateos (Orinda)", "Escuela Primaria Adolfo López Mateos, Orinda"),
        SeedRow(19, "2539", "B", "Norte", "2539-B · V. Carranza (Loma Linda)", "Escuela Primaria Venustiano Carranza, Loma Linda"),
        SeedRow(20, "2544", "B", "Norte", "2544-B · Evolución Juvenil (Km. 99)", "Escuela Primaria Evolución Juvenil Núm. 2307, Kilómetro 99"),
        SeedRow(21, "2544", "C01", "Norte", "2544-C01 · Evolución Juvenil (Km. 99)", "Escuela Primaria Evolución Juvenil Núm. 2307, Kilómetro 99"),
        SeedRow(22, "2537", "B", "Sur", "2537-B · CECyTECH (Cong. Ortiz)", "CECyTECH EMSAD Núm. 25, Congregación Ortiz"),
        SeedRow(23, "2537", "C01", "Sur", "2537-C01 · CECyTECH (Cong. Ortiz)", "CECyTECH EMSAD Núm. 25, Congregación Ortiz"),
        SeedRow(24, "2538", "B", "Sur", "2538-B · Sec. Est. 3053 (Cong. Ortiz)", "Escuela Secundaria Estatal Núm. 3053, Congregación Ortiz"),
        SeedRow(25, "2538", "C01", "Sur", "2538-C01 · Sec. Est. 3053 (Cong. Ortiz)", "Escuela Secundaria Estatal Núm. 3053, Congregación Ortiz"),
        SeedRow(26, "2540", "B", "Sur", "2540-B · Oralia Méndez (San Valentín)", "Escuela Primaria Oralia Méndez, San Valentín"),
        SeedRow(27, "2541", "B", "Sur", "2541-B · Cristóbal Colón (Ex Hac. Delicias)", "Escuela Primaria Cristóbal Colón, Ex Hacienda Delicias")
    )

    val NOMBRES = listOf(
        "María", "José", "Ana", "Luis", "Carmen", "Pedro", "Rosa", "Jorge", "Elena", "Miguel",
        "Lucía", "Raúl", "Sofía", "Héctor", "Patricia", "Ramón", "Alma", "Víctor", "Dulce", "Iván"
    )
    val APELLIDOS = listOf(
        "Hernández", "Ramírez", "Gómez", "Soto", "Ruiz", "Lara", "Márquez", "Ortiz",
        "Varela", "Chávez", "Prieto", "Domínguez", "Aguirre", "Nava", "Cano", "Esparza"
    )

    val TIPOS_INC = listOf(
        "Apertura tardía",
        "Falta de material",
        "Conflicto o disturbio",
        "Problema técnico",
        "Otro"
    )

    val ETAPAS = listOf(
        EtapaDef("presente", "Presente", "Ya llegué a la casilla"),
        EtapaDef("instalada", "Instalada", "Casilla instalada"),
        EtapaDef("abierta", "Votación abierta", "Abrió la votación")
    )

    val URGENCIAS = listOf(
        "normal" to "Normal",
        "alta" to "Alta",
        "critica" to "Crítica"
    )

    val ALERTA_CORTA = mapOf(
        "sin_instalar" to "Sin instalar",
        "sin_abrir" to "Sin abrir",
        "sin_reporte" to "Sin votos",
        "hora_cierre" to "Pasó el cierre",
        "acta_pendiente" to "Acta pendiente",
        "inc_critica" to "Incidencia crítica",
        "inc_alta" to "Incidencia urgente"
    )

    val MUNI_CHIH: List<String?> = listOf(
        null, "Ahumada", "Aldama", "Allende", "Aquiles Serdán", "Ascensión", "Bachíniva", "Balleza",
        "Batopilas", "Bocoyna", "Buenaventura", "Camargo", "Carichí", "Casas Grandes", "Coronado",
        "Coyame del Sotol", "La Cruz", "Cuauhtémoc", "Cusihuiriachi", "Chihuahua", "Chínipas",
        "Delicias", "Dr. Belisario Domínguez", "Galeana", "Santa Isabel", "Gómez Farías",
        "Gran Morelos", "Guachochi", "Guadalupe", "Guadalupe y Calvo", "Guazapares", "Guerrero",
        "Hidalgo del Parral", "Huejotitán", "Ignacio Zaragoza", "Janos", "Jiménez", "Juárez",
        "Julimes", "López", "Madera", "Maguarichi", "Manuel Benavides", "Matachí", "Matamoros",
        "Meoqui", "Morelos", "Moris", "Namiquipa", "Nonoava", "Nuevo Casas Grandes", "Ocampo",
        "Ojinaga", "Praxedis G. Guerrero", "Riva Palacio", "Rosales", "Rubio",
        "San Francisco de Borja", "San Francisco de Conchos", "San Francisco del Oro",
        "Santa Bárbara", "Satevó", "Saucillo", "Temósachic", "El Tule", "Urique", "Uruachi",
        "Valle de Zaragoza"
    )

    val TIPO_SEC = mapOf(2 to "Urbana", 3 to "Mixta", 4 to "Rural")

    data class GuiaStep(val iconKey: String, val titulo: String, val texto: String)

    val GUIA = listOf(
        GuiaStep(
            "reloj",
            "Marca cada etapa",
            "Al llegar toca «Ya llegué». Al instalar la casilla, «Casilla instalada». Cuando empiece la votación, «Abrió la votación». Así tu coordinador sabe en qué etapa va tu casilla."
        ),
        GuiaStep(
            "lista",
            "Registra cada voto",
            "Entra a «Capturar», busca al elector por nombre o folio, toca «Votar» y elige el partido. Si te equivocas puedes deshacer durante 2 minutos."
        ),
        GuiaStep(
            "alerta",
            "Reporta problemas con foto",
            "En la casilla toca «Reportar incidencia»: elige el tipo, la urgencia y toma una foto. Si es alta o crítica, la app te muestra cómo llamar al jurídico."
        ),
        GuiaStep(
            "candado",
            "Cierra y captura el acta",
            "Al terminar toca «Cerrar y firmar casilla». Después captura las cifras del acta oficial y toma su foto: queda firmada con SHA-256."
        ),
        GuiaStep(
            "telefono",
            "Pide ayuda en un toque",
            "En «Contactos de esta casilla» llamas o escribes por WhatsApp a tu coordinador. «Cómo llegar» abre Google Maps con la ruta a la casilla."
        )
    )

    fun estadoInicial(rosalesHist: Map<String, Map<String, HistoricoSeccion>> = emptyMap()): AppState {
        return AppState(
            casillas = SEED.map { r ->
                Casilla(
                    id = r.id,
                    seccion = r.seccion,
                    casilla = r.casilla,
                    zona = r.zona,
                    municipioId = "rosales",
                    municipio = "Rosales",
                    nombre = r.nombre,
                    ubicacion = r.ubicacion
                )
            },
            usuarios = listOf(
                Usuario(
                    id = "admin",
                    nombre = "Administrador",
                    usuario = "admin",
                    hash = "",
                    rol = Rol.ADMIN,
                    casillas = emptyList(),
                    activo = true
                )
            ),
            municipios = listOf(Municipio("rosales", "Rosales")),
            bitacora = emptyList(),
            config = AppConfig(),
            historico = rosalesHist,
            metas = emptyMap(),
            simulacro = false,
            simInicio = null
        )
    }

    fun estadoSimulacro(): AppState {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 11)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val baseMs = cal.timeInMillis
        fun t(min: Int): String = formatIsoUtc(baseMs + min * 60_000L)

        data class SimDef(val sec: String, val cas: String, val zona: String, val lugar: String, val caso: String)
        val defs = listOf(
            SimDef("9001", "B", "Norte", "Escuela Primaria Práctica 1", "ok"),
            SimDef("9001", "C01", "Norte", "Escuela Primaria Práctica 1", "lento"),
            SimDef("9002", "B", "Norte", "Casa ejidal de práctica", "nada"),
            SimDef("9003", "B", "Sur", "Jardín de niños de práctica", "inc"),
            SimDef("9003", "C01", "Sur", "Jardín de niños de práctica", "sinabrir"),
            SimDef("9004", "B", "Sur", "Salón comunitario de práctica", "ok")
        )

        val casillas = defs.mapIndexed { i, def ->
            val n = 24
            val votos = emptyVotos().toMutableMap()
            val padron = MutableList(n) { k ->
                Elector(
                    id = "sim$i-$k",
                    nombre = "${NOMBRES[(k + i) % NOMBRES.size]} ${APELLIDOS[(k * 3 + i) % APELLIDOS.size]} ${APELLIDOS[(k + 5 * i) % APELLIDOS.size]}",
                    folio = (9000000 + i * 100 + k + 1).toString()
                )
            }
            val emite = when (def.caso) {
                "ok" -> 14
                "lento" -> 6
                else -> 0
            }
            var ultimo: String? = null
            for (k in 0 until emite) {
                val p = PARTIDOS[(k * 3 + i) % 7].id
                votos[p] = (votos[p] ?: 0) + 1
                ultimo = if (def.caso == "lento") t(-170 + k * 3) else t(-200 + k * 12)
                padron[k] = padron[k].copy(votoEmitido = true, ts = ultimo)
            }
            val jornada = when (def.caso) {
                "nada" -> Jornada()
                "sinabrir" -> Jornada(presente = t(-210), instalada = t(-185), abierta = null)
                else -> Jornada(presente = t(-215), instalada = t(-205), abierta = t(-190))
            }
            val incidencias = if (def.caso == "inc") {
                listOf(
                    Incidencia(
                        id = "sim-inc",
                        ts = t(-12),
                        tipo = "Conflicto o disturbio",
                        urgencia = "critica",
                        texto = "Discusión fuerte entre representantes en la fila. Práctica: llama al jurídico desde aquí.",
                        por = "Titular de práctica",
                        resuelta = false,
                        foto = null
                    )
                )
            } else emptyList()

            Casilla(
                id = 9000L + i,
                seccion = def.sec,
                casilla = def.cas,
                zona = def.zona,
                municipioId = "sim",
                municipio = "Municipio de práctica",
                nombre = "${def.sec}-${def.cas} · ${def.lugar}",
                ubicacion = "${def.lugar}, Municipio de práctica",
                votos = votos,
                padron = padron,
                jornada = jornada,
                ultimoEn = ultimo,
                incidencias = incidencias
            )
        }

        val ids = casillas.map { it.id }
        val usuarios = listOf(
            Usuario(
                id = "sim-titular",
                nombre = "Titular de práctica",
                usuario = "titular.sim",
                hash = "-",
                rol = Rol.TITULAR,
                casillas = ids.take(3),
                activo = true,
                telefono = "0000000001"
            ),
            Usuario(
                id = "sim-zona",
                nombre = "Coord. de zona de práctica",
                usuario = "zona.sim",
                hash = "-",
                rol = Rol.ZONA,
                casillas = ids,
                activo = true,
                telefono = "0000000002"
            ),
            Usuario(
                id = "sim-admin",
                nombre = "Administrador de práctica",
                usuario = "admin.sim",
                hash = "-",
                rol = Rol.ADMIN,
                casillas = emptyList(),
                activo = true
            )
        )

        val hist2024 = listOf("9001", "9002", "9003", "9004").mapIndexed { k, s ->
            s to HistoricoSeccion(
                ln = 480 + k * 30,
                total = 290 + k * 15,
                nulos = 8,
                noReg = 0,
                partidos = mapOf(
                    "PAN" to (110 + k * 5),
                    "MORENA" to 90,
                    "PT" to 40,
                    "PRI" to 30,
                    "MC" to 12
                )
            )
        }.toMap()

        return AppState(
            casillas = casillas,
            usuarios = usuarios,
            municipios = listOf(Municipio("sim", "Municipio de práctica")),
            bitacora = emptyList(),
            historico = mapOf("2024" to hist2024),
            metas = emptyMap(),
            config = AppConfig(
                meta = MetaConfig(propios = listOf("MORENA", "PT"), partEsp = 62.0),
                jornada = JornadaConfig(fecha = ""),
                juridico = JuridicoConfig(nombre = "Lic. de práctica", telefono = "0000000003")
            ),
            simulacro = true,
            simInicio = baseMs
        )
    }

    fun normalizar(d: AppState, rosalesHist: Map<String, Map<String, HistoricoSeccion>>): AppState {
        val muns = d.municipios.ifEmpty { listOf(Municipio("rosales", "Rosales")) }
        val porId = muns.associate { it.id to it.nombre }
        val base = muns.first()
        val cfg = d.config.copy(
            columnasActa = d.config.columnasActa.ifEmpty { COLUMNAS_ACTA_DEFAULT }
        )
        return d.copy(
            municipios = muns,
            historico = d.historico.ifEmpty { rosalesHist },
            config = cfg,
            casillas = d.casillas.map { c ->
                if (c.municipioId.isNotBlank() && porId.containsKey(c.municipioId)) c
                else c.copy(municipioId = base.id, municipio = base.nombre)
            },
            usuarios = d.usuarios.map { u ->
                if (u.rol == Rol.MPIO && u.municipioId.isNullOrBlank()) u.copy(municipioId = base.id) else u
            }
        )
    }
}
