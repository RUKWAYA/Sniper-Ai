package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.broker.CloudBridgeStatus
import com.example.data.broker.RecommendedBroker
import com.example.data.broker.RecommendedBrokersCatalog
import com.example.data.firebase.BrokerAccount
import com.example.data.firebase.ExecutionLogRecord
import com.example.data.firebase.InstrumentTrailingConfig
import com.example.data.firebase.UserProfileConfig
import com.example.domain.model.Instrument
import com.example.ui.components.InstrumentSelectorRow
import com.example.ui.components.SniperSurfaceCard
import com.example.ui.components.WhatsAppEaStoreCard
import com.example.ui.components.formatCountdownMs
import com.example.ui.components.formatLiveClock
import com.example.ui.components.formatSignalTimestamp
import com.example.ui.components.rememberLiveClockMs
import com.example.ui.theme.*

@Composable
fun AutoTradingScreen(
    profile: UserProfileConfig,
    instrumentConfigs: Map<Instrument, InstrumentTrailingConfig>,
    brokers: List<BrokerAccount>,
    executionLogs: List<ExecutionLogRecord>,
    bridgeStatus: CloudBridgeStatus,
    nextScanAtMs: Long,
    onStartAutoBot: () -> Unit,
    onStopAutoBot: () -> Unit,
    onConnectBroker: (
        brokerName: String,
        platformType: String,
        accountMode: String,
        serverName: String,
        accountLogin: String,
        rawSecret: String,
        bridgeEndpoint: String,
        xauSymbol: String,
        btcSymbol: String,
        gbpSymbol: String,
        eurSymbol: String,
        jpySymbol: String
    ) -> Unit,
    onToggleBrokerAutoTrade: (BrokerAccount) -> Unit,
    onDisconnectBroker: (String) -> Unit,
    onUpdateProfile: (Map<String, Any>) -> Unit,
    onSaveTrailingConfig: (InstrumentTrailingConfig) -> Unit,
    whatsAppNumber: String = "+1234567890",
    onUpdateWhatsAppNumber: ((String) -> Unit)? = null
) {
    val isBotRunning = profile.autoTradingEnabled && !profile.emergencyStopped
    val activeBroker = brokers.firstOrNull { it.autoTradeActive } ?: brokers.firstOrNull()
    val nowMs = rememberLiveClockMs()
    val scanCountdown = formatCountdownMs(nextScanAtMs - nowMs)

    // Inline MT4 / MT5 Direct Connection State
    var selectedPreset by remember { mutableStateOf<RecommendedBroker?>(RecommendedBrokersCatalog.brokers[1]) } // Exness default
    var brokerName by remember { mutableStateOf(selectedPreset?.name ?: "Exness") }
    var platformType by remember { mutableStateOf("MT5") }
    var accountMode by remember { mutableStateOf("DEMO") }
    var serverName by remember { mutableStateOf(selectedPreset?.defaultServerDemo ?: "Exness-MT5Trial") }
    var accountLogin by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var bridgeUrl by remember(profile.cloudEngineUrl) { mutableStateOf(profile.cloudEngineUrl) }

    // Global Risk Controls State
    var selectedTrailInst by remember { mutableStateOf(Instrument.XAU_USD) }
    val activeTrailCfg = instrumentConfigs[selectedTrailInst]
        ?: InstrumentTrailingConfig.defaultsFor(selectedTrailInst, profile.userId)

    var fixedLotStr by remember(profile.fixedLotSize) { mutableStateOf(profile.fixedLotSize.toString()) }
    var riskPctStr by remember(profile.riskPercent) { mutableStateOf(profile.riskPercent.toString()) }
    var maxOpenStr by remember(profile.maxOpenTrades) { mutableStateOf(profile.maxOpenTrades.toString()) }
    var maxDailyLossStr by remember(profile.maxDailyLossUsd) { mutableStateOf(profile.maxDailyLossUsd.toString()) }
    var maxDailyTradesStr by remember(profile.maxDailyTrades) { mutableStateOf(profile.maxDailyTrades.toString()) }
    var maxSpreadStr by remember(profile.maxAllowedSpreadPips) { mutableStateOf(profile.maxAllowedSpreadPips.toString()) }

    // Per-Instrument Trailing Controls State
    var autoTrail by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.autoTrailingEnabled) }
    var beEnabled by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.breakEvenEnabled) }
    var beTrig by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.breakEvenTriggerPips.toString()) }
    var beOff by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.breakEvenOffsetPips.toString()) }
    var plEnabled by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.profitLockEnabled) }
    var plTrig by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.profitLockTriggerPips.toString()) }
    var plAmt by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.profitLockAmountPips.toString()) }
    var stepEnabled by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.stepTrailingEnabled) }
    var stepDist by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.stepTrailingDistancePips.toString()) }
    var stepSize by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.stepTrailingStepPips.toString()) }
    var instLot by remember(activeTrailCfg) { mutableStateOf(activeTrailCfg.defaultLotSize.toString()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("AUTO TRADING BOT", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text("Connect Broker Server, MT4/MT5 ID & Password — Start or Stop Bot anytime", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        // 1. AUTO BOT & STOP BOT CONTROL CONSOLE
        item {
            val statusColor = when {
                isBotRunning -> BullEmerald
                profile.emergencyStopped -> BearCrimson
                else -> NeutralAmber
            }
            val statusText = when {
                isBotRunning -> "AUTO BOT RUNNING"
                profile.emergencyStopped -> "BOT STOPPED (HALTED)"
                else -> "BOT STANDBY (STOPPED)"
            }
            SniperSurfaceCard(borderColor = statusColor.copy(alpha = 0.7f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(statusText, style = MaterialTheme.typography.titleMedium, color = statusColor, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isBotRunning) "LIVE SCAN" else "IDLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                if (activeBroker != null) {
                    Text(
                        text = "Active Account: ${activeBroker.brokerName} (${activeBroker.platformType} • ${activeBroker.accountMode})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Server: ${activeBroker.serverName}  |  ID: ${activeBroker.accountLogin}",
                        style = MonoMetricStyle,
                        color = CyanTelemetry
                    )
                } else {
                    Text(
                        text = "No MT4 / MT5 account linked yet — connect your Broker Server, ID & Password below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeutralAmber
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = bridgeStatus.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (bridgeStatus.isReachable) BullEmerald else TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Time ${formatLiveClock(nowMs)}  •  " +
                        if (isBotRunning) "Next Bot Scan: $scanCountdown" else "Next Scan: $scanCountdown (Standby)",
                    style = MonoMetricStyle,
                    color = if (isBotRunning) CyanTelemetry else TextSecondary
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartAutoBot,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("start_auto_bot_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isBotRunning) BullEmerald.copy(alpha = 0.25f) else BullEmerald,
                            contentColor = if (isBotRunning) BullEmerald else ObsidianBg
                        )
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Start Auto Bot", modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isBotRunning) "AUTO ON" else "AUTO BOT",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = onStopAutoBot,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("stop_auto_bot_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BearCrimson,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop Bot", modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("STOP BOT", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // WhatsApp EA Store & VIP Updates Card
        item {
            WhatsAppEaStoreCard(
                whatsAppNumber = whatsAppNumber,
                onUpdateWhatsAppNumber = onUpdateWhatsAppNumber
            )
        }

        // 2. INLINE MT4 / MT5 BROKER SERVER, ID & PASSWORD CONNECTION
        item {
            SniperSurfaceCard(borderColor = GoldChampagne.copy(alpha = 0.45f)) {
                Text("MT4 / MT5 BROKER CONNECTION", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                Text(
                    "Select a broker preset or enter your custom Broker Server, MT4/MT5 ID, and Password (Keystore AES-256 encrypted).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))

                // Quick Broker Presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecommendedBrokersCatalog.brokers.forEach { preset ->
                        val isPicked = selectedPreset?.id == preset.id
                        FilterChip(
                            selected = isPicked,
                            onClick = {
                                selectedPreset = preset
                                brokerName = preset.name
                                serverName = if (accountMode == "DEMO") preset.defaultServerDemo else preset.defaultServerLive
                                if (platformType !in preset.supportedPlatforms) {
                                    platformType = preset.supportedPlatforms.first()
                                }
                            },
                            label = { Text(preset.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldChampagne,
                                selectedLabelColor = ObsidianBg
                            )
                        )
                    }
                    FilterChip(
                        selected = selectedPreset == null,
                        onClick = {
                            selectedPreset = null
                            brokerName = ""
                            serverName = ""
                        },
                        label = { Text("Custom") }
                    )
                }

                Spacer(Modifier.height(8.dp))
                // MT4 / MT5 Platform & Demo/Live Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("MT4", "MT5").forEach { plat ->
                        FilterChip(
                            selected = platformType == plat,
                            onClick = { platformType = plat },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("platform_${plat.lowercase()}"),
                            label = { Text(plat, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = CyanTelemetry
                            )
                        )
                    }
                    listOf("DEMO", "LIVE").forEach { mode ->
                        FilterChip(
                            selected = accountMode == mode,
                            onClick = {
                                accountMode = mode
                                selectedPreset?.let { p ->
                                    serverName = if (mode == "DEMO") p.defaultServerDemo else p.defaultServerLive
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mode_${mode.lowercase()}"),
                            label = { Text(mode, fontWeight = FontWeight.Bold) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = brokerName,
                    onValueChange = { brokerName = it },
                    label = { Text("Broker Name") },
                    placeholder = { Text("e.g. Exness, XM, FBS, Deriv") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = serverName,
                    onValueChange = { serverName = it },
                    label = { Text("Broker Server ($platformType)") },
                    placeholder = { Text("e.g. Exness-MT5Real or XMGlobal-MT5") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_broker_server_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = accountLogin,
                        onValueChange = { accountLogin = it },
                        label = { Text("$platformType ID / Login") },
                        placeholder = { Text("12345678") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auto_broker_id_input")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("$platformType Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPassword) "Hide password" else "Show password"
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("auto_broker_password_input")
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = bridgeUrl,
                    onValueChange = { bridgeUrl = it },
                    label = { Text("MT4/MT5 Cloud Bridge HTTPS URL (Optional)") },
                    placeholder = { Text("https://your-mt5-bridge.run.app") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auto_bridge_url_input")
                )

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onConnectBroker(
                            brokerName,
                            platformType,
                            accountMode,
                            serverName,
                            accountLogin,
                            password,
                            bridgeUrl,
                            selectedPreset?.xauSymbol ?: "XAUUSD",
                            selectedPreset?.btcSymbol ?: "BTCUSD",
                            selectedPreset?.gbpSymbol ?: "GBPUSD",
                            selectedPreset?.eurSymbol ?: "EURUSD",
                            selectedPreset?.jpySymbol ?: "USDJPY"
                        )
                        password = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auto_connect_broker_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Connect $platformType Account", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Connected MT4 / MT5 Accounts shown right inside Auto side
        if (brokers.isNotEmpty()) {
            item {
                Text("LINKED MT4 / MT5 ACCOUNTS (${brokers.size})", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
            }
            items(brokers, key = { "auto_broker_${it.id}" }) { b ->
                val badgeColor = when (b.connectionStatus) {
                    "CONNECTED" -> BullEmerald
                    "PENDING_BRIDGE" -> CyanTelemetry
                    else -> BearCrimson
                }
                val badgeText = when (b.connectionStatus) {
                    "CONNECTED" -> "CONNECTED"
                    "PENDING_BRIDGE" -> "SAVED • LOCAL GUARD"
                    else -> b.connectionStatus
                }
                SniperSurfaceCard(borderColor = badgeColor.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${b.brokerName} • ${b.platformType} (${b.accountMode})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Server: ${b.serverName} | ID: ${b.accountLogin}",
                                style = MonoMetricStyle,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Lock, contentDescription = "Encrypted", tint = BullEmerald, modifier = Modifier.size(14.dp))
                            Text("Keystore Encrypted", style = MaterialTheme.typography.labelSmall, color = BullEmerald)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Active", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Switch(
                                checked = b.autoTradeActive,
                                onCheckedChange = { onToggleBrokerAutoTrade(b) }
                            )
                            IconButton(
                                onClick = { onDisconnectBroker(b.id) },
                                modifier = Modifier.testTag("auto_disconnect_broker_${b.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Disconnect account", tint = BearCrimson)
                            }
                        }
                    }
                }
            }
        }

        // 3. PORTFOLIO RISK & LOT CONTROLS
        item {
            SniperSurfaceCard {
                Text("PORTFOLIO RISK & LOT CONTROLS", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RISK_PERCENT" to "Risk % Auto Lot", "FIXED" to "Fixed Lot").forEach { (mode, label) ->
                        FilterChip(
                            selected = profile.lotMode == mode,
                            onClick = { onUpdateProfile(mapOf("lotMode" to mode)) },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fixedLotStr,
                        onValueChange = { fixedLotStr = it },
                        label = { Text("Fixed Lot") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = riskPctStr,
                        onValueChange = { riskPctStr = it },
                        label = { Text("Risk % / Trade") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxOpenStr,
                        onValueChange = { maxOpenStr = it },
                        label = { Text("Max Open Trades") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxDailyTradesStr,
                        onValueChange = { maxDailyTradesStr = it },
                        label = { Text("Max Daily Trades") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = maxDailyLossStr,
                        onValueChange = { maxDailyLossStr = it },
                        label = { Text("Max Daily Loss ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxSpreadStr,
                        onValueChange = { maxSpreadStr = it },
                        label = { Text("Max Spread (pips)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Partial Profit Taking (TP1 / TP2 / TP3)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(
                        checked = profile.partialTpEnabled,
                        onCheckedChange = { onUpdateProfile(mapOf("partialTpEnabled" to it)) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onUpdateProfile(
                            mapOf(
                                "fixedLotSize" to (fixedLotStr.toDoubleOrNull() ?: 0.05).coerceIn(0.01, 100.0),
                                "riskPercent" to (riskPctStr.toDoubleOrNull() ?: 1.0).coerceIn(0.1, 10.0),
                                "maxOpenTrades" to (maxOpenStr.toLongOrNull() ?: 3L).coerceIn(1L, 20L),
                                "maxDailyTrades" to (maxDailyTradesStr.toLongOrNull() ?: 10L).coerceIn(1L, 100L),
                                "maxDailyLossUsd" to (maxDailyLossStr.toDoubleOrNull() ?: 500.0).coerceIn(10.0, 100000.0),
                                "maxAllowedSpreadPips" to (maxSpreadStr.toDoubleOrNull() ?: 35.0).coerceIn(0.5, 500.0)
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_global_risk_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                ) {
                    Text("Save Global Risk Limits", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 4. SEPARATE PER-INSTRUMENT TRAILING STOP SETTINGS
        item {
            SniperSurfaceCard(borderColor = CyanTelemetry.copy(alpha = 0.55f)) {
                Text("PER-INSTRUMENT TRAILING & BREAK-EVEN", style = MaterialTheme.typography.titleSmall, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                Text(
                    "Separate Automatic Trailing, Break-Even, Profit-Lock, and Step Trailing rules for XAU/USD, BTC/USD, GBP/USD, EUR/USD, and USD/JPY.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                InstrumentSelectorRow(selected = selectedTrailInst, onSelect = { selectedTrailInst = it })
                Spacer(Modifier.height(12.dp))

                AutoToggleSettingRow("Automatic Trailing Stop (${selectedTrailInst.symbol})", autoTrail) { autoTrail = it }
                HorizontalDivider(color = ObsidianBorder, modifier = Modifier.padding(vertical = 6.dp))

                AutoToggleSettingRow("Break-Even Protection", beEnabled) { beEnabled = it }
                if (beEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = beTrig,
                            onValueChange = { beTrig = it },
                            label = { Text("BE Trigger (pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = beOff,
                            onValueChange = { beOff = it },
                            label = { Text("BE Offset (+pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                AutoToggleSettingRow("Profit-Locking Trailing Stop", plEnabled) { plEnabled = it }
                if (plEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = plTrig,
                            onValueChange = { plTrig = it },
                            label = { Text("Lock Trigger (pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = plAmt,
                            onValueChange = { plAmt = it },
                            label = { Text("Lock Profit (pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                AutoToggleSettingRow("Step Trailing Stop", stepEnabled) { stepEnabled = it }
                if (stepEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stepDist,
                            onValueChange = { stepDist = it },
                            label = { Text("Trail Distance (pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = stepSize,
                            onValueChange = { stepSize = it },
                            label = { Text("Step Increment (pips)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = instLot,
                    onValueChange = { instLot = it },
                    label = { Text("${selectedTrailInst.symbol} Default Lot Size") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveTrailingConfig(
                            activeTrailCfg.copy(
                                instrument = selectedTrailInst.symbol,
                                autoTrailingEnabled = autoTrail,
                                breakEvenEnabled = beEnabled,
                                breakEvenTriggerPips = (beTrig.toDoubleOrNull() ?: activeTrailCfg.breakEvenTriggerPips).coerceIn(1.0, 50000.0),
                                breakEvenOffsetPips = (beOff.toDoubleOrNull() ?: activeTrailCfg.breakEvenOffsetPips).coerceIn(0.0, 5000.0),
                                profitLockEnabled = plEnabled,
                                profitLockTriggerPips = (plTrig.toDoubleOrNull() ?: activeTrailCfg.profitLockTriggerPips).coerceIn(1.0, 50000.0),
                                profitLockAmountPips = (plAmt.toDoubleOrNull() ?: activeTrailCfg.profitLockAmountPips).coerceIn(0.5, 50000.0),
                                stepTrailingEnabled = stepEnabled,
                                stepTrailingDistancePips = (stepDist.toDoubleOrNull() ?: activeTrailCfg.stepTrailingDistancePips).coerceIn(1.0, 50000.0),
                                stepTrailingStepPips = (stepSize.toDoubleOrNull() ?: activeTrailCfg.stepTrailingStepPips).coerceIn(0.5, 10000.0),
                                defaultLotSize = (instLot.toDoubleOrNull() ?: activeTrailCfg.defaultLotSize).coerceIn(0.01, 100.0)
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_instrument_trailing_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = CyanTelemetry, contentColor = ObsidianBg)
                ) {
                    Text("Save ${selectedTrailInst.symbol} Trailing Rules", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 5. LIVE BOT ACTIVITY LOG
        item {
            SniperSurfaceCard {
                Text("LIVE BOT ACTIVITY LOG", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val recentLogs = executionLogs.take(8)
                if (recentLogs.isEmpty()) {
                    Text("No bot activity recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    recentLogs.forEachIndexed { idx, log ->
                        val sevColor = when (log.severity) {
                            "CRITICAL" -> BearCrimson
                            "WARNING" -> NeutralAmber
                            else -> CyanTelemetry
                        }
                        val logTime = log.createdAt?.toDate()?.time?.let { formatSignalTimestamp(it) } ?: "Now"
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${log.eventType} • ${log.instrument}", style = MaterialTheme.typography.labelSmall, color = sevColor, fontWeight = FontWeight.Bold)
                                Text(logTime, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Text(log.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                        if (idx < recentLogs.lastIndex) {
                            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoToggleSettingRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
