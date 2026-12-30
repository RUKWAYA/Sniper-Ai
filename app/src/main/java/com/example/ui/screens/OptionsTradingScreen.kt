package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.Instrument
import com.example.domain.model.OptionContract
import com.example.domain.model.Timeframe
import com.example.ui.MarketUiState
import com.example.ui.components.SniperSurfaceCard
import com.example.ui.components.TradingViewChartWidget
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsTradingScreen(
    optionsAccountMode: String, // "REAL" or "DEMO"
    demoBalance: Double,
    realBalance: Double,
    optionsContracts: List<OptionContract>,
    selectedInstrument: Instrument,
    marketState: MarketUiState,
    onSelectInstrument: (Instrument) -> Unit,
    onSetAccountMode: (String) -> Unit,
    onResetDemoBalance: () -> Unit,
    onPlaceOptionContract: (Instrument, String, Int, Double, String) -> Unit,
    onCheckAndSettleOptions: (Long) -> Unit
) {
    var selectedExpirySeconds by remember { mutableIntStateOf(60) }
    var investmentText by remember { mutableStateOf("50") }
    var liveClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedChartTimeframe by remember { mutableStateOf(Timeframe.M1) }

    // Settlement and clock ticker every 1 second
    LaunchedEffect(Unit) {
        while (isActive) {
            val now = System.currentTimeMillis()
            liveClockMs = now
            onCheckAndSettleOptions(now)
            delay(1000L)
        }
    }

    val isRealMode = optionsAccountMode.equals("REAL", ignoreCase = true)
    val currentBalance = if (isRealMode) realBalance else demoBalance

    val snapshots = when (marketState) {
        is MarketUiState.Ready -> marketState.snapshots
        is MarketUiState.Error -> marketState.partialSnapshots
        MarketUiState.Loading -> emptyMap()
    }
    val quote = snapshots[selectedInstrument]?.quote
    val currentPrice = quote?.lastPrice ?: when (selectedInstrument) {
        Instrument.XAU_USD -> 2715.40
        Instrument.BTC_USD -> 96500.00
        Instrument.GBP_USD -> 1.2580
        Instrument.EUR_USD -> 1.0450
        Instrument.USD_JPY -> 155.00
    }

    val payoutPercent = when (selectedInstrument) {
        Instrument.XAU_USD -> 88.0
        Instrument.BTC_USD -> 90.0
        Instrument.GBP_USD -> 86.0
        Instrument.EUR_USD -> 85.0
        Instrument.USD_JPY -> 87.0
    }

    val investmentAmount = investmentText.toDoubleOrNull() ?: 0.0
    val potentialProfit = investmentAmount * (payoutPercent / 100.0)
    val totalReturn = investmentAmount + potentialProfit

    val activeContracts = optionsContracts.filter { it.status == "ACTIVE" }
    val expiredContracts = optionsContracts.filter { it.status != "ACTIVE" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Real vs Demo Account Header Card
        item {
            SniperSurfaceCard(borderColor = if (isRealMode) GoldChampagne else CyanTelemetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "IQ OPTION STYLE DESK",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isRealMode) GoldChampagne.copy(alpha = 0.2f) else CyanContainer,
                                border = BorderStroke(1.dp, if (isRealMode) GoldChampagne else CyanTelemetry)
                            ) {
                                Text(
                                    text = if (isRealMode) "REAL ACCOUNT" else "DEMO ACCOUNT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRealMode) GoldChampagne else CyanTelemetry,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Balance: $${String.format(Locale.US, "%,.2f", currentBalance)}",
                            style = MonoPriceLarge.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                            color = if (isRealMode) GoldChampagne else BullEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!isRealMode) {
                        OutlinedButton(
                            onClick = onResetDemoBalance,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reset_demo_balance_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanTelemetry),
                            border = BorderStroke(1.dp, CyanTelemetry.copy(alpha = 0.6f))
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset $10k", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Mode Toggle Tabs (Real vs Demo)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("options_demo_mode_tab")
                            .clickable { onSetAccountMode("DEMO") },
                        shape = RoundedCornerShape(10.dp),
                        color = if (!isRealMode) CyanContainer else ObsidianSurfaceElevated,
                        border = BorderStroke(1.dp, if (!isRealMode) CyanTelemetry else ObsidianBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "DEMO ($10,000)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (!isRealMode) CyanTelemetry else TextSecondary,
                                fontWeight = if (!isRealMode) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("options_real_mode_tab")
                            .clickable { onSetAccountMode("REAL") },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isRealMode) GoldChampagne.copy(alpha = 0.15f) else ObsidianSurfaceElevated,
                        border = BorderStroke(1.dp, if (isRealMode) GoldChampagne else ObsidianBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "REAL ($1,250)",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isRealMode) GoldChampagne else TextSecondary,
                                fontWeight = if (isRealMode) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Instrument Selector with Payout %
        item {
            SniperSurfaceCard {
                Text(
                    text = "SELECT ASSET & PAYOUT",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Instrument.entries.forEach { inst ->
                        val isSelected = inst == selectedInstrument
                        val pct = when (inst) {
                            Instrument.XAU_USD -> "88%"
                            Instrument.BTC_USD -> "90%"
                            Instrument.GBP_USD -> "86%"
                            Instrument.EUR_USD -> "85%"
                            Instrument.USD_JPY -> "87%"
                        }
                        Surface(
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("opt_inst_${inst.symbol}")
                                .clickable { onSelectInstrument(inst) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) GoldChampagne.copy(alpha = 0.15f) else ObsidianSurfaceElevated,
                            border = BorderStroke(1.dp, if (isSelected) GoldChampagne else ObsidianBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = inst.symbol,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSelected) GoldChampagne else TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Payout $pct",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) BullEmerald else TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Live Strike Price & Market Spread
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LIVE STRIKE PRICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanTelemetry
                        )
                        Text(
                            text = selectedInstrument.formatPrice(currentPrice),
                            style = MonoPriceLarge,
                            color = TextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "MARKET SPREAD",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "${quote?.spreadPips ?: 1.2} pips",
                            style = MonoMetricStyle,
                            color = GoldChampagne
                        )
                    }
                }
            }
        }

        // IQ Option Style Live Interactive Trading Chart Widget with Timeframe Selector
        item {
            SniperSurfaceCard(borderColor = CyanTelemetry.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.ShowChart, contentDescription = null, tint = CyanTelemetry, modifier = Modifier.size(20.dp))
                        Text(
                            text = "IQ OPTION LIVE CHART (${selectedInstrument.symbol})",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Chart Timeframe Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(Timeframe.M1, Timeframe.M5, Timeframe.M15, Timeframe.H1, Timeframe.H4).forEach { tf ->
                        val isSel = selectedChartTimeframe == tf
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clickable { selectedChartTimeframe = tf },
                            shape = RoundedCornerShape(6.dp),
                            color = if (isSel) CyanContainer else ObsidianSurfaceElevated,
                            border = BorderStroke(1.dp, if (isSel) CyanTelemetry else ObsidianBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = tf.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) CyanTelemetry else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Embedded TradingView Advanced Chart (IQ Option style institutional charting feed)
                TradingViewChartWidget(
                    instrument = selectedInstrument,
                    timeframe = selectedChartTimeframe,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }

        // Expiry Time Selector
        item {
            SniperSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "EXPIRATION TIME",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${selectedExpirySeconds}s Duration",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val expiries = listOf(
                        30 to "30s",
                        60 to "1m",
                        120 to "2m",
                        300 to "5m",
                        900 to "15m"
                    )
                    expiries.forEach { (sec, label) ->
                        val isSel = selectedExpirySeconds == sec
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("expiry_${sec}s")
                                .clickable { selectedExpirySeconds = sec },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSel) CyanContainer else ObsidianSurfaceElevated,
                            border = BorderStroke(1.dp, if (isSel) CyanTelemetry else ObsidianBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isSel) CyanTelemetry else TextSecondary,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // Investment Amount & Payout Calculation
        item {
            SniperSurfaceCard {
                Text(
                    text = "INVESTMENT AMOUNT (USD)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = investmentText,
                    onValueChange = { investmentText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("investment_input"),
                    leadingIcon = {
                        Text("$", style = MaterialTheme.typography.titleMedium, color = GoldChampagne, fontWeight = FontWeight.Bold)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldChampagne,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(Modifier.height(8.dp))

                // Quick preset chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("10", "25", "50", "100", "250", "500").forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preset_$preset")
                                .clickable { investmentText = preset },
                            shape = RoundedCornerShape(8.dp),
                            color = if (investmentText == preset) GoldChampagne.copy(alpha = 0.15f) else ObsidianSurfaceElevated,
                            border = BorderStroke(1.dp, if (investmentText == preset) GoldChampagne else ObsidianBorder)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$$preset",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (investmentText == preset) GoldChampagne else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = ObsidianBorder)
                Spacer(Modifier.height(12.dp))

                // Payout Breakdown Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Payout (${payoutPercent.toInt()}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "+$${String.format(Locale.US, "%.2f", potentialProfit)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = BullEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total Return If Won",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "$${String.format(Locale.US, "%.2f", totalReturn)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GoldChampagne,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Action Buttons: CALL (Higher) & PUT (Lower)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // CALL BUTTON
                Button(
                    onClick = {
                        if (investmentAmount > 0) {
                            onPlaceOptionContract(
                                selectedInstrument,
                                "CALL",
                                selectedExpirySeconds,
                                investmentAmount,
                                optionsAccountMode
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("option_call_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BullEmerald,
                        contentColor = Color.White
                    ),
                    enabled = investmentAmount > 0 && currentBalance >= investmentAmount
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("CALL (HIGHER)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("Win if price rises", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }

                // PUT BUTTON
                Button(
                    onClick = {
                        if (investmentAmount > 0) {
                            onPlaceOptionContract(
                                selectedInstrument,
                                "PUT",
                                selectedExpirySeconds,
                                investmentAmount,
                                optionsAccountMode
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .testTag("option_put_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BearCrimson,
                        contentColor = Color.White
                    ),
                    enabled = investmentAmount > 0 && currentBalance >= investmentAmount
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text("PUT (LOWER)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            Text("Win if price falls", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        }
                    }
                }
            }
        }

        // Active Option Contracts (Live Countdown & ITM Tracker)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ACTIVE CONTRACTS (${activeContracts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live Settlement",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanTelemetry
                )
            }
        }

        if (activeContracts.isEmpty()) {
            item {
                SniperSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = TextMuted)
                        Text(
                            text = "No active option contracts. Select an asset, choose CALL or PUT, and submit above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(activeContracts, key = { it.id }) { contract ->
                val quoteForInst = snapshots[contract.instrument]?.quote
                val livePrice = quoteForInst?.lastPrice ?: contract.strikePrice
                val isCall = contract.optionType == "CALL"
                val isItm = if (isCall) livePrice > contract.strikePrice else livePrice < contract.strikePrice
                val isAtm = livePrice == contract.strikePrice
                val remainingSec = contract.remainingSeconds(liveClockMs)

                SniperSurfaceCard(
                    borderColor = if (isItm) BullEmerald else if (isAtm) NeutralAmber else BearCrimson
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isCall) BullEmeraldContainer else BearCrimsonContainer,
                                border = BorderStroke(1.dp, if (isCall) BullEmerald else BearCrimson)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isCall) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                        contentDescription = null,
                                        tint = if (isCall) BullEmerald else BearCrimson,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${contract.optionType} • ${contract.instrument.symbol}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isCall) BullEmerald else BearCrimson,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = ObsidianSurfaceElevated
                            ) {
                                Text(
                                    text = contract.mode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (contract.mode == "REAL") GoldChampagne else CyanTelemetry,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        // Countdown Pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = NeutralAmberContainer,
                            border = BorderStroke(1.dp, NeutralAmber)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.HourglassTop, contentDescription = null, tint = NeutralAmber, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60),
                                    style = MonoMetricStyle,
                                    color = NeutralAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Strike Price", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(contract.instrument.formatPrice(contract.strikePrice), style = MonoMetricStyle, color = TextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Live Market", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                contract.instrument.formatPrice(livePrice),
                                style = MonoMetricStyle,
                                color = if (isItm) BullEmerald else if (isAtm) NeutralAmber else BearCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Investment", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text("$${String.format(Locale.US, "%.2f", contract.investmentUsd)}", style = MonoMetricStyle, color = GoldChampagne)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // In The Money (ITM) Status Bar
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = if (isItm) BullEmeraldContainer.copy(alpha = 0.6f) else if (isAtm) NeutralAmberContainer.copy(alpha = 0.6f) else BearCrimsonContainer.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isItm) "🟢 IN THE MONEY (ITM)" else if (isAtm) "🟡 AT THE MONEY" else "🔴 OUT OF THE MONEY (OTM)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isItm) BullEmerald else if (isAtm) NeutralAmber else BearCrimson,
                                fontWeight = FontWeight.Bold
                            )
                            val estWinProfit = contract.investmentUsd * (contract.payoutPercent / 100.0)
                            Text(
                                text = if (isItm) "+$${String.format(Locale.US, "%.2f", estWinProfit)}" else "-$${String.format(Locale.US, "%.2f", contract.investmentUsd)}",
                                style = MonoMetricStyle,
                                color = if (isItm) BullEmerald else BearCrimson,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Expired & Settled Contracts History
        if (expiredContracts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "SETTLED CONTRACTS HISTORY (${expiredContracts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }

            items(expiredContracts.take(10), key = { it.id }) { contract ->
                val isWin = contract.status == "EXPIRED_WIN"
                val isTie = contract.status == "EXPIRED_TIE"

                SniperSurfaceCard(
                    borderColor = if (isWin) BullEmerald.copy(alpha = 0.5f) else if (isTie) NeutralAmber.copy(alpha = 0.5f) else ObsidianBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (contract.optionType == "CALL") BullEmeraldContainer else BearCrimsonContainer
                            ) {
                                Text(
                                    text = "${contract.optionType} ${contract.instrument.symbol}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (contract.optionType == "CALL") BullEmerald else BearCrimson,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "• ${contract.mode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isWin) BullEmeraldContainer else if (isTie) NeutralAmberContainer else BearCrimsonContainer,
                            border = BorderStroke(1.dp, if (isWin) BullEmerald else if (isTie) NeutralAmber else BearCrimson)
                        ) {
                            Text(
                                text = if (isWin) "WIN +$${String.format(Locale.US, "%.2f", contract.pnlUsd)}"
                                else if (isTie) "TIE $0.00"
                                else "LOSS -$${String.format(Locale.US, "%.2f", contract.investmentUsd)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWin) BullEmerald else if (isTie) NeutralAmber else BearCrimson,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Strike: ${contract.instrument.formatPrice(contract.strikePrice)} -> Exit: ${contract.exitPrice?.let { contract.instrument.formatPrice(it) } ?: "--"}",
                            style = MonoMetricStyle,
                            color = TextSecondary
                        )
                        Text(
                            text = "Invest $$contract.investmentUsd",
                            style = MonoMetricStyle,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}
