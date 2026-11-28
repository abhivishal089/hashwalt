package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityType
import com.example.data.model.BtcMarketData
import com.example.data.model.MiningConstants
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WithdrawalTransaction
import com.example.data.remote.CoinGeckoApi
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Date
import java.util.Locale

class MiningRepository(
    private val db: FirebaseFirestore,
    private val coinGeckoApi: CoinGeckoApi = CoinGeckoApi.create(),
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun generateReferralCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = buildString {
            for (i in 0 until 6) {
                val idx = (digest[i].toInt() and 0xFF) % alphabet.length
                append(alphabet[idx])
            }
        }
        return "HV-$suffix"
    }

    /**
     * Ensures the authenticated user's profile and referral code registry exist in Firestore.
     */
    suspend fun ensureUserProfile(
        userId: String,
        displayName: String?,
        email: String?
    ): Result<Unit> {
        val docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            if (existing.exists()) {
                return Result.success(Unit)
            }

            val safeName = displayName?.trim()?.take(80).takeIf { !it.isNullOrBlank() } ?: "Cloud Miner"
            val safeEmail = email?.trim()?.take(160) ?: ""
            val code = generateReferralCode(uid)

            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to safeEmail,
                "referralCode" to code,
                "satoshiBalance" to 0L,
                "totalMinedSatoshis" to 0L,
                "baseHashrateGhs" to MiningConstants.BASE_HASHRATE_GHS,
                "bonusHashrateGhs" to 0L,
                "referralCount" to 0L,
                "sessionActive" to false,
                "sessionHashrateGhs" to 0L,
                "boostHashrateGhs" to 0L,
                "checkInStreak" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val codeRef = db.collection("referralCodes").document(code)
            val codePayload = mapOf(
                "code" to code,
                "ownerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(userRef, profilePayload)
            batch.set(codeRef, codePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Real-time observer for the authenticated user's mining profile.
     */
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Real-time observer for the user's PayPal withdrawal transactions.
     */
    fun observeWithdrawals(userId: String): Flow<List<WithdrawalTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/withdrawals"
        emitAll(
            db.collection("users").document(uid).collection("withdrawals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WithdrawalTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Real-time observer for the user's mining & reward activity ledger.
     */
    fun observeActivity(userId: String): Flow<List<ActivityEvent>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/activity"
        emitAll(
            db.collection("users").document(uid).collection("activity")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ActivityEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Starts a 4-hour server-timestamped cloud mining session in Firestore.
     */
    suspend fun startMiningSession(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not initialized.")

                require(!profile.sessionActive) { "A cloud mining session is already active." }

                val nowMs = System.currentTimeMillis()
                val effectiveBoost = profile.effectiveBoostGhs(nowMs)
                val sessionHashrate = profile.baseHashrateGhs + profile.bonusHashrateGhs + effectiveBoost
                val endTimestamp = Timestamp(Date(nowMs + MiningConstants.SESSION_DURATION_MS))

                tx.update(
                    userRef,
                    mapOf(
                        "sessionActive" to true,
                        "sessionStartAt" to FieldValue.serverTimestamp(),
                        "sessionEndAt" to endTimestamp,
                        "sessionHashrateGhs" to sessionHashrate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Settles an active or completed 4-hour cloud mining session and credits earned Satoshis.
     * Protected by Firestore Rules mathematically capping claimable Satoshis by server elapsed time.
     */
    suspend fun settleMiningSession(userId: String): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val activityRef = userRef.collection("activity").document()

            val credited = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not found.")

                require(profile.sessionActive) { "No active mining session to claim." }
                val startMs = profile.sessionStartAt?.toDate()?.time
                    ?: throw IllegalStateException("Session start timestamp missing.")

                val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
                val earnedSats = MiningConstants.computeSessionAccruedSatoshis(
                    sessionHashrateGhs = profile.sessionHashrateGhs,
                    elapsedMillis = elapsedMs
                )

                tx.update(
                    userRef,
                    mapOf(
                        "sessionActive" to false,
                        "satoshiBalance" to (profile.satoshiBalance + earnedSats),
                        "totalMinedSatoshis" to (profile.totalMinedSatoshis + earnedSats),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "type" to ActivityType.SESSION_CLAIM.name,
                        "title" to "Cloud Session Settled",
                        "subtitle" to "${profile.sessionHashrateGhs} GH/s cloud worker",
                        "satoshiDelta" to earnedSats,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                earnedSats
            }.await()

            Result.success(credited)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Activates a +100 GH/s 30-minute Turbo Hashrate Boost after rewarded video completion.
     */
    suspend fun activateHashrateBoost(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val activityRef = userRef.collection("activity").document()

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not found.")

                val nowMs = System.currentTimeMillis()
                val boostEnd = Timestamp(Date(nowMs + MiningConstants.BOOST_DURATION_MS))
                val updatedSessionRate = if (profile.sessionActive) {
                    profile.baseHashrateGhs + profile.bonusHashrateGhs + MiningConstants.BOOST_HASHRATE_GHS
                } else {
                    profile.sessionHashrateGhs
                }

                tx.update(
                    userRef,
                    mapOf(
                        "boostEndAt" to boostEnd,
                        "boostHashrateGhs" to MiningConstants.BOOST_HASHRATE_GHS,
                        "sessionHashrateGhs" to updatedSessionRate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "type" to ActivityType.HASHRATE_BOOST.name,
                        "title" to "Turbo Hashrate Activated",
                        "subtitle" to "+${MiningConstants.BOOST_HASHRATE_GHS} GH/s for 30 minutes",
                        "satoshiDelta" to 0L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Claims the daily check-in Satoshi reward with server-enforced 24-hour cooldown.
     */
    suspend fun claimDailyCheckIn(userId: String): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userRef = db.collection("users").document(uid)
            val activityRef = userRef.collection("activity").document()

            val rewardSats = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not found.")

                val nowMs = System.currentTimeMillis()
                val lastMs = profile.lastCheckInAt?.toDate()?.time
                if (lastMs != null && nowMs - lastMs < MiningConstants.CHECKIN_COOLDOWN_MS) {
                    throw IllegalStateException("Daily check-in cooldown is still active.")
                }

                val isConsecutive = lastMs != null &&
                    (nowMs - lastMs) <= (MiningConstants.CHECKIN_COOLDOWN_MS * 2L)
                val nextStreak = if (isConsecutive) {
                    (profile.checkInStreak + 1L).coerceAtMost(365L)
                } else {
                    1L
                }
                val bonus = MiningConstants.computeDailyCheckInReward(nextStreak.toInt())

                tx.update(
                    userRef,
                    mapOf(
                        "satoshiBalance" to (profile.satoshiBalance + bonus),
                        "totalMinedSatoshis" to (profile.totalMinedSatoshis + bonus),
                        "lastCheckInAt" to FieldValue.serverTimestamp(),
                        "checkInStreak" to nextStreak,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "type" to ActivityType.DAILY_CHECKIN.name,
                        "title" to "Day $nextStreak Check-In Bonus",
                        "subtitle" to "Daily loyalty reward claimed",
                        "satoshiDelta" to bonus,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                bonus
            }.await()

            Result.success(rewardSats)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Redeems a friend's referral code once for +25 GH/s permanent bonus hashrate.
     */
    suspend fun applyReferralCode(userId: String, rawCode: String): Result<Unit> {
        val normalized = rawCode.trim().uppercase(Locale.US)
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            require(normalized.length in 6..16 && normalized.matches(Regex("^[A-Z0-9\\-]+$"))) {
                "Enter a valid referral code (e.g., HV-8K4P9M)."
            }

            val codeDoc = db.collection("referralCodes").document(normalized).get().await()
            if (!codeDoc.exists()) {
                return Result.failure(IllegalArgumentException("Referral code not found."))
            }
            val ownerId = codeDoc.getString("ownerId")
            if (ownerId == uid) {
                return Result.failure(IllegalArgumentException("You cannot redeem your own referral code."))
            }

            val userRef = db.collection("users").document(uid)
            val activityRef = userRef.collection("activity").document()

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not found.")

                require(profile.referredByCode.isNullOrBlank()) {
                    "You have already redeemed a referral code."
                }
                require(profile.referralCode != normalized) {
                    "You cannot redeem your own referral code."
                }

                val nextBonus = (profile.bonusHashrateGhs + MiningConstants.REFERRAL_BONUS_GHS)
                    .coerceAtMost(MiningConstants.MAX_BONUS_HASHRATE_GHS)

                tx.update(
                    userRef,
                    mapOf(
                        "referredByCode" to normalized,
                        "bonusHashrateGhs" to nextBonus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "type" to ActivityType.REFERRAL_BONUS.name,
                        "title" to "Referral Code Applied",
                        "subtitle" to "+${MiningConstants.REFERRAL_BONUS_GHS} GH/s unlocked with $normalized",
                        "satoshiDelta" to 0L,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically deducts Satoshis from `users/{uid}` and creates a `PENDING` PayPal withdrawal
     * in `users/{uid}/withdrawals/{withdrawalId}`, triggering the Node.js PayPal Cloud Function.
     */
    suspend fun requestPayPalWithdrawal(
        userId: String,
        paypalEmail: String,
        amountUsd: Double,
        btcPriceUsd: Double
    ): Result<String> {
        val cleanEmail = paypalEmail.trim()
        val path = "users/$userId/withdrawals"
        return try {
            val uid = requireUserId(userId)
            require(
                cleanEmail.length in 5..160 &&
                    cleanEmail.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            ) {
                "Please enter a valid PayPal email address."
            }
            require(amountUsd >= MiningConstants.MIN_WITHDRAWAL_USD) {
                "Minimum withdrawal amount is $${String.format(Locale.US, "%.2f", MiningConstants.MIN_WITHDRAWAL_USD)} USD."
            }
            require(amountUsd <= MiningConstants.MAX_WITHDRAWAL_USD) {
                "Amount exceeds single withdrawal limit."
            }
            require(btcPriceUsd > 0.0) { "Live BTC exchange rate unavailable." }

            val satoshisToDeduct = MiningConstants.usdToSatoshis(amountUsd, btcPriceUsd)
            require(satoshisToDeduct >= 100L) { "Withdrawal Satoshi amount is too small." }

            val userRef = db.collection("users").document(uid)
            val withdrawalRef = userRef.collection("withdrawals").document()
            val activityRef = userRef.collection("activity").document()

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val profile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Miner profile not found.")

                if (profile.satoshiBalance < satoshisToDeduct) {
                    throw IllegalStateException(
                        "Insufficient balance. Need $satoshisToDeduct sats for $${String.format(Locale.US, "%.2f", amountUsd)} USD."
                    )
                }

                tx.update(
                    userRef,
                    mapOf(
                        "satoshiBalance" to (profile.satoshiBalance - satoshisToDeduct),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // Note: Never include "id" in Map when @DocumentId is used on WithdrawalTransaction
                tx.set(
                    withdrawalRef,
                    mapOf(
                        "userId" to uid,
                        "paypalEmail" to cleanEmail,
                        "amountUsd" to amountUsd,
                        "satoshisDeducted" to satoshisToDeduct,
                        "btcPriceUsd" to btcPriceUsd,
                        "status" to WithdrawalStatus.PENDING.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                tx.set(
                    activityRef,
                    mapOf(
                        "userId" to uid,
                        "type" to ActivityType.WITHDRAWAL_REQUEST.name,
                        "title" to "PayPal Withdrawal Requested",
                        "subtitle" to "$${String.format(Locale.US, "%.2f", amountUsd)} USD -> $cleanEmail",
                        "satoshiDelta" to -satoshisToDeduct,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(withdrawalRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Fetches real-time BTC/USD spot price and 24h change from CoinGecko free public API.
     */
    suspend fun fetchLiveBtcPrice(): Result<BtcMarketData> {
        return try {
            val response = coinGeckoApi.getBitcoinPrice()
            val price = response.bitcoin?.usd
                ?: return Result.failure(IllegalStateException("BTC price missing from CoinGecko response"))
            val change = response.bitcoin.usd24hChange ?: 0.0
            Result.success(
                BtcMarketData(
                    priceUsd = price,
                    change24hPercent = change,
                    lastUpdatedMillis = System.currentTimeMillis(),
                    isLive = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
