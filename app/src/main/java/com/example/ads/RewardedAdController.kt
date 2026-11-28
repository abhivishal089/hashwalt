package com.example.ads

/**
 * Clean abstraction for Rewarded Video Ads (e.g., Google AdMob RewardedAd).
 *
 * Swap [RewardedAdPreviewConfig] for a real AdMob implementation by passing your
 * Ad Unit ID and calling `RewardedAd.load(...)` -> `rewardedAd.show(activity) { ... }`
 * without modifying any ViewModel or Dashboard UI state logic.
 */
interface RewardedAdController {
    val placementName: String
    val rewardDurationMinutes: Int
    val rewardHashrateBonusGhs: Long
}

object DefaultRewardedAdController : RewardedAdController {
    override val placementName: String = "hashrate_turbo_boost"
    override val rewardDurationMinutes: Int = 30
    override val rewardHashrateBonusGhs: Long = 100L
}
