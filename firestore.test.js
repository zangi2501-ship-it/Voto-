const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const ADMIN_UID = "uid_admin";
const MPIO_UID = "uid_mpio_rosales";
const MPIO2_UID = "uid_mpio_delicias";
const ZONA_UID = "uid_zona_centro";
const TITULAR_UID = "uid_titular_101";
const CAPT_UID = "uid_capt_101";
const SUP_UID = "uid_sup_101";
const INACTIVO_UID = "uid_inactivo";

const CASILLA_ID = "101";
const CASILLA_ID_NUM = 101;
const OTHER_CASILLA_ID = "202";
const OTHER_CASILLA_ID_NUM = 202;

function usuarioDoc(overrides = {}) {
  return {
    nombre: "Usuario Prueba",
    usuario: "prueba",
    rol: "TITULAR",
    casillasIds: [CASILLA_ID_NUM],
    municipioId: "rosales",
    activo: true,
    creadoEn: "2026-12-31T12:00:00Z",
    telefono: "6141234567",
    ...overrides,
  };
}

function contactoDoc(overrides = {}) {
  return {
    nombre: "Usuario Prueba",
    rol: "TITULAR",
    telefono: "6141234567",
    casillasIds: [CASILLA_ID_NUM],
    municipioId: "rosales",
    activo: true,
    ...overrides,
  };
}

function casillaDoc(idNum = CASILLA_ID_NUM, munId = "rosales", overrides = {}) {
  return {
    id: idNum,
    seccion: "2528",
    casilla: "B",
    zona: "Centro",
    municipioId: munId,
    municipio: munId === "rosales" ? "Rosales" : "Delicias",
    nombre: "2528-B · Escuela Benito Juárez",
    ubicacion: "Col. Centro",
    titularId: TITULAR_UID,
    cerrada: false,
    cierreEn: null,
    firmaCierre: null,
    votos: { PAN: 0, PRI: 0, PT: 0, PVEM: 0, MC: 0, MORENA: 0, UDC: 0, NULO: 0 },
    votaron: 0,
    empadronados: 1,
    ultimoHash: null,
    ultimoEn: null,
    jornada: { presente: null, instalada: null, abierta: null },
    incidencias: {},
    actaOficial: null,
    lat: 28.1885,
    lng: -105.5572,
    ...overrides,
  };
}

function electorDoc(id = "el_1", votoEmitido = false) {
  return {
    id,
    nombre: "María Hernández López",
    folio: "100201",
    votoEmitido,
    partidoVotado: null,
    registradoPor: votoEmitido ? TITULAR_UID : null,
    actualizadoEn: votoEmitido ? "2026-12-31T12:05:00Z" : null,
  };
}

function bitacoraDoc(id = "b_1", uid = TITULAR_UID, accion = "voto") {
  return {
    id,
    casillaId: CASILLA_ID_NUM,
    ts: "2026-12-31T12:05:00Z",
    usuario: "t2528",
    usuarioId: uid,
    nombre: "Titular 2528",
    accion,
    detalle: "Folio 100201",
    prevHash: "GENESIS",
    hash: "abc123def456",
  };
}

function fotoDoc(porId = TITULAR_UID, dataLen = 1024) {
  return {
    tipo: "incidencia",
    refId: "inc_1",
    data: "A".repeat(dataLen),
    hash: "deadbeef",
    bytes: 512,
    por: "Titular 2528",
    porId,
    en: "2026-12-31T12:06:00Z",
  };
}

async function seedBase() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc("config/setup").set({ simulacro: true });
    await db.doc("config/ajustes").set({
      secreto: true,
      meta: { propios: ["PAN"], pctObj: 45, partEsp: null, sumarCoaliciones: true },
      jornada: { inicio: "08:00", cierre: "18:00", alertaHoras: 2, fecha: "2027-06-06" },
      juridico: { nombre: "Lic. Jurídico", telefono: "6140000000" },
      columnasActa: ["PAN", "PRI", "MORENA"],
      simulacro: true,
      actualizadoEn: "2026-12-31T12:00:00Z",
    });
    await db.doc("municipios/rosales").set({ nombre: "Rosales" });
    await db.doc("municipios/delicias").set({ nombre: "Delicias" });

    await db.doc(`usuarios/${ADMIN_UID}`).set(
      usuarioDoc({ nombre: "Admin", usuario: "admin", rol: "ADMIN", casillasIds: [], municipioId: null })
    );
    await db.doc(`usuarios/${MPIO_UID}`).set(
      usuarioDoc({ nombre: "Coord Rosales", usuario: "cmrosales", rol: "COORD_MUNICIPIO", casillasIds: [], municipioId: "rosales" })
    );
    await db.doc(`usuarios/${MPIO2_UID}`).set(
      usuarioDoc({ nombre: "Coord Delicias", usuario: "cmdelicias", rol: "COORD_MUNICIPIO", casillasIds: [], municipioId: "delicias" })
    );
    await db.doc(`usuarios/${ZONA_UID}`).set(
      usuarioDoc({ nombre: "Coord Zona", usuario: "czcentro", rol: "COORDINADOR", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`usuarios/${TITULAR_UID}`).set(
      usuarioDoc({ nombre: "Titular 2528", usuario: "t2528", rol: "TITULAR", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`usuarios/${CAPT_UID}`).set(
      usuarioDoc({ nombre: "Capturista 2528", usuario: "c2528", rol: "CAPTURISTA", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`usuarios/${SUP_UID}`).set(
      usuarioDoc({ nombre: "Supervisor 2528", usuario: "s2528", rol: "SUPERVISOR", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`usuarios/${INACTIVO_UID}`).set(
      usuarioDoc({ nombre: "Inactivo", usuario: "inactivo", rol: "TITULAR", activo: false, casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );

    await db.doc(`directorio/${ZONA_UID}`).set(
      contactoDoc({ nombre: "Coord Zona", rol: "COORDINADOR", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`directorioCampo/${TITULAR_UID}`).set(
      contactoDoc({ nombre: "Titular 2528", rol: "TITULAR", casillasIds: [CASILLA_ID_NUM], municipioId: "rosales" })
    );
    await db.doc(`directorioCampo/${OTHER_CASILLA_ID}`).set(
      contactoDoc({ nombre: "Titular Delicias", rol: "TITULAR", casillasIds: [OTHER_CASILLA_ID_NUM], municipioId: "delicias" })
    );

    await db.doc("historico/2024_2528").set({
      anio: "2024",
      seccion: "2528",
      ln: 500,
      total: 300,
      nulos: 10,
      noReg: 0,
      partidos: { PAN: 150, MORENA: 140 },
      casillas: {},
    });
    await db.doc("metas/2528").set({ meta: 250 });

    await db.doc(`casillas/${CASILLA_ID}`).set(casillaDoc(CASILLA_ID_NUM, "rosales"));
    await db.doc(`casillas/${OTHER_CASILLA_ID}`).set(casillaDoc(OTHER_CASILLA_ID_NUM, "delicias"));
    await db.doc(`casillas/${CASILLA_ID}/electores/el_1`).set(electorDoc("el_1", false));
    await db.doc(`casillas/${OTHER_CASILLA_ID}/electores/el_2`).set(electorDoc("el_2", false));
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Primer uso: solo permite crear ADMIN mientras no exista config/setup", async () => {
  const firstDb = testEnv.authenticatedContext("uid_first").firestore();
  await assertSucceeds(firstDb.doc("config/setup").get());
  await assertSucceeds(
    firstDb.doc("usuarios/uid_first").set(
      usuarioDoc({ nombre: "Primer Admin", usuario: "admin", rol: "ADMIN", casillasIds: [], municipioId: null })
    )
  );
  await assertSucceeds(firstDb.doc("config/setup").set({ simulacro: true }));

  // Una vez creado config/setup, otro usuario no puede auto-asignarse ADMIN
  const attackerDb = testEnv.authenticatedContext("uid_attacker").firestore();
  await assertFails(
    attackerDb.doc("usuarios/uid_attacker").set(
      usuarioDoc({ nombre: "Atacante", usuario: "evil", rol: "ADMIN", casillasIds: [], municipioId: null })
    )
  );
});

test("Sin sesión e inactivo: acceso bloqueado a datos operativos", async () => {
  await seedBase();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("casillas").get());
  await assertFails(unauth.doc("config/ajustes").get());
  await assertFails(unauth.collection("municipios").get());

  const inactive = testEnv.authenticatedContext(INACTIVO_UID).firestore();
  await assertFails(inactive.collection("casillas").get());
  await assertFails(inactive.doc(`casillas/${CASILLA_ID}/electores/el_1`).get());
});

test("Consultas filtradas por rol coinciden exactamente con firestore.rules", async () => {
  await seedBase();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const mpioDb = testEnv.authenticatedContext(MPIO_UID).firestore();
  const zonaDb = testEnv.authenticatedContext(ZONA_UID).firestore();
  const titularDb = testEnv.authenticatedContext(TITULAR_UID).firestore();
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();

  // ADMIN lee todo
  await assertSucceeds(adminDb.collection("usuarios").get());
  await assertSucceeds(adminDb.collection("directorioCampo").get());
  await assertSucceeds(adminDb.collection("historico").get());
  await assertSucceeds(adminDb.collection("metas").get());
  await assertSucceeds(adminDb.collection(`casillas/${OTHER_CASILLA_ID}/electores`).get());

  // COORD_MUNICIPIO debe filtrar por municipioId (sin filtro falla)
  await assertSucceeds(mpioDb.collection("usuarios").where("municipioId", "==", "rosales").get());
  await assertFails(mpioDb.collection("usuarios").get());
  await assertSucceeds(mpioDb.collection("directorioCampo").where("municipioId", "==", "rosales").get());
  await assertFails(mpioDb.collection("directorioCampo").get());
  await assertSucceeds(mpioDb.collection("historico").get());
  await assertSucceeds(mpioDb.collection("metas").get());
  await assertSucceeds(mpioDb.collection(`casillas/${CASILLA_ID}/electores`).get());
  await assertFails(mpioDb.collection(`casillas/${OTHER_CASILLA_ID}/electores`).get());

  // COORDINADOR lee historico, metas y directorioCampo, pero solo subcolecciones asignadas
  await assertSucceeds(zonaDb.collection("directorioCampo").get());
  await assertSucceeds(zonaDb.collection("historico").get());
  await assertSucceeds(zonaDb.collection("metas").get());
  await assertSucceeds(zonaDb.collection(`casillas/${CASILLA_ID}/electores`).get());
  await assertFails(zonaDb.collection(`casillas/${OTHER_CASILLA_ID}/electores`).get());

  // TITULAR y SUPERVISOR no leen historico ni metas ni directorioCampo
  await assertFails(titularDb.collection("historico").get());
  await assertFails(titularDb.collection("metas").get());
  await assertFails(titularDb.collection("directorioCampo").get());
  await assertSucceeds(titularDb.doc(`usuarios/${TITULAR_UID}`).get());
  await assertFails(titularDb.doc(`usuarios/${ADMIN_UID}`).get());
  await assertSucceeds(supDb.collection(`casillas/${CASILLA_ID}/electores`).get());
  await assertFails(supDb.collection(`casillas/${OTHER_CASILLA_ID}/electores`).get());
});

test("COORD_MUNICIPIO no puede crear ni escalar usuarios ADMIN/COORD_MUNICIPIO", async () => {
  await seedBase();
  const mpioDb = testEnv.authenticatedContext(MPIO_UID).firestore();

  // Permitido: crear TITULAR en su propio municipio con exactas 6 llaves en directorioCampo
  const batchOk = mpioDb.batch();
  batchOk.set(
    mpioDb.doc("usuarios/uid_nuevo_titular"),
    usuarioDoc({ rol: "TITULAR", municipioId: "rosales", casillasIds: [CASILLA_ID_NUM] })
  );
  batchOk.set(
    mpioDb.doc("directorioCampo/uid_nuevo_titular"),
    contactoDoc({ rol: "TITULAR", municipioId: "rosales", casillasIds: [CASILLA_ID_NUM] })
  );
  await assertSucceeds(batchOk.commit());

  // Permitido: crear COORDINADOR en su propio municipio con exactas 6 llaves en directorio
  const batchZona = mpioDb.batch();
  batchZona.set(
    mpioDb.doc("usuarios/uid_nuevo_zona"),
    usuarioDoc({ rol: "COORDINADOR", municipioId: "rosales", casillasIds: [CASILLA_ID_NUM] })
  );
  batchZona.set(
    mpioDb.doc("directorio/uid_nuevo_zona"),
    contactoDoc({ rol: "COORDINADOR", municipioId: "rosales", casillasIds: [CASILLA_ID_NUM] })
  );
  await assertSucceeds(batchZona.commit());

  // Prohibido: crear ADMIN o usuario en otro municipio o llave extra en directorioCampo
  await assertFails(
    mpioDb.doc("usuarios/uid_evil_admin").set(
      usuarioDoc({ rol: "ADMIN", municipioId: "rosales", casillasIds: [] })
    )
  );
  await assertFails(
    mpioDb.doc("usuarios/uid_other_mpio").set(
      usuarioDoc({ rol: "TITULAR", municipioId: "delicias", casillasIds: [OTHER_CASILLA_ID_NUM] })
    )
  );
  await assertFails(
    mpioDb.doc("directorioCampo/uid_extra").set({
      ...contactoDoc({ rol: "TITULAR", municipioId: "rosales" }),
      extraKey: "nope",
    })
  );
});

test("WriteBatch de voto secreto y sincronización en tiempo real entre dos dispositivos", async () => {
  await seedBase();
  const deviceATitular = testEnv.authenticatedContext(TITULAR_UID).firestore();
  const deviceBAdmin = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const deviceCZona = testEnv.authenticatedContext(ZONA_UID).firestore();

  // Dispositivo B (ADMIN) y Dispositivo C (COORDINADOR) escuchan en tiempo real (onSnapshot)
  const adminSeen = new Promise((resolve, reject) => {
    const unsub = deviceBAdmin.doc(`casillas/${CASILLA_ID}`).onSnapshot(
      (snap) => {
        const d = snap.data();
        if (d && d.votaron === 1 && d.votos.PAN === 1 && d.ultimoHash === "abc123def456") {
          unsub();
          resolve(d);
        }
      },
      reject
    );
  });

  const zonaBitacoraSeen = new Promise((resolve, reject) => {
    const unsub = deviceCZona.collection(`casillas/${CASILLA_ID}/bitacora`).onSnapshot(
      (snap) => {
        const docs = snap.docs.map((x) => x.data());
        if (docs.some((b) => b.id === "b_1" && b.accion === "voto")) {
          unsub();
          resolve(docs);
        }
      },
      reject
    );
  });

  const adminElectorSeen = new Promise((resolve, reject) => {
    const unsub = deviceBAdmin.doc(`casillas/${CASILLA_ID}/electores/el_1`).onSnapshot(
      (snap) => {
        const d = snap.data();
        if (d && d.votoEmitido === true && d.partidoVotado === null) {
          unsub();
          resolve(d);
        }
      },
      reject
    );
  });

  // Dispositivo A (TITULAR) registra el voto con WriteBatch (partidoVotado: null)
  const batch = deviceATitular.batch();
  batch.update(deviceATitular.doc(`casillas/${CASILLA_ID}/electores/el_1`), {
    votoEmitido: true,
    partidoVotado: null,
    registradoPor: TITULAR_UID,
    actualizadoEn: "2026-12-31T12:05:00Z",
  });
  batch.update(deviceATitular.doc(`casillas/${CASILLA_ID}`), {
    votaron: 1,
    "votos.PAN": 1,
    ultimoHash: "abc123def456",
    ultimoEn: "2026-12-31T12:05:00Z",
    jornada: { presente: "2026-12-31T12:05:00Z", instalada: null, abierta: null },
  });
  batch.set(
    deviceATitular.doc(`casillas/${CASILLA_ID}/bitacora/b_1`),
    bitacoraDoc("b_1", TITULAR_UID, "voto")
  );
  await assertSucceeds(batch.commit());

  // Esperar recepción en tiempo real en los otros dos dispositivos
  const [casSnap, bitSnap, elSnap] = await Promise.all([
    adminSeen,
    zonaBitacoraSeen,
    adminElectorSeen,
  ]);
  assert.equal(casSnap.votaron, 1);
  assert.equal(casSnap.votos.PAN, 1);
  assert.equal(elSnap.partidoVotado, null);
  assert.equal(bitSnap[0].usuarioId, TITULAR_UID);

  // Voto secreto: rechazar si intenta guardar partidoVotado != null
  await assertFails(
    deviceATitular.doc(`casillas/${CASILLA_ID}/electores/el_1`).update({
      votoEmitido: false,
      partidoVotado: "PAN",
      registradoPor: null,
      actualizadoEn: "2026-12-31T12:06:00Z",
    })
  );

  // Doble voto bloqueado (true -> true)
  await assertFails(
    deviceATitular.doc(`casillas/${CASILLA_ID}/electores/el_1`).update({
      votoEmitido: true,
      partidoVotado: null,
      registradoPor: TITULAR_UID,
      actualizadoEn: "2026-12-31T12:06:00Z",
    })
  );

  // Deshacer voto (true -> false) permitido dentro de las reglas
  const undoBatch = deviceATitular.batch();
  undoBatch.update(deviceATitular.doc(`casillas/${CASILLA_ID}/electores/el_1`), {
    votoEmitido: false,
    partidoVotado: null,
    registradoPor: null,
    actualizadoEn: "2026-12-31T12:06:30Z",
  });
  undoBatch.update(deviceATitular.doc(`casillas/${CASILLA_ID}`), {
    votaron: 0,
    "votos.PAN": 0,
    ultimoHash: "undo_hash",
    ultimoEn: "2026-12-31T12:06:30Z",
  });
  undoBatch.set(
    deviceATitular.doc(`casillas/${CASILLA_ID}/bitacora/b_undo`),
    bitacoraDoc("b_undo", TITULAR_UID, "deshacer_voto")
  );
  await assertSucceeds(undoBatch.commit());
});

test("Incidencias, fotos (<700 KB), cierre, acta oficial y bitácora inmutable", async () => {
  await seedBase();
  const titularDb = testEnv.authenticatedContext(TITULAR_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const supDb = testEnv.authenticatedContext(SUP_UID).firestore();

  // Supervisor NO puede votar ni registrar incidencias
  await assertFails(
    supDb.doc(`casillas/${CASILLA_ID}/electores/el_1`).update({
      votoEmitido: true,
      partidoVotado: null,
      registradoPor: SUP_UID,
      actualizadoEn: "2026-12-31T12:05:00Z",
    })
  );

  // Dispositivo ADMIN escucha fotos en tiempo real
  const adminFotoSeen = new Promise((resolve, reject) => {
    const unsub = adminDb.collection(`casillas/${CASILLA_ID}/fotos`).onSnapshot(
      (snap) => {
        const docs = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
        if (docs.some((f) => f.id === "f_1" && f.tipo === "incidencia")) {
          unsub();
          resolve(docs[0]);
        }
      },
      reject
    );
  });

  // TITULAR registra incidencia + foto válida (8 llaves, < 700,000 chars) + bitácora
  const incBatch = titularDb.batch();
  incBatch.update(titularDb.doc(`casillas/${CASILLA_ID}`), {
    "incidencias.inc_1": {
      id: "inc_1",
      ts: "2026-12-31T12:06:00Z",
      tipo: "Falta de boletas",
      texto: "Reportado",
      por: "Titular 2528",
      resuelta: false,
      urgencia: "alta",
      foto: "f_1",
      fotoHash: "deadbeef",
    },
    ultimoHash: "h_inc",
  });
  incBatch.set(titularDb.doc(`casillas/${CASILLA_ID}/fotos/f_1`), fotoDoc(TITULAR_UID, 1024));
  incBatch.set(
    titularDb.doc(`casillas/${CASILLA_ID}/bitacora/b_inc`),
    bitacoraDoc("b_inc", TITULAR_UID, "incidencia")
  );
  await assertSucceeds(incBatch.commit());
  const receivedFoto = await adminFotoSeen;
  assert.equal(receivedFoto.porId, TITULAR_UID);

  // Foto >= 700,000 chars rechazada
  await assertFails(
    titularDb.doc(`casillas/${CASILLA_ID}/fotos/f_big`).set(fotoDoc(TITULAR_UID, 700001))
  );

  // Bitácora es inmutable (no update ni delete ni siquiera ADMIN)
  await assertFails(
    adminDb.doc(`casillas/${CASILLA_ID}/bitacora/b_inc`).update({ detalle: "editado" })
  );
  await assertFails(adminDb.doc(`casillas/${CASILLA_ID}/bitacora/b_inc`).delete());

  // Acta oficial antes de cerrar rechazada
  const actaMap = {
    version: 1,
    partidos: { PAN: 1, PRI: 0 },
    nulos: 0,
    noReg: 0,
    total: 1,
    por: "Titular 2528",
    porId: TITULAR_UID,
    ts: "2026-12-31T12:10:00Z",
    hash: "h_acta",
    foto: null,
    fotoHash: null,
    nota: "",
  };
  await assertFails(
    titularDb.doc(`casillas/${CASILLA_ID}/actasOficiales/v1`).set(actaMap)
  );

  // Cierre de casilla por TITULAR con las 6 llaves permitidas
  const closeBatch = titularDb.batch();
  closeBatch.update(titularDb.doc(`casillas/${CASILLA_ID}`), {
    votos: { PAN: 1, PRI: 0, PT: 0, PVEM: 0, MC: 0, MORENA: 0, UDC: 0, NULO: 0 },
    votaron: 1,
    ultimoHash: "h_cierre",
    cerrada: true,
    cierreEn: "2026-12-31T12:09:00Z",
    firmaCierre: "firma_sha256",
  });
  closeBatch.set(titularDb.doc(`casillas/${CASILLA_ID}/actas/cierre_1`), {
    id: "cierre_1",
    casillaId: CASILLA_ID_NUM,
    cierreEn: "2026-12-31T12:09:00Z",
    cerradoPor: TITULAR_UID,
    porNombre: "Titular 2528",
    votaron: 1,
    empadronados: 1,
    votos: { PAN: 1, PRI: 0, PT: 0, PVEM: 0, MC: 0, MORENA: 0, UDC: 0, NULO: 0 },
    ultimoHash: "h_cierre",
    firmaCierre: "firma_sha256",
  });
  closeBatch.set(
    titularDb.doc(`casillas/${CASILLA_ID}/bitacora/b_cierre`),
    bitacoraDoc("b_cierre", TITULAR_UID, "cierre")
  );
  await assertSucceeds(closeBatch.commit());

  // Una vez cerrada, el acta oficial sí se acepta
  const actaBatch = titularDb.batch();
  actaBatch.update(titularDb.doc(`casillas/${CASILLA_ID}`), {
    actaOficial: actaMap,
    ultimoHash: "h_acta",
  });
  actaBatch.set(titularDb.doc(`casillas/${CASILLA_ID}/actasOficiales/v1`), actaMap);
  actaBatch.set(
    titularDb.doc(`casillas/${CASILLA_ID}/bitacora/b_acta`),
    bitacoraDoc("b_acta", TITULAR_UID, "acta_oficial")
  );
  await assertSucceeds(actaBatch.commit());
});
