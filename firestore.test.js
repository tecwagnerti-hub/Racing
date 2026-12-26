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

function validProfilePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Piloto Alice",
    totalRaces: 12,
    totalWins: 7,
    careerPoints: 2450,
    cashBalance: 15000,
    cheatPassPurchased: false,
    unlockedCarIds: ["fusca-1600", "gol-99-tunado"],
    revealedCarIds: ["fusca-1600", "gol-99-tunado"],
    unlockedCheats: [],
    purchasedBundleIds: [],
    bestStarsByTrack: { "costa-do-sol": 3 },
    careerMedalsByTrack: { "costa-do-sol": "gold" },
    selectedPalettesByCar: { "fusca-1600": "azul-classico" },
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validRecordPayload(uid, trackId, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId: uid,
    trackId,
    timeSec: 54.32,
    carName: "Gol 99 Tunado",
    stars: 3,
    medal: "gold",
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated users cannot read or write profiles or records", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("records").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("records")
      .doc("costa-do-sol")
      .set(validRecordPayload(ALICE_UID, "costa-do-sol"))
  );
});

test("Owner can create, read, and partially update profile; listing /users is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());
  await assertFails(aliceDb.collection("users").get());

  await assertSucceeds(
    profileRef.update({
      displayName: "Alice GT",
      totalRaces: 13,
      totalWins: 8,
      careerPoints: 2650,
      cashBalance: 16200,
      cheatPassPurchased: false,
      unlockedCarIds: ["fusca-1600", "gol-99-tunado"],
      revealedCarIds: ["fusca-1600", "gol-99-tunado"],
      unlockedCheats: [],
      purchasedBundleIds: [],
      bestStarsByTrack: { "costa-do-sol": 3 },
      careerMedalsByTrack: { "costa-do-sol": "gold" },
      selectedPalettesByCar: { "fusca-1600": "azul-classico" },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt cannot be overwritten
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Future timestamp rejected
  await assertFails(
    profileRef.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field & @DocumentId 'id' rejected on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validProfilePayload(ALICE_UID, { isAdmin: true }))
  );
});

test("Cross-user profile & record access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfilePayload(BOB_UID));
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("records")
      .doc("costa-do-sol")
      .set(validRecordPayload(BOB_UID, "costa-do-sol"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hijack" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("records").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("records").doc("costa-do-sol").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("records").doc("costa-do-sol").delete()
  );
});

test("Owner can CRUD track records and list own subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const recordsCol = aliceDb.collection("users").doc(ALICE_UID).collection("records");

  // Empty list query succeeds (no existing() check in allow list)
  await assertSucceeds(recordsCol.get());

  // Create matching Kotlin payload (no @DocumentId `id`)
  await assertSucceeds(
    recordsCol.doc("costa-do-sol").set(validRecordPayload(ALICE_UID, "costa-do-sol"))
  );

  // Read & list succeed
  await assertSucceeds(recordsCol.doc("costa-do-sol").get());
  await assertSucceeds(recordsCol.get());

  // Partial update of mutable fields succeeds
  await assertSucceeds(
    recordsCol.doc("costa-do-sol").update({
      timeSec: 52.89,
      carName: "Skyline R34",
      stars: 3,
      medal: "gold",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid medal enum rejected
  await assertFails(
    recordsCol.doc("costa-do-sol").update({
      medal: "platinum",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Out-of-bounds timeSec rejected
  await assertFails(
    recordsCol.doc("costa-do-sol").update({
      timeSec: -5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Extra @DocumentId 'id' field rejected on create
  await assertFails(
    recordsCol
      .doc("interlagos")
      .set(validRecordPayload(ALICE_UID, "interlagos", { id: "interlagos" }))
  );

  // TrackId mismatch rejected
  await assertFails(
    recordsCol
      .doc("interlagos")
      .set(validRecordPayload(ALICE_UID, "paulista"))
  );

  // Invalid trackId format rejected
  await assertFails(
    recordsCol
      .doc("bad track id!")
      .set(validRecordPayload(ALICE_UID, "bad track id!"))
  );

  // Owner can delete own record
  await assertSucceeds(recordsCol.doc("costa-do-sol").delete());
});
