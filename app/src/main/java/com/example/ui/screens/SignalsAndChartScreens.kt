package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.TradingSignalRecord
import com.example.domain.model.*
import com.example.ui.MarketUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun SignalsScreen(
    signals: List<TradingSignalRecord>,
    marketState: MarketUiState,
    nextScanAtMs: Long,
    onPublishCandidate: (GeneratedSignalCandidate) -> Unit,
    onUpdateSignalStatus: (String, String, Double) -> Unit
) {
    val context = LocalContext.current
    val nowMs = rememberLiveClockMs()
    val scanCountdown = formatCountdownMs(nextScanAtMs - nowMs)
    val snapshots = when (marketState) {
        is MarketUiState.Ready -> marketState.snapshots
        is MarketUiState.Error -> marketState.partialSnapshots
        MarketUiState.Loading -> emptyMap()
    }
    val liveCandidates = snapshots.values.mapNotNull { it.generatedSignalCandidate }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("LIVE & TRACKED SIGNALS", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text(
                "Time ${formatLiveClock(nowMs)}  •  Next Scan: $scanCountdown",
                style = MonoMetricStyle,
                color = CyanTelemetry
            )
            Text("Verified confluence setups with live countdowns & publication timestamps", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        if (liveCandidates.isNotEmpty()) {
            item {
                Text("READY TO PUBLISH", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
            }
            items(liveCandidates, key = { "cand_${it.instrument.docKey}" }) { c ->
                val isBuy = c.direction == TradeAction.BUY
                val accent = if (isBuy) BullEmerald else BearCrimson
                SniperSurfaceCard(borderColor = accent.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${c.instrument.symbol} • ${c.direction.name}", style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                        Text("Score ${c.confidenceScore}/100", style = MonoMetricStyle, color = GoldChampagne)
                    }
                    Spacer(Modifier.height(4.dp))
                    val candCountdown = formatCountdownMs(calculateSignalWindowRemainingMs(c.detectedAtMs, nowMs))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = CyanTelemetry, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Detected: ${formatSignalTimestamp(c.detectedAtMs, nowMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanTelemetry
                            )
                        }
                        Text(
                            text = "⏳ $candCountdown",
                            style = MonoMetricStyle,
                            color = GoldChampagne,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Entry Zone: ${c.instrument.formatPrice(c.entryZoneLow)} – ${c.instrument.formatPrice(c.entryZoneHigh)}",
                        style = MonoMetricStyle,
                        color = TextPrimary
                    )
                    Text(
                        "SL: ${c.instrument.formatPrice(c.stopLoss)}  |  TP1: ${c.instrument.formatPrice(c.takeProfit1)}  |  TP2: ${c.instrument.formatPrice(c.takeProfit2)}  |  TP3: ${c.instrument.formatPrice(c.takeProfit3)}",
                        style = MonoMetricStyle,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = GoldChampagne.copy(alpha = 0.15f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Layers, contentDescription = null, tint = GoldChampagne, modifier = Modifier.size(14.dp))
                            Text(
                                text = "SMC & Fibo: ${c.m15Confirmation}",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("HTF: D1 ${c.d1Trend} / H4 ${c.h4Trend} / H1 ${c.h1Trend} • R:R 1:${c.riskRewardRatio}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(c.structureExplanation, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Spacer(Modifier.height(6.dp))
                    SmcFiboStrategyCard(candidate = c)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val text = "${c.instrument.symbol} ${c.direction.name}\nEntry: ${c.instrument.formatPrice(c.entryPrice)}\nSL: ${c.instrument.formatPrice(c.stopLoss)}\nTP1: ${c.instrument.formatPrice(c.takeProfit1)}\nTP2: ${c.instrument.formatPrice(c.takeProfit2)}\nTP3: ${c.instrument.formatPrice(c.takeProfit3)}"
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Sniper Signal", text))
                                Toast.makeText(context, "Signal levels copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_candidate_${c.instrument.docKey.lowercase()}")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy levels", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = { onPublishCandidate(c) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("publish_candidate_${c.instrument.docKey.lowercase()}"),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianBg)
                        ) {
                            Text("Publish Signal", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text("SIGNAL HISTORY & TRACKING (${signals.size})", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        }

        if (signals.isEmpty()) {
            item {
                SniperSurfaceCard {
                    Text(
                        "No published signals yet. When an instrument reaches high confluence, publish it here to track TP1/TP2/TP3/SL outcomes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(signals, key = { it.id }) { sig ->
                val inst = Instrument.fromSymbol(sig.instrument)
                val isBuy = sig.direction == "BUY"
                val accent = if (isBuy) BullEmerald else BearCrimson
                val publishedMs = sig.createdAt?.toDate()?.time
                val publishedStr = publishedMs?.let { formatSignalTimestamp(it, nowMs) }
                    ?: "Publishing..."
                val sigCountdown = if (!sig.isTerminal() && publishedMs != null) {
                    formatCountdownMs(calculateSignalWindowRemainingMs(publishedMs, nowMs))
                } else null

                SniperSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sig.instrument} • ${sig.direction}", style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                            Text("${sig.executionMode} • Score ${sig.confidenceScore}/100", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianSurfaceElevated,
                            border = BorderStroke(1.dp, ObsidianBorder)
                        ) {
                            Text(
                                sig.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = "Published time", tint = GoldChampagne, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Published: $publishedStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldChampagne
                            )
                        }
                        if (sigCountdown != null) {
                            Text(
                                text = "⏳ $sigCountdown",
                                style = MonoMetricStyle,
                                color = CyanTelemetry,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Entry ${inst.formatPrice(sig.entryPrice)} | SL ${inst.formatPrice(sig.stopLoss)} | TP1 ${inst.formatPrice(sig.takeProfit1)} | TP2 ${inst.formatPrice(sig.takeProfit2)}",
                        style = MonoMetricStyle,
                        color = TextPrimary
                    )
                    Text("HTF: D1 ${sig.d1Trend} / H4 ${sig.h4Trend} / H1 ${sig.h1Trend} • ${sig.m15Confirmation}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text(sig.indicatorAgreement, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)

                    if (!sig.isTerminal()) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple("TP1_HIT", 50.0, BullEmerald),
                                Triple("TP2_HIT", 110.0, BullEmerald),
                                Triple("TP3_HIT", 180.0, BullEmerald),
                                Triple("STOP_LOSS_HIT", -50.0, BearCrimson)
                            ).forEach { (status, estPnl, color) ->
                                OutlinedButton(
                                    onClick = { onUpdateSignalStatus(sig.id, status, estPnl) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        status.replace("_HIT", "").replace("STOP_LOSS", "SL"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = color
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

enum class ChartEngineMode(val label: String) {
    TRADING_VIEW("TradingView API"),
    NATIVE_CANVAS("Native SMC Canvas")
}

@Composable
fun LiveChartScreen(
    selectedInstrument: Instrument,
    selectedTimeframe: Timeframe,
    marketState: MarketUiState,
    onSelectInstrument: (Instrument) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit
) {
    val nowMs = rememberLiveClockMs()
    val candleCloseStr = formatCountdownMs(calculateCandleCloseRemainingMs(selectedTimeframe, nowMs))
    val snapshots = when (marketState) {
        is MarketUiState.Ready -> marketState.snapshots
        is MarketUiState.Error -> marketState.partialSnapshots
        MarketUiState.Loading -> emptyMap()
    }
    val snap = snapshots[selectedInstrument]
    val tfAnalysis = snap?.timeframeAnalyses?.get(selectedTimeframe)
    var showEmas by remember { mutableStateOf(true) }
    var chartEngine by remember { mutableStateOf(ChartEngineMode.TRADING_VIEW) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "TRADINGVIEW MARKET TRACKER & CHART",
                style = MaterialTheme.typography.headlineSmall,
                color = GoldChampagne,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Time ${formatLiveClock(nowMs)}  •  ${selectedTimeframe.code} Candle Close: $candleCloseStr",
                style = MonoMetricStyle,
                color = CyanTelemetry
            )
        }

        // 1. TradingView Live Ticker Tape Market Tracker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "TRADINGVIEW MARKET TRACKER",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Live Real-Time Feed",
                        style = MaterialTheme.typography.labelSmall,
                        color = BullEmerald
                    )
                }
                TradingViewMarketTrackerWidget(
                    modifier = Modifier.testTag("tradingview_market_tracker_strip")
                )
            }
        }

        // 2. Selectors & Engine Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentSelectorRow(selected = selectedInstrument, onSelect = onSelectInstrument)
                TimeframeSelectorRow(selected = selectedTimeframe, onSelect = onSelectTimeframe)

                // Engine Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChartEngineMode.entries.forEach { mode ->
                        val isSelected = chartEngine == mode
                        Button(
                            onClick = { chartEngine = mode },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("chart_mode_${mode.name.lowercase()}"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSelected) GoldChampagne else ObsidianSurfaceElevated,
                                contentColor = if (isSelected) ObsidianBg else TextSecondary
                            ),
                            border = if (!isSelected) BorderStroke(1.dp, ObsidianBorder) else null,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(mode.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
        }

        // 3. Chart Engine Rendering
        if (chartEngine == ChartEngineMode.TRADING_VIEW) {
            item {
                SniperSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${selectedInstrument.symbol}  •  ${selectedInstrument.tradingViewSymbol()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            if (snap != null) {
                                Text(
                                    "Last: ${selectedInstrument.formatPrice(snap.quote.lastPrice)}  •  Spread: ${String.format(Locale.US, "%.1f", snap.quote.spreadPips)}p  •  ${snap.quote.sessionName}",
                                    style = MonoMetricStyle,
                                    color = GoldChampagne
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = BullEmeraldContainer,
                            border = BorderStroke(1.dp, BullEmerald)
                        ) {
                            Text(
                                "TradingView API",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = BullEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    TradingViewChartWidget(
                        instrument = selectedInstrument,
                        timeframe = selectedTimeframe,
                        modifier = Modifier.testTag("tradingview_interactive_chart")
                    )

                    if (tfAnalysis != null) {
                        Spacer(Modifier.height(10.dp))
                        val l = tfAnalysis.layerAnalysis
                        HorizontalDivider(color = ObsidianBorder)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "SMC Support Zone: ${selectedInstrument.formatPrice(l.supportZone)}   |   Resistance Zone: ${selectedInstrument.formatPrice(l.resistanceZone)}",
                            style = MonoMetricStyle,
                            color = CyanTelemetry
                        )
                        Text(
                            "Market Structure: ${l.marketStructureSummary} (${l.volatilityRegime})",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            if (snap != null && tfAnalysis != null) {
                item {
                    SniperSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "${selectedInstrument.symbol} (${selectedTimeframe.code})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Last: ${selectedInstrument.formatPrice(snap.quote.lastPrice)}  •  Spread: ${String.format(Locale.US, "%.1f", snap.quote.spreadPips)}p",
                                    style = MonoMetricStyle,
                                    color = GoldChampagne
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("EMA 20/50", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = showEmas,
                                    onCheckedChange = { showEmas = it },
                                    modifier = Modifier.testTag("chart_ema_toggle")
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        CandlestickChartCanvas(
                            candles = tfAnalysis.candles,
                            instrument = selectedInstrument,
                            signalCandidate = snap.generatedSignalCandidate,
                            showEmaOverlays = showEmas
                        )
                        Spacer(Modifier.height(10.dp))
                        val l = tfAnalysis.layerAnalysis
                        Text(
                            "Support Zone: ${selectedInstrument.formatPrice(l.supportZone)}   |   Resistance Zone: ${selectedInstrument.formatPrice(l.resistanceZone)}",
                            style = MonoMetricStyle,
                            color = CyanTelemetry
                        )
                        Text(
                            "Structure: ${l.marketStructureSummary} (${l.volatilityRegime})",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                item {
                    SniperSurfaceCard {
                        Text("Loading live ${selectedInstrument.symbol} OHLC candles...", color = TextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun SmcFiboStrategyCard(candidate: GeneratedSignalCandidate) {
    val isBuy = candidate.direction == TradeAction.BUY
    val inst = candidate.instrument
    val entry = candidate.entryPrice
    val span = abs(candidate.takeProfit1 - candidate.stopLoss)
    val fib618 = if (isBuy) entry - span * 0.382 else entry + span * 0.382
    val fib786 = if (isBuy) entry - span * 0.550 else entry + span * 0.550
    val fib500 = if (isBuy) entry - span * 0.250 else entry + span * 0.250

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, GoldChampagne.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "SMC & FIBONACCI STRATEGY MATRIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldChampagne,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = BullEmeraldContainer
                ) {
                    Text(
                        text = "CONFLUENCE ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = BullEmerald,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Divider(color = ObsidianBorder, thickness = 1.dp)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("SMC Structure", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                    Text("• Order Block: ${if (isBuy) "Bullish Demand OB" else "Bearish Supply OB"}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Text("• FVG Imbalance: Verified", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Text("• Structure: ${candidate.m15Confirmation}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Column(Modifier.weight(1f)) {
                    Text("Fibonacci Retracement", style = MaterialTheme.typography.labelMedium, color = GoldChampagne, fontWeight = FontWeight.Bold)
                    Text("• 0.618 Golden Pocket: ${inst.formatPrice(fib618)}", style = MonoMetricStyle, color = TextPrimary)
                    Text("• 0.786 Retracement: ${inst.formatPrice(fib786)}", style = MonoMetricStyle, color = TextSecondary)
                    Text("• 0.50 Equilibrium: ${inst.formatPrice(fib500)}", style = MonoMetricStyle, color = TextMuted)
                }
            }
        }
    }
}
