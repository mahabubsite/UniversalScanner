const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Mahbub Rahman",
    email: "mahbub@example.com",
    preferredLanguage: "bn",
    themeMode: "light",
    powerMode: "balanced",
    currency: "BDT",
    voiceAutoSpeak: false,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validScan(uid, ts) {
  return {
    userId: uid,
    name: "Casio fx-991EX Scientific Calculator",
    brand: "Casio",
    model: "fx-991EX",
    category: "ELECTRONICS",
    scanMode: "AUTO",
    shortDescription: "High-resolution scientific calculator with solar power.",
    overview: "Designed for engineering and university mathematics.",
    howItWorks: "Uses solar cell with battery backup and LCD dot-matrix screen.",
    qualityAnalysis: "Visible casing looks intact; authenticity requires serial verification.",
    priceSummary: "Estimated range in Bangladesh retailers.",
    estimatedPriceBdt: "৳2,400 - ৳3,200",
    confidence: 0.91,
    requiresVerification: false,
    saved: false,
    uses: ["Scientific calculations", "Matrix algebra"],
    materials: ["ABS plastic", "LCD glass"],
    specifications: ["552 functions", "Two-way solar + battery"],
    advantages: ["Fast processor", "Crisp display"],
    disadvantages: ["Counterfeits common in market"],
    safetyWarnings: ["Avoid high heat exposure"],
    alternatives: ["Casio fx-991CW", "TI-36X Pro"],
    faqs: ["How to check authenticity? Scan QR code on authentic unit."],
    priceListings: [
      {
        retailer: "Star Tech",
        price: "৳2,850",
        currency: "BDT",
        availability: "Check retailer",
        url: "https://www.startech.com.bd",
        sourceType: "grounded",
      },
    ],
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_1").set(validScan(ALICE_UID, ts))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("comparisons").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("User profile: owner create, partial update, shadow field rejection, cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Partial update language & theme
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en",
      themeMode: "dark",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "light",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject cross-user PII read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Scans subcollection: Kotlin create, bookmark toggle, deep enrichment, list query, security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Empty subcollection list must succeed for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").orderBy("createdAt", "desc").get()
  );

  // Create valid scan (NO `id` field in map)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").set(validScan(ALICE_UID, ts))
  );

  // Reject `@DocumentId` `id` leaked into map payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_002").set({
      ...validScan(ALICE_UID, ts),
      id: "scan_002",
    })
  );

  // Action 1: Toggle saved bookmark
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").update({
      saved: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Enrich price analysis
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").update({
      priceSummary: "Updated grounded price summary",
      estimatedPriceBdt: "৳2,750 - ৳3,100",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid confidence out of bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_003").set({
      ...validScan(ALICE_UID, ts),
      confidence: 1.5,
    })
  );

  // Reject cross-user read, list, update, delete
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").delete());

  // Owner delete succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scans").doc("scan_001").delete());
});

test("Comparisons & Conversations: owner create/list/delete and strict immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("comparisons").doc("cmp_1").set({
      userId: ALICE_UID,
      title: "Casio fx-991EX vs fx-991CW",
      objectIds: ["scan_1", "scan_2"],
      objectNames: ["Casio fx-991EX", "Casio fx-991CW"],
      summary: "Both are capable scientific calculators.",
      winnerVerdict: "fx-991CW offers newer UI; fx-991EX has classic layout.",
      dimensions: [{ criterion: "Display", itemA: "High-res LCD", itemB: "4-gradation LCD" }],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject comparison with only 1 object
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("comparisons").doc("cmp_bad").set({
      userId: ALICE_UID,
      title: "Invalid",
      objectIds: ["scan_1"],
      objectNames: ["Only One"],
      summary: "Bad",
      winnerVerdict: "None",
      dimensions: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Conversation turn create succeeds; update forbidden
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "এই ফোনটি ভালো হবে?",
      language: "bn",
      contextObjectId: "scan_001",
      contextObjectName: "Smartphone",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("msg_1").update({
      text: "Tampered",
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("msg_1").delete()
  );
});
