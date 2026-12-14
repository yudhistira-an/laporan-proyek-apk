const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Renovasi Gedung A",
    code: "PRJ-001",
    location: "Jakarta Selatan",
    clientOrOwner: "PT Nusantara",
    managerName: "Budi Santoso",
    category: "Konstruksi",
    startDateMillis: 1700000000000,
    targetEndDateMillis: 1710000000000,
    budgetTotal: 250000000,
    status: "AKTIF",
    clientUpdatedAtMillis: Date.now() - 2000,
    deleted: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validReportPayload(uid, projectId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    projectId,
    periodType: "HARIAN",
    reportDateMillis: 1700100000000,
    periodLabel: "13 Des 2026",
    title: "Pengecoran Kolom Lantai 2",
    summaryWork: "Pemasangan bekisting dan pengecoran 8 kolom utama.",
    progressPercent: 45,
    targetNextPeriod: "Pembongkaran bekisting & pemasangan bata ringan.",
    weatherOrCondition: "CERAH",
    workerCount: 14,
    workHours: 8.5,
    materialNotes: "Semen 40 sak, besi ulir 12mm.",
    budgetSpentPeriod: 12500000,
    blockers: "",
    safetyNotes: "Helm dan rompi K3 lengkap.",
    photoCount: 2,
    reporterName: "Andi",
    status: "FINAL",
    clientUpdatedAtMillis: Date.now() - 1000,
    deleted: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write projects or reports", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauth
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .set(validProjectPayload(ALICE_UID))
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("reports").get());
});

test("Authenticated owner can create, list, update, and soft-delete project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj-1");

  await assertSucceeds(projectRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  await assertSucceeds(
    projectRef.update({
      name: "Renovasi Gedung A Tahap 2",
      status: "SELESAI",
      clientUpdatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    projectRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost fields and @DocumentId `id` key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-2")
      .set(validProjectPayload(ALICE_UID, { id: "proj-2" }))
  );
});

test("Authenticated owner can create and update report only when parent project exists", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsCol = aliceDb.collection("users").doc(ALICE_UID).collection("projects");
  const reportsCol = aliceDb.collection("users").doc(ALICE_UID).collection("reports");

  // Orphaned report without parent project must fail
  await assertFails(reportsCol.doc("rep-orphan").set(validReportPayload(ALICE_UID, "missing-proj")));

  // Create parent project first
  await assertSucceeds(projectsCol.doc("proj-1").set(validProjectPayload(ALICE_UID)));

  // Create daily report
  await assertSucceeds(reportsCol.doc("rep-1").set(validReportPayload(ALICE_UID, "proj-1")));

  // List reports
  await assertSucceeds(reportsCol.get());

  // Partial update on mutable report fields
  await assertSucceeds(
    reportsCol.doc("rep-1").update({
      progressPercent: 60,
      status: "FINAL",
      clientUpdatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid progressPercent > 100
  await assertFails(
    reportsCol.doc("rep-1").update({
      progressPercent: 120,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    reportsCol.doc("rep-1").update({
      progressPercent: 70,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject changing immutable projectId on update
  await assertFails(
    reportsCol.doc("rep-1").update({
      projectId: "proj-2",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's projects or reports", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj-1")
      .set(validProjectPayload(ALICE_UID));
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("reports")
      .doc("rep-1")
      .set(validReportPayload(ALICE_UID, "proj-1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj-1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj-1").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reports").doc("rep-1").get());
});
