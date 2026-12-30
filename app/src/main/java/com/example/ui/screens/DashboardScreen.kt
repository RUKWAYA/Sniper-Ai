package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.broker.CloudBridgeStatus
import com.example.data.firebase.TradingSignalRecord
import com.example.data.firebase.UserProfileConfig
import com.example.domain.model.*
import com.example.ui.AiInsightState
import com.example.ui.MarketUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun DashboardScreen(
    selectedInstrument: Instrument,
    marketState: MarketUiState,
    aiState: AiInsightState,
    profile: UserProfileConfig,
    bridgeStatus: CloudBridgeStatus,
    isSignedIn: Boolean,
    nextScanAtMs: Long,
    signals: List<TradingSignalRecord>,
    onSelectInstrument: (Instrument) -> Unit,
    onRefreshMarkets: () -> Unit,
    onRequestAiInsight: (MultiTimeframeSnapshot) -> Unit,
    onPublishCandidate: (GeneratedSignalCandidate) -> Unit,
    onEmergencyStop: () -> Unit = {},
    onResumeEmergencyStop: () -> Unit = {},
    onNavigateToChart: () -> Unit,
    onNavigateToTechnical: () -> Unit,
    onNavigateToOptions: () -> Unit = {},
    whatsAppNumber: String = "+1234567890",
    onUpdateWhatsAppNumber: ((String) -> Unit)? = null
) {
    val nowMs = rememberLiveClockMs()
    val scanRemainingStr = formatCountdownMs(nextScanAtMs - nowMs)
    val h1CloseStr = formatCountdownMs(calculateCandleCloseRemainingMs(Timeframe.H1, nowMs))
    val m15CloseStr = formatCountdownMs(calculateCandleCloseRemainingMs(Timeframe.M15, nowMs))

    val snapshots = when (marketState) {
        is MarketUiState.Ready -> marketState.snapshots
        is MarketUiState.Error -> marketState.partialSnapshots
        MarketUiState.Loading -> emptyMap()
    }
    val activeSnapshot = snapshots[selectedInstrument]

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Status + Refresh
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "SNIPER AI",
                        style = MaterialTheme.typography.headlineSmall,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "SMC & Fibo Confluence • Cloud Engine",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CloudStatusChip(
                        isOnline = bridgeStatus.isReachable,
                        label = when {
                            bridgeStatus.isReachable -> "Cloud Online"
                            isSignedIn -> "Firestore Sync"
                            else -> "Instant Local"
                        }
                    )
                    IconButton(
                        onClick = onRefreshMarkets,
                        modifier = Modifier.testTag("refresh_markets_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh live market feeds", tint = GoldChampagne)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Time ${formatLiveClock(nowMs)}",
                        style = MonoMetricStyle,
                        color = TextPrimary
                    )
                    Text(
                        text = "Scan $scanRemainingStr",
                        style = MonoMetricStyle,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "M15 $m15CloseStr • H1 $h1CloseStr",
                        style = MonoMetricStyle,
                        color = CyanTelemetry
                    )
                }
            }
        }


        if (marketState is MarketUiState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = NeutralAmberContainer,
                    border = BorderStroke(1.dp, NeutralAmber)
                ) {
                    Text(
                        text = marketState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeutralAmber,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Live Multi-Instrument Price Ticker Strip (Gold, BTC, GBPUSD, EURUSD, USDJPY)
        item {
            Text(
                "LIVE MARKET QUOTES",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Instrument.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { inst ->
                            val snap = snapshots[inst]
                            val isSelected = inst == selectedInstrument
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ticker_card_${inst.docKey.lowercase()}")
                                    .clickable { onSelectInstrument(inst) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) ObsidianSurfaceElevated else ObsidianSurface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) GoldChampagne else ObsidianBorder
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            inst.symbol,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) GoldChampagne else TextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (snap != null) {
                                            SignalStrengthBadge(snap.signalStrength)
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    if (snap != null) {
                                        Text(
                                            text = inst.formatPrice(snap.quote.lastPrice),
                                            style = MonoPriceLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
                                            color = TextPrimary
                                        )
                                        val pct = snap.quote.changePercent24h
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (pct >= 0) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                                                contentDescription = null,
                                                tint = if (pct >= 0) BullEmerald else BearCrimson,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = String.format(Locale.US, "%+.2f%% • Sp %.1fp", pct, snap.quote.spreadPips),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (pct >= 0) BullEmerald else BearCrimson
                                            )
                                        }
                                    } else {
                                        Text("Scanning...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (marketState is MarketUiState.Loading && activeSnapshot == null) {
            item {
                SniperSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = GoldChampagne)
                        Text(
                            "Fetching genuine OHLCV candles & computing 128 indicator matrices...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Active Instrument Deep Confluence Card
        if (activeSnapshot != null) {
            item {
                SniperSurfaceCard(borderColor = GoldChampagne.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${activeSnapshot.instrument.symbol} • ${activeSnapshot.quote.sessionName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanTelemetry
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                activeSnapshot.instrument.formatPrice(activeSnapshot.quote.lastPrice),
                                style = MonoPriceLarge,
                                color = TextPrimary
                            )
                            Text(
                                "Bid ${activeSnapshot.instrument.formatPrice(activeSnapshot.quote.bid)}  |  Ask ${activeSnapshot.instrument.formatPrice(activeSnapshot.quote.ask)}",
                                style = MonoMetricStyle,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "BUY Score: ${activeSnapshot.buyScore}/100  •  SELL Score: ${activeSnapshot.sellScore}/100",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldChampagne
                            )
                            Text(
                                "Source: ${activeSnapshot.quote.providerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                        ConfluenceScoreGauge(
                            buyScore = activeSnapshot.buyScore,
                            sellScore = activeSnapshot.sellScore,
                            strength = activeSnapshot.signalStrength
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateToChart,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_chart_button")
                        ) {
                            Icon(Icons.Filled.ShowChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("TradingView Chart")
                        }
                        Button(
                            onClick = onNavigateToTechnical,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("dashboard_open_ta_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                        ) {
                            Text("SMC & Fibo", fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onNavigateToOptions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_open_options_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanTelemetry,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Icon(Icons.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Option Trading • Real & Demo ($10,000)", fontWeight = FontWeight.Bold)
                    }

                    val candidate = activeSnapshot.generatedSignalCandidate
                    if (candidate != null) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = ObsidianBorder)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "HIGH-CONFLUENCE SETUP DETECTED (${candidate.direction.name})",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (candidate.direction == TradeAction.BUY) BullEmerald else BearCrimson,
                            fontWeight = FontWeight.Bold
                        )
                        val candCountdown = formatCountdownMs(calculateSignalWindowRemainingMs(candidate.detectedAtMs, nowMs))
                        Text(
                            "Detected: ${formatSignalTimestamp(candidate.detectedAtMs, nowMs)}  •  Window $candCountdown",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanTelemetry
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Entry ${activeSnapshot.instrument.formatPrice(candidate.entryPrice)} • SL ${activeSnapshot.instrument.formatPrice(candidate.stopLoss)} • TP2 ${activeSnapshot.instrument.formatPrice(candidate.takeProfit2)} (R:R 1:${candidate.riskRewardRatio})",
                            style = MonoMetricStyle,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onPublishCandidate(candidate) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("publish_signal_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (candidate.direction == TradeAction.BUY) BullEmerald else BearCrimson,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Text("Publish & Track Signal", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 8-Timeframe Matrix
            item {
                SniperSurfaceCard {
                    Text(
                        "8-TIMEFRAME DIRECTIONAL MATRIX",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    Timeframe.entries.chunked(4).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { tf ->
                                val tfAnalysis = activeSnapshot.timeframeAnalyses[tf]
                                val bg = when (tfAnalysis?.overallAction) {
                                    TradeAction.BUY -> BullEmeraldContainer
                                    TradeAction.SELL -> BearCrimsonContainer
                                    else -> ObsidianSurfaceElevated
                                }
                                val fg = when (tfAnalysis?.overallAction) {
                                    TradeAction.BUY -> BullEmerald
                                    TradeAction.SELL -> BearCrimson
                                    else -> NeutralAmber
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(tf.code, style = MaterialTheme.typography.labelLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                                        Text(
                                            tfAnalysis?.overallAction?.name ?: "--",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "${tfAnalysis?.buyCount ?: 0}B/${tfAnalysis?.sellCount ?: 0}S",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // Gemini AI Quantitative Commentary Card
            item {
                SniperSurfaceCard(borderColor = CyanTelemetry.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "AI Analysis", tint = CyanTelemetry)
                            Text("AI MARKET STRUCTURE BRIEF", style = MaterialTheme.typography.titleSmall, color = CyanTelemetry)
                        }
                        TextButton(
                            onClick = { onRequestAiInsight(activeSnapshot) },
                            modifier = Modifier.testTag("generate_ai_insight_button")
                        ) {
                            Text(if (aiState is AiInsightState.Loading) "Analyzing..." else "Analyze Now")
                        }
                    }

                    when (aiState) {
                        AiInsightState.Idle -> {
                            Text(
                                "Tap Analyze Now for an AI synthesis of SMC structure and Fibonacci retracement confluence on ${activeSnapshot.instrument.symbol}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        AiInsightState.Loading -> {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                color = CyanTelemetry
                            )
                        }
                        is AiInsightState.Error -> {
                            Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = BearCrimson)
                        }
                        is AiInsightState.Success -> {
                            val ins = aiState.insight
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(ins.biasSummary, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Text("Structure: ${ins.structureCatalyst}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("Levels: ${ins.keyLevelsNote}", style = MaterialTheme.typography.bodySmall, color = GoldChampagne)
                                Text("Risk: ${ins.riskCaution}", style = MaterialTheme.typography.bodySmall, color = NeutralAmber)
                            }
                        }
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

        // Active Published Signals Count + Latest Published Timestamp
        item {
            val activeCount = signals.count { !it.isTerminal() }
            val latestSig = signals.firstOrNull()
            SniperSurfaceCard {
                Text("ACTIVE SIGNALS TRACKED: $activeCount", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                if (latestSig != null) {
                    val pubMs = latestSig.createdAt?.toDate()?.time
                    val pubTime = pubMs?.let { formatSignalTimestamp(it, nowMs) } ?: "Publishing..."
                    val pubWindow = if (!latestSig.isTerminal() && pubMs != null) {
                        " • Countdown ${formatCountdownMs(calculateSignalWindowRemainingMs(pubMs, nowMs))}"
                    } else ""
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Latest: ${latestSig.instrument} ${latestSig.direction} (${latestSig.status}) • Published: $pubTime$pubWindow",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Confidence scores measure analytical confluence across 5 layers — never a guaranteed 100% win rate. Enforce strict risk management.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
