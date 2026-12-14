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

test("Unauthenticated user cannot read or write budgets, limits, or expenses", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Unauthorized",
      amount: 25.0,
      category: "DINING",
      entryType: "EXPENSE",
      dateMillis: Date.now(),
      notes: "",
      recurring: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("monthlyBudgets").doc("2026-12").get()
  );
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's records", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_alice").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Alice Groceries",
      amount: 64.5,
      category: "GROCERIES",
      entryType: "EXPENSE",
      dateMillis: Date.now() - 5000,
      notes: "Weekly produce",
      recurring: false,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ALICE_UID).collection("monthlyBudgets").doc("2026-12").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      totalBudget: 3200.0,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_alice").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_alice").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_alice").delete()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("monthlyBudgets").doc("2026-12").get()
  );
});

test("Owner can create, query, partially update, and delete expense and income records matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create expense (no @DocumentId 'id' key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Trader Joe's",
      amount: 88.25,
      category: "GROCERIES",
      entryType: "EXPENSE",
      dateMillis: Date.now() - 5000,
      notes: "",
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create income entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("inc_1").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Monthly Payroll",
      amount: 2400.0,
      category: "SALARY",
      entryType: "INCOME",
      dateMillis: Date.now() - 4500,
      notes: "Direct deposit",
      recurring: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Query matching Kotlin BudgetRepository.observeExpensesForMonth
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .where("yearMonth", "==", "2026-12")
      .get()
  );

  // Query matching Kotlin BudgetRepository.observeAllExpenses
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );

  // Partial update preserving userId & createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").update({
      yearMonth: "2026-12",
      title: "Trader Joe's Market",
      amount: 92.1,
      category: "GROCERIES",
      entryType: "EXPENSE",
      dateMillis: Date.now() - 4000,
      notes: "Updated receipt",
      recurring: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mismatched entryType and category (e.g. INCOME with GROCERIES)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("bad_cat").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Mismatch",
      amount: 50.0,
      category: "GROCERIES",
      entryType: "INCOME",
      dateMillis: Date.now(),
      notes: "",
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject modifying createdAt or injecting unknown ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_ghost").set({
      id: "exp_ghost",
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Ghost ID",
      amount: 10.0,
      category: "OTHER",
      entryType: "EXPENSE",
      dateMillis: Date.now(),
      notes: "",
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid category, non-positive amount, and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_bad_amt").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Zero",
      amount: 0,
      category: "OTHER",
      entryType: "EXPENSE",
      dateMillis: Date.now(),
      notes: "",
      recurring: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_future_ts").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      title: "Future",
      amount: 10.0,
      category: "OTHER",
      entryType: "EXPENSE",
      dateMillis: Date.now(),
      notes: "",
      recurring: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").delete()
  );
});

test("Owner can create, update (including $0 base budget), and query monthlyBudgets and categoryLimits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthlyBudgets").doc("2026-12").set({
      userId: ALICE_UID,
      yearMonth: "2026-12",
      totalBudget: 3500.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthlyBudgets").doc("2026-12").update({
      totalBudget: 0.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("categoryLimits")
      .doc("2026-12_GROCERIES")
      .set({
        userId: ALICE_UID,
        yearMonth: "2026-12",
        category: "GROCERIES",
        limitAmount: 550.0,
        createdAt: created,
        updatedAt: created,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("categoryLimits")
      .where("yearMonth", "==", "2026-12")
      .get()
  );
});
