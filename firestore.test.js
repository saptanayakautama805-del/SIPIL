const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_engineer_123";
const BOB_UID = "bob_contractor_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated access is denied across all user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/calculations`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/materials`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/floor_designs`).get());
});

test("Owner can list empty user-scoped subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/projects`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/calculations`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/materials`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/floor_designs`).get());
});

test("Owner can create and partially update CivilProject; ghost/immutable fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const projectRef = aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_01");

  await assertSucceeds(
    projectRef.set({
      userId: ALICE_UID,
      name: "Gedung Perkantoran Nusantara",
      location: "Jakarta Selatan",
      buildingType: "COMMERCIAL",
      seismicZone: "KDS_D",
      floors: 4,
      areaSqm: 1250.5,
      budgetPlanIdr: 8500000000,
      progressPercent: 35,
      deadlineEpochMs: Date.now() + 86400000 * 60,
      reminderEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    projectRef.update({
      progressPercent: 45,
      activeDesignOption: "Opsi B: Komposit Baja IWF",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    projectRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_02").set({
      id: "proj_02",
      userId: ALICE_UID,
      name: "Test",
      location: "Bandung",
      buildingType: "RESIDENTIAL",
      seismicZone: "KDS_D",
      floors: 2,
      areaSqm: 180,
      budgetPlanIdr: 900000000,
      progressPercent: 10,
      deadlineEpochMs: Date.now() + 86400000,
      reminderEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    projectRef.update({
      progressPercent: 50,
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Cross-user access is strictly blocked on all collections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const past = new Date(Date.now() - 5000);
    await ctx.firestore().collection(`users/${BOB_UID}/projects`).doc("bob_proj").set({
      userId: BOB_UID,
      name: "Jembatan Surabaya",
      location: "Surabaya",
      buildingType: "INFRASTRUCTURE",
      seismicZone: "KDS_C",
      floors: 1,
      areaSqm: 400,
      budgetPlanIdr: 2000000000,
      progressPercent: 20,
      deadlineEpochMs: Date.now() + 86400000,
      reminderEnabled: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/projects`).doc("bob_proj").update({
      progressPercent: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("StructuralCalculation, MaterialItem, FinancialTransaction, FloorDesignOption create & update succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/calculations`).doc("calc_1").set({
      userId: ALICE_UID,
      projectId: "proj_01",
      calcType: "CONCRETE_BEAM",
      title: "Balok B1 300x600",
      sniCode: "SNI 2847:2019",
      inputSummary: "L=6m, fc=25 MPa, fy=420 MPa",
      resultSummary: "4D16 atas, 5D16 bawah, D10-150",
      safetyRatio: 0.78,
      status: "AMAN",
      estimatedCostIdr: 12500000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/materials`).doc("mat_1").set({
      userId: ALICE_UID,
      code: "MAT-BTN-K300",
      name: "Beton Ready Mix K-300",
      category: "BETON",
      unit: "m3",
      unitPriceIdr: 1050000,
      region: "DKI Jakarta",
      sniSpec: "SNI 2847:2019",
      carbonKgPerUnit: 310.0,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/transactions`).doc("tx_1").set({
      userId: ALICE_UID,
      projectId: "proj_01",
      title: "Pembelian Besi D16",
      txType: "EXPENSE",
      category: "MATERIAL",
      amountIdr: 45000000,
      dateEpochMs: Date.now() - 1000,
      notes: "Tahap 1 pondasi",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/floor_designs`).doc("des_1").set({
      userId: ALICE_UID,
      projectId: "proj_01",
      designName: "Opsi A: Beton Konvensional SNI",
      structuralSystem: "SRPMM SNI 2847:2019",
      columnGrid: "5.0m x 5.0m (Kolom 400x400)",
      beamDimension: "Balok Induk 300x550",
      estimatedCostIdr: 1450000000,
      durationWeeks: 28,
      greenScore: 78,
      selected: true,
      summary: "Desain ekonomis optimal untuk bangunan 2 lantai.",
      createdAt: past,
      updatedAt: past,
    })
  );
});
