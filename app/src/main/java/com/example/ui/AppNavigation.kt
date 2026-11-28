package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.data.model.UserProfile
import com.example.data.repository.MiningRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.RewardsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AlabasterText
import com.example.ui.theme.CarbonSlate
import com.example.ui.theme.CoolSteelText
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSurface
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TitaniumCard
import com.example.viewmodel.MiningViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_WALLET = "wallet"
const val ROUTE_REWARDS = "rewards"

private data class VaultNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val VaultNavItems = listOf(
    VaultNavItem(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_mining,
        selectedIcon = Icons.Filled.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_tab_mining"
    ),
    VaultNavItem(
        route = ROUTE_WALLET,
        labelRes = R.string.nav_wallet,
        selectedIcon = Icons.Filled.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_tab_wallet"
    ),
    VaultNavItem(
        route = ROUTE_REWARDS,
        labelRes = R.string.nav_rewards,
        selectedIcon = Icons.Filled.CardGiftcard,
        unselectedIcon = Icons.Outlined.CardGiftcard,
        testTag = "nav_tab_rewards"
    )
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener drives transition reactively */ })
    } else {
        key(user.uid) {
            AuthenticatedVaultShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedVaultShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MiningViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MiningViewModel(
                    repository = MiningRepository(db = db),
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userEmail = user.email
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val withdrawalsState by viewModel.withdrawalsState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityState.collectAsStateWithLifecycle()
    val btcMarket by viewModel.btcMarket.collectAsStateWithLifecycle()
    val isRefreshingPrice by viewModel.isRefreshingPrice.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val isActionBusy by viewModel.isActionBusy.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()

    LaunchedEffect(actionBanner?.id) {
        val banner = actionBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = banner.message,
            duration = SnackbarDuration.Short
        )
        viewModel.clearBanner()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    val isErr = actionBanner?.isError == true
                    Snackbar(
                        containerColor = if (isErr) CrimsonSurface else EmeraldSurface,
                        contentColor = if (isErr) CrimsonAlert else EmeraldLive,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(data.visuals.message)
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = CarbonSlate,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        VaultNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = MoltenGold,
                                    indicatorColor = MoltenGold,
                                    unselectedIconColor = CoolSteelText,
                                    unselectedTextColor = CoolSteelText
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = CarbonSlate,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        VaultNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = MoltenGold,
                                    indicatorColor = MoltenGold,
                                    unselectedIconColor = CoolSteelText,
                                    unselectedTextColor = CoolSteelText
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (val state = profileState) {
                        is UiState.Loading -> {
                            LoadingVaultState()
                        }

                        is UiState.Error -> {
                            ErrorVaultState(message = state.message)
                        }

                        is UiState.Success -> {
                            val profile = state.data
                            if (profile == null) {
                                LoadingVaultState(label = "Provisioning your cloud mining node...")
                            } else {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_DASHBOARD,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(ROUTE_DASHBOARD) {
                                        DashboardScreen(
                                            profile = profile,
                                            btcMarket = btcMarket,
                                            isRefreshingPrice = isRefreshingPrice,
                                            nowMillis = nowMillis,
                                            isActionBusy = isActionBusy,
                                            onRefreshPrice = viewModel::refreshBtcPrice,
                                            onStartMining = viewModel::startMiningSession,
                                            onSettleMining = viewModel::settleMiningSession,
                                            onBoostCompleted = viewModel::activateRewardedBoost
                                        )
                                    }

                                    composable(ROUTE_WALLET) {
                                        WalletScreen(
                                            profile = profile,
                                            btcMarket = btcMarket,
                                            withdrawalsState = withdrawalsState,
                                            isActionBusy = isActionBusy,
                                            onSubmitWithdrawal = viewModel::submitPayPalWithdrawal
                                        )
                                    }

                                    composable(ROUTE_REWARDS) {
                                        RewardsScreen(
                                            profile = profile,
                                            activityState = activityState,
                                            nowMillis = nowMillis,
                                            isActionBusy = isActionBusy,
                                            onClaimDailyCheckIn = viewModel::claimDailyCheckIn,
                                            onApplyReferralCode = viewModel::applyReferralCode,
                                            onCodeCopied = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Referral code copied!")
                                                }
                                            },
                                            onSignOut = {
                                                signOutUser(credentialManager, scope)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingVaultState(label: String = "Syncing HashVault Cloud...") {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = MoltenGold,
            modifier = Modifier.size(38.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CoolSteelText
        )
    }
}

@Composable
private fun ErrorVaultState(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Cloud Sync Interrupted",
            style = MaterialTheme.typography.titleLarge,
            color = AlabasterText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = CrimsonAlert
        )
    }
}
