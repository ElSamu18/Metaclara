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

test("Unauthenticated user cannot read or write any MetaClara collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/pockets`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/goals`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/challenges`).get());
  await assertFails(unauthDb.doc(`users/${ALICE_UID}/settings/preferences`).get());
});

test("Owner can create, update, and list settings, pockets, transactions, goals, and challenges", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).set({
      userId: ALICE_UID,
      primaryCurrency: "USD",
      secondaryCurrency: "VES",
      exchangeRate: 48.50,
      dailyLimitPrimary: 35.0,
      darkTheme: true,
      streakDays: 4,
      lastStreakDate: "2026-12-13",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/settings/preferences`).update({
      exchangeRate: 49.10,
      darkTheme: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/pockets/pocket_savings`).set({
      userId: ALICE_UID,
      name: "Ahorro Intocable",
      kind: "SAVINGS",
      allocationPercent: 30,
      balancePrimary: 500.0,
      iconName: "shield",
      colorHex: "emerald",
      settled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set({
      userId: ALICE_UID,
      title: "Café latte",
      kind: "EXPENSE",
      amountPrimary: 4.5,
      originalAmount: 4.5,
      originalCurrency: "USD",
      exchangeRateUsed: 48.50,
      category: "Café y Snacks",
      pocketId: "pocket_free",
      pocketName: "Fondo Libre",
      antExpense: true,
      source: "TEXT_AI",
      merchantRef: "Café Central",
      dateIso: "2026-12-13",
      hourOfDay: 9,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_1`).set({
      userId: ALICE_UID,
      title: "Fondo de Emergencia",
      targetPrimary: 2000.0,
      savedPrimary: 1250.0,
      targetDateIso: "2027-06-01",
      primaryGoal: true,
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/challenges/chal_1`).set({
      userId: ALICE_UID,
      kind: "COOLING_48H",
      title: "Audífonos Pro",
      amountPrimary: 120.0,
      originalCurrency: "USD",
      needLevel: "LOW",
      delayDays: 6,
      weeklyBudgetPercent: 48.0,
      futureValuePrimary: 138.0,
      aiVerdict: "Retrasa tu meta 6 días.",
      status: "WAITING",
      unlockAtMillis: Date.now() + 172800000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/challenges/chal_1`).update({
      status: "SKIPPED_SAVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal status cannot be changed again
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/challenges/chal_1`).update({
      status: "BOUGHT",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/transactions`).get());
});

test("Cross-user isolation, ghost fields, and @DocumentId injection are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_1`).set({
      userId: ALICE_UID,
      title: "Viaje",
      targetPrimary: 1000.0,
      savedPrimary: 100.0,
      targetDateIso: "2027-01-01",
      primaryGoal: true,
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot read or write Alice's data
  await assertFails(bobDb.collection(`users/${ALICE_UID}/goals`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/goals/goal_1`).update({ savedPrimary: 999.0, updatedAt: ts }));

  // Reject ghost 'id' field matching @DocumentId trap
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_2`).set({
      id: "goal_2",
      userId: ALICE_UID,
      title: "Bad ID",
      targetPrimary: 500.0,
      savedPrimary: 0.0,
      targetDateIso: "2027-01-01",
      primaryGoal: false,
      completed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/goals/goal_3`).set({
      userId: ALICE_UID,
      title: "Future",
      targetPrimary: 500.0,
      savedPrimary: 0.0,
      targetDateIso: "2027-01-01",
      primaryGoal: false,
      completed: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});
