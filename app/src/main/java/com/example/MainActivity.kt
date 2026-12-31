package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.SniperFirestoreRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.configureAppCheck
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOut
import com.example.data.local.GuestLocalStore
import com.example.ui.SniperViewModel
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class SniperDestination(
    val title: String,
    val shortLabel: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD("Dashboard", "Dashboard", Icons.Filled.Dashboard, "nav_dashboard"),
    SIGNALS("Signals", "Signals", Icons.Filled.Bolt, "nav_signals"),
    TECHNICAL_ANALYSIS("SMC & Fibonacci", "SMC & Fibo", Icons.Filled.Analytics, "nav_technical"),
    LIVE_CHART("TradingView Chart", "TradingView", Icons.Filled.ShowChart, "nav_live_chart"),
    BROKER_ACCOUNTS("Broker Accounts", "Brokers", Icons.Filled.AccountBalance, "nav_brokers"),
    STATISTICS("Performance Stats", "Stats", Icons.Filled.BarChart, "nav_stats"),
    TRADE_HISTORY("Trade History & Logs", "History", Icons.Filled.History, "nav_history"),
    OPTIONS_TRADING("Options Trading", "Options", Icons.Filled.TrendingUp, "nav_options"),
    SETTINGS("Settings", "Settings", Icons.Filled.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must install App Check before Firebase / ViewModel / Compose initialization
        val firebaseConfigured = configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            SniperAiTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }

                val authState = remember(firebaseConfigured) {
                    if (firebaseConfigured) Firebase.auth.authStateFlow() else flowOf(null)
                }
                val initialUser = if (firebaseConfigured) Firebase.auth.currentUser else null
                val currentUser by authState.collectAsStateWithLifecycle(initialValue = initialUser)

                // Silently restore previously authorized Google session if available, without blocking launch
                LaunchedEffect(Unit) {
                    if (firebaseConfigured && Firebase.auth.currentUser == null) {
                        attemptAutoSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {},
                            onUnauthenticated = {},
                            scope = scope
                        )
                    }
                }

                val user = currentUser
                val scopeKey = user?.uid ?: "guest"
                val appContext = applicationContext
                val guestStore = remember(appContext) { GuestLocalStore(appContext) }

                key(scopeKey) {
                    val vm: SniperViewModel = viewModel(
                        key = scopeKey,
                        factory = viewModelFactory {
                            initializer {
                                SniperViewModel(
                                    repository = user?.let { SniperFirestoreRepository(appContext) },
                                    currentUserId = user?.uid,
                                    guestStore = guestStore
                                )
                            }
                        }
                    )
                    SniperMainShell(
                        viewModel = vm,
                        isSignedIn = user != null,
                        userEmail = user?.email
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SniperMainShell(
    viewModel: SniperViewModel,
    isSignedIn: Boolean,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val selectedInstrument by viewModel.selectedInstrument.collectAsStateWithLifecycle()
    val selectedTimeframe by viewModel.selectedTimeframe.collectAsStateWithLifecycle()
    val marketState by viewModel.marketState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val instrumentConfigs by viewModel.instrumentConfigs.collectAsStateWithLifecycle()
    val bridgeStatus by viewModel.bridgeStatus.collectAsStateWithLifecycle()
    val brokers by viewModel.brokers.collectAsStateWithLifecycle()
    val signals by viewModel.signals.collectAsStateWithLifecycle()
    val trades by viewModel.trades.collectAsStateWithLifecycle()
    val executionLogs by viewModel.executionLogs.collectAsStateWithLifecycle()
    val nextScanAtMs by viewModel.nextScanAtMs.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()
    val firestoreError by viewModel.firestoreError.collectAsStateWithLifecycle()
    val whatsAppNumber by viewModel.whatsAppNumber.collectAsStateWithLifecycle()
    val optionsAccountMode by viewModel.optionsAccountMode.collectAsStateWithLifecycle()
    val demoOptionsBalance by viewModel.demoOptionsBalance.collectAsStateWithLifecycle()
    val optionsContracts by viewModel.optionsContracts.collectAsStateWithLifecycle()

    var currentDest by remember { mutableStateOf(SniperDestination.DASHBOARD) }
    var showMoreSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionBanner) {
        val msg = actionBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    BackHandler(enabled = currentDest != SniperDestination.DASHBOARD) {
        currentDest = SniperDestination.DASHBOARD
    }

    val primaryTabs = remember {
        listOf(
            SniperDestination.DASHBOARD,
            SniperDestination.SIGNALS,
            SniperDestination.TECHNICAL_ANALYSIS,
            SniperDestination.LIVE_CHART
        )
    }
    val secondaryTabs = remember {
        listOf(
            SniperDestination.OPTIONS_TRADING,
            SniperDestination.BROKER_ACCOUNTS,
            SniperDestination.STATISTICS,
            SniperDestination.TRADE_HISTORY,
            SniperDestination.SETTINGS
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary
                    ) {
                        primaryTabs.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.shortLabel, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldChampagne,
                                    selectedTextColor = GoldChampagne,
                                    indicatorColor = NeutralAmberContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                        NavigationBarItem(
                            selected = currentDest in secondaryTabs,
                            onClick = { showMoreSheet = true },
                            modifier = Modifier.testTag("nav_more"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Apps,
                                    contentDescription = "More trading screens"
                                )
                            },
                            label = {
                                Text(
                                    text = if (currentDest in secondaryTabs) currentDest.shortLabel else "More",
                                    maxLines = 1
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CyanTelemetry,
                                selectedTextColor = CyanTelemetry,
                                indicatorColor = CyanContainer,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary,
                        modifier = Modifier.verticalScroll(rememberScrollState())
                    ) {
                        SniperDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.title
                                    )
                                },
                                label = { Text(dest.shortLabel) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GoldChampagne,
                                    selectedTextColor = GoldChampagne,
                                    indicatorColor = NeutralAmberContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    firestoreError?.let { fsErr ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = BearCrimsonContainer,
                            border = BorderStroke(1.dp, BearCrimson)
                        ) {
                            Text(
                                text = fsErr,
                                style = MaterialTheme.typography.bodySmall,
                                color = BearCrimson,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    when (currentDest) {
                        SniperDestination.DASHBOARD -> DashboardScreen(
                            selectedInstrument = selectedInstrument,
                            marketState = marketState,
                            aiState = aiState,
                            profile = profile,
                            bridgeStatus = bridgeStatus,
                            isSignedIn = isSignedIn,
                            nextScanAtMs = nextScanAtMs,
                            signals = signals,
                            onSelectInstrument = viewModel::selectInstrument,
                            onRefreshMarkets = viewModel::refreshAllMarkets,
                            onRequestAiInsight = viewModel::requestGeminiInsight,
                            onPublishCandidate = viewModel::publishCurrentSignal,
                            onEmergencyStop = viewModel::emergencyStopAllTrading,
                            onResumeEmergencyStop = viewModel::resumeFromEmergencyStop,
                            onNavigateToChart = { currentDest = SniperDestination.LIVE_CHART },
                            onNavigateToTechnical = { currentDest = SniperDestination.TECHNICAL_ANALYSIS },
                            onNavigateToOptions = { currentDest = SniperDestination.OPTIONS_TRADING },
                            whatsAppNumber = whatsAppNumber,
                            onUpdateWhatsAppNumber = viewModel::updateWhatsAppNumber
                        )

                        SniperDestination.OPTIONS_TRADING -> OptionsTradingScreen(
                            optionsAccountMode = optionsAccountMode,
                            demoBalance = demoOptionsBalance,
                            optionsContracts = optionsContracts,
                            selectedInstrument = selectedInstrument,
                            marketState = marketState,
                            onSelectInstrument = viewModel::selectInstrument,
                            onSetAccountMode = viewModel::setOptionsAccountMode,
                            onResetDemoBalance = viewModel::resetDemoOptionsBalance,
                            onPlaceOptionContract = viewModel::placeOptionContract,
                            onCheckAndSettleOptions = viewModel::checkAndSettleOptions
                        )

                        SniperDestination.SIGNALS -> SignalsScreen(
                            signals = signals,
                            marketState = marketState,
                            nextScanAtMs = nextScanAtMs,
                            onPublishCandidate = viewModel::publishCurrentSignal,
                            onUpdateSignalStatus = viewModel::updateSignalStatus
                        )

                        SniperDestination.LIVE_CHART -> LiveChartScreen(
                            selectedInstrument = selectedInstrument,
                            selectedTimeframe = selectedTimeframe,
                            marketState = marketState,
                            onSelectInstrument = viewModel::selectInstrument,
                            onSelectTimeframe = viewModel::selectTimeframe
                        )

                        SniperDestination.TECHNICAL_ANALYSIS -> TechnicalAnalysisScreen(
                            selectedInstrument = selectedInstrument,
                            selectedTimeframe = selectedTimeframe,
                            marketState = marketState,
                            onSelectInstrument = viewModel::selectInstrument,
                            onSelectTimeframe = viewModel::selectTimeframe
                        )

                        SniperDestination.BROKER_ACCOUNTS -> BrokerAccountsScreen(
                            brokers = brokers,
                            defaultCloudUrl = profile.cloudEngineUrl,
                            onConnectBroker = viewModel::connectBrokerAccount,
                            onToggleBrokerAutoTrade = viewModel::toggleBrokerAutoTrade,
                            onDisconnectBroker = viewModel::disconnectBroker
                        )

                        SniperDestination.STATISTICS -> StatisticsScreen(
                            computeStats = viewModel::computeStats
                        )

                        SniperDestination.TRADE_HISTORY -> TradeHistoryScreen(
                            trades = trades,
                            executionLogs = executionLogs,
                            marketState = marketState,
                            onRecordManualTrade = viewModel::recordManualTrade,
                            onFinalizeOpenTrade = viewModel::finalizeOpenTrade,
                            onQuickScalpOrder = viewModel::executeQuickScalpTrade
                        )

                        SniperDestination.SETTINGS -> SettingsScreen(
                            profile = profile,
                            bridgeStatus = bridgeStatus,
                            isSignedIn = isSignedIn,
                            userEmail = userEmail,
                            onUpdateProfile = viewModel::updateProfileSettings,
                            onRefreshMarkets = viewModel::refreshAllMarkets,
                            whatsAppNumber = whatsAppNumber,
                            onUpdateWhatsAppNumber = viewModel::updateWhatsAppNumber,
                            onSignInWithGoogle = {
                                if (firebaseConfigured) {
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Google Cloud Sync connected")
                                            }
                                        },
                                        onAuthError = { err ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(err)
                                            }
                                        },
                                        scope = scope
                                    )
                                } else {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Cloud sign-in is unavailable: Firebase is not configured for this build."
                                        )
                                    }
                                }
                            },
                            onSignOut = {
                                if (firebaseConfigured) {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = ObsidianSurfaceElevated,
            contentColor = TextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "TRADING MODULES",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldChampagne,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                secondaryTabs.forEach { dest ->
                    val isSelected = currentDest == dest
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("sheet_${dest.testTag}")
                            .clickable {
                                currentDest = dest
                                showMoreSheet = false
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) CyanContainer else ObsidianSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) CyanTelemetry else ObsidianBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.title,
                                tint = if (isSelected) CyanTelemetry else GoldChampagne
                            )
                            Text(
                                text = dest.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}
