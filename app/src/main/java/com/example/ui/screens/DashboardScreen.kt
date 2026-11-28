package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BtcMarketData
import com.example.data.model.MiningConstants
import com.example.data.model.UserProfile
import com.example.ui.components.MiningSpeedometer
import com.example.ui.components.RewardedAdBoostDialog
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.CarbonSlate
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.ForgeAmberContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MetallicBorder
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstGold
import com.example.ui.theme.TitaniumCard
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: UserProfile,
    btcMarket: BtcMarketData,
    isRefreshingPrice: Boolean,
    nowMillis: Long,
    isActionBusy: Boolean,
    onRefreshPrice: () -> Unit,
    onStartMining: () -> Unit,
    onSettleMining: () -> Unit,
    onBoostCompleted: () -> Unit
) {
    var showRewardedAdDialog by remember { mutableStateOf(false) }

    val sessionStartMs = profile.sessionStartAt?.toDate()?.time ?: nowMillis
    val sessionEndMs = profile.sessionEndAt?.toDate()?.time
        ?: (sessionStartMs + MiningConstants.SESSION_DURATION_MS)
    val elapsedMs = if (profile.sessionActive) (nowMillis - sessionStartMs).coerceAtLeast(0L) else 0L
    val remainingMs = if (profile.sessionActive) (sessionEndMs - nowMillis).coerceAtLeast(0L) else 0L
    val sessionCompleted = profile.sessionActive && remainingMs == 0L
    val sessionProgress = if (profile.sessionActive) {
        (elapsedMs.toFloat() / MiningConstants.SESSION_DURATION_MS.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val boostEndMs = profile.boostEndAt?.toDate()?.time ?: 0L
    val boostRemainingMs = (boostEndMs - nowMillis).coerceAtLeast(0L)
    val isBoostActive = boostRemainingMs > 0L && profile.boostHashrateGhs > 0L

    val currentHashrate = profile.currentHashrateGhs(nowMillis)
    val liveSessionAccrued = if (profile.sessionActive) {
        MiningConstants.computeSessionAccruedSatoshis(profile.sessionHashrateGhs, elapsedMs)
    } else {
        0L
    }
    val displayTotalSats = profile.satoshiBalance + liveSessionAccrued
    val displayUsd = MiningConstants.satoshisToUsd(displayTotalSats, btcMarket.priceUsd)
    val hourlyRateSats = currentHashrate * MiningConstants.SATS_PER_GHS_PER_HOUR

    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    if (showRewardedAdDialog) {
        RewardedAdBoostDialog(
            onDismiss = { showRewardedAdDialog = false },
            onRewardEarned = {
                showRewardedAdDialog = false
                onBoostCompleted()
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header with Cloud Node Live Pulse
            item {
                DashboardHeader(
                    displayName = profile.displayName,
                    isMiningActive = profile.sessionActive
                )
            }

            // 2. Live BTC/USD CoinGecko Ticker
            item {
                LiveBtcTickerCard(
                    btcMarket = btcMarket,
                    isRefreshing = isRefreshingPrice,
                    onRefresh = onRefreshPrice
                )
            }

            // 3. Hero Animated Speedometer & Live Satoshi Vault Card
            item {
                Surface(
                    color = CarbonSlate,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    MoltenGold.copy(alpha = if (profile.sessionActive) 0.55f else 0.2f),
                                    MetallicBorder.copy(alpha = 0.5f)
                                )
                            ),
                            shape = RoundedCornerShape(26.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MiningSpeedometer(
                            currentHashrateGhs = currentHashrate,
                            isMiningActive = profile.sessionActive,
                            isBoostActive = isBoostActive,
                            totalDisplaySatoshis = displayTotalSats,
                            sessionAccruedSatoshis = liveSessionAccrued
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // USD Equivalent Pill
                        Surface(
                            color = TitaniumCard,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "EST. VALUE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoolSteelText
                                )
                                Text(
                                    text = "$${String.format(Locale.US, "%.4f", displayUsd)} USD",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = SunburstGold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // 4-Hour Server-Synced Cloud Session Controls
                        if (profile.sessionActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (sessionCompleted) "4h Cloud Session Complete" else "4h Cloud Session Remaining",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sessionCompleted) EmeraldLive else CoolSteelText
                                )
                                Text(
                                    text = formatDurationHms(remainingMs),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (sessionCompleted) EmeraldLive else MoltenGold
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            LinearProgressIndicator(
                                progress = { sessionProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = if (sessionCompleted) EmeraldLive else MoltenGold,
                                trackColor = TitaniumCard,
                                strokeCap = StrokeCap.Round
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            if (sessionCompleted) {
                                Button(
                                    onClick = onSettleMining,
                                    enabled = !isActionBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EmeraldLive,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("claim_mining_button")
                                ) {
                                    if (isActionBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = ObsidianVoid,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Filled.Savings, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Claim +${numberFmt.format(liveSessionAccrued)} Satoshis",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onSettleMining,
                                    enabled = !isActionBusy,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        MoltenGold.copy(alpha = 0.6f)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("claim_mining_button")
                                ) {
                                    if (isActionBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MoltenGold,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = "${stringResource(R.string.dashboard_stop_and_claim)} (+${numberFmt.format(liveSessionAccrued)} sats)",
                                            color = MoltenGold,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Cloud timer synced to Firestore — mining continues even when the app is closed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolSteelText
                                )
                            }
                        } else {
                            Button(
                                onClick = onStartMining,
                                enabled = !isActionBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MoltenGold,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("start_mining_button")
                            ) {
                                if (isActionBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = ObsidianVoid,
                                        strokeWidth = 2.5.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.dashboard_start_mining),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Boost Hashrate Card (Rewarded Video Ad Integration Hook)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(ForgeAmberContainer, TitaniumCard)
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .border(
                            1.dp,
                            NeonAmber.copy(alpha = 0.5f),
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NeonAmber.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = SunburstGold,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBoostActive) {
                                    stringResource(R.string.dashboard_boost_active)
                                } else {
                                    stringResource(R.string.dashboard_boost_title)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = AlabasterText
                            )
                            Text(
                                text = if (isBoostActive) {
                                    "+100 GH/s active • ${formatDurationMs(boostRemainingMs)} remaining"
                                } else {
                                    stringResource(R.string.dashboard_boost_subtitle)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = CoolSteelText
                            )
                        }

                        Button(
                            onClick = { showRewardedAdDialog = true },
                            enabled = !isActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonAmber,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("boost_hashrate_button")
                        ) {
                            Text(
                                text = if (isBoostActive) "Extend" else stringResource(R.string.dashboard_boost_action),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // 5. Telemetry Metrics Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryStatCard(
                        icon = Icons.Filled.Speed,
                        label = "Yield Rate",
                        value = "${numberFmt.format(hourlyRateSats)}/hr",
                        sublabel = "Satoshis",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatCard(
                        icon = Icons.Filled.CloudDone,
                        label = "Total Mined",
                        value = numberFmt.format(profile.totalMinedSatoshis + liveSessionAccrued),
                        sublabel = "Lifetime sats",
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryStatCard(
                        icon = Icons.Filled.Bolt,
                        label = "Bonus Speed",
                        value = "+${profile.bonusHashrateGhs}",
                        sublabel = "GH/s permanent",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun DashboardHeader(
    displayName: String,
    isMiningActive: Boolean
) {
    val pulseTransition = rememberInfiniteTransition(label = "nodePulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = "Welcome back,",
                style = MaterialTheme.typography.bodyMedium,
                color = CoolSteelText
            )
            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = AlabasterText
            )
        }

        Surface(
            color = if (isMiningActive) EmeraldSurface else TitaniumCard,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.border(
                1.dp,
                if (isMiningActive) EmeraldLive.copy(alpha = 0.45f) else MetallicBorder,
                RoundedCornerShape(999.dp)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isMiningActive) EmeraldLive.copy(alpha = dotAlpha) else CoolSteelText
                        )
                )
                Text(
                    text = if (isMiningActive) {
                        stringResource(R.string.dashboard_node_online)
                    } else {
                        stringResource(R.string.dashboard_node_standby)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMiningActive) EmeraldLive else CoolSteelText
                )
            }
        }
    }
}

@Composable
private fun LiveBtcTickerCard(
    btcMarket: BtcMarketData,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val isPositive = btcMarket.change24hPercent >= 0.0
    val deltaColor = if (isPositive) EmeraldLive else CrimsonAlert
    val deltaBg = if (isPositive) EmeraldSurface else CrimsonSurface
    val priceFormatted = remember(btcMarket.priceUsd) {
        NumberFormat.getCurrencyInstance(Locale.US).format(btcMarket.priceUsd)
    }

    Surface(
        color = TitaniumCard,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MetallicBorder, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MoltenGold.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CurrencyBitcoin,
                    contentDescription = "Bitcoin",
                    tint = MoltenGold,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_btc_live),
                        style = MaterialTheme.typography.labelMedium,
                        color = CoolSteelText
                    )
                    Text(
                        text = if (btcMarket.isLive) "COINGECKO LIVE" else "MARKET EST.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (btcMarket.isLive) EmeraldLive else CoolSteelText
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = priceFormatted,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = AlabasterText
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(deltaBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                            contentDescription = null,
                            tint = deltaColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${if (isPositive) "+" else ""}${String.format(Locale.US, "%.2f", btcMarket.change24hPercent)}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = deltaColor
                        )
                    }
                }
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("refresh_btc_price_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MoltenGold,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.dashboard_refresh_price),
                        tint = MoltenGold
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    sublabel: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CarbonSlate,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, MetallicBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MoltenGold,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = CoolSteelText,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = AlabasterText,
                maxLines = 1
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = CoolSteelText,
                maxLines = 1
            )
        }
    }
}

internal fun formatDurationHms(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

internal fun formatDurationMs(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d", m, s)
}
