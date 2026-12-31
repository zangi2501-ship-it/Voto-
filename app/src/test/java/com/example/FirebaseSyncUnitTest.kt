package com.example

import com.example.data.ActaOficial
import com.example.data.AppConfig
import com.example.data.BitacoraEntry
import com.example.data.Casilla
import com.example.data.FirebaseSyncMappers
import com.example.data.Rol
import com.example.data.pinAleatorio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseSyncUnitTest {

    @Test
    fun authCredentials_formatMatchesRulesAndSpec() {
        assertEquals("admin@votocontrol.invalid", FirebaseSyncMappers.authEmail("  Admin "))
        assertEquals("123456-VC27", FirebaseSyncMappers.authPassword(" 123456 "))
        assertEquals("2024_2528", FirebaseSyncMappers.historicoDocId(" 2024 ", " 2528 "))
    }

    @Test
    fun pinAleatorio_generatesSixDigitNumericPins() {
        val pins = (1..200).map { pinAleatorio() }
        pins.forEach { pin ->
            assertEquals("Expected 6 digits for $pin", 6, pin.length)
            assertTrue("Expected digits only for $pin", pin.all(Char::isDigit))
            assertTrue("Expected range 100000..999999 for $pin", pin.toInt() in 100000..999999)
        }
        assertTrue("Expected strong entropy across 200 generated PINs", pins.toSet().size > 190)
    }

    @Test
    fun rolFromId_parsesFirestoreAndLegacyIds() {
        assertEquals(Rol.ADMIN, Rol.fromId("ADMIN"))
        assertEquals(Rol.ADMIN, Rol.fromId("admin"))
        assertEquals(Rol.MPIO, Rol.fromId("COORD_MUNICIPIO"))
        assertEquals(Rol.MPIO, Rol.fromId("coord_municipio"))
        assertEquals(Rol.ZONA, Rol.fromId("COORDINADOR"))
        assertEquals(Rol.TITULAR, Rol.fromId("TITULAR"))
        assertEquals(Rol.CAPT, Rol.fromId("CAPTURISTA"))
        assertEquals(Rol.SUP, Rol.fromId("SUPERVISOR"))
        assertEquals(Rol.SUP, Rol.fromId("desconocido"))
    }

    @Test
    fun contactoToMap_hasExactlySixRuleAllowedKeys() {
        val map = FirebaseSyncMappers.contactoToMap(
            nombre = "Titular Prueba",
            rol = Rol.TITULAR,
            telefono = "6141234567",
            casillasIds = listOf(101L),
            municipioId = "rosales",
            activo = true
        )
        assertEquals(
            setOf("nombre", "rol", "telefono", "casillasIds", "municipioId", "activo"),
            map.keys
        )
        assertEquals("TITULAR", map["rol"])
    }

    @Test
    fun fotoToMap_hasExactlyEightRuleAllowedKeys() {
        val map = FirebaseSyncMappers.fotoToMap(
            tipo = "acta",
            refId = "v1",
            data = "base64data",
            hash = "abc",
            bytes = 123,
            por = "Titular",
            porId = "uid_1",
            en = "2026-12-31T12:00:00Z"
        )
        assertEquals(
            setOf("tipo", "refId", "data", "hash", "bytes", "por", "porId", "en"),
            map.keys
        )
    }

    @Test
    fun electorToCreateMap_enforcesVotoSecreto() {
        val map = FirebaseSyncMappers.electorToCreateMap(
            id = "el_1",
            nombre = "Juan Pérez",
            folio = "1001",
            votoEmitido = true,
            registradoPor = "uid_titular",
            actualizadoEn = "2026-12-31T12:00:00Z"
        )
        assertTrue(map.containsKey("partidoVotado"))
        assertNull(map["partidoVotado"])
    }

    @Test
    fun casillaAndBitacoraAndAjustes_keepExpectedFieldsAndNoPin() {
        val casilla = Casilla(
            id = 101L,
            seccion = "2528",
            casilla = "B",
            zona = "Centro",
            municipioId = "rosales",
            municipio = "Rosales",
            nombre = "2528-B · Escuela",
            ubicacion = "Centro"
        )
        val cMap = FirebaseSyncMappers.casillaToMap(casilla)
        assertEquals(101L, cMap["id"])
        assertEquals("rosales", cMap["municipioId"])
        assertEquals(0L, cMap["votaron"])

        val userMap = FirebaseSyncMappers.usuarioToMap(
            nombre = "Titular",
            usuario = "T2528",
            rol = Rol.TITULAR,
            casillasIds = listOf(101L),
            municipioId = "rosales",
            activo = true,
            creadoEn = "2026-12-31T12:00:00Z",
            telefono = "6141234567"
        )
        assertTrue("PIN must never appear in usuarios map", !userMap.containsKey("pin"))
        assertTrue("hash must never appear in usuarios map", !userMap.containsKey("hash"))
        assertEquals("t2528", userMap["usuario"])

        val entry = BitacoraEntry(
            id = "b_1",
            casillaId = 101L,
            ts = "2026-12-31T12:00:00Z",
            usuario = "t2528",
            nombre = "Titular",
            accion = "voto",
            detalle = "Folio 1001",
            prev = "GENESIS",
            hash = "hash1"
        )
        val bMap = FirebaseSyncMappers.bitacoraToMap(entry, "uid_1")
        assertEquals("uid_1", bMap["usuarioId"])

        val aMap = FirebaseSyncMappers.ajustesToMap(AppConfig(secreto = false), "2026-12-31T12:00:00Z")
        assertEquals(true, aMap["secreto"])

        val actaMap = FirebaseSyncMappers.actaOficialToMap(
            ActaOficial(version = 1, partidos = mapOf("PAN" to 10), total = 10),
            "uid_1"
        )
        assertEquals("uid_1", actaMap["porId"])
        assertEquals(10L, actaMap["total"])
    }
}
