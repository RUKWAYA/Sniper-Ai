package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Instrument
import com.example.domain.model.SignalStrength
import com.example.domain.model.Timeframe
import com.example.domain.model.TradeAction
import java.net.URLEncoder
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

fun launchWhatsApp(context: Context, rawNumber: String, message: String) {
    val cleanDigits = rawNumber.filter { it.isDigit() }
    val encoded = URLEncoder.encode(message, "UTF-8")
    val uri = if (cleanDigits.isNotEmpty()) {
        Uri.parse("https://wa.me/$cleanDigits?text=$encoded")
    } else {
        Uri.parse("https://wa.me/?text=$encoded")
    }
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Could not open WhatsApp. Please ensure WhatsApp or a web browser is installed.", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun WhatsAppNumberEditDialog(
    currentNumber: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var textVal by remember(currentNumber) { mutableStateOf(currentNumber) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update WhatsApp Phone Number") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Enter your direct WhatsApp contact number including country code (e.g. +1234567890 or +255...):",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = textVal,
                    onValueChange = { textVal = it },
                    label = { Text("WhatsApp Phone Number") },
                    placeholder = { Text("+1234567890") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_number_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(textVal.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("save_whatsapp_number_button"),
                colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
            ) {
                Text("Save Number", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun WhatsAppEaStoreCard(
    whatsAppNumber: String,
    onUpdateWhatsAppNumber: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }

    if (showEditDialog && onUpdateWhatsAppNumber != null) {
        WhatsAppNumberEditDialog(
            currentNumber = whatsAppNumber,
            onDismiss = { showEditDialog = false },
            onSave = { newNum ->
                onUpdateWhatsAppNumber(newNum)
                showEditDialog = false
            }
        )
    }

    SniperSurfaceCard(
        modifier = modifier,
        borderColor = BullEmerald.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.Chat,
                    contentDescription = "WhatsApp Desk",
                    tint = BullEmerald,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        "OFFICIAL WHATSAPP & EA STORE",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldChampagne,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Direct Developer Channel & MT4/MT5 Automated Bots",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = BullEmeraldContainer
            ) {
                Text(
                    text = "VERIFIED",
                    style = MaterialTheme.typography.labelSmall,
                    color = BullEmerald,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            "Contact our development desk on WhatsApp to buy our proprietary automated MT4/MT5 Expert Advisors (EAs), request custom features, or get instant assistance on new version updates.",
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary
        )

        Spacer(Modifier.height(8.dp))

        // Product Catalog Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SuggestionChip(
                onClick = {
                    launchWhatsApp(
                        context,
                        whatsAppNumber,
                        "Hello! I am interested in purchasing your automated Sniper Gold Scalper EA (MT4/MT5). Please provide pricing and broker compatibility."
                    )
                },
                label = { Text("Gold Scalper EA (MT4/MT5)", color = GoldChampagne) }
            )
            SuggestionChip(
                onClick = {
                    launchWhatsApp(
                        context,
                        whatsAppNumber,
                        "Hello! I want information on the Sniper Bitcoin Momentum EA. How does it handle volatility and risk?"
                    )
                },
                label = { Text("BTC Momentum EA", color = CyanTelemetry) }
            )
            SuggestionChip(
                onClick = {
                    launchWhatsApp(
                        context,
                        whatsAppNumber,
                        "Hello! I am interested in your Multi-Asset Trend Hunter EA with automated trailing stops."
                    )
                },
                label = { Text("Trend Hunter EA", color = BullEmerald) }
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    launchWhatsApp(
                        context,
                        whatsAppNumber,
                        "Hello! I would like to purchase your Sniper automated trading EA for MT4/MT5. Please send pricing, license details, and setup instructions."
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("buy_ea_whatsapp_button"),
                colors = ButtonDefaults.buttonColors(containerColor = BullEmerald, contentColor = ObsidianBg)
            ) {
                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buy EA", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = {
                    launchWhatsApp(
                        context,
                        whatsAppNumber,
                        "Hello! I am using the Sniper AI app and would like more information about the latest version, new features, and updates."
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("new_version_whatsapp_button"),
                border = BorderStroke(1.dp, GoldChampagne)
            ) {
                Icon(Icons.Filled.Smartphone, contentDescription = null, modifier = Modifier.size(18.dp), tint = GoldChampagne)
                Spacer(Modifier.width(6.dp))
                Text("New Version", color = GoldChampagne, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "WhatsApp: $whatsAppNumber",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            if (onUpdateWhatsAppNumber != null) {
                TextButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.testTag("edit_whatsapp_number_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit Number", modifier = Modifier.size(14.dp), tint = GoldChampagne)
                    Spacer(Modifier.width(4.dp))
                    Text("Change Number", style = MaterialTheme.typography.labelSmall, color = GoldChampagne)
                }
            }
        }
    }
}

