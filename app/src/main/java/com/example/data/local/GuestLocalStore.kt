package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.firebase.*
import com.example.domain.model.Instrument
import com.google.firebase.Timestamp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.sniperGuestDataStore by preferencesDataStore(name = "sniper_guest_prefs")

class GuestLocalStore(private val context: Context? = null) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val KEY_PROFILE_JSON = stringPreferencesKey("guest_profile_json")
    private val KEY_BROKERS_JSON = stringPreferencesKey("guest_brokers_json")
    private val KEY_WHATSAPP_NUMBER = stringPreferencesKey("guest_whatsapp_number")
    private val KEY_TRAILING_PREFIX = "guest_trailing_"

    private val _whatsAppNumber = MutableStateFlow("+255786659188")
    val whatsAppNumber: StateFlow<String> = _whatsAppNumber.asStateFlow()

    private val _profile = MutableStateFlow(
        UserProfileConfig(
            userId = "guest",
            displayName = "Guest Trader"
        )
    )
    val profile: StateFlow<UserProfileConfig> = _profile.asStateFlow()

    private val _instrumentConfigs = MutableStateFlow(
        Instrument.entries.associateWith { InstrumentTrailingConfig.defaultsFor(it, "guest") }
    )
    val instrumentConfigs: StateFlow<Map<Instrument, InstrumentTrailingConfig>> = _instrumentConfigs.asStateFlow()

    private val _brokers = MutableStateFlow<List<BrokerAccount>>(emptyList())
    val brokers: StateFlow<List<BrokerAccount>> = _brokers.asStateFlow()

    private val _signals = MutableStateFlow<List<TradingSignalRecord>>(emptyList())
    val signals: StateFlow<List<TradingSignalRecord>> = _signals.asStateFlow()

    private val _trades = MutableStateFlow<List<TradeRecord>>(
        listOf(
            TradeRecord(
                id = "demo_scalp_1",
                userId = "guest",
                signalId = "scalp_sig_1",
                instrument = "XAU/USD",
                direction = "BUY",
                executionMode = "SCALP_FAST",
                accountMode = "LIVE_MARKET",
                brokerName = "Sniper Scalp Engine",
                lotSize = 0.10,
                entryPrice = 2715.40,
                exitPrice = 2719.80,
                stopLoss = 2713.40,
                takeProfit = 2720.00,
                pnlUsd = 440.0,
                riskRewardAchieved = 2.2,
                outcome = "WIN",
                timeframe = "M1",
                executionNote = "⚡ Long Scalp BUY NOW: Captured first movement impulse off M1 demand block + 61.8% Golden Pocket bounce.",
                createdAt = Timestamp.now()
            ),
            TradeRecord(
                id = "demo_scalp_2",
                userId = "guest",
                signalId = "scalp_sig_2",
                instrument = "BTC/USD",
                direction = "SELL",
                executionMode = "SCALP_FAST",
                accountMode = "LIVE_MARKET",
                brokerName = "Sniper Scalp Engine",
                lotSize = 0.05,
                entryPrice = 96450.0,
                exitPrice = 95800.0,
                stopLoss = 96800.0,
                takeProfit = 95700.0,
                pnlUsd = 325.0,
                riskRewardAchieved = 1.86,
                outcome = "WIN",
                timeframe = "M5",
                executionNote = "⚡ Short Scalp SELL NOW: Tracked first movement breakdown after liquidity sweep on BTC.",
                createdAt = Timestamp.now()
            )
        )
    )
    val trades: StateFlow<List<TradeRecord>> = _trades.asStateFlow()

    private val _executionLogs = MutableStateFlow<List<ExecutionLogRecord>>(
        listOf(
            ExecutionLogRecord(
                id = "init_guest_scalp",
                userId = "guest",
                eventType = "SCALP",
                instrument = "XAU/USD",
                severity = "INFO",
                message = "⚡ Long Scalp BUY NOW executed @ 2715.40: Tracking market first movement on M1 impulse",
                createdAt = Timestamp.now()
            ),
            ExecutionLogRecord(
                id = "init_guest",
                userId = "guest",
                eventType = "RISK_GUARD",
                instrument = "ALL",
                severity = "INFO",
                message = "Instant Local Mode active. Real-time market tracking & institutional scalp engine armed.",
                createdAt = Timestamp.now()
            )
        )
    )
    val executionLogs: StateFlow<List<ExecutionLogRecord>> = _executionLogs.asStateFlow()

    init {
        context?.let { ctx ->
            scope.launch {
                ctx.sniperGuestDataStore.data.firstOrNull()?.let { prefs ->
                    prefs[KEY_PROFILE_JSON]?.let { json ->
                        runCatching { decodeProfile(json) }.getOrNull()?.let { _profile.value = it }
                    }
                    prefs[KEY_BROKERS_JSON]?.let { json ->
                        runCatching { decodeBrokers(json) }.getOrNull()?.let { _brokers.value = it }
                    }
                    prefs[KEY_WHATSAPP_NUMBER]?.let { num ->
                        if (num.isNotBlank()) _whatsAppNumber.value = num
                    }
                    val loadedConfigs = Instrument.entries.associateWith { inst ->
                        val raw = prefs[stringPreferencesKey("$KEY_TRAILING_PREFIX${inst.docKey}")]
                        raw?.let { runCatching { decodeTrailing(it, inst) }.getOrNull() }
                            ?: InstrumentTrailingConfig.defaultsFor(inst, "guest")
                    }
                    _instrumentConfigs.value = loadedConfigs
                }
            }
        }
    }

    suspend fun updateWhatsAppNumber(number: String) {
        val clean = number.trim()
        if (clean.isNotBlank()) {
            _whatsAppNumber.value = clean
            context?.sniperGuestDataStore?.edit { prefs ->
                prefs[KEY_WHATSAPP_NUMBER] = clean
            }
        }
    }

    suspend fun updateProfile(updates: Map<String, Any>) {
        val cur = _profile.value
        val next = cur.copy(
            displayName = (updates["displayName"] as? String) ?: cur.displayName,
            autoTradingEnabled = (updates["autoTradingEnabled"] as? Boolean) ?: cur.autoTradingEnabled,
            emergencyStopped = (updates["emergencyStopped"] as? Boolean) ?: cur.emergencyStopped,
            lotMode = (updates["lotMode"] as? String) ?: cur.lotMode,
            fixedLotSize = (updates["fixedLotSize"] as? Number)?.toDouble() ?: cur.fixedLotSize,
            riskPercent = (updates["riskPercent"] as? Number)?.toDouble() ?: cur.riskPercent,
            maxOpenTrades = (updates["maxOpenTrades"] as? Number)?.toLong() ?: cur.maxOpenTrades,
            maxDailyLossUsd = (updates["maxDailyLossUsd"] as? Number)?.toDouble() ?: cur.maxDailyLossUsd,
            maxDailyTrades = (updates["maxDailyTrades"] as? Number)?.toLong() ?: cur.maxDailyTrades,
            maxAllowedSpreadPips = (updates["maxAllowedSpreadPips"] as? Number)?.toDouble() ?: cur.maxAllowedSpreadPips,
            confidenceThreshold = (updates["confidenceThreshold"] as? Number)?.toLong() ?: cur.confidenceThreshold,
            partialTpEnabled = (updates["partialTpEnabled"] as? Boolean) ?: cur.partialTpEnabled,
            cloudEngineUrl = (updates["cloudEngineUrl"] as? String) ?: cur.cloudEngineUrl
        )
        _profile.value = next
        context?.sniperGuestDataStore?.edit { prefs ->
            prefs[KEY_PROFILE_JSON] = encodeProfile(next)
        }
    }

    suspend fun saveInstrumentTrailingConfig(config: InstrumentTrailingConfig) {
        val inst = Instrument.fromSymbol(config.instrument)
        val clean = config.copy(userId = "guest", instrument = inst.symbol)
        _instrumentConfigs.value = _instrumentConfigs.value.toMutableMap().apply {
            put(inst, clean)
        }
        context?.sniperGuestDataStore?.edit { prefs ->
            prefs[stringPreferencesKey("$KEY_TRAILING_PREFIX${inst.docKey}")] = encodeTrailing(clean)
        }
    }

    suspend fun addBroker(account: BrokerAccount) {
        val record = account.copy(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            createdAt = Timestamp.now()
        )
        val updated = listOf(record) + _brokers.value
        _brokers.value = updated
        persistBrokers(updated)
    }

    suspend fun updateBrokerStatus(brokerId: String, status: String, autoActive: Boolean) {
        val updated = _brokers.value.map {
            if (it.id == brokerId) it.copy(connectionStatus = status, autoTradeActive = autoActive) else it
        }
        _brokers.value = updated
        persistBrokers(updated)
    }

    suspend fun deleteBroker(brokerId: String) {
        val updated = _brokers.value.filterNot { it.id == brokerId }
        _brokers.value = updated
        persistBrokers(updated)
    }

    private suspend fun persistBrokers(list: List<BrokerAccount>) {
        context?.sniperGuestDataStore?.edit { prefs ->
            prefs[KEY_BROKERS_JSON] = encodeBrokers(list)
        }
    }

    fun publishSignal(record: TradingSignalRecord): String {
        val id = UUID.randomUUID().toString()
        val saved = record.copy(id = id, userId = "guest", createdAt = Timestamp.now())
        _signals.value = listOf(saved) + _signals.value
        return id
    }

    fun updateSignalStatus(signalId: String, newStatus: String, pnlUsd: Double) {
        _signals.value = _signals.value.map {
            if (it.id == signalId && !it.isTerminal()) it.copy(status = newStatus, pnlUsd = pnlUsd) else it
        }
    }

    fun recordTrade(trade: TradeRecord): String {
        val id = UUID.randomUUID().toString()
        val saved = trade.copy(
            id = id,
            userId = "guest",
            createdAt = Timestamp.now()
        )
        _trades.value = listOf(saved) + _trades.value
        return id
    }

    fun updateOpenTradeStopLoss(tradeId: String, newSl: Double, note: String) {
        _trades.value = _trades.value.map {
            if (it.id == tradeId && it.outcome == "OPEN") {
                it.copy(stopLoss = newSl, executionNote = note)
            } else it
        }
    }

    fun finalizeOpenTrade(
        tradeId: String,
        exitPrice: Double,
        pnlUsd: Double,
        riskRewardAchieved: Double,
        outcome: String,
        note: String
    ) {
        _trades.value = _trades.value.map {
            if (it.id == tradeId && it.outcome == "OPEN") {
                it.copy(
                    exitPrice = exitPrice,
                    pnlUsd = pnlUsd,
                    riskRewardAchieved = riskRewardAchieved,
                    outcome = outcome,
                    executionNote = note,
                    updatedAt = Timestamp.now()
                )
            } else it
        }
    }

    fun appendExecutionLog(eventType: String, instrument: String, severity: String, message: String) {
        val log = ExecutionLogRecord(
            id = UUID.randomUUID().toString(),
            userId = "guest",
            eventType = eventType,
            instrument = instrument,
            severity = severity,
            message = message,
            createdAt = Timestamp.now()
        )
        _executionLogs.value = (listOf(log) + _executionLogs.value).take(100)
    }

    private fun encodeBrokers(list: List<BrokerAccount>): String {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("brokerName", b.brokerName)
                put("platformType", b.platformType)
                put("accountMode", b.accountMode)
                put("serverName", b.serverName)
                put("accountLogin", b.accountLogin)
                put("encryptedCredential", b.encryptedCredential)
                put("connectionStatus", b.connectionStatus)
                put("autoTradeActive", b.autoTradeActive)
                put("xauSymbol", b.xauSymbol)
                put("btcSymbol", b.btcSymbol)
                put("gbpSymbol", b.gbpSymbol)
                put("eurSymbol", b.eurSymbol)
                put("jpySymbol", b.jpySymbol)
                put("bridgeEndpoint", b.bridgeEndpoint)
            })
        }
        return arr.toString()
    }

    private fun decodeBrokers(raw: String): List<BrokerAccount> {
        val arr = JSONArray(raw)
        val out = mutableListOf<BrokerAccount>()
        for (i in 0 until arr.length()) {
            val j = arr.optJSONObject(i) ?: continue
            out += BrokerAccount(
                id = j.optString("id", UUID.randomUUID().toString()),
                userId = "guest",
                brokerName = j.optString("brokerName", "Exness"),
                platformType = j.optString("platformType", "MT5"),
                accountMode = j.optString("accountMode", "DEMO"),
                serverName = j.optString("serverName", ""),
                accountLogin = j.optString("accountLogin", ""),
                encryptedCredential = j.optString("encryptedCredential", ""),
                connectionStatus = j.optString("connectionStatus", "CONNECTED"),
                autoTradeActive = j.optBoolean("autoTradeActive", true),
                xauSymbol = j.optString("xauSymbol", "XAUUSD"),
                btcSymbol = j.optString("btcSymbol", "BTCUSD"),
                gbpSymbol = j.optString("gbpSymbol", "GBPUSD"),
                eurSymbol = j.optString("eurSymbol", "EURUSD"),
                jpySymbol = j.optString("jpySymbol", "USDJPY"),
                bridgeEndpoint = j.optString("bridgeEndpoint", "")
            )
        }
        return out
    }

    private fun encodeProfile(p: UserProfileConfig): String = JSONObject().apply {
        put("displayName", p.displayName)
        put("autoTradingEnabled", p.autoTradingEnabled)
        put("emergencyStopped", p.emergencyStopped)
        put("lotMode", p.lotMode)
        put("fixedLotSize", p.fixedLotSize)
        put("riskPercent", p.riskPercent)
        put("maxOpenTrades", p.maxOpenTrades)
        put("maxDailyLossUsd", p.maxDailyLossUsd)
        put("maxDailyTrades", p.maxDailyTrades)
        put("maxAllowedSpreadPips", p.maxAllowedSpreadPips)
        put("confidenceThreshold", p.confidenceThreshold)
        put("partialTpEnabled", p.partialTpEnabled)
        put("cloudEngineUrl", p.cloudEngineUrl)
    }.toString()

    private fun decodeProfile(raw: String): UserProfileConfig {
        val j = JSONObject(raw)
        return UserProfileConfig(
            userId = "guest",
            displayName = j.optString("displayName", "Guest Trader"),
            autoTradingEnabled = j.optBoolean("autoTradingEnabled", false),
            emergencyStopped = j.optBoolean("emergencyStopped", false),
            lotMode = j.optString("lotMode", "RISK_PERCENT"),
            fixedLotSize = j.optDouble("fixedLotSize", 0.05),
            riskPercent = j.optDouble("riskPercent", 1.0),
            maxOpenTrades = j.optLong("maxOpenTrades", 3L),
            maxDailyLossUsd = j.optDouble("maxDailyLossUsd", 500.0),
            maxDailyTrades = j.optLong("maxDailyTrades", 10L),
            maxAllowedSpreadPips = j.optDouble("maxAllowedSpreadPips", 35.0),
            confidenceThreshold = j.optLong("confidenceThreshold", 85L),
            partialTpEnabled = j.optBoolean("partialTpEnabled", true),
            cloudEngineUrl = j.optString("cloudEngineUrl", "")
        )
    }

    private fun encodeTrailing(c: InstrumentTrailingConfig): String = JSONObject().apply {
        put("autoTrailingEnabled", c.autoTrailingEnabled)
        put("breakEvenEnabled", c.breakEvenEnabled)
        put("breakEvenTriggerPips", c.breakEvenTriggerPips)
        put("breakEvenOffsetPips", c.breakEvenOffsetPips)
        put("profitLockEnabled", c.profitLockEnabled)
        put("profitLockTriggerPips", c.profitLockTriggerPips)
        put("profitLockAmountPips", c.profitLockAmountPips)
        put("stepTrailingEnabled", c.stepTrailingEnabled)
        put("stepTrailingDistancePips", c.stepTrailingDistancePips)
        put("stepTrailingStepPips", c.stepTrailingStepPips)
        put("defaultLotSize", c.defaultLotSize)
        put("maxSpreadPips", c.maxSpreadPips)
    }.toString()

    private fun decodeTrailing(raw: String, inst: Instrument): InstrumentTrailingConfig {
        val d = InstrumentTrailingConfig.defaultsFor(inst, "guest")
        val j = JSONObject(raw)
        return d.copy(
            autoTrailingEnabled = j.optBoolean("autoTrailingEnabled", d.autoTrailingEnabled),
            breakEvenEnabled = j.optBoolean("breakEvenEnabled", d.breakEvenEnabled),
            breakEvenTriggerPips = j.optDouble("breakEvenTriggerPips", d.breakEvenTriggerPips),
            breakEvenOffsetPips = j.optDouble("breakEvenOffsetPips", d.breakEvenOffsetPips),
            profitLockEnabled = j.optBoolean("profitLockEnabled", d.profitLockEnabled),
            profitLockTriggerPips = j.optDouble("profitLockTriggerPips", d.profitLockTriggerPips),
            profitLockAmountPips = j.optDouble("profitLockAmountPips", d.profitLockAmountPips),
            stepTrailingEnabled = j.optBoolean("stepTrailingEnabled", d.stepTrailingEnabled),
            stepTrailingDistancePips = j.optDouble("stepTrailingDistancePips", d.stepTrailingDistancePips),
            stepTrailingStepPips = j.optDouble("stepTrailingStepPips", d.stepTrailingStepPips),
            defaultLotSize = j.optDouble("defaultLotSize", d.defaultLotSize),
            maxSpreadPips = j.optDouble("maxSpreadPips", d.maxSpreadPips)
        )
    }
}
