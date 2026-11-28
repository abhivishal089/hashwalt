package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BtcMarketData
import com.example.data.model.MiningConstants
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalStatus
import com.example.data.model.WithdrawalTransaction
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.CarbonSlate
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.CyberBlue
import com.example.ui.theme.CyberBlueSurface
import com.example.ui.theme.DeepBronze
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
import com.example.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun WalletScreen(
    profile: UserProfile,
    btcMarket: BtcMarketData,
    withdrawalsState: UiState<List<WithdrawalTransaction>>,
    isActionBusy: Boolean,
    onSubmitWithdrawal: (email: String, amountUsd: String, onSuccess: () -> Unit) -> Unit
) {
    var paypalEmail by rememberSaveable { mutableStateOf(profile.email) }
    var amountInput by rememberSaveable { mutableStateOf("5.00") }

    val availableSats = profile.satoshiBalance
    val availableUsd = MiningConstants.satoshisToUsd(availableSats, btcMarket.priceUsd)
    val availableBtc = availableSats.toDouble() / MiningConstants.SATOSHIS_PER_BTC
    val thresholdProgress = (availableUsd / MiningConstants.MIN_WITHDRAWAL_USD).toFloat().coerceIn(0f, 1f)

    val parsedAmount = amountInput.trim().toDoubleOrNull()
    val estimatedSats = if (parsedAmount != null && parsedAmount > 0.0) {
        MiningConstants.usdToSatoshis(parsedAmount, btcMarket.priceUsd)
    } else {
        0L
    }

    val emailValid = paypalEmail.trim().matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
    val amountValid = parsedAmount != null &&
        parsedAmount >= MiningConstants.MIN_WITHDRAWAL_USD &&
        estimatedSats <= availableSats &&
        estimatedSats >= 100L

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
                    text = stringResource(R.string.wallet_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = AlabasterText
                )
            }

            // 1. Vault Balance Card
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(DeepBronze, CarbonSlate, TitaniumCard)
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .border(1.dp, MoltenGold.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MoltenGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.wallet_available_balance).uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = SunburstGold
                            )
                        }

                        Text(
                            text = "$${String.format(Locale.US, "%.4f", availableUsd)} USD",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 34.sp,
                            color = AlabasterText
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${numberFmt.format(availableSats)} SATS",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                color = MoltenGold
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.8f", availableBtc)} BTC",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                color = CoolSteelText
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.wallet_min_threshold_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = CoolSteelText
                            )
                            Text(
                                text = "${(thresholdProgress * 100).toInt()}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (thresholdProgress >= 1f) EmeraldLive else MoltenGold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { thresholdProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (thresholdProgress >= 1f) EmeraldLive else MoltenGold,
                            trackColor = ObsidianVoid.copy(alpha = 0.65f),
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }

            // 2. PayPal Withdrawal Form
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
                        Text(
                            text = stringResource(R.string.wallet_withdraw_heading),
                            style = MaterialTheme.typography.titleLarge,
                            color = AlabasterText
                        )

                        OutlinedTextField(
                            value = paypalEmail,
                            onValueChange = { paypalEmail = it },
                            label = { Text(stringResource(R.string.wallet_paypal_email_label)) },
                            placeholder = { Text(stringResource(R.string.wallet_paypal_email_placeholder)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Email, contentDescription = null, tint = MoltenGold)
                            },
                            singleLine = true,
                            isError = paypalEmail.isNotBlank() && !emailValid,
                            supportingText = {
                                if (paypalEmail.isNotBlank() && !emailValid) {
                                    Text("Enter a valid PayPal email address", color = CrimsonAlert)
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MoltenGold,
                                unfocusedBorderColor = MetallicBorder,
                                focusedLabelColor = MoltenGold
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("paypal_email_input")
                        )

                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            label = { Text(stringResource(R.string.wallet_amount_usd_label)) },
                            leadingIcon = {
                                Icon(Icons.Filled.AttachMoney, contentDescription = null, tint = MoltenGold)
                            },
                            singleLine = true,
                            isError = amountInput.isNotBlank() && !amountValid,
                            supportingText = {
                                when {
                                    parsedAmount == null -> Text("Enter a numeric USD amount", color = CrimsonAlert)
                                    parsedAmount < MiningConstants.MIN_WITHDRAWAL_USD ->
                                        Text("Minimum PayPal payout is $5.00 USD", color = CrimsonAlert)
                                    estimatedSats > availableSats ->
                                        Text(
                                            "Need ${numberFmt.format(estimatedSats)} sats (you have ${numberFmt.format(availableSats)} sats)",
                                            color = CrimsonAlert
                                        )
                                    else ->
                                        Text(
                                            "Deducts ${numberFmt.format(estimatedSats)} sats at $${numberFmt.format(btcMarket.priceUsd.toLong())}/BTC",
                                            color = EmeraldLive
                                        )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MoltenGold,
                                unfocusedBorderColor = MetallicBorder,
                                focusedLabelColor = MoltenGold
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("withdrawal_amount_input")
                        )

                        // Quick USD Presets
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf("5.00" to "$5", "10.00" to "$10", "25.00" to "$25").forEach { (valStr, label) ->
                                FilterChip(
                                    selected = amountInput == valStr,
                                    onClick = { amountInput = valStr },
                                    label = { Text(label, fontFamily = JetBrainsMonoFontFamily) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MoltenGold.copy(alpha = 0.22f),
                                        selectedLabelColor = MoltenGold
                                    )
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = {
                                    amountInput = String.format(
                                        Locale.US,
                                        "%.2f",
                                        availableUsd.coerceAtLeast(MiningConstants.MIN_WITHDRAWAL_USD)
                                    )
                                },
                                label = { Text("MAX", fontFamily = JetBrainsMonoFontFamily) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MoltenGold.copy(alpha = 0.22f),
                                    selectedLabelColor = MoltenGold
                                )
                            )
                        }

                        Button(
                            onClick = {
                                onSubmitWithdrawal(paypalEmail, amountInput) {
                                    amountInput = "5.00"
                                }
                            },
                            enabled = emailValid && amountValid && !isActionBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MoltenGold,
                                contentColor = ObsidianVoid,
                                disabledContainerColor = TitaniumCard,
                                disabledContentColor = CoolSteelText
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .testTag("submit_withdrawal_button")
                        ) {
                            if (isActionBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = ObsidianVoid,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.wallet_submit_withdrawal),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = "Submitting atomically deducts Satoshis in Firestore and triggers our Node.js PayPal Payouts Cloud Function.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoolSteelText
                        )
                    }
                }
            }

            // 3. Payout History Section
            item {
                Text(
                    text = stringResource(R.string.wallet_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = AlabasterText
                )
            }

            when (withdrawalsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = MoltenGold)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = CrimsonSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = withdrawalsState.message,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (withdrawalsState.data.isEmpty()) {
                        item {
                            Surface(
                                color = CarbonSlate,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MetallicBorder.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ReceiptLong,
                                        contentDescription = null,
                                        tint = MoltenGold.copy(alpha = 0.7f),
                                        modifier = Modifier.size(38.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.wallet_history_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AlabasterText
                                    )
                                    Text(
                                        text = stringResource(R.string.wallet_history_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CoolSteelText
                                    )
                                }
                            }
                        }
                    } else {
                        items(withdrawalsState.data, key = { it.id }) { tx ->
                            WithdrawalHistoryCard(tx = tx, numberFmt = numberFmt)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun WithdrawalHistoryCard(
    tx: WithdrawalTransaction,
    numberFmt: NumberFormat
) {
    val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US) }
    val displayDate = (tx.createdAt ?: tx.updatedAt ?: Timestamp.now()).toDate()

    val (statusColor, statusBg, statusIcon) = when (tx.parsedStatus) {
        WithdrawalStatus.PENDING -> Triple(MoltenGold, ForgeAmberContainer, Icons.Filled.Schedule)
        WithdrawalStatus.PROCESSING -> Triple(CyberBlue, CyberBlueSurface, Icons.Filled.Sync)
        WithdrawalStatus.COMPLETED -> Triple(EmeraldLive, EmeraldSurface, Icons.Filled.CheckCircle)
        WithdrawalStatus.FAILED -> Triple(CrimsonAlert, CrimsonSurface, Icons.Filled.ErrorOutline)
    }

    Surface(
        color = TitaniumCard,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MetallicBorder.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$${String.format(Locale.US, "%.2f", tx.amountUsd)} USD",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = AlabasterText
                    )
                    Text(
                        text = "-${numberFmt.format(tx.satoshisDeducted)} SATS",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = NeonAmber
                    )
                }

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = tx.parsedStatus.name,
                            tint = statusColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = tx.parsedStatus.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }
            }

            Text(
                text = "PayPal: ${tx.paypalEmail}",
                style = MaterialTheme.typography.bodyMedium,
                color = AlabasterText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dateFmt.format(displayDate),
                    style = MaterialTheme.typography.labelSmall,
                    color = CoolSteelText
                )
                if (!tx.paypalBatchId.isNullOrBlank()) {
                    Text(
                        text = "Batch: ${tx.paypalBatchId.take(12)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldLive
                    )
                }
            }

            if (!tx.failureReason.isNullOrBlank()) {
                Text(
                    text = "Refunded: ${tx.failureReason}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CrimsonAlert
                )
            }
        }
    }
}
