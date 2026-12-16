package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.broker.RecommendedBroker
import com.example.data.broker.RecommendedBrokersCatalog
import com.example.data.firebase.BrokerAccount
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun BrokerAccountsScreen(
    brokers: List<BrokerAccount>,
    defaultCloudUrl: String,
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
    onDisconnectBroker: (String) -> Unit
) {
    val context = LocalContext.current
    var showConnectDialog by remember { mutableStateOf(false) }
    var preselectedPartner by remember { mutableStateOf<RecommendedBroker?>(null) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("BROKER ACCOUNTS", style = MaterialTheme.typography.headlineSmall, color = GoldChampagne, fontWeight = FontWeight.Bold)
                    Text("Cloud-managed MT4, MT5 & Official API bridges", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Button(
                    onClick = {
                        preselectedPartner = null
                        showConnectDialog = true
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("add_broker_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldChampagne, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Connect", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Connected User Broker Accounts
        item {
            Text("CONNECTED ACCOUNTS (${brokers.size})", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        }
        if (brokers.isEmpty()) {
            item {
                SniperSurfaceCard {
                    Text(
                        "No broker accounts connected yet. Tap Connect on any recommended broker below or add your custom MT4/MT5/API credentials.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(brokers, key = { it.id }) { b ->
                val statusColor = when (b.connectionStatus) {
                    "CONNECTED" -> BullEmerald
                    "PENDING_BRIDGE" -> NeutralAmber
                    else -> BearCrimson
                }
                SniperSurfaceCard(borderColor = statusColor.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${b.brokerName} (${b.platformType} • ${b.accountMode})", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text("Login: ${b.accountLogin} • Server: ${b.serverName}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(b.connectionStatus, style = MaterialTheme.typography.labelSmall, color = statusColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Symbols: ${b.xauSymbol} | ${b.btcSymbol} | ${b.gbpSymbol} | ${b.eurSymbol} | ${b.jpySymbol}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanTelemetry
                    )
                    Text(
                        "Specs: MinLot ${b.minLot} • Step ${b.lotStep} • MaxLot ${b.maxLot} • Contract ${b.contractSizeXau}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = "Keystore encrypted", tint = BullEmerald, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Encrypted", style = MaterialTheme.typography.labelSmall, color = BullEmerald)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(
                                checked = b.autoTradeActive,
                                onCheckedChange = { onToggleBrokerAutoTrade(b) }
                            )
                            IconButton(
                                onClick = { onDisconnectBroker(b.id) },
                                modifier = Modifier.testTag("disconnect_broker_${b.id}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Disconnect broker", tint = BearCrimson)
                            }
                        }
                    }
                }
            }
        }

        // RECOMMENDED PARTNER BROKERS WITH CUSTOM LOGOS
        item {
            Spacer(Modifier.height(6.dp))
            Text("RECOMMENDED BROKERS", style = MaterialTheme.typography.labelMedium, color = GoldChampagne)
            Text("Open an account with our supported MT4/MT5/API brokers or link an existing login", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }

        items(RecommendedBrokersCatalog.brokers, key = { it.id }) { partner ->
            SniperSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BrokerLogoBadge(style = partner.logoStyle)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(partner.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                        Text(partner.tagline, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            "Platforms: ${partner.supportedPlatforms.joinToString(", ")} • XAU: ${partner.xauSymbol}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanTelemetry
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val url = partner.partnerUrl
                            if (url.startsWith("https://")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    Toast.makeText(context, "Unable to open browser", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_broker_link_${partner.id}")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Account")
                    }
                    Button(
                        onClick = {
                            preselectedPartner = partner
                            showConnectDialog = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("link_broker_${partner.id}"),
                        colors = ButtonDefaults.buttonColors(containerColor = ObsidianSurfaceHighest, contentColor = GoldChampagne)
                    ) {
                        Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Link Login")
                    }
                }
            }
        }
    }

    if (showConnectDialog) {
        ConnectBrokerDialog(
            partner = preselectedPartner,
            defaultBridgeUrl = defaultCloudUrl,
            onDismiss = { showConnectDialog = false },
            onSave = { name, platform, mode, server, login, secret, bridge, xau, btc, gbp, eur, jpy ->
                onConnectBroker(name, platform, mode, server, login, secret, bridge, xau, btc, gbp, eur, jpy)
                showConnectDialog = false
            }
        )
    }
}

@Composable
private fun ConnectBrokerDialog(
    partner: RecommendedBroker?,
    defaultBridgeUrl: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, String, String, String, String) -> Unit
) {
    var brokerName by remember { mutableStateOf(partner?.name ?: "Exness") }
    var platformType by remember { mutableStateOf(partner?.supportedPlatforms?.firstOrNull() ?: "MT5") }
    var accountMode by remember { mutableStateOf("DEMO") }
    var serverName by remember { mutableStateOf(partner?.defaultServerDemo ?: "Exness-MT5Trial") }
    var accountLogin by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var bridgeUrl by remember { mutableStateOf(defaultBridgeUrl) }
    var xauSym by remember { mutableStateOf(partner?.xauSymbol ?: "XAUUSD") }
    var btcSym by remember { mutableStateOf(partner?.btcSymbol ?: "BTCUSD") }
    var gbpSym by remember { mutableStateOf(partner?.gbpSymbol ?: "GBPUSD") }
    var eurSym by remember { mutableStateOf(partner?.eurSymbol ?: "EURUSD") }
    var jpySym by remember { mutableStateOf(partner?.jpySymbol ?: "USDJPY") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect Broker Account", color = GoldChampagne) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = brokerName, onValueChange = { brokerName = it }, label = { Text("Broker Name") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MT4", "MT5", "OFFICIAL_API").forEach { p ->
                            FilterChip(selected = platformType == p, onClick = { platformType = p }, label = { Text(p) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("DEMO", "LIVE").forEach { m ->
                            FilterChip(
                                selected = accountMode == m,
                                onClick = {
                                    accountMode = m
                                    if (partner != null) {
                                        serverName = if (m == "DEMO") partner.defaultServerDemo else partner.defaultServerLive
                                    }
                                },
                                label = { Text(m) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(value = serverName, onValueChange = { serverName = it }, label = { Text("Broker Server") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(value = accountLogin, onValueChange = { accountLogin = it }, label = { Text("Account Login / ID") }, modifier = Modifier.fillMaxWidth())
                }
                item {
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text("Trading Password / API Token (Encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bridgeUrl,
                        onValueChange = { bridgeUrl = it },
                        label = { Text("Hosted Cloud Bridge HTTPS URL (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Symbol Mapping", style = MaterialTheme.typography.labelMedium, color = CyanTelemetry)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = xauSym, onValueChange = { xauSym = it }, label = { Text("XAU") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = btcSym, onValueChange = { btcSym = it }, label = { Text("BTC") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = gbpSym, onValueChange = { gbpSym = it }, label = { Text("GBP") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = eurSym, onValueChange = { eurSym = it }, label = { Text("EUR") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = jpySym, onValueChange = { jpySym = it }, label = { Text("JPY") }, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (brokerName.isNotBlank() && serverName.isNotBlank() && accountLogin.isNotBlank() && secret.isNotBlank()) {
                        onSave(brokerName, platformType, accountMode, serverName, accountLogin, secret, bridgeUrl, xauSym, btcSym, gbpSym, eurSym, jpySym)
                    }
                },
                modifier = Modifier.testTag("confirm_connect_broker_button")
            ) {
                Text("Encrypt & Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
