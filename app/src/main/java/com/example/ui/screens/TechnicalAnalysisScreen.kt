package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.HorizontalRule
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("TECHNICAL ANALYSIS", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
            Text("All 16 Indicators × 8 Timeframes (128 calculations per pair)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
                    Text("Calculating 16 indicators for ${selectedInstrument.symbol} (${selectedTimeframe.code})...", color = TextSecondary)
                }
            }
        } else {
            // Investing.com-style Summary Header
            item {
                SniperSurfaceCard(borderColor = CyanTelemetry.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${selectedTimeframe.code} • ${selectedTimeframe.label}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(selectedTimeframe.roleDescription, style = MaterialTheme.typography.bodySmall, color = CyanTelemetry)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Buy: ${tfAnalysis.buyCount}", style = MonoMetricStyle, color = BullEmerald)
                                Text("Neutral: ${tfAnalysis.neutralCount}", style = MonoMetricStyle, color = NeutralAmber)
                                Text("Sell: ${tfAnalysis.sellCount}", style = MonoMetricStyle, color = BearCrimson)
                            }
                        }
                        ActionChipBadge(action = tfAnalysis.overallAction)
                    }
                }
            }

            // 5-Layer Strategy Breakdown
            item {
                val l = tfAnalysis.layerAnalysis
                SniperSurfaceCard {
                    Text("5-LAYER INSTITUTIONAL STRATEGY", style = MaterialTheme.typography.titleSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    StrategyLayerRow("Layer A • Trend", "${l.trendDirection} | ADX ${String.format(Locale.US, "%.1f", l.trendStrengthAdx)} | MA Aligned=${l.emaSmaAligned}")
                    StrategyLayerRow("Layer B • Momentum", l.divergenceDetected ?: l.momentumSummary)
                    StrategyLayerRow("Layer C • Structure", "${l.marketStructureSummary} (S: ${selectedInstrument.formatPrice(l.supportZone)} / R: ${selectedInstrument.formatPrice(l.resistanceZone)})")
                    StrategyLayerRow("Layer D • Entry", l.entryNotes)
                    StrategyLayerRow(
                        "Layer E • Conditions",
                        if (l.isSafeToTrade) "${l.volatilityRegime} • Safe to trade" else l.riskWarnings.joinToString("; ")
                    )
                }
            }

            // Moving Averages Section (8 indicators)
            val maList = tfAnalysis.indicators.filter { it.category == "Moving Averages" }
            item {
                Text("MOVING AVERAGES (${maList.size})", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
            items(maList, key = { "ma_${it.name}" }) { ind ->
                IndicatorRowCard(ind)
            }

            // Oscillators & Trend Section (8 indicators)
            val oscList = tfAnalysis.indicators.filter { it.category != "Moving Averages" }
            item {
                Text("OSCILLATORS & TREND (${oscList.size})", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
            items(oscList, key = { "osc_${it.name}" }) { ind ->
                IndicatorRowCard(ind)
            }
        }
    }
}

@Composable
private fun StrategyLayerRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
        Text(value, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}

@Composable
private fun IndicatorRowCard(ind: IndicatorResult) {
    val (moveIcon, moveColor, moveDesc) = when (ind.movement) {
        MovementDirection.UP -> Triple(Icons.Filled.ArrowUpward, BullEmerald, "Rising")
        MovementDirection.DOWN -> Triple(Icons.Filled.ArrowDownward, BearCrimson, "Falling")
        MovementDirection.FLAT -> Triple(Icons.Filled.HorizontalRule, TextMuted, "Flat")
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1.2f)) {
                Text(ind.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                if (ind.detail.isNotBlank()) {
                    Text(ind.detail, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(moveIcon, contentDescription = moveDesc, tint = moveColor, modifier = Modifier.size(14.dp))
                    Text(ind.formattedValue, style = MonoMetricStyle, color = TextPrimary, fontWeight = FontWeight.Bold)
                }
                Text("Prev: ${ind.formattedPrevValue}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Spacer(Modifier.width(10.dp))
            ActionChipBadge(action = ind.action)
        }
    }
}
