package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityEvent
import com.example.data.model.BtcMarketData
import com.example.data.model.MiningConstants
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalTransaction
import com.example.data.repository.MiningRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class MiningViewModel(
    private val repository: MiningRepository,
    private val currentUserId: String,
    userDisplayName: String?,
    userEmail: String?
) : ViewModel() {

    private val _btcMarket = MutableStateFlow(BtcMarketData())
    val btcMarket: StateFlow<BtcMarketData> = _btcMarket.asStateFlow()

    private val _isRefreshingPrice = MutableStateFlow(false)
    val isRefreshingPrice: StateFlow<Boolean> = _isRefreshingPrice.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    private val _actionBanner = MutableStateFlow<ActionBanner?>(null)
    val actionBanner: StateFlow<ActionBanner?> = _actionBanner.asStateFlow()

    // Two-tier Flow error unwrapping: safely extract FirebaseFirestoreException before .stateIn()
    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user profile", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to sync mining profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val withdrawalsState: StateFlow<UiState<List<WithdrawalTransaction>>> =
        repository.observeWithdrawals(currentUserId)
            .map<List<WithdrawalTransaction>, UiState<List<WithdrawalTransaction>>> {
                UiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing withdrawals", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load payout history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val activityState: StateFlow<UiState<List<ActivityEvent>>> =
        repository.observeActivity(currentUserId)
            .map<List<ActivityEvent>, UiState<List<ActivityEvent>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing activity", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load activity feed"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            val initResult = repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
            initResult.onFailure { err ->
                showBanner(err.message ?: "Unable to initialize cloud profile.", isError = true)
            }
        }

        // 1-second real-time ticker for animated Satoshi counter & countdown timers
        viewModelScope.launch {
            while (isActive) {
                _nowMillis.value = System.currentTimeMillis()
                delay(1000L)
            }
        }

        // Periodic CoinGecko live BTC/USD refresh every 60 seconds
        viewModelScope.launch {
            while (isActive) {
                refreshBtcPrice()
                delay(60_000L)
            }
        }
    }

    fun refreshBtcPrice() {
        viewModelScope.launch {
            _isRefreshingPrice.value = true
            repository.fetchLiveBtcPrice()
                .onSuccess { market -> _btcMarket.value = market }
                .onFailure { err ->
                    Log.w(TAG, "CoinGecko refresh failed: ${err.message}")
                }
            _isRefreshingPrice.value = false
        }
    }

    fun startMiningSession() {
        if (_isActionBusy.value) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.startMiningSession(currentUserId)
                .onSuccess {
                    showBanner("4-hour cloud mining session activated!", isError = false)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Could not start mining session.", isError = true)
                }
            _isActionBusy.value = false
        }
    }

    fun settleMiningSession() {
        if (_isActionBusy.value) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.settleMiningSession(currentUserId)
                .onSuccess { sats ->
                    showBanner("Credited +$sats Satoshis to your Vault!", isError = false)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Could not settle mining session.", isError = true)
                }
            _isActionBusy.value = false
        }
    }

    fun activateRewardedBoost() {
        if (_isActionBusy.value) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.activateHashrateBoost(currentUserId)
                .onSuccess {
                    showBanner("+${MiningConstants.BOOST_HASHRATE_GHS} GH/s Turbo Boost active for 30 min!", isError = false)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Failed to apply hashrate boost.", isError = true)
                }
            _isActionBusy.value = false
        }
    }

    fun claimDailyCheckIn() {
        if (_isActionBusy.value) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.claimDailyCheckIn(currentUserId)
                .onSuccess { sats ->
                    showBanner("Daily check-in claimed: +$sats Satoshis!", isError = false)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Daily check-in unavailable right now.", isError = true)
                }
            _isActionBusy.value = false
        }
    }

    fun applyReferralCode(code: String) {
        if (_isActionBusy.value) return
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.applyReferralCode(currentUserId, code)
                .onSuccess {
                    showBanner("Referral applied! +${MiningConstants.REFERRAL_BONUS_GHS} GH/s permanently added.", isError = false)
                }
                .onFailure { err ->
                    showBanner(err.message ?: "Unable to redeem referral code.", isError = true)
                }
            _isActionBusy.value = false
        }
    }

    fun submitPayPalWithdrawal(paypalEmail: String, amountUsdInput: String, onSuccess: () -> Unit) {
        if (_isActionBusy.value) return
        val amountUsd = amountUsdInput.trim().toDoubleOrNull()
        if (amountUsd == null) {
            showBanner("Enter a valid USD withdrawal amount.", isError = true)
            return
        }
        val liveBtcPrice = _btcMarket.value.priceUsd
        viewModelScope.launch {
            _isActionBusy.value = true
            repository.requestPayPalWithdrawal(
                userId = currentUserId,
                paypalEmail = paypalEmail,
                amountUsd = amountUsd,
                btcPriceUsd = liveBtcPrice
            ).onSuccess {
                showBanner(
                    "PayPal payout ($${String.format(Locale.US, "%.2f", amountUsd)}) queued for processing!",
                    isError = false
                )
                onSuccess()
            }.onFailure { err ->
                showBanner(err.message ?: "Withdrawal request failed.", isError = true)
            }
            _isActionBusy.value = false
        }
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    private fun showBanner(message: String, isError: Boolean) {
        _actionBanner.value = ActionBanner(
            id = System.currentTimeMillis(),
            message = message,
            isError = isError
        )
    }

    private companion object {
        const val TAG = "MiningViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
