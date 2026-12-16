package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Instrument
import com.example.domain.model.SignalStrength
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeAction
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun SniperSurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianBorder,
    containerColor: Color = ObsidianSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun SignalStrengthBadge(strength: SignalStrength, modifier: Modifier = Modifier) {
    val (bg, fg) = when (strength) {
        SignalStrength.STRONG_BUY, SignalStrength.BUY -> BullEmeraldContainer to BullEmerald
        SignalStrength.STRONG_SELL, SignalStrength.SELL -> BearCrimsonContainer to BearCrimson
        SignalStrength.WAIT -> NeutralAmberContainer to NeutralAmber
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.5f))
    ) {
        Text(
            text = strength.label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun ActionChipBadge(action: TradeAction, modifier: Modifier = Modifier) {
    val (bg, fg, label) = when (action) {
        TradeAction.BUY -> Triple(BullEmeraldContainer, BullEmerald, "BUY")
        TradeAction.SELL -> Triple(BearCrimsonContainer, BearCrimson, "SELL")
        TradeAction.NEUTRAL -> Triple(NeutralAmberContainer, NeutralAmber, "NEUTRAL")
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun InstrumentSelectorRow(
    selected: Instrument,
    onSelect: (Instrument) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Instrument.entries.forEach { inst ->
            val isSelected = inst == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(inst) },
                modifier = Modifier.testTag("instrument_chip_${inst.docKey.lowercase()}"),
                label = {
                    Text(
                        text = inst.symbol,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = GoldChampagne,
                    selectedLabelColor = ObsidianBg,
                    containerColor = ObsidianSurfaceElevated,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = ObsidianBorder,
                    selectedBorderColor = GoldChampagne
                )
            )
        }
    }
}

@Composable
fun TimeframeSelectorRow(
    selected: Timeframe,
    onSelect: (Timeframe) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Timeframe.entries.forEach { tf ->
            val isSelected = tf == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(tf) },
                modifier = Modifier.testTag("tf_chip_${tf.code.lowercase()}"),
                label = {
                    Text(
                        text = tf.code,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyanContainer,
                    selectedLabelColor = CyanTelemetry,
                    containerColor = ObsidianSurfaceElevated,
                    labelColor = TextSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = ObsidianBorder,
                    selectedBorderColor = CyanTelemetry
                )
            )
        }
    }
}

@Composable
fun EmergencyStopBanner(
    isEmergencyStopped: Boolean,
    autoTradingEnabled: Boolean,
    onEmergencyStop: () -> Unit,
    onResume: () -> Unit
) {
    if (isEmergencyStopped) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = BearCrimsonContainer,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, BearCrimson)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Block, contentDescription = "Emergency stop active", tint = BearCrimson)
                    Column {
                        Text(
                            "EMERGENCY STOP ACTIVE",
                            style = MaterialTheme.typography.titleSmall,
                            color = BearCrimson,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "All automated cloud orders halted",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onResume,
                    modifier = Modifier.testTag("resume_trading_button"),
                    border = BorderStroke(1.dp, TextPrimary)
                ) {
                    Text("Reset", color = TextPrimary)
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = if (autoTradingEnabled) BullEmeraldContainer else ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, if (autoTradingEnabled) BullEmerald else ObsidianBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (autoTradingEnabled) BullEmerald else TextMuted)
                    )
                    Text(
                        text = if (autoTradingEnabled) "Auto Cloud: ARMED" else "Manual Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (autoTradingEnabled) BullEmerald else TextSecondary
                    )
                }
            }
            Button(
                onClick = onEmergencyStop,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("emergency_stop_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BearCrimson,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("STOP ALL", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CloudStatusChip(isOnline: Boolean, label: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isOnline) BullEmeraldContainer else ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, if (isOnline) BullEmerald.copy(alpha = 0.5f) else ObsidianBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                contentDescription = label,
                tint = if (isOnline) BullEmerald else NeutralAmber,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnline) BullEmerald else TextSecondary
            )
        }
    }
}

fun formatSignalTimestamp(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val formatted = java.text.SimpleDateFormat("MMM dd, yyyy • HH:mm:ss", java.util.Locale.US)
        .format(java.util.Date(epochMs))
    val diffSec = ((nowMs - epochMs) / 1000L).coerceAtLeast(0L)
    val rel = when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86_400L -> "${diffSec / 3600L}h ago"
        else -> "${diffSec / 86_400L}d ago"
    }
    return "$formatted ($rel)"
}

@Composable
fun rememberLiveClockMs(): Long {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    return nowMs
}

fun formatLiveClock(nowMs: Long): String =
    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(nowMs))

fun formatCountdownMs(remainingMs: Long): String {
    val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(java.util.Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
}

fun calculateCandleCloseRemainingMs(timeframe: Timeframe, nowMs: Long = System.currentTimeMillis()): Long {
    val periodMs = timeframe.minutes.toLong() * 60_000L
    if (periodMs <= 0L) return 0L
    val elapsed = nowMs % periodMs
    return (periodMs - elapsed).coerceAtLeast(0L)
}

fun calculateSignalWindowRemainingMs(
    publishedOrDetectedMs: Long,
    nowMs: Long = System.currentTimeMillis(),
    windowMinutes: Int = 60
): Long {
    val expiresAtMs = publishedOrDetectedMs + windowMinutes.toLong() * 60_000L
    return (expiresAtMs - nowMs).coerceAtLeast(0L)
}
