package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.broker.CloudBridgeStatus
import com.example.data.firebase.ExecutionLogRecord
import com.example.data.firebase.TradeRecord
import com.example.data.firebase.UserProfileConfig
import com.example.domain.model.Instrument
import com.example.domain.model.Timeframe
import com.example.ui.TradingStatisticsSummary
import com.example.ui.components.SniperSurfaceCard
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun StatisticsScreen(
    computeStats: (String) -> TradingStatisticsSummary
) {
    var modeFilter by remember { mutableStateOf("DEMO") }
    val stats = remember(modeFilter, computeStats) { computeStats(modeFilter) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("VERIFIED PERFORMANCE", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text("Strictly separated Real-Money, Demo, and Backtest telemetry", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("REAL", "DEMO", "BACKTEST").forEach { mode ->
                    FilterChip(
                        selected = modeFilter == mode,
                        onClick = { modeFilter = mode },
                        modifier = Modifier.testTag("stats_mode_${mode.lowercase()}"),
                        label = { Text(mode) }
                    )
                }
            }
        }

        item {
            SniperSurfaceCard(borderColor = GoldChampagne.copy(alpha = 0.45f)) {
                Text("$modeFilter VERIFIED METRICS", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Win Rate", String.format(Locale.US, "%.1f%%", stats.winRatePercent), BullEmerald, Modifier.weight(1f))
                    StatTile("Profit Factor", String.format(Locale.US, "%.2f", stats.profitFactor), CyanTelemetry, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Avg R:R", String.format(Locale.US, "1:%.2f", stats.avgRiskReward), TextPrimary, Modifier.weight(1f))
                    StatTile("Max Drawdown", String.format(Locale.US, "$%.2f", stats.maxDrawdownUsd), BearCrimson, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile("Verified Trades", "${stats.winningSignals}W / ${stats.losingSignals}L", TextPrimary, Modifier.weight(1f))
                    StatTile("Total Signals", "${stats.totalSignals}", GoldChampagne, Modifier.weight(1f))
                }
            }
        }

        item {
            SniperSurfaceCard {
                Text("TIME HORIZON & EXECUTION MODE", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Daily: $${String.format(Locale.US, "%+.2f", stats.dailyPnlUsd)}  |  Weekly: $${String.format(Locale.US, "%+.2f", stats.weeklyPnlUsd)}  |  Monthly: $${String.format(Locale.US, "%+.2f", stats.monthlyPnlUsd)}",
                    style = MonoMetricStyle,
                    color = TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text("Manual Trades: ${stats.manualWins}/${stats.manualTotal} wins", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Auto Cloud Trades: ${stats.autoWins}/${stats.autoTotal} wins", style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
            }
        }

        item {
            SniperSurfaceCard {
                Text("BREAKDOWN BY INSTRUMENT", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (stats.pnlByInstrument.isEmpty()) {
                    Text("No finalized $modeFilter trades recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    stats.pnlByInstrument.forEach { (inst, pnl) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(inst, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                String.format(Locale.US, "$%+.2f", pnl),
                                style = MonoMetricStyle,
                                color = if (pnl >= 0) BullEmerald else BearCrimson
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("BREAKDOWN BY TIMEFRAME", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                if (stats.pnlByTimeframe.isEmpty()) {
                    Text("No timeframe outcomes recorded yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                } else {
                    stats.pnlByTimeframe.forEach { (tf, pnl) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(tf, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text(
                                String.format(Locale.US, "$%+.2f", pnl),
                                style = MonoMetricStyle,
                                color = if (pnl >= 0) BullEmerald else BearCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TradeHistoryScreen(
    trades: List<TradeRecord>,
    executionLogs: List<ExecutionLogRecord>,
    onRecordManualTrade: (Instrument, String, String, Double, Double, Double, Double, Double, String, Timeframe, String) -> Unit,
    onFinalizeOpenTrade: (TradeRecord, Double, String) -> Unit
) {
    var showLogDialog by remember { mutableStateOf(false) }
    var tradeToClose by remember { mutableStateOf<TradeRecord?>(null) }
    var tab by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("TRADE HISTORY & LOGS", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                    Text("Verified manual & automated cloud executions", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Button(
                    onClick = { showLogDialog = true },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("record_manual_trade_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log Trade", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Trades (${trades.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Cloud Logs (${executionLogs.size})") })
            }
        }

        if (tab == 0) {
            if (trades.isEmpty()) {
                item {
                    SniperSurfaceCard {
                        Text("No trades recorded yet. Tap Log Trade to record a manual position or arm Cloud Auto-Trading.", color = TextSecondary)
                    }
                }
            } else {
                items(trades, key = { it.id }) { t ->
                    val inst = Instrument.fromSymbol(t.instrument)
                    val pnlColor = when {
                        t.outcome == "OPEN" -> CyanTelemetry
                        t.pnlUsd >= 0 -> BullEmerald
                        else -> BearCrimson
                    }
                    SniperSurfaceCard {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.instrument} • ${t.direction} (${t.lotSize} lot)", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                if (t.outcome == "OPEN") "OPEN" else String.format(Locale.US, "$%+.2f (%s)", t.pnlUsd, t.outcome),
                                style = MonoMetricStyle,
                                color = pnlColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Entry ${inst.formatPrice(t.entryPrice)} | SL ${inst.formatPrice(t.stopLoss)} | TP ${inst.formatPrice(t.takeProfit)}",
                            style = MonoMetricStyle,
                            color = TextSecondary
                        )
                        Text("${t.accountMode} • ${t.executionMode} • ${t.brokerName} • ${t.timeframe}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        if (t.executionNote.isNotBlank()) {
                            Text(t.executionNote, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
                        }
                        if (t.outcome == "OPEN") {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { tradeToClose = t },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Close & Verify Outcome")
                            }
                        }
                    }
                }
            }
        } else {
            items(executionLogs, key = { it.id }) { log ->
                val sevColor = when (log.severity) {
                    "CRITICAL" -> BearCrimson
                    "WARNING" -> NeutralAmber
                    else -> CyanTelemetry
                }
                val ts = log.createdAt?.toDate()?.let {
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(it)
                } ?: "--:--"
                SniperSurfaceCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${log.eventType} • ${log.instrument}", style = MaterialTheme.typography.labelLarge, color = sevColor)
                        Text(ts, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(log.message, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                }
            }
        }
    }

    if (showLogDialog) {
        RecordManualTradeDialog(
            onDismiss = { showLogDialog = false },
            onSave = { inst, dir, mode, lot, entry, exit, sl, tp, outcome, tf, note ->
                onRecordManualTrade(inst, dir, mode, lot, entry, exit, sl, tp, outcome, tf, note)
                showLogDialog = false
            }
        )
    }

    tradeToClose?.let { openTrade ->
        var exitStr by remember { mutableStateOf(openTrade.takeProfit.toString()) }
        var outcome by remember { mutableStateOf("WIN") }
        AlertDialog(
            onDismissRequest = { tradeToClose = null },
            title = { Text("Finalize ${openTrade.instrument} Trade") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = exitStr,
                        onValueChange = { exitStr = it },
                        label = { Text("Verified Exit Price") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("WIN", "LOSS", "BREAKEVEN").forEach { o ->
                            FilterChip(selected = outcome == o, onClick = { outcome = o }, label = { Text(o) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val exit = exitStr.toDoubleOrNull() ?: openTrade.entryPrice
                    onFinalizeOpenTrade(openTrade, exit, outcome)
                    tradeToClose = null
                }) { Text("Save Outcome") }
            },
            dismissButton = {
                TextButton(onClick = { tradeToClose = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun RecordManualTradeDialog(
    onDismiss: () -> Unit,
    onSave: (Instrument, String, String, Double, Double, Double, Double, Double, String, Timeframe, String) -> Unit
) {
    var inst by remember { mutableStateOf(Instrument.XAU_USD) }
    var dir by remember { mutableStateOf("BUY") }
    var mode by remember { mutableStateOf("DEMO") }
    var outcome by remember { mutableStateOf("OPEN") }
    var lotStr by remember { mutableStateOf("0.05") }
    var entryStr by remember { mutableStateOf("2650.00") }
    var exitStr by remember { mutableStateOf("2665.00") }
    var slStr by remember { mutableStateOf("2640.00") }
    var tpStr by remember { mutableStateOf("2670.00") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Manual Trade", color = GoldChampagne) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Instrument.entries.take(3).forEach { i ->
                            FilterChip(selected = inst == i, onClick = { inst = i }, label = { Text(i.symbol) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Instrument.entries.drop(3).forEach { i ->
                            FilterChip(selected = inst == i, onClick = { inst = i }, label = { Text(i.symbol) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("BUY", "SELL").forEach { d ->
                            FilterChip(selected = dir == d, onClick = { dir = d }, label = { Text(d) })
                        }
                        listOf("DEMO", "REAL", "BACKTEST").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = lotStr, onValueChange = { lotStr = it }, label = { Text("Lot") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = entryStr, onValueChange = { entryStr = it }, label = { Text("Entry") }, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = slStr, onValueChange = { slStr = it }, label = { Text("SL") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tpStr, onValueChange = { tpStr = it }, label = { Text("TP") }, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("OPEN", "WIN", "LOSS", "BREAKEVEN").forEach { o ->
                            FilterChip(selected = outcome == o, onClick = { outcome = o }, label = { Text(o) })
                        }
                    }
                    if (outcome != "OPEN") {
                        OutlinedTextField(value = exitStr, onValueChange = { exitStr = it }, label = { Text("Exit Price") }, modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Execution Note") }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entry = entryStr.toDoubleOrNull() ?: return@Button
                    val sl = slStr.toDoubleOrNull() ?: return@Button
                    val tp = tpStr.toDoubleOrNull() ?: return@Button
                    val lot = lotStr.toDoubleOrNull() ?: 0.05
                    val exit = exitStr.toDoubleOrNull() ?: entry
                    onSave(inst, dir, mode, lot, entry, exit, sl, tp, outcome, Timeframe.H1, note)
                },
                modifier = Modifier.testTag("confirm_log_trade_button")
            ) {
                Text("Save Trade")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SettingsScreen(
    profile: UserProfileConfig,
    bridgeStatus: CloudBridgeStatus,
    isSignedIn: Boolean,
    userEmail: String?,
    onUpdateProfile: (Map<String, Any>) -> Unit,
    onRefreshMarkets: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit
) {
    var cloudUrl by remember(profile.cloudEngineUrl) { mutableStateOf(profile.cloudEngineUrl) }
    var threshold by remember(profile.confidenceThreshold) { mutableFloatStateOf(profile.confidenceThreshold.toFloat()) }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("PLATFORM SETTINGS", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text("Cloud Run Execution Endpoint, Thresholds & Security", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        item {
            SniperSurfaceCard {
                if (isSignedIn) {
                    Text("CLOUD ACCOUNT (SYNCED)", style = MaterialTheme.typography.titleSmall, color = BullEmerald, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(profile.displayName, style = MaterialTheme.typography.bodyLarge, color = GoldChampagne)
                    if (!userEmail.isNullOrBlank()) {
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                        border = BorderStroke(1.dp, BearCrimson)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = BearCrimson)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out (Switch to Local Mode)", color = BearCrimson)
                    }
                } else {
                    Text("INSTANT LOCAL MODE (NO LOGIN)", style = MaterialTheme.typography.titleSmall, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "You have full access to live quotes, 16 indicators, charts, AI insights, and trailing stops without signing in. Connect Google anytime to sync signals, trades, and broker configs across devices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onSignInWithGoogle,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("google_sign_in_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign in with Google (Optional Sync)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SniperSurfaceCard {
                Text("GOOGLE CLOUD RUN EXECUTION SERVICE", style = MaterialTheme.typography.titleSmall, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(bridgeStatus.message, style = MaterialTheme.typography.bodySmall, color = if (bridgeStatus.isReachable) BullEmerald else TextSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = cloudUrl,
                    onValueChange = { cloudUrl = it },
                    label = { Text("Cloud Run Service HTTPS URL") },
                    placeholder = { Text("https://sniper-engine-xyz.run.app") },
                    modifier = Modifier.fillMaxWidth().testTag("cloud_url_input")
                )
                Spacer(Modifier.height(10.dp))
                Text("Signal Confidence Threshold: ${threshold.toInt()}/100", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Slider(
                    value = threshold,
                    onValueChange = { threshold = it },
                    valueRange = 55f..95f,
                    steps = 7
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        onUpdateProfile(
                            mapOf(
                                "cloudEngineUrl" to cloudUrl.trim(),
                                "confidenceThreshold" to threshold.toLong()
                            )
                        )
                        onRefreshMarkets()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                ) {
                    Text("Save & Test Cloud Bridge", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SniperSurfaceCard {
                Text("RISK & ACCURACY DISCLOSURE", style = MaterialTheme.typography.titleSmall, color = NeutralAmber, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Sniper AI provides multi-timeframe quantitative confluence scoring using genuine market feeds. Confidence scores reflect indicator & market-structure agreement — never a guaranteed 100% win rate. Broker passwords and API tokens are encrypted via Android Keystore AES-256-GCM.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        item {
            SniperSurfaceCard {
                Text("MORE INFO", style = MaterialTheme.typography.titleSmall, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "WhatsApp: 0786659188",
                    style = MaterialTheme.typography.bodyLarge,
                    color = GoldChampagne
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/2786659188"))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Chat on WhatsApp", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
