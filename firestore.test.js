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

function makeTransaction(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    title: "Makan Siang",
    amount: 35000,
    type: "EXPENSE",
    frequency: "DAILY",
    categoryId: "exp_food",
    categoryName: "Makan Harian",
    categoryColorHex: "#EF4444",
    categoryIconKey: "restaurant",
    occurredAtMillis: Date.now() - 10000,
    note: "Warteg dekat kantor",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeCategory(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    name: "Kopi & Snack",
    type: "EXPENSE",
    defaultFrequency: "DAILY",
    colorHex: "#D97706",
    iconKey: "coffee",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeBill(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    title: "PayLater Belanja",
    amount: 450000,
    categoryType: "PAYLATER",
    dueDay: 25,
    reminderDaysBefore: 3,
    reminderEnabled: true,
    paidPeriod: "",
    note: "Cicilan ke-2",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(
    unauth
      .collection(`users/${ALICE_UID}/transactions`)
      .doc("tx_1")
      .set(makeTransaction(ALICE_UID))
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/categories`).get());
  await assertFails(unauth.collection(`users/${ALICE_UID}/bills`).get());
});

test("Owner can CRUD transactions matching Kotlin payloads and queries", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = alice.collection(`users/${ALICE_UID}/transactions`).doc("tx_1");

  await assertSucceeds(txRef.set(makeTransaction(ALICE_UID)));

  // Optional note omitted
  const noNote = makeTransaction(ALICE_UID);
  delete noNote.note;
  await assertSucceeds(
    alice.collection(`users/${ALICE_UID}/transactions`).doc("tx_2").set(noNote)
  );

  // List matches repository query
  await assertSucceeds(alice.collection(`users/${ALICE_UID}/transactions`).get());

  // Partial update preserves createdAt and userId
  await assertSucceeds(
    txRef.update({
      title: "Makan Malam",
      amount: 50000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & id field
  await assertFails(
    alice
      .collection(`users/${ALICE_UID}/transactions`)
      .doc("tx_3")
      .set(makeTransaction(ALICE_UID, { id: "tx_3" }))
  );
  await assertFails(
    txRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    txRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp & negative amount
  await assertFails(
    alice
      .collection(`users/${ALICE_UID}/transactions`)
      .doc("tx_future")
      .set(makeTransaction(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  await assertFails(
    alice
      .collection(`users/${ALICE_UID}/transactions`)
      .doc("tx_neg")
      .set(makeTransaction(ALICE_UID, { amount: -500 }))
  );

  await assertSucceeds(txRef.delete());
});

test("Cross-user access to transactions, categories, and bills is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/transactions`).doc("bob_tx").set(makeTransaction(BOB_UID));
    await db.collection(`users/${BOB_UID}/categories`).doc("bob_cat").set(makeCategory(BOB_UID));
    await db.collection(`users/${BOB_UID}/bills`).doc("bob_bill").set(makeBill(BOB_UID));
  });

  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(alice.collection(`users/${BOB_UID}/transactions`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/transactions`).doc("bob_tx").get());
  await assertFails(
    alice.collection(`users/${BOB_UID}/transactions`).doc("bob_tx").update({
      title: "Hijack",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(alice.collection(`users/${BOB_UID}/categories`).get());
  await assertFails(alice.collection(`users/${BOB_UID}/bills`).doc("bob_bill").delete());
});

test("Owner can manage custom categories and validate fields", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const catRef = alice.collection(`users/${ALICE_UID}/categories`).doc("cat_1");

  await assertSucceeds(catRef.set(makeCategory(ALICE_UID)));
  await assertSucceeds(
    catRef.update({
      name: "Kopi Spesial",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/categories`).doc("cat_bad").set(
      makeCategory(ALICE_UID, { colorHex: "not-a-color" })
    )
  );
  await assertSucceeds(catRef.delete());
});

test("Owner can manage Pinjol/PayLater bill reminders with strict validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const billRef = alice.collection(`users/${ALICE_UID}/bills`).doc("bill_1");

  await assertSucceeds(billRef.set(makeBill(ALICE_UID)));
  await assertSucceeds(
    billRef.update({
      paidPeriod: "2026-12",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    billRef.update({
      paidPeriod: "2026-99-99",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/bills`).doc("bill_bad").set(
      makeBill(ALICE_UID, { dueDay: 32 })
    )
  );
  await assertFails(
    alice.collection(`users/${ALICE_UID}/bills`).doc("bill_bad2").set(
      makeBill(ALICE_UID, { categoryType: "INVALID" })
    )
  );
  await assertSucceeds(billRef.delete());
});
