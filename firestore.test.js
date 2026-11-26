const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("ledgers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Hacker",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile: owner create, partial update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Nguyen",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds; createdAt preserved
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M. Nguyen",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user PII read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Ledgers, Categories, Budgets, Transactions: Kotlin payloads succeed & reject ghost/invalid writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create ledger (NO 'id' field; @DocumentId maps from path)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("default_personal").set({
      userId: ALICE_UID,
      name: "Sổ cá nhân",
      description: "Chi tiêu sinh hoạt",
      iconName: "Person",
      color: 0xFF059669,
      defaultLedger: true,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field 'id' rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ledgers").doc("ledger_ghost").set({
      id: "ledger_ghost",
      userId: ALICE_UID,
      name: "Ghost",
      description: "",
      iconName: "Work",
      color: 0xFF2563EB,
      defaultLedger: false,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create category
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("food_dining").set({
      userId: ALICE_UID,
      name: "Ăn uống",
      iconName: "Restaurant",
      color: 0xFFEF4444,
      type: "EXPENSE",
      budgetLimit: 3000000,
      defaultCategory: true,
      sortOrder: 0,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create budget
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("default_personal_food_dining_2026_11").set({
      userId: ALICE_UID,
      ledgerId: "default_personal",
      categoryId: "food_dining",
      categoryName: "Ăn uống",
      monthlyLimit: 3000000,
      month: 11,
      year: 2026,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create transaction
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_uuid_001").set({
      userId: ALICE_UID,
      ledgerId: "default_personal",
      type: "EXPENSE",
      amount: 45000,
      categoryId: "food_dining",
      categoryName: "Ăn uống",
      categoryIcon: "Restaurant",
      categoryColor: 0xFFEF4444,
      date: Date.now(),
      note: "Cà phê sáng",
      wallet: "Tiền mặt",
      deleted: false,
      clientUpdatedAt: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update on transaction succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_uuid_001").update({
      amount: 55000,
      note: "Cà phê & bánh mì",
      clientUpdatedAt: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp spoofing fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_uuid_002").set({
      userId: ALICE_UID,
      ledgerId: "default_personal",
      type: "EXPENSE",
      amount: 10000,
      categoryId: "food_dining",
      categoryName: "Ăn uống",
      categoryIcon: "Restaurant",
      categoryColor: 0xFFEF4444,
      date: Date.now(),
      note: "",
      wallet: "Tiền mặt",
      deleted: false,
      clientUpdatedAt: Date.now(),
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // List queries on Alice's subcollections succeed for Alice, fail for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ledgers").get());
});
