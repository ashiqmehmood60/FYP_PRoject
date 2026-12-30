const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_farmer_123";
const BOB_UID = "bob_gardener_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

async function seedGarden(uid, gardenId = "garden_1") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(uid)
      .collection("gardens")
      .doc(gardenId)
      .set({
        userId: uid,
        name: "North Coriander Plot",
        location: "Backyard",
        cropName: "Coriander",
        createdAt: pastDate(10000),
        updatedAt: pastDate(10000),
      });
  });
}

async function seedDevice(uid, gardenId = "garden_1", deviceId = "device_1") {
  await seedGarden(uid, gardenId);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(uid)
      .collection("devices")
      .doc(deviceId)
      .set({
        userId: uid,
        gardenId,
        name: "Zone 1 Controller",
        deviceKey: "sf_demo_key_123456",
        mode: "AUTO",
        manualPumpOn: false,
        startThreshold: 35,
        stopThreshold: 65,
        lastPumpOn: false,
        lastSensorOk: true,
        demoMode: true,
        createdAt: pastDate(10000),
        updatedAt: pastDate(10000),
      });
  });
}

test("Unauthenticated users cannot read or write any user collection", async () => {
  await seedDevice(ALICE_UID);
  const unauth = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("gardens").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("devices").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("readings").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("alerts").get());

  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("gardens").doc("g_bad").set({
      userId: ALICE_UID,
      name: "Hack",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's farm data", async () => {
  await seedDevice(ALICE_UID);
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("gardens").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("devices").doc("device_1").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("devices").doc("device_1").update({
      mode: "MANUAL",
      manualPumpOn: true,
      updatedAt: pastDate(),
    })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("gardens").doc("garden_1").delete());
});

test("Owner can create, update, list, and delete gardens matching Kotlin payload", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const gardens = alice.collection("users").doc(ALICE_UID).collection("gardens");

  await assertSucceeds(
    gardens.doc("g_1").set({
      userId: ALICE_UID,
      name: "Alpha-1 Garden",
      cropName: "Coriander",
      location: "Peshawar Terrace",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Reject ghost field / @DocumentId field "id"
  await assertFails(
    gardens.doc("g_2").set({
      id: "g_2",
      userId: ALICE_UID,
      name: "Bad Garden",
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Valid partial update
  await assertSucceeds(
    gardens.doc("g_1").update({
      name: "Alpha-1 Renamed",
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    gardens.doc("g_1").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(gardens.get());
  await assertSucceeds(gardens.doc("g_1").delete());
});

test("Owner device creation enforces parent garden existence and threshold invariant (start < stop)", async () => {
  await seedGarden(ALICE_UID, "garden_1");
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const devices = alice.collection("users").doc(ALICE_UID).collection("devices");

  // Valid device
  await assertSucceeds(
    devices.doc("dev_ok").set({
      userId: ALICE_UID,
      gardenId: "garden_1",
      name: "ESP32 Zone 1",
      deviceKey: "sf_valid_key_987654",
      mode: "AUTO",
      manualPumpOn: false,
      startThreshold: 35,
      stopThreshold: 65,
      lastPumpOn: false,
      lastSensorOk: true,
      demoMode: true,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Reject missing parent garden
  await assertFails(
    devices.doc("dev_orphan").set({
      userId: ALICE_UID,
      gardenId: "missing_garden",
      name: "Orphan Device",
      deviceKey: "sf_valid_key_111111",
      mode: "AUTO",
      manualPumpOn: false,
      startThreshold: 35,
      stopThreshold: 65,
      lastPumpOn: false,
      lastSensorOk: true,
      demoMode: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Reject startThreshold >= stopThreshold
  await assertFails(
    devices.doc("dev_bad_thresh").set({
      userId: ALICE_UID,
      gardenId: "garden_1",
      name: "Bad Thresholds",
      deviceKey: "sf_valid_key_222222",
      mode: "AUTO",
      manualPumpOn: false,
      startThreshold: 70,
      stopThreshold: 60,
      lastPumpOn: false,
      lastSensorOk: true,
      demoMode: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Valid irrigation control update
  await assertSucceeds(
    devices.doc("dev_ok").update({
      mode: "MANUAL",
      manualPumpOn: true,
      startThreshold: 30,
      stopThreshold: 75,
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid threshold update
  await assertFails(
    devices.doc("dev_ok").update({
      startThreshold: 80,
      stopThreshold: 75,
      updatedAt: pastDate(500),
    })
  );

  // Valid reading ingestion update
  await assertSucceeds(
    devices.doc("dev_ok").update({
      lastSoilMoisture: 48,
      lastTemperature: 26.5,
      lastHumidity: 58,
      lastPumpOn: true,
      lastSensorOk: true,
      demoMode: true,
      lastSeenAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Valid rename + key regeneration
  await assertSucceeds(
    devices.doc("dev_ok").update({
      name: "Pump Shed ESP32",
      deviceKey: "sf_new_rotated_key_88",
      updatedAt: pastDate(200),
    })
  );
});

test("Readings are append-only with strict bounds and future timestamp denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const readings = alice.collection("users").doc(ALICE_UID).collection("readings");

  await assertSucceeds(
    readings.doc("r_1").set({
      userId: ALICE_UID,
      deviceId: "device_1",
      gardenId: "garden_1",
      soilMoisture: 42,
      temperature: 27.4,
      humidity: 60,
      pumpOn: false,
      sensorOk: true,
      demoData: true,
      recordedAt: pastDate(60000),
      createdAt: pastDate(1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    readings.doc("r_future").set({
      userId: ALICE_UID,
      deviceId: "device_1",
      gardenId: "garden_1",
      soilMoisture: 42,
      temperature: 27.4,
      humidity: 60,
      pumpOn: false,
      sensorOk: true,
      demoData: true,
      recordedAt: new Date(Date.now() + 60000),
      createdAt: pastDate(1000),
    })
  );

  // Reject out-of-bounds moisture
  await assertFails(
    readings.doc("r_oob").set({
      userId: ALICE_UID,
      deviceId: "device_1",
      gardenId: "garden_1",
      soilMoisture: 140,
      temperature: 27.4,
      humidity: 60,
      pumpOn: false,
      sensorOk: true,
      demoData: true,
      recordedAt: pastDate(5000),
      createdAt: pastDate(1000),
    })
  );

  // Reject updating readings (immutable history)
  await assertFails(
    readings.doc("r_1").update({ soilMoisture: 99 })
  );

  // Allow owner cleanup delete
  await assertSucceeds(readings.doc("r_1").delete());
});

test("Alerts can be created by owner and only acknowledged flag can be updated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const alerts = alice.collection("users").doc(ALICE_UID).collection("alerts");

  await assertSucceeds(
    alerts.doc("a_1").set({
      userId: ALICE_UID,
      deviceId: "device_1",
      gardenId: "garden_1",
      type: "DRY_SOIL",
      title: "Very dry soil",
      message: "Moisture dropped to 18%. Start watering soon.",
      severity: "CRITICAL",
      demoData: true,
      acknowledged: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    })
  );

  // Valid acknowledge update
  await assertSucceeds(
    alerts.doc("a_1").update({
      acknowledged: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject modifying alert message or severity
  await assertFails(
    alerts.doc("a_1").update({
      message: "Tampered",
      updatedAt: pastDate(300),
    })
  );
});
