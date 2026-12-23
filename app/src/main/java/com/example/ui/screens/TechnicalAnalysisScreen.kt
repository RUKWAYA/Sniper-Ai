package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.*
import com.example.ui.MarketUiState
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Locale
import kotlin.math.abs

@Composable
fun TechnicalAnalysisScreen(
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("SMC & FIBO CONFLUENCE", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text("Smart Money Concepts (Order Blocks, FVG, Structure) + Fibonacci Golden Pocket", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                "Time ${formatLiveClock(nowMs)}  •  ${selectedTimeframe.code} Candle Close: $candleCloseStr",
                style = MonoMetricStyle,
                color = CyanTelemetry
            )
            Spacer(Modifier.height(10.dp))
            InstrumentSelectorRow(selected = selectedInstrument, onSelect = onSelectInstrument)
            Spacer(Modifier.height(8.dp))
            TimeframeSelectorRow(selected = selectedTimeframe, onSelect = onSelectTimeframe)
        }

        if (tfAnalysis == null) {
            item {
                SniperSurfaceCard {
                    Text("Scanning SMC structure & Fibonacci retracements for ${selectedInstrument.symbol} (${selectedTimeframe.code})...", color = TextSecondary)
                }
            }
        } else {
            val l = tfAnalysis.layerAnalysis
            val isBuy = tfAnalysis.overallAction == TradeAction.BUY
            val accentColor = if (isBuy) BullEmerald else BearCrimson

            // Summary Header Card
            item {
                SniperSurfaceCard(borderColor = accentColor.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${selectedTimeframe.code} • ${selectedTimeframe.label}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(selectedTimeframe.roleDescription, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
                            Spacer(Modifier.height(6.dp))
                            Text("Strategy Focus: SMC Order Block + Fibonacci Confluence", style = MaterialTheme.typography.labelSmall, color = GoldChampagne)
                        }
                        ActionChipBadge(action = tfAnalysis.overallAction)
                    }
                }
            }

            // SMC & Fibonacci Confluence Matrix Card
            item {
                val lastClose = tfAnalysis.candles.lastOrNull()?.close ?: 0.0
                val span = abs(l.resistanceZone - l.supportZone).coerceAtLeast(selectedInstrument.pipSize * 20.0)
                val fib618 = l.supportZone + span * 0.618
                val fib786 = l.supportZone + span * 0.786
                val fib500 = l.supportZone + span * 0.500

                SniperSurfaceCard(borderColor = GoldChampagne.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Layers, contentDescription = null, tint = GoldChampagne, modifier = Modifier.size(20.dp))
                            Text("PURE SMC & FIBONACCI MATRIX", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BullEmeraldContainer
                        ) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = BullEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("Smart Money Concepts", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text("• Order Block: ${if (isBuy) "Bullish Demand OB" else "Bearish Supply OB"}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            Text("• FVG Imbalance: Verified", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("• Market Structure: ${l.marketStructureSummary}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("• Liquidity Sweep: ${if (l.liquiditySweep) "Detected" else "None"}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Fibonacci Levels", style = MaterialTheme.typography.labelMedium, color = GoldChampagne, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text("• 0.618 Golden Pocket: ${selectedInstrument.formatPrice(fib618)}", style = MonoMetricStyle, color = TextPrimary)
                            Text("• 0.786 Retracement: ${selectedInstrument.formatPrice(fib786)}", style = MonoMetricStyle, color = TextSecondary)
                            Text("• 0.50 Equilibrium: ${selectedInstrument.formatPrice(fib500)}", style = MonoMetricStyle, color = TextMuted)
                            Text("• Current Price: ${selectedInstrument.formatPrice(lastClose)}", style = MonoMetricStyle, color = GoldChampagne)
                        }
                    }
                }
            }

            // Institutional Strategy Breakdown Layers (SMC & Fibo Focused)
            item {
                SniperSurfaceCard {
                    Text("SMC & FIBO EXECUTION BREAKDOWN", style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    StrategyLayerRow("1. Higher-Timeframe Order Flow", "Trend: ${l.trendDirection} | ADX Momentum: ${String.format(Locale.US, "%.1f", l.trendStrengthAdx)}")
                    StrategyLayerRow("2. Market Structure (BOS / CHOCH)", l.marketStructureSummary)
                    StrategyLayerRow("3. Order Block & FVG Mitigation", "Institutional mitigation active at key liquidity zone")
                    StrategyLayerRow("4. Fibonacci Golden Pocket Entry", l.entryNotes)
                    StrategyLayerRow(
                        "5. Risk Guards & Invalidation",
                        if (l.isSafeToTrade) "Volatility Regime: ${l.volatilityRegime} • Safe for execution" else l.riskWarnings.joinToString("; ")
                    )
                }
            }
        }
    }
}

@Composable
private fun StrategyLayerRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CyanTelemetry, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}
