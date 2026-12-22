package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.firebase.TradingRepository
import com.example.data.local.LocalDemoRepository
import com.example.data.security.BrokerSecretVault
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.StatusPill
import com.example.ui.screens.BrokersScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.RiskScreen
import com.example.ui.screens.StrategiesScreen
import com.example.ui.state.TradingSnapshot
import com.example.ui.state.TradingViewModel
import com.example.ui.state.UiState
import com.example.ui.theme.Obsidian
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorderSubtle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class TerminalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    OVERVIEW("Desk", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_overview"),
    STRATEGIES("Bots", Icons.Rounded.AutoGraph, Icons.Outlined.AutoGraph, "nav_strategies"),
    RISK("Risk", Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_risk"),
    BROKERS("Brokers", Icons.Rounded.AccountBalance, Icons.Outlined.AccountBalance, "nav_brokers"),
    JOURNAL("Journal", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_journal"),
}

@Composable
fun TradeIncApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestDemoMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                guestDemoMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> key(user.uid) {
            AuthenticatedTerminal(
                currentUserId = user.uid,
                isLocalDemo = false,
                onExitDemo = {},
            )
        }
        guestDemoMode -> key("local_demo") {
            AuthenticatedTerminal(
                currentUserId = "local_demo",
                isLocalDemo = true,
                onExitDemo = { guestDemoMode = false },
            )
        }
        else -> AuthScreen(
            onAuthSuccess = {
                guestDemoMode = false
                currentUser = Firebase.auth.currentUser
            },
            onContinueAsGuest = { guestDemoMode = true },
        )
    }
}

@Composable
private fun AuthenticatedTerminal(
    currentUserId: String,
    isLocalDemo: Boolean,
    onExitDemo: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isLocalDemo) {
                    LocalDemoRepository()
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    TradingRepository(FirebaseFirestore.getInstance(databaseId))
                }
                TradingViewModel(
                    repository = dataSource,
                    secretVault = BrokerSecretVault(app),
                    currentUserId = currentUserId,
                    isLocalDemo = isLocalDemo,
                )
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pingResults by viewModel.pingResults.collectAsStateWithLifecycle()
    val testingBrokerId by viewModel.testingBrokerId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var activeTab by remember { mutableStateOf(TerminalTab.OVERVIEW) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Obsidian)) {
        val useRail = maxWidth >= 700.dp
        val halted = (uiState as? UiState.Success)?.data?.riskConfig?.tradingHalted == true

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    modifier = Modifier.border(1.dp, SlateBorderSubtle),
                ) {
                    TerminalTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { activeTab = tab },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                containerColor = Obsidian,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.navigationBars,
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSurface)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.trade_inc_cyber_logo_1797934969382),
                                contentDescription = "Trade Inc logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(
                                        width = 1.5.dp,
                                        brush = Brush.linearGradient(listOf(SignalEmerald, SignalCrimson)),
                                        shape = RoundedCornerShape(10.dp),
                                    ),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Trade Inc",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = activeTab.label.uppercase() + " TERMINAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCyan,
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isLocalDemo) {
                                StatusPill(
                                    text = "FREE DEMO",
                                    color = SignalAmber,
                                    showDot = true,
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            StatusPill(
                                text = if (halted) "HALTED" else "GUARD ON",
                                color = if (halted) SignalCrimson else SignalEmerald,
                                showDot = true,
                            )
                            IconButton(
                                onClick = {
                                    if (isLocalDemo) onExitDemo()
                                    else signOut(credentialManager, scope)
                                },
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = if (isLocalDemo) "Sign in with Google" else "Sign out",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            TerminalTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SignalEmerald,
                                        selectedTextColor = SignalEmerald,
                                        indicatorColor = SignalEmerald.copy(alpha = 0.14f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    when (val state = uiState) {
                        UiState.Loading -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = SignalEmerald)
                            Spacer(Modifier.size(12.dp))
                            Text("Syncing brokers & risk rules…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        is UiState.Error -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp),
                        ) {
                            Text("Connection Issue", style = MaterialTheme.typography.headlineMedium, color = SignalCrimson)
                            Spacer(Modifier.size(6.dp))
                            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        is UiState.Success -> TerminalTabContent(
                            tab = activeTab,
                            snapshot = state.data,
                            viewModel = viewModel,
                            pingResults = pingResults,
                            testingBrokerId = testingBrokerId,
                            isLocalDemo = isLocalDemo,
                            onRequestSignIn = onExitDemo,
                            onNavigate = { activeTab = it },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalTabContent(
    tab: TerminalTab,
    snapshot: TradingSnapshot,
    viewModel: TradingViewModel,
    pingResults: Map<String, com.example.domain.market.BrokerPingResult>,
    testingBrokerId: String?,
    isLocalDemo: Boolean,
    onRequestSignIn: () -> Unit,
    onNavigate: (TerminalTab) -> Unit,
) {
    when (tab) {
        TerminalTab.OVERVIEW -> OverviewScreen(
            snapshot = snapshot,
            onToggleAutoTrading = viewModel::toggleAutoTrading,
            onEmergencyHalt = viewModel::manualEmergencyHalt,
            onResetBreaker = viewModel::resetCircuitBreakerAndStartNewDay,
            onOpenRiskCalculator = { onNavigate(TerminalTab.RISK) },
            onOpenBrokers = { onNavigate(TerminalTab.BROKERS) },
            onSelectBroker = viewModel::setDefaultBroker,
            onClosePosition = viewModel::closePosition,
            onMoveToBreakEven = viewModel::moveStopToBreakEven,
            onFlattenAll = viewModel::flattenAllPositions,
            onExecuteQuickOrder = viewModel::executeQuickOrder,
        )

        TerminalTab.STRATEGIES -> StrategiesScreen(
            snapshot = snapshot,
            onToggleActive = viewModel::toggleStrategyActive,
            onDelete = viewModel::deleteStrategy,
            onCreateStrategy = viewModel::addStrategy,
        )

        TerminalTab.RISK -> RiskScreen(
            snapshot = snapshot,
            onUpdateRiskConfig = viewModel::updateRiskConfig,
            onResetBreaker = viewModel::resetCircuitBreakerAndStartNewDay,
            onSimulateBreach = viewModel::simulateDailyDrawdownBreach,
            onExecuteSizedOrder = viewModel::executeQuickOrder,
        )

        TerminalTab.BROKERS -> BrokersScreen(
            snapshot = snapshot,
            pingResults = pingResults,
            testingBrokerId = testingBrokerId,
            onSetDefault = viewModel::setDefaultBroker,
            onToggleConnected = viewModel::toggleBrokerConnected,
            onTestConnection = viewModel::testBrokerConnection,
            onDeleteBroker = viewModel::deleteBroker,
            onAddBroker = viewModel::addBrokerConnection,
            isLocalDemo = isLocalDemo,
            onRequestSignIn = onRequestSignIn,
        )

        TerminalTab.JOURNAL -> JournalScreen(snapshot = snapshot)
    }
}
