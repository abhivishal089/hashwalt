package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ActivityEvent
import com.example.data.model.ActivityType
import com.example.data.model.MiningConstants
import com.example.data.model.UserProfile
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.CarbonSlate
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MetallicBorder
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SunburstGold
import com.example.ui.theme.TitaniumCard
import com.example.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun RewardsScreen(
    profile: UserProfile,
    activityState: UiState<List<ActivityEvent>>,
    nowMillis: Long,
    isActionBusy: Boolean,
    onClaimDailyCheckIn: () -> Unit,
    onApplyReferralCode: (String) -> Unit,
    onCodeCopied: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var referralInput by rememberSaveable { mutableStateOf("") }

    val lastCheckInMs = profile.lastCheckInAt?.toDate()?.time
    val cooldownRemainingMs = if (lastCheckInMs != null) {
        ((lastCheckInMs + MiningConstants.CHECKIN_COOLDOWN_MS) - nowMillis).coerceAtLeast(0L)
    } else {
        0L
    }
    val canCheckIn = cooldownRemainingMs == 0L
    val nextReward = MiningConstants.computeDailyCheckInReward((profile.checkInStreak + 1L).toInt())
    val numberFmt = remember { NumberFormat.getNumberInstance(Locale.US) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.rewards_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = AlabasterText
                )
            }

            // 1. Daily Check-In Bonus Card with 24h Cooldown
            item {
                Surface(
                    color = CarbonSlate,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MoltenGold.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = MoltenGold,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.rewards_daily_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = AlabasterText
                                    )
                                    Text(
                                        text = "Current Streak: ${profile.checkInStreak} days",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoolSteelText
                                    )
                                }
                            }

                            Surface(
                                color = TitaniumCard,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = "+$nextReward SATS",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = SunburstGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // 7-day visual streak strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val activeDayCount = (profile.checkInStreak % 7L).toInt().let {
                                if (it == 0 && profile.checkInStreak > 0L) 7 else it
                            }
                            for (day in 1..7) {
                                val achieved = day <= activeDayCount
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (achieved) MoltenGold else TitaniumCard
                                            )
                                            .border(
                                                1.dp,
                                                if (achieved) SunburstGold else MetallicBorder,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "D$day",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (achieved) ObsidianVoid else CoolSteelText
                                        )
                                    }
                                    Text(
                                        text = "+${MiningConstants.computeDailyCheckInReward(day)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = if (achieved) SunburstGold else CoolSteelText
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onClaimDailyCheckIn,
                            enabled = canCheckIn && !isActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoltenGold,
                                contentColor = ObsidianVoid,
                                disabledContainerColor = TitaniumCard,
                                disabledContentColor = CoolSteelText
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("daily_checkin_button")
                        ) {
                            if (isActionBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ObsidianVoid,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.CardGiftcard, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (canCheckIn) {
                                        "${stringResource(R.string.rewards_daily_claim)} (+$nextReward sats)"
                                    } else {
                                        "Next Check-In in ${formatDurationHms(cooldownRemainingMs)}"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 2. Unique Referral Code Hub
            item {
                Surface(
                    color = CarbonSlate,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MetallicBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GroupAdd,
                                contentDescription = null,
                                tint = NeonAmber,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.rewards_referral_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AlabasterText
                                )
                                Text(
                                    text = "${profile.referralCount} friends invited • +${profile.bonusHashrateGhs} GH/s permanent",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldLive
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.rewards_referral_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSteelText
                        )

                        // Unique Code Ticket Box
                        Surface(
                            color = ObsidianVoid,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.5.dp, MoltenGold.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "YOUR UNIQUE REFERRAL CODE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoolSteelText
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = profile.referralCode.ifBlank { "HV-LOADING" },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 26.sp,
                                    letterSpacing = 2.sp,
                                    color = SunburstGold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(profile.referralCode))
                                    onCodeCopied()
                                },
                                border = androidx.compose.foundation.BorderStroke(1.dp, MoltenGold.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("copy_referral_button")
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = null,
                                    tint = MoltenGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.rewards_copy_code), color = MoltenGold)
                            }

                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join HashVault Cloud Bitcoin Mining with my referral code ${profile.referralCode} and unlock +25 GH/s bonus hashrate!"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share HashVault Code"))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonAmber,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("share_referral_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.rewards_share_code), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. Redeem Friend's Code Card
            item {
                Surface(
                    color = TitaniumCard,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MetallicBorder, RoundedCornerShape(20.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.rewards_redeem_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = AlabasterText
                        )

                        if (!profile.referredByCode.isNullOrBlank()) {
                            Surface(
                                color = EmeraldSurface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = EmeraldLive
                                    )
                                    Text(
                                        text = "Redeemed code ${profile.referredByCode} (+25 GH/s active)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = EmeraldLive
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = referralInput,
                                    onValueChange = { referralInput = it.uppercase(Locale.US) },
                                    placeholder = { Text(stringResource(R.string.rewards_redeem_placeholder)) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MoltenGold,
                                        unfocusedBorderColor = MetallicBorder
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("referral_code_input")
                                )
                                Button(
                                    onClick = {
                                        onApplyReferralCode(referralInput)
                                        referralInput = ""
                                    },
                                    enabled = referralInput.trim().length >= 6 && !isActionBusy,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MoltenGold,
                                        contentColor = ObsidianVoid
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .heightIn(min = 54.dp)
                                        .testTag("apply_referral_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.rewards_redeem_button),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Recent Cloud Activity Feed
            item {
                Text(
                    text = stringResource(R.string.rewards_activity_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText
                )
            }

            when (activityState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MoltenGold, modifier = Modifier.size(28.dp))
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Text(
                            text = activityState.message,
                            color = CrimsonAlert,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                is UiState.Success -> {
                    if (activityState.data.isEmpty()) {
                        item {
                            Surface(
                                color = CarbonSlate,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.rewards_activity_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CoolSteelText,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(activityState.data, key = { it.id }) { event ->
                            ActivityRow(event = event, numberFmt = numberFmt)
                        }
                    }
                }
            }

            // 5. Account & Cloud Sync Footer Card
            item {
                Surface(
                    color = CarbonSlate,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MetallicBorder, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CloudDone,
                                    contentDescription = null,
                                    tint = EmeraldLive,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Cloud Firestore Synced",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = profile.email.ifBlank { profile.displayName },
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlabasterText
                            )
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = CrimsonAlert,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.rewards_sign_out), color = CrimsonAlert)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ActivityRow(
    event: ActivityEvent,
    numberFmt: NumberFormat
) {
    val dateFmt = remember { SimpleDateFormat("MMM dd • HH:mm", Locale.US) }
    val timestamp = (event.createdAt ?: Timestamp.now()).toDate()

    val icon = when (event.parsedType) {
        ActivityType.SESSION_CLAIM -> Icons.Filled.Bolt
        ActivityType.DAILY_CHECKIN -> Icons.Filled.CardGiftcard
        ActivityType.HASHRATE_BOOST -> Icons.Filled.Bolt
        ActivityType.REFERRAL_BONUS -> Icons.Filled.GroupAdd
        ActivityType.WITHDRAWAL_REQUEST -> Icons.Filled.Send
    }

    val deltaColor = when {
        event.satoshiDelta > 0L -> EmeraldLive
        event.satoshiDelta < 0L -> CrimsonAlert
        else -> MoltenGold
    }

    Surface(
        color = TitaniumCard,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MetallicBorder.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = deltaColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AlabasterText
                )
                Text(
                    text = "${event.subtitle} • ${dateFmt.format(timestamp)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoolSteelText
                )
            }

            if (event.satoshiDelta != 0L) {
                Text(
                    text = "${if (event.satoshiDelta > 0) "+" else ""}${numberFmt.format(event.satoshiDelta)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = deltaColor
                )
            }
        }
    }
}
