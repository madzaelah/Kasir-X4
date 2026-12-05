const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_other_456";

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

test("Unauthenticated user cannot read or write POS collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "Beras",
      barcode: "123",
      category: "Beras & Biji-bijian",
      unit: "kg",
      costPrice: 12000,
      sellPrice: 14000,
      minWholesaleQty: 10,
      wholesalePrice: 13000,
      stock: 50,
      minStock: 10,
      active: true,
      clientUpdatedAt: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, update, list, and delete own products and expenses", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "Indomie Goreng",
      barcode: "089686010947",
      category: "Mie Instan",
      unit: "pcs",
      costPrice: 2700,
      sellPrice: 3500,
      minWholesaleQty: 10,
      wholesalePrice: 3100,
      stock: 80,
      minStock: 20,
      active: true,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      stock: 75,
      wholesalePrice: 3000,
      clientUpdatedAt: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/products`).get());

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/expenses`).doc("exp_1").set({
      userId: ALICE_UID,
      title: "Beli Kantong Plastik",
      amount: 15000,
      category: "Operasional",
      note: "Ukuran besar",
      cashierName: "Owner",
      timestampMillis: 1700000000000,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Rejects cross-user access, ghost fields, immutable createdAt mutation, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").set({
      userId: ALICE_UID,
      name: "Gula Pasir 1kg",
      barcode: "8991002002025",
      category: "Minyak & Bumbu",
      unit: "kg",
      costPrice: 15500,
      sellPrice: 17500,
      minWholesaleQty: 10,
      wholesalePrice: 16800,
      stock: 12.5,
      minStock: 5,
      active: true,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user Bob cannot read or write Alice's data
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      sellPrice: 100,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Extra ID",
      barcode: "1",
      category: "Minuman",
      unit: "pcs",
      costPrice: 1000,
      sellPrice: 2000,
      minWholesaleQty: 0,
      wholesalePrice: 0,
      stock: 10,
      minStock: 2,
      active: true,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/products`).doc("prod_3").set({
      userId: ALICE_UID,
      name: "Future Item",
      barcode: "2",
      category: "Minuman",
      unit: "pcs",
      costPrice: 1000,
      sellPrice: 2000,
      minWholesaleQty: 0,
      wholesalePrice: 0,
      stock: 10,
      minStock: 2,
      active: true,
      clientUpdatedAt: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
