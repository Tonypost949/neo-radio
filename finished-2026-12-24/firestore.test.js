const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_neoradio_1";
const BOB_UID = "bob_neoradio_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEq31() {
  return Array.from({ length: 31 }, () => 0);
}

function validSettingsPayload(uid, ts) {
  return {
    userId: uid,
    visualizerOn: true,
    randomCycleOn: true,
    lyricsOn: true,
    beatResponseOn: true,
    responseLightsOn: true,
    eqEnabled: true,
    autoTuneEqOn: false,
    radioModeOn: false,
    songIdOn: true,
    lockScreenDisplayOn: false,
    shuffleOn: true,
    repeatOn: false,
    eqPreset: "FLAT",
    eqBands31: validEq31(),
    visualizerPresetId: "AVS:tornado_funnel",
    radioSource: "RTL_TCP",
    radioFreqMhz: 98.5,
    rtlTcpHost: "192.168.1.100",
    rtlTcpPort: 1234,
    translationLanguage: "Off",
    lastArchiveId: "arch_001",
    createdAt: ts,
    updatedAt: ts,
  };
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

test("Unauthenticated users cannot read or write any NeoRadio collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("settings").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("settings").doc("current").set(validSettingsPayload(ALICE_UID, now))
  );
  await assertFails(db.collection("users").doc(ALICE_UID).collection("archives").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("songHistory").get());
});

test("Owner can create archive, create/update settings, and archives remain strictly immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // 1. Archive creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("archives").doc("arch_001").set({
      userId: ALICE_UID,
      reason: "Pre-sync backup",
      summary: "Backup before updating settings",
      eqPreset: "FLAT",
      eqBands31: validEq31(),
      toggleSnapshot: { visualizerOn: true, eqEnabled: true },
      playlistCount: 2,
      createdAt: created,
    })
  );

  // 2. Archives cannot be modified or deleted (immutable backup rule)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("archives").doc("arch_001").update({ reason: "Tampered" })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("archives").doc("arch_001").delete()
  );

  // 3. Settings create + partial update succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("current").set(validSettingsPayload(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("current").update({
      autoTuneEqOn: true,
      lastArchiveId: "arch_002",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 4. Reject shadow/ghost fields and immutable createdAt tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("current").update({
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("current").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").set({
      userId: ALICE_UID,
      name: "Night Drive",
      trackIds: ["neo_tornado_pulse"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("playlists").doc("pl_1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can log and list identified radio songs, and future timestamps are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("songHistory").doc("hit_1").set({
      userId: ALICE_UID,
      title: "Midnight City",
      artist: "M83",
      sourceLabel: "RTL-SDR (rtl_tcp)",
      frequencyMhz: 98.5,
      confidence: "High",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("songHistory").get());

  // Reject future tampered timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("songHistory").doc("hit_future").set({
      userId: ALICE_UID,
      title: "Future Track",
      artist: "Time Traveler",
      sourceLabel: "Stream",
      frequencyMhz: 0.0,
      confidence: "Low",
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
