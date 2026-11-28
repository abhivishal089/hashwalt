# HashVault — Firebase & PayPal Payouts Setup Guide

## 1. Firebase Project & Firestore (Pre-Provisioned in AI Studio)
Your Android app is already linked to Firebase (`app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`) with:
- **Cloud Firestore Enterprise** (named database ID in `R.string.firestore_database_id`)
- **Firebase Authentication** with Google Sign-In via Jetpack Credential Manager
- **Hardened Security Rules** (`firestore.rules`) that prevent client-side balance tampering, enforce 24-hour check-in cooldowns, cap 4-hour mining claims mathematically by elapsed server time and hashrate, and require atomic Satoshi deduction when creating a `PENDING` withdrawal.

### Optional: Enabling Email/Password Sign-In
AI Studio auto-provisions Google Sign-In. If you also want Email/Password login in production:
1. Open the **Firebase Console** -> **Authentication** -> **Sign-in method**.
2. Click **Add new provider** -> **Email/Password** -> **Enable** -> **Save**.

---

## 2. PayPal Developer Credentials (Sandbox & Live)
1. Sign in to the **PayPal Developer Dashboard** (`https://developer.paypal.com/dashboard/`).
2. Navigate to **Apps & Credentials** -> toggle **Sandbox** (for testing) or **Live** (for production).
3. Click **Create App**, name it `HashVault Payouts`, and enable the **Payouts** feature under **App Feature Options** (Live Payouts requires PayPal business account approval).
4. Copy the generated **Client ID** and **Secret**.

---

## 3. Deploy the Node.js PayPal Payouts Cloud Function
Never store PayPal secrets in the Android APK. Store them in Google Cloud Secret Manager and deploy `/functions`:

```bash
# 1. Install dependencies
cd functions
npm install
cd ..

# 2. Authenticate Firebase CLI and select your project
firebase login
firebase use <your-firebase-project-id>

# 3. Store PayPal credentials in Firebase Secret Manager
firebase functions:secrets:set PAYPAL_CLIENT_ID
firebase functions:secrets:set PAYPAL_CLIENT_SECRET

# 4. Deploy Firestore rules and Cloud Functions
firebase deploy --only firestore:rules,functions
```

Switch from Sandbox to Live payouts by setting `PAYPAL_ENV=live` during deployment or in `functions/.env`.

---

## 4. Rewarded Video Ads Integration (AdMob)
The **Boost Hashrate (+100 GH/s for 30 min)** feature uses a clean `RewardedAdController` interface (`app/src/main/java/com/example/ads/RewardedAdController.kt`). To connect Google AdMob in production:
1. Add `implementation("com.google.android.gms:play-services-ads:<version>")` to `app/build.gradle.kts`.
2. Add your AdMob App ID `<meta-data>` tag to `AndroidManifest.xml`.
3. Replace `SimulatedRewardedAdController` with an `AdMobRewardedAdController` implementing `RewardedAdController` using your Rewarded Ad Unit ID.
