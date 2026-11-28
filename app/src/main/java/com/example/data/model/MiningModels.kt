package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object MiningConstants {
    const val BASE_HASHRATE_GHS: Long = 150L
    const val BOOST_HASHRATE_GHS: Long = 100L
    const val REFERRAL_BONUS_GHS: Long = 25L
    const val MAX_BONUS_HASHRATE_GHS: Long = 1000L

    const val SESSION_DURATION_MS: Long = 4L * 60L * 60L * 1000L // 4 hours
    const val SESSION_DURATION_SEC: Long = 4L * 60L * 60L // 14,400 seconds
    const val BOOST_DURATION_MS: Long = 30L * 60L * 1000L // 30 minutes
    const val CHECKIN_COOLDOWN_MS: Long = 24L * 60L * 60L * 1000L // 24 hours

    // Rate: 6 Satoshis per GH/s per hour (e.g., 150 GH/s = 900 sats/hr = 3,600 sats per 4h session)
    const val SATS_PER_GHS_PER_HOUR: Long = 6L
    const val SATOSHIS_PER_BTC: Double = 100_000_000.0
    const val MIN_WITHDRAWAL_USD: Double = 5.0
    const val MAX_WITHDRAWAL_USD: Double = 10_000.0

    fun computeSessionAccruedSatoshis(
        sessionHashrateGhs: Long,
        elapsedMillis: Long
    ): Long {
        if (sessionHashrateGhs <= 0L || elapsedMillis <= 0L) return 0L
        val clampedSec = (elapsedMillis / 1000L).coerceIn(0L, SESSION_DURATION_SEC)
        return (clampedSec * sessionHashrateGhs * SATS_PER_GHS_PER_HOUR) / 3600L
    }

    fun computeDailyCheckInReward(nextStreak: Int): Long {
        val streakStep = (nextStreak - 1).coerceAtLeast(0).coerceAtMost(8)
        return (100L + streakStep * 50L).coerceIn(100L, 500L)
    }

    fun satoshisToUsd(satoshis: Long, btcPriceUsd: Double): Double {
        if (satoshis <= 0L || btcPriceUsd <= 0.0) return 0.0
        return (satoshis.toDouble() / SATOSHIS_PER_BTC) * btcPriceUsd
    }

    fun usdToSatoshis(amountUsd: Double, btcPriceUsd: Double): Long {
        if (amountUsd <= 0.0 || btcPriceUsd <= 0.0) return 0L
        return kotlin.math.ceil((amountUsd / btcPriceUsd) * SATOSHIS_PER_BTC).toLong()
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Miner",
    val email: String = "",
    val referralCode: String = "",
    val referredByCode: String? = null,
    val satoshiBalance: Long = 0L,
    val totalMinedSatoshis: Long = 0L,
    val baseHashrateGhs: Long = MiningConstants.BASE_HASHRATE_GHS,
    val bonusHashrateGhs: Long = 0L,
    val referralCount: Long = 0L,
    val sessionActive: Boolean = false,
    val sessionStartAt: Timestamp? = null,
    val sessionEndAt: Timestamp? = null,
    val sessionHashrateGhs: Long = 0L,
    val boostEndAt: Timestamp? = null,
    val boostHashrateGhs: Long = 0L,
    val lastCheckInAt: Timestamp? = null,
    val checkInStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveBoostGhs(nowMillis: Long): Long {
        val endMs = boostEndAt?.toDate()?.time ?: 0L
        return if (endMs > nowMillis && boostHashrateGhs > 0L) boostHashrateGhs else 0L
    }

    fun currentHashrateGhs(nowMillis: Long): Long {
        val liveBoost = effectiveBoostGhs(nowMillis)
        return if (sessionActive) {
            maxOf(sessionHashrateGhs, baseHashrateGhs + bonusHashrateGhs + liveBoost)
        } else {
            baseHashrateGhs + bonusHashrateGhs + liveBoost
        }
    }
}

enum class WithdrawalStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): WithdrawalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class WithdrawalTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val paypalEmail: String = "",
    val amountUsd: Double = 0.0,
    val satoshisDeducted: Long = 0L,
    val btcPriceUsd: Double = 0.0,
    val status: String = WithdrawalStatus.PENDING.name,
    val paypalBatchId: String? = null,
    val failureReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val processedAt: Timestamp? = null
) {
    val parsedStatus: WithdrawalStatus
        get() = WithdrawalStatus.fromRaw(status)
}

enum class ActivityType {
    SESSION_CLAIM,
    DAILY_CHECKIN,
    HASHRATE_BOOST,
    REFERRAL_BONUS,
    WITHDRAWAL_REQUEST;

    companion object {
        fun fromRaw(raw: String?): ActivityType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SESSION_CLAIM
    }
}

@Keep
@IgnoreExtraProperties
data class ActivityEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = ActivityType.SESSION_CLAIM.name,
    val title: String = "",
    val subtitle: String = "",
    val satoshiDelta: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedType: ActivityType
        get() = ActivityType.fromRaw(type)
}

data class BtcMarketData(
    val priceUsd: Double = 96_500.0,
    val change24hPercent: Double = 0.0,
    val lastUpdatedMillis: Long = 0L,
    val isLive: Boolean = false
)
