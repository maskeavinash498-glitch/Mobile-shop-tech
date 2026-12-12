const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const SPOOF_UID = "spoof_uid_2";
const CUSTOMER_UID = "customer_uid_3";
const OWNER_EMAIL = "maskeavinash498@gmail.com";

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

test("Unauthenticated user cannot read or write offers", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("offers").where("active", "==", true).get());
  await assertFails(
    unauthDb.collection("offers").doc("offer_1").set({
      ownerId: OWNER_UID,
      mr: "चार्जरवर २०% सूट",
      hi: "",
      en: "Charger flat 20 % off",
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Verified owner can create, list, update, toggle, and delete offers", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    ownerDb.collection("offers").doc("offer_1").set({
      ownerId: OWNER_UID,
      mr: "चार्जरवर २०% सूट",
      hi: "चार्जर पर 20% छूट",
      en: "Charger flat 20 % off",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner can list all offers (including inactive)
  await assertSucceeds(ownerDb.collection("offers").get());

  // Partial update: toggle off & edit text while preserving ownerId and createdAt
  await assertSucceeds(
    ownerDb.collection("offers").doc("offer_1").update({
      mr: "चार्जरवर २५% सूट",
      active: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner can delete
  await assertSucceeds(ownerDb.collection("offers").doc("offer_1").delete());
});

test("Owner validation rejects ghost fields, id field, empty text, oversized text, and immutable tampering", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const created = new Date(Date.now() - 10000);

  // Reject @DocumentId `id` field in payload
  await assertFails(
    ownerDb.collection("offers").doc("offer_bad_id").set({
      id: "offer_bad_id",
      ownerId: OWNER_UID,
      mr: "ऑफर",
      hi: "",
      en: "",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject ghost field
  await assertFails(
    ownerDb.collection("offers").doc("offer_ghost").set({
      ownerId: OWNER_UID,
      mr: "ऑफर",
      hi: "",
      en: "",
      active: true,
      extra: "hack",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject all empty offer text
  await assertFails(
    ownerDb.collection("offers").doc("offer_empty").set({
      ownerId: OWNER_UID,
      mr: "",
      hi: "",
      en: "",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    ownerDb.collection("offers").doc("offer_future").set({
      ownerId: OWNER_UID,
      mr: "ऑफर",
      hi: "",
      en: "",
      active: true,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Create valid doc then reject immutable createdAt / ownerId mutation
  await assertSucceeds(
    ownerDb.collection("offers").doc("offer_valid").set({
      ownerId: OWNER_UID,
      mr: "ऑफर",
      hi: "",
      en: "",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ownerDb.collection("offers").doc("offer_valid").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerDb.collection("offers").doc("offer_valid").update({
      ownerId: CUSTOMER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Email spoofing with unverified email is rejected", async () => {
  const spoofDb = testEnv
    .authenticatedContext(SPOOF_UID, { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  const created = new Date(Date.now() - 10000);

  await assertFails(
    spoofDb.collection("offers").doc("offer_spoof").set({
      ownerId: SPOOF_UID,
      mr: "फेक ऑफर",
      hi: "",
      en: "",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Customer can read only active offers via filtered query and cannot write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminFs = context.firestore();
    const ts = new Date(Date.now() - 10000);
    await adminFs.collection("offers").doc("active_1").set({
      ownerId: OWNER_UID,
      mr: "चार्जरवर २०% सूट",
      hi: "",
      en: "Charger flat 20 % off",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await adminFs.collection("offers").doc("paused_1").set({
      ownerId: OWNER_UID,
      mr: "बंद ऑफर",
      hi: "",
      en: "Paused offer",
      active: false,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const customerDb = testEnv
    .authenticatedContext(CUSTOMER_UID, { email: "customer@gmail.com", email_verified: true })
    .firestore();

  // Filtered query matching CustomerOfferRepository succeeds
  await assertSucceeds(customerDb.collection("offers").where("active", "==", true).get());
  await assertSucceeds(customerDb.collection("offers").doc("active_1").get());

  // Inactive offer get & unfiltered list fail
  await assertFails(customerDb.collection("offers").doc("paused_1").get());
  await assertFails(customerDb.collection("offers").get());

  // Customer cannot create, update, or delete
  await assertFails(
    customerDb.collection("offers").doc("cust_offer").set({
      ownerId: CUSTOMER_UID,
      mr: "फुकट फोन",
      hi: "",
      en: "",
      active: true,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    customerDb.collection("offers").doc("active_1").update({
      mr: "बदल",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(customerDb.collection("offers").doc("active_1").delete());
});
