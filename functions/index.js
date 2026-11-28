/**
 * HashVault — Firebase Cloud Functions (Node.js 20, Functions v2)
 *
 * 1. processPayPalWithdrawal: Triggered when a user submits a PENDING withdrawal
 *    in Firestore (`users/{userId}/withdrawals/{withdrawalId}`). Atomically locks
 *    the transaction as PROCESSING, obtains a PayPal OAuth2 token, calls the
 *    PayPal Payouts REST API (`/v1/payments/payouts`), and marks COMPLETED or
 *    refunds Satoshis on FAILED.
 *
 * 2. creditReferrerBonus: Triggered when a user redeems a referral code on
 *    `users/{userId}`, securely crediting +25 GH/s and incrementing referralCount
 *    on the referrer's profile via Admin SDK.
 *
 * Secrets (configured via Firebase Secret Manager, never hardcoded):
 *   firebase functions:secrets:set PAYPAL_CLIENT_ID
 *   firebase functions:secrets:set PAYPAL_CLIENT_SECRET
 */

const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onRequest } = require("firebase-functions/v2/https");
const { defineSecret, defineString } = require("firebase-functions/params");
const { logger } = require("firebase-functions");
const admin = require("firebase-admin");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

admin.initializeApp();

// Matches the provisioned enterprise Firestore database ID in app/src/main/res/values/firebase_applet_config.xml
const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-hashvaul-7cdf79a5-82f6-43f7-ae99-e73e32576984";

const db = getFirestore(admin.app(), FIRESTORE_DATABASE_ID);

// Secret Manager credentials (never stored in source control)
const paypalClientId = defineSecret("PAYPAL_CLIENT_ID");
const paypalClientSecret = defineSecret("PAYPAL_CLIENT_SECRET");
const paypalEnv = defineString("PAYPAL_ENV", { default: "sandbox" });

const MIN_WITHDRAWAL_USD = 5.0;
const MAX_WITHDRAWAL_USD = 10000.0;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

function getPayPalBaseUrl() {
  return paypalEnv.value() === "live"
    ? "https://api-m.paypal.com"
    : "https://api-m.sandbox.paypal.com";
}

/**
 * Exchanges PayPal Client ID & Secret for a short-lived OAuth2 Bearer token.
 */
async function fetchPayPalAccessToken(clientId, clientSecret, baseUrl) {
  const credentials = Buffer.from(`${clientId}:${clientSecret}`).toString("base64");
  const response = await fetch(`${baseUrl}/v1/oauth2/token`, {
    method: "POST",
    headers: {
      Authorization: `Basic ${credentials}`,
      "Content-Type": "application/x-www-form-urlencoded",
      Accept: "application/json",
    },
    body: "grant_type=client_credentials",
  });

  if (!response.ok) {
    const errorBody = await response.text();
    throw new Error(`PayPal OAuth failed (${response.status}): ${errorBody}`);
  }

  const data = await response.json();
  if (!data.access_token) {
    throw new Error("PayPal OAuth response missing access_token");
  }
  return data.access_token;
}

/**
 * Submits a real PayPal Payouts REST API batch request.
 * Uses `sender_batch_id` tied to the Firestore `withdrawalId` for strict idempotency.
 */
async function sendPayPalPayout({ accessToken, baseUrl, withdrawalId, paypalEmail, amountUsd }) {
  const formattedAmount = Number(amountUsd).toFixed(2);
  const payload = {
    sender_batch_header: {
      sender_batch_id: `HV_${withdrawalId}`,
      email_subject: "Your HashVault Bitcoin Reward Payout",
      email_message: `You received $${formattedAmount} USD from your HashVault Satoshi rewards.`,
    },
    items: [
      {
        recipient_type: "EMAIL",
        amount: {
          value: formattedAmount,
          currency: "USD",
        },
        note: `HashVault payout #${withdrawalId}`,
        sender_item_id: withdrawalId,
        receiver: paypalEmail,
      },
    ],
  };

  const response = await fetch(`${baseUrl}/v1/payments/payouts`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${accessToken}`,
      "Content-Type": "application/json",
      Accept: "application/json",
    },
    body: JSON.stringify(payload),
  });

  const responseBody = await response.json().catch(() => ({}));
  if (!response.ok) {
    const message =
      responseBody.message ||
      responseBody.error_description ||
      `PayPal Payouts API HTTP ${response.status}`;
    throw new Error(message);
  }

  return responseBody;
}

/**
 * Atomically marks a withdrawal FAILED and refunds the deducted Satoshis back to the user.
 */
async function failAndRefundWithdrawal(userRef, withdrawalRef, satoshisDeducted, reason) {
  await db.runTransaction(async (tx) => {
    const txSnap = await tx.get(withdrawalRef);
    if (!txSnap.exists) return;
    const currentStatus = txSnap.data().status;
    if (currentStatus === "COMPLETED" || currentStatus === "FAILED") {
      return; // Idempotency guard: never double-refund
    }

    tx.update(withdrawalRef, {
      status: "FAILED",
      failureReason: String(reason).slice(0, 240),
      updatedAt: FieldValue.serverTimestamp(),
      processedAt: FieldValue.serverTimestamp(),
    });

    if (typeof satoshisDeducted === "number" && satoshisDeducted > 0) {
      tx.update(userRef, {
        satoshiBalance: FieldValue.increment(satoshisDeducted),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  });
}

/**
 * Trigger 1: Process PayPal withdrawal requests created by authenticated clients.
 */
exports.processPayPalWithdrawal = onDocumentCreated(
  {
    document: "users/{userId}/withdrawals/{withdrawalId}",
    database: FIRESTORE_DATABASE_ID,
    region: "us-central1",
    secrets: [paypalClientId, paypalClientSecret],
    retry: false,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const { userId, withdrawalId } = event.params;
    const data = snap.data();
    const userRef = db.collection("users").document
      ? db.collection("users").doc(userId)
      : db.doc(`users/${userId}`);
    const withdrawalRef = snap.ref;

    // 1. Atomic idempotency lock: transition PENDING -> PROCESSING
    let locked = false;
    await db.runTransaction(async (tx) => {
      const fresh = await tx.get(withdrawalRef);
      if (!fresh.exists || fresh.data().status !== "PENDING") {
        return;
      }
      tx.update(withdrawalRef, {
        status: "PROCESSING",
        updatedAt: FieldValue.serverTimestamp(),
      });
      locked = true;
    });

    if (!locked) {
      logger.info(`Withdrawal ${withdrawalId} already processed or not PENDING.`);
      return;
    }

    const amountUsd = Number(data.amountUsd);
    const satoshisDeducted = Number(data.satoshisDeducted);
    const paypalEmail = String(data.paypalEmail || "").trim();

    // 2. Server-side validation (defense in depth)
    if (
      !EMAIL_REGEX.test(paypalEmail) ||
      !Number.isFinite(amountUsd) ||
      amountUsd < MIN_WITHDRAWAL_USD ||
      amountUsd > MAX_WITHDRAWAL_USD ||
      !Number.isInteger(satoshisDeducted) ||
      satoshisDeducted <= 0
    ) {
      logger.warn(`Invalid withdrawal parameters for ${withdrawalId}`);
      await failAndRefundWithdrawal(
        userRef,
        withdrawalRef,
        satoshisDeducted,
        "Invalid withdrawal parameters"
      );
      return;
    }

    // 3. Call PayPal Payouts REST API
    try {
      const baseUrl = getPayPalBaseUrl();
      const accessToken = await fetchPayPalAccessToken(
        paypalClientId.value(),
        paypalClientSecret.value(),
        baseUrl
      );

      const payoutResult = await sendPayPalPayout({
        accessToken,
        baseUrl,
        withdrawalId,
        paypalEmail,
        amountUsd,
      });

      const batchId = payoutResult?.batch_header?.payout_batch_id || "";

      await withdrawalRef.update({
        status: "COMPLETED",
        paypalBatchId: batchId,
        updatedAt: FieldValue.serverTimestamp(),
        processedAt: FieldValue.serverTimestamp(),
      });

      logger.info(`PayPal payout completed for ${withdrawalId}, batch=${batchId}`);
    } catch (err) {
      logger.error(`PayPal payout error for ${withdrawalId}`, err);
      await failAndRefundWithdrawal(
        userRef,
        withdrawalRef,
        satoshisDeducted,
        err.message || "PayPal payout dispatch failed"
      );
    }
  }
);

/**
 * Trigger 2: Credit +25 GH/s bonus hashrate to referrer when a new user redeems their code.
 * Runs with Admin SDK so clients never need cross-user write permissions.
 */
exports.creditReferrerBonus = onDocumentUpdated(
  {
    document: "users/{userId}",
    database: FIRESTORE_DATABASE_ID,
    region: "us-central1",
  },
  async (event) => {
    const before = event.data?.before?.data();
    const after = event.data?.after?.data();
    if (!before || !after) return;

    const prevCode = before.referredByCode || "";
    const nextCode = after.referredByCode || "";
    if (prevCode !== "" || nextCode === "") return;

    const codeSnap = await db.doc(`referralCodes/${nextCode}`).get();
    if (!codeSnap.exists) return;

    const referrerUid = codeSnap.data().ownerId;
    if (!referrerUid || referrerUid === event.params.userId) return;

    const referrerRef = db.doc(`users/${referrerUid}`);
    await db.runTransaction(async (tx) => {
      const refSnap = await tx.get(referrerRef);
      if (!refSnap.exists) return;
      const currentBonus = Number(refSnap.data().bonusHashrateGhs || 0);
      const nextBonus = Math.min(1000, currentBonus + 25);

      tx.update(referrerRef, {
        bonusHashrateGhs: nextBonus,
        referralCount: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    await referrerRef.collection("activity").add({
      userId: referrerUid,
      type: "REFERRAL_BONUS",
      title: "Referral Bonus Unlocked",
      subtitle: "+25 GH/s permanent hashrate from friend invite",
      satoshiDelta: 0,
      createdAt: FieldValue.serverTimestamp(),
    });
  }
);

/**
 * Optional Webhook Endpoint for asynchronous PayPal Payout item settlement updates.
 * Configure PAYPAL_WEBHOOK_ID and verify PayPal signature headers in production.
 */
exports.paypalPayoutWebhook = onRequest({ region: "us-central1" }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).send("Method Not Allowed");
    return;
  }

  const eventType = req.body?.event_type;
  const senderItemId = req.body?.resource?.payout_item?.sender_item_id;

  logger.info("Received PayPal webhook event", { eventType, senderItemId });
  // Verify PayPal webhook signature via /v1/notifications/verify-webhook-signature before mutating records.
  res.status(200).json({ received: true });
});
