package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ads.DefaultRewardedAdController
import com.example.ads.RewardedAdController
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MetallicBorder
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TitaniumCard
import kotlinx.coroutines.delay

@Composable
fun RewardedAdBoostDialog(
    controller: RewardedAdController = DefaultRewardedAdController,
    onDismiss: () -> Unit,
    onRewardEarned: () -> Unit
) {
    var secondsRemaining by remember { mutableIntStateOf(5) }
    val rewardUnlocked = secondsRemaining <= 0

    LaunchedEffect(Unit) {
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining -= 1
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = TitaniumCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MoltenGold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REWARDED VIDEO AD HOOK",
                        style = MaterialTheme.typography.labelSmall,
                        color = MoltenGold
                    )
                    Text(
                        text = controller.placementName,
                        style = MaterialTheme.typography.labelSmall,
                        color = CoolSteelText
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(ObsidianVoid)
                        .border(
                            2.dp,
                            if (rewardUnlocked) EmeraldLive else NeonAmber,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (!rewardUnlocked) {
                        CircularProgressIndicator(
                            progress = { (5 - secondsRemaining) / 5f },
                            modifier = Modifier.size(74.dp),
                            color = MoltenGold,
                            trackColor = MetallicBorder,
                            strokeWidth = 4.dp
                        )
                        Text(
                            text = "${secondsRemaining}s",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge,
                            color = MoltenGold
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Reward unlocked",
                            tint = EmeraldLive,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = if (rewardUnlocked) {
                        "+${controller.rewardHashrateBonusGhs} GH/s Boost Unlocked!"
                    } else {
                        "Rewarded Ad Preview Playing..."
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "AdMob RewardedAd callback ready. Claiming activates +${controller.rewardHashrateBonusGhs} GH/s for ${controller.rewardDurationMinutes} minutes in Cloud Firestore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CoolSteelText,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onRewardEarned,
                    enabled = rewardUnlocked,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MoltenGold,
                        contentColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("claim_ad_boost_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = if (rewardUnlocked) "Activate +${controller.rewardHashrateBonusGhs} GH/s Boost" else "Wait ${secondsRemaining}s...",
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Cancel",
                        color = CoolSteelText
                    )
                }
            }
        }
    }
}
