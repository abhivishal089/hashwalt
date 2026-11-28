const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_miner_01";
const BOB_UID = "bob_miner_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead) {
  return new Date(Date.now() + msAhead);
}

function validUserProfilePayload(uid, referralCode) {
  const now = pastDate(2000);
  return {
    userId: uid,
    displayName: "Alice Miner",
    email: "alice@example.com",
    referralCode,
    satoshiBalance: 0,
    totalMinedSatoshis: 0,
    baseHashrateGhs: 150,
    bonusHashrateGhs: 0,
    referralCount: 0,
    sessionActive: false,
    sessionHashrateGhs: 0,
    boostHashrateGhs: 0,
    checkInStreak: 0,
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserProfilePayload(ALICE_UID, "HV-ALICE1"))
  );
  await assertFails(unauthDb.collection("referralCodes").doc("HV-ALICE1").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("withdrawals").get()
  );
});

test("Owner can initialize profile with 0 balance & 150 GH/s; rejects hacked initial balance or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid Kotlin create payload
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set(validUserProfilePayload(ALICE_UID, "HV-ALICE1"))
  );

  // Reject hacked non-zero initial balance on create
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({
        ...validUserProfilePayload(BOB_UID, "HV-BOB222"),
        satoshiBalance: 999999,
      })
  );

  // Reject shadow/ghost field injection (including forbidden @DocumentId `id`)
  await assertFails(
    bobDb
      .collection("users")
      .doc(BOB_UID)
      .set({
        ...validUserProfilePayload(BOB_UID, "HV-BOB222"),
        id: BOB_UID,
      })
  );
});

test("Cross-user isolation blocks reading or modifying another user's profile and subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfilePayload(BOB_UID, "HV-BOB222"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .update({ displayName: "Hacked", updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("withdrawals").get()
  );
});

test("Mining session lifecycle: start 4h session, boost +100 GH/s, settle valid reward, block balance hacking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(userRef.set(validUserProfilePayload(ALICE_UID, "HV-ALICE1")));

  // 1. Direct balance inflation hack MUST fail
  await assertFails(
    userRef.update({
      satoshiBalance: 500000,
      totalMinedSatoshis: 500000,
      updatedAt: pastDate(500),
    })
  );

  // 2. Start 4-hour mining session (exact Kotlin payload)
  await assertSucceeds(
    userRef.update({
      sessionActive: true,
      sessionStartAt: pastDate(5000),
      sessionEndAt: futureDate(4 * 3600 * 1000),
      sessionHashrateGhs: 150,
      updatedAt: pastDate(1000),
    })
  );

  // 3. Activate +100 GH/s 30-min rewarded-ad boost
  await assertSucceeds(
    userRef.update({
      boostEndAt: futureDate(30 * 60 * 1000),
      boostHashrateGhs: 100,
      sessionHashrateGhs: 250,
      updatedAt: pastDate(500),
    })
  );

  // 4. Reject over-inflated session settlement (claiming 50,000 sats after 5 seconds)
  await assertFails(
    userRef.update({
      sessionActive: false,
      satoshiBalance: 50000,
      totalMinedSatoshis: 50000,
      updatedAt: pastDate(500),
    })
  );

  // 5. Valid bounded settlement succeeds
  await assertSucceeds(
    userRef.update({
      sessionActive: false,
      satoshiBalance: 2,
      totalMinedSatoshis: 2,
      updatedAt: pastDate(500),
    })
  );
});

test("Daily check-in enforces 24-hour cooldown and reward bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(userRef.set(validUserProfilePayload(ALICE_UID, "HV-ALICE1")));

  // Reject over-inflated daily bonus (> 500 sats)
  await assertFails(
    userRef.update({
      satoshiBalance: 5000,
      totalMinedSatoshis: 5000,
      lastCheckInAt: pastDate(1000),
      checkInStreak: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Valid first daily check-in (+100 sats)
  await assertSucceeds(
    userRef.update({
      satoshiBalance: 100,
      totalMinedSatoshis: 100,
      lastCheckInAt: pastDate(1000),
      checkInStreak: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Immediate second check-in MUST fail 24h cooldown
  await assertFails(
    userRef.update({
      satoshiBalance: 250,
      totalMinedSatoshis: 250,
      lastCheckInAt: pastDate(500),
      checkInStreak: 2,
      updatedAt: pastDate(500),
    })
  );
});

test("Referral code registry and one-time redemption (+25 GH/s)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfilePayload(ALICE_UID, "HV-ALICE1"))
  );
  await assertSucceeds(
    aliceDb.collection("referralCodes").doc("HV-ALICE1").set({
      code: "HV-ALICE1",
      ownerId: ALICE_UID,
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set(validUserProfilePayload(BOB_UID, "HV-BOB222"))
  );

  // Self-referral MUST fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      referredByCode: "HV-ALICE1",
      bonusHashrateGhs: 25,
      updatedAt: pastDate(500),
    })
  );

  // Bob redeems Alice's valid code for +25 GH/s
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).update({
      referredByCode: "HV-ALICE1",
      bonusHashrateGhs: 25,
      updatedAt: pastDate(500),
    })
  );

  // Double redemption MUST fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      referredByCode: "HV-ALICE1",
      bonusHashrateGhs: 50,
      updatedAt: pastDate(400),
    })
  );
});

test("Atomic PayPal withdrawal deducts exact Satoshis, blocks client status tampering & below-$5 requests", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .set({
        ...validUserProfilePayload(ALICE_UID, "HV-ALICE1"),
        satoshiBalance: 15000,
        totalMinedSatoshis: 15000,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);
  const withdrawalsCol = userRef.collection("withdrawals");

  // 1. Creating withdrawal WITHOUT atomic balance deduction MUST fail
  await assertFails(
    withdrawalsCol.doc("tx_unpaired").set({
      userId: ALICE_UID,
      paypalEmail: "alice@paypal.com",
      amountUsd: 5.0,
      satoshisDeducted: 5200,
      btcPriceUsd: 96000.0,
      status: "PENDING",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // 2. Atomic batch deducting exact 5200 sats and creating PENDING $5.00 withdrawal SUCCEEDS
  const validBatch = aliceDb.batch();
  validBatch.update(userRef, {
    satoshiBalance: 9800,
    updatedAt: pastDate(1000),
  });
  validBatch.set(withdrawalsCol.doc("tx_valid_1"), {
    userId: ALICE_UID,
    paypalEmail: "alice@paypal.com",
    amountUsd: 5.0,
    satoshisDeducted: 5200,
    btcPriceUsd: 96000.0,
    status: "PENDING",
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(validBatch.commit());

  // 3. Owner can list their own withdrawals (matches Kotlin subcollection query)
  await assertSucceeds(withdrawalsCol.orderBy("createdAt", "desc").limit(50).get());

  // 4. Below-$5.00 withdrawal MUST fail even with atomic deduction
  const smallBatch = aliceDb.batch();
  smallBatch.update(userRef, { satoshiBalance: 8800, updatedAt: pastDate(500) });
  smallBatch.set(withdrawalsCol.doc("tx_small"), {
    userId: ALICE_UID,
    paypalEmail: "alice@paypal.com",
    amountUsd: 1.0,
    satoshisDeducted: 1000,
    btcPriceUsd: 96000.0,
    status: "PENDING",
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  });
  await assertFails(smallBatch.commit());

  // 5. Client CANNOT mark their own withdrawal COMPLETED or delete it
  await assertFails(
    withdrawalsCol.doc("tx_valid_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(withdrawalsCol.doc("tx_valid_1").delete());
});

test("Activity ledger and displayName update work within expression budget; cross-user blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const userRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(userRef.set(validUserProfilePayload(ALICE_UID, "HV-ALICE1")));
  await assertSucceeds(
    userRef.update({
      displayName: "Alice Pro Miner",
      updatedAt: pastDate(500),
    })
  );

  // Valid activity log creation + owner list query
  await assertSucceeds(
    userRef.collection("activity").doc("act_1").set({
      userId: ALICE_UID,
      type: "DAILY_CHECKIN",
      title: "Day 1 Check-In Bonus",
      subtitle: "Daily loyalty reward claimed",
      satoshiDelta: 100,
      createdAt: pastDate(500),
    })
  );
  await assertSucceeds(
    userRef.collection("activity").orderBy("createdAt", "desc").limit(25).get()
  );

  // Cross-user activity access blocked
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("activity").get()
  );
});

