package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiTradingAdvisor
import com.example.data.broker.CloudBridgeStatus
import com.example.data.broker.CloudExecutionClient
import com.example.data.broker.CredentialCipher
import com.example.data.firebase.*
import com.example.data.local.GuestLocalStore
import com.example.data.market.MarketDataService
import com.example.domain.engine.StrategyAndScoringEngine
import com.example.domain.engine.TrailingStopEngine
import com.example.domain.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

sealed interface MarketUiState {
    data object Loading : MarketUiState
    data class Ready(val snapshots: Map<Instrument, MultiTimeframeSnapshot>) : MarketUiState
    data class Error(val message: String, val partialSnapshots: Map<Instrument, MultiTimeframeSnapshot> = emptyMap()) : MarketUiState
}

sealed interface AiInsightState {
    data object Idle : AiInsightState
    data object Loading : AiInsightState
    data class Success(val insight: GeminiMarketInsight) : AiInsightState
    data class Error(val message: String) : AiInsightState
}

data class TradingStatisticsSummary(
    val totalSignals: Int = 0,
    val winningSignals: Int = 0,
    val losingSignals: Int = 0,
    val winRatePercent: Double = 0.0,
    val profitFactor: Double = 0.0,
    val avgRiskReward: Double = 0.0,
    val maxDrawdownUsd: Double = 0.0,
    val totalPnlUsd: Double = 0.0,
    val dailyPnlUsd: Double = 0.0,
    val weeklyPnlUsd: Double = 0.0,
    val monthlyPnlUsd: Double = 0.0,
    val manualWins: Int = 0,
    val manualTotal: Int = 0,
    val autoWins: Int = 0,
    val autoTotal: Int = 0,
    val pnlByInstrument: Map<String, Double> = emptyMap(),
    val pnlByTimeframe: Map<String, Double> = emptyMap()
)

class SniperViewModel(
    private val repository: SniperFirestoreRepository?,
    private val currentUserId: String?,
    private val guestStore: GuestLocalStore,
    private val marketDataService: MarketDataService = MarketDataService(),
    private val geminiAdvisor: GeminiTradingAdvisor = GeminiTradingAdvisor(),
    private val cloudClient: CloudExecutionClient = CloudExecutionClient(),
    private val autoStartLoop: Boolean = true
) : ViewModel() {

    private val isCloudSignedIn: Boolean = repository != null && !currentUserId.isNullOrBlank()
    private val effectiveUserId: String = currentUserId ?: "guest"

    private val _selectedInstrument = MutableStateFlow(Instrument.XAU_USD)
    val selectedInstrument: StateFlow<Instrument> = _selectedInstrument.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow(Timeframe.H1)
    val selectedTimeframe: StateFlow<Timeframe> = _selectedTimeframe.asStateFlow()

    private val _marketState = MutableStateFlow<MarketUiState>(MarketUiState.Loading)
    val marketState: StateFlow<MarketUiState> = _marketState.asStateFlow()

    private val _aiState = MutableStateFlow<AiInsightState>(AiInsightState.Idle)
    val aiState: StateFlow<AiInsightState> = _aiState.asStateFlow()

    private val _bridgeStatus = MutableStateFlow(
        CloudBridgeStatus(false, "Checking cloud execution bridge...", "INITIALIZING")
    )
    val bridgeStatus: StateFlow<CloudBridgeStatus> = _bridgeStatus.asStateFlow()

    private val _actionBanner = MutableStateFlow<String?>(null)
    val actionBanner: StateFlow<String?> = _actionBanner.asStateFlow()

    private val _firestoreError = MutableStateFlow<String?>(null)
    val firestoreError: StateFlow<String?> = _firestoreError.asStateFlow()

    private val _nextScanAtMs = MutableStateFlow(System.currentTimeMillis() + 25_000L)
    val nextScanAtMs: StateFlow<Long> = _nextScanAtMs.asStateFlow()

    private val _optionsAccountMode = MutableStateFlow("DEMO")
    val optionsAccountMode: StateFlow<String> = _optionsAccountMode.asStateFlow()

    private val _demoOptionsBalance = MutableStateFlow(10_000.0)
    val demoOptionsBalance: StateFlow<Double> = _demoOptionsBalance.asStateFlow()

    private val _realOptionsBalance = MutableStateFlow(1_250.0)
    val realOptionsBalance: StateFlow<Double> = _realOptionsBalance.asStateFlow()

    private val _optionsContracts = MutableStateFlow<List<OptionContract>>(
        listOf(
            OptionContract(
                id = "opt_demo_1",
                instrument = Instrument.XAU_USD,
                optionType = "CALL",
                mode = "DEMO",
                strikePrice = 2714.20,
                expirySeconds = 60,
                investmentUsd = 100.0,
                payoutPercent = 88.0,
                entryTimeMs = System.currentTimeMillis() - 75_000L,
                expiryTimeMs = System.currentTimeMillis() - 15_000L,
                exitPrice = 2716.80,
                status = "EXPIRED_WIN",
                pnlUsd = 88.0
            ),
            OptionContract(
                id = "opt_demo_2",
                instrument = Instrument.BTC_USD,
                optionType = "PUT",
                mode = "REAL",
                strikePrice = 96800.0,
                expirySeconds = 300,
                investmentUsd = 50.0,
                payoutPercent = 90.0,
                entryTimeMs = System.currentTimeMillis() - 400_000L,
                expiryTimeMs = System.currentTimeMillis() - 100_000L,
                exitPrice = 96420.0,
                status = "EXPIRED_WIN",
                pnlUsd = 45.0
            )
        )
    )
    val optionsContracts: StateFlow<List<OptionContract>> = _optionsContracts.asStateFlow()

    val profile: StateFlow<UserProfileConfig> = if (repository != null && !currentUserId.isNullOrBlank()) {
        repository.observeProfile(currentUserId)
            .map { it ?: UserProfileConfig(userId = currentUserId) }
            .catch { e -> handleStreamError("profile", e); emit(UserProfileConfig(userId = currentUserId)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserProfileConfig(userId = currentUserId))
    } else {
        guestStore.profile
    }

    val instrumentConfigs: StateFlow<Map<Instrument, InstrumentTrailingConfig>> =
        if (repository != null && !currentUserId.isNullOrBlank()) {
            repository.observeInstrumentConfigs(currentUserId)
                .map { list ->
                    val byInst = list.associateBy { Instrument.fromSymbol(it.instrument) }
                    Instrument.entries.associateWith { inst ->
                        byInst[inst] ?: InstrumentTrailingConfig.defaultsFor(inst, currentUserId)
                    }
                }
                .catch { e ->
                    handleStreamError("instrumentConfigs", e)
                    emit(Instrument.entries.associateWith { InstrumentTrailingConfig.defaultsFor(it, currentUserId) })
                }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5000L),
                    Instrument.entries.associateWith { InstrumentTrailingConfig.defaultsFor(it, currentUserId) }
                )
        } else {
            guestStore.instrumentConfigs
        }

    val brokers: StateFlow<List<BrokerAccount>> = if (repository != null && !currentUserId.isNullOrBlank()) {
        repository.observeBrokers(currentUserId)
            .catch { e -> handleStreamError("brokers", e); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        guestStore.brokers
    }

    val signals: StateFlow<List<TradingSignalRecord>> = if (repository != null && !currentUserId.isNullOrBlank()) {
        repository.observeSignals(currentUserId)
            .catch { e -> handleStreamError("signals", e); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        guestStore.signals
    }

    val trades: StateFlow<List<TradeRecord>> = if (repository != null && !currentUserId.isNullOrBlank()) {
        repository.observeTrades(currentUserId)
            .catch { e -> handleStreamError("trades", e); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        guestStore.trades
    }

    val executionLogs: StateFlow<List<ExecutionLogRecord>> = if (repository != null && !currentUserId.isNullOrBlank()) {
        repository.observeExecutionLogs(currentUserId)
            .catch { e -> handleStreamError("executionLogs", e); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        guestStore.executionLogs
    }

    val whatsAppNumber: StateFlow<String> = guestStore.whatsAppNumber

    fun updateWhatsAppNumber(number: String) {
        viewModelScope.launch {
            guestStore.updateWhatsAppNumber(number)
            _actionBanner.value = "WhatsApp contact updated to ${number.trim()}"
        }
    }

    init {
        if (repository != null && !currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                val user = Firebase.auth.currentUser
                repository.ensureInitialUserSetup(currentUserId, user?.displayName, user?.email)
            }
        }
        if (autoStartLoop) {
            startMarketScanLoop()
        }
    }

    private fun startMarketScanLoop() {
        viewModelScope.launch {
            while (isActive) {
                scanAllMarketsInternal(forceAutoBotActive = false)
                val nextTarget = System.currentTimeMillis() + 25_000L
                _nextScanAtMs.value = nextTarget
                delay(25_000L)
            }
        }
    }

    fun selectInstrument(instrument: Instrument) {
        _selectedInstrument.value = instrument
        _aiState.value = AiInsightState.Idle
    }

    fun selectTimeframe(timeframe: Timeframe) {
        _selectedTimeframe.value = timeframe
    }

    fun clearBanner() {
        _actionBanner.value = null
    }

    fun refreshAllMarkets() {
        viewModelScope.launch {
            scanAllMarketsInternal(forceAutoBotActive = false)
        }
    }

    private suspend fun scanAllMarketsInternal(forceAutoBotActive: Boolean) {
        val existing = when (val cur = _marketState.value) {
            is MarketUiState.Ready -> cur.snapshots
            is MarketUiState.Error -> cur.partialSnapshots
            else -> emptyMap()
        }
        if (existing.isEmpty()) {
            _marketState.value = MarketUiState.Loading
        }

        val currentProfile = profile.value
        val configs = instrumentConfigs.value
        val errors = mutableListOf<String>()
        val newMap = existing.toMutableMap()

        val results = kotlinx.coroutines.coroutineScope {
            Instrument.entries.map { instrument ->
                async {
                    instrument to marketDataService.fetchInstrumentBundle(instrument)
                }
            }.awaitAll()
        }

        for ((instrument, res) in results) {
            res.onSuccess { bundle ->
                val instConfig = configs[instrument] ?: InstrumentTrailingConfig.defaultsFor(instrument, effectiveUserId)
                val maxSpread = instConfig.maxSpreadPips.coerceAtLeast(currentProfile.maxAllowedSpreadPips * 0.1)
                val tfMap = bundle.candlesByTimeframe.mapValues { (tf, candles) ->
                    StrategyAndScoringEngine.analyzeTimeframe(
                        instrument = instrument,
                        timeframe = tf,
                        candles = candles,
                        quote = bundle.quote,
                        maxSpreadPips = maxSpread
                    )
                }
                newMap[instrument] = StrategyAndScoringEngine.buildSnapshot(
                    instrument = instrument,
                    quote = bundle.quote,
                    tfAnalyses = tfMap,
                    confidenceThreshold = currentProfile.confidenceThreshold.toInt(),
                    maxSpreadPips = maxSpread
                )
            }.onFailure { err ->
                errors += "${instrument.symbol}: ${err.localizedMessage ?: "Unavailable"}"
            }
        }

        if (newMap.isNotEmpty()) {
            _marketState.value = if (errors.isEmpty()) {
                MarketUiState.Ready(newMap)
            } else {
                MarketUiState.Error("Partial market feed warning: ${errors.first()}", newMap)
            }
            evaluateTrailingStopsOnOpenTrades(newMap)
            val botRunning = forceAutoBotActive || (profile.value.autoTradingEnabled && !profile.value.emergencyStopped)
            if (botRunning) {
                val best = newMap.values.maxByOrNull { max(it.buyScore, it.sellScore) }
                val bestScore = best?.let { max(it.buyScore, it.sellScore) } ?: 0
                appendLog(
                    eventType = "SCAN",
                    instrument = best?.instrument?.symbol ?: "ALL",
                    severity = "INFO",
                    message = "Bot scanned ${newMap.size} pairs • Top confluence: ${best?.instrument?.symbol ?: "--"} ($bestScore/100, ${best?.signalStrength?.label ?: "WAIT"})"
                )
                evaluateAutoBotExecution(newMap, forceAutoBot = true)
            }
        } else {
            _marketState.value = MarketUiState.Error(
                errors.firstOrNull() ?: "Unable to connect to live market feeds."
            )
        }

        // Refresh Cloud Run bridge health if configured
        val cloudUrl = currentProfile.cloudEngineUrl
        _bridgeStatus.value = cloudClient.verifyBridgeHealth(cloudUrl)
        _nextScanAtMs.value = System.currentTimeMillis() + 25_000L
    }

    private suspend fun evaluateAutoBotExecution(
        snapshots: Map<Instrument, MultiTimeframeSnapshot>,
        forceAutoBot: Boolean = false
    ) {
        val prof = profile.value
        if (!forceAutoBot && (!prof.autoTradingEnabled || prof.emergencyStopped)) return
        val recentCutoff = System.currentTimeMillis() - 15 * 60_000L

        for ((_, snap) in snapshots) {
            val candidate = snap.generatedSignalCandidate ?: continue
            val alreadyTracked = signals.value.any { sig ->
                sig.instrument == candidate.instrument.symbol &&
                    sig.direction == candidate.direction.name &&
                    !sig.isTerminal() &&
                    (sig.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= recentCutoff
            }
            if (alreadyTracked) continue

            val record = TradingSignalRecord(
                userId = effectiveUserId,
                instrument = candidate.instrument.symbol,
                direction = candidate.direction.name,
                entryPrice = candidate.entryPrice,
                entryZoneLow = candidate.entryZoneLow,
                entryZoneHigh = candidate.entryZoneHigh,
                stopLoss = candidate.stopLoss,
                takeProfit1 = candidate.takeProfit1,
                takeProfit2 = candidate.takeProfit2,
                takeProfit3 = candidate.takeProfit3,
                riskRewardRatio = candidate.riskRewardRatio,
                confidenceScore = candidate.confidenceScore.toLong(),
                h4Trend = candidate.h4Trend,
                d1Trend = candidate.d1Trend,
                h1Trend = candidate.h1Trend,
                m15Confirmation = candidate.m15Confirmation,
                indicatorAgreement = candidate.indicatorAgreement,
                structureExplanation = candidate.structureExplanation,
                executionMode = "AUTO_CLOUD",
                accountMode = "LIVE_MARKET",
                status = "ACTIVE",
                pnlUsd = 0.0,
                timeframePrimary = candidate.primaryTimeframe.code
            )

            if (isCloudSignedIn && repository != null) {
                repository.publishSignal(record).onSuccess { sigId ->
                    appendLog(
                        eventType = "SIGNAL",
                        instrument = candidate.instrument.symbol,
                        severity = "INFO",
                        message = "Auto Bot detected ${candidate.direction.name} (${candidate.confidenceScore}/100)"
                    )
                    maybeExecuteCloudAutoOrder(record.copy(id = sigId))
                }
            } else {
                val sigId = guestStore.publishSignal(record)
                appendLog(
                    eventType = "SIGNAL",
                    instrument = candidate.instrument.symbol,
                    severity = "INFO",
                    message = "Auto Bot detected ${candidate.direction.name} (${candidate.confidenceScore}/100)"
                )
                maybeExecuteCloudAutoOrder(record.copy(id = sigId))
            }
        }
    }

    private suspend fun evaluateTrailingStopsOnOpenTrades(snapshots: Map<Instrument, MultiTimeframeSnapshot>) {
        val openTrades = trades.value.filter { it.outcome == "OPEN" }
        if (openTrades.isEmpty()) return
        val configs = instrumentConfigs.value
        val activeBroker = brokers.value.firstOrNull { it.autoTradeActive }

        for (trade in openTrades) {
            val inst = Instrument.fromSymbol(trade.instrument)
            val snap = snapshots[inst] ?: continue
            val cfg = configs[inst] ?: continue
            val eval = TrailingStopEngine.evaluate(
                trade = trade,
                quote = snap.quote,
                config = cfg,
                minStopDistancePts = activeBroker?.minStopDistancePts ?: 0.0
            ) ?: continue

            if (isCloudSignedIn && repository != null) {
                repository.updateOpenTradeStopLoss(trade.id, eval.newStopLoss, eval.reason)
                repository.appendExecutionLog(
                    eventType = "TRAILING_SL",
                    instrument = inst.symbol,
                    severity = "INFO",
                    message = "${eval.reason} -> SL updated to ${inst.formatPrice(eval.newStopLoss)}"
                )
            } else {
                guestStore.updateOpenTradeStopLoss(trade.id, eval.newStopLoss, eval.reason)
                guestStore.appendExecutionLog(
                    eventType = "TRAILING_SL",
                    instrument = inst.symbol,
                    severity = "INFO",
                    message = "${eval.reason} -> SL updated to ${inst.formatPrice(eval.newStopLoss)}"
                )
            }
        }
    }

    fun requestGeminiInsight(snapshot: MultiTimeframeSnapshot) {
        viewModelScope.launch {
            _aiState.value = AiInsightState.Loading
            geminiAdvisor.analyzeSnapshot(snapshot)
                .onSuccess { _aiState.value = AiInsightState.Success(it) }
                .onFailure { err -> _aiState.value = AiInsightState.Error(err.localizedMessage ?: "AI insight failed") }
        }
    }

    fun publishCurrentSignal(candidate: GeneratedSignalCandidate) {
        viewModelScope.launch {
            val record = TradingSignalRecord(
                userId = effectiveUserId,
                instrument = candidate.instrument.symbol,
                direction = candidate.direction.name,
                entryPrice = candidate.entryPrice,
                entryZoneLow = candidate.entryZoneLow,
                entryZoneHigh = candidate.entryZoneHigh,
                stopLoss = candidate.stopLoss,
                takeProfit1 = candidate.takeProfit1,
                takeProfit2 = candidate.takeProfit2,
                takeProfit3 = candidate.takeProfit3,
                riskRewardRatio = candidate.riskRewardRatio,
                confidenceScore = candidate.confidenceScore.toLong(),
                h4Trend = candidate.h4Trend,
                d1Trend = candidate.d1Trend,
                h1Trend = candidate.h1Trend,
                m15Confirmation = candidate.m15Confirmation,
                indicatorAgreement = candidate.indicatorAgreement,
                structureExplanation = candidate.structureExplanation,
                executionMode = if (profile.value.autoTradingEnabled && !profile.value.emergencyStopped) "AUTO_CLOUD" else "MANUAL",
                accountMode = "LIVE_MARKET",
                status = "ACTIVE",
                pnlUsd = 0.0,
                timeframePrimary = candidate.primaryTimeframe.code
            )
            if (isCloudSignedIn && repository != null) {
                repository.publishSignal(record)
                    .onSuccess { sigId ->
                        repository.appendExecutionLog(
                            eventType = "SIGNAL",
                            instrument = candidate.instrument.symbol,
                            severity = "INFO",
                            message = "Published ${candidate.direction.name} signal (${candidate.confidenceScore}/100)"
                        )
                        _actionBanner.value = "Signal published & tracked (${candidate.instrument.symbol})"
                        maybeExecuteCloudAutoOrder(record.copy(id = sigId))
                    }
                    .onFailure { e ->
                        _actionBanner.value = "Failed to publish signal: ${e.localizedMessage}"
                    }
            } else {
                val sigId = guestStore.publishSignal(record)
                guestStore.appendExecutionLog(
                    eventType = "SIGNAL",
                    instrument = candidate.instrument.symbol,
                    severity = "INFO",
                    message = "Published ${candidate.direction.name} signal (${candidate.confidenceScore}/100)"
                )
                _actionBanner.value = "Signal published locally (${candidate.instrument.symbol})"
                maybeExecuteCloudAutoOrder(record.copy(id = sigId))
            }
        }
    }

    private suspend fun appendLog(eventType: String, instrument: String, severity: String, message: String) {
        if (isCloudSignedIn && repository != null) {
            repository.appendExecutionLog(eventType, instrument, severity, message)
        } else {
            guestStore.appendExecutionLog(eventType, instrument, severity, message)
        }
    }

    private suspend fun maybeExecuteCloudAutoOrder(signal: TradingSignalRecord) {
        val prof = profile.value
        if (!prof.autoTradingEnabled || prof.emergencyStopped) return

        val inst = Instrument.fromSymbol(signal.instrument)
        val instCfg = instrumentConfigs.value[inst] ?: InstrumentTrailingConfig.defaultsFor(inst, effectiveUserId)
        val activeBroker = brokers.value.firstOrNull { it.autoTradeActive }
            ?: run {
                appendLog(
                    eventType = "RISK_GUARD",
                    instrument = signal.instrument,
                    severity = "WARNING",
                    message = "Auto-trade skipped: no active MT4/MT5 broker linked."
                )
                return
            }

        // Risk Guards: duplicate order check, max open trades, max daily trades, max daily loss
        val openTrades = trades.value.filter { it.outcome == "OPEN" }
        if (openTrades.any { it.instrument == signal.instrument && it.direction == signal.direction }) {
            appendLog("RISK_GUARD", signal.instrument, "WARNING", "Blocked duplicate ${signal.direction} position")
            return
        }
        if (openTrades.size >= prof.maxOpenTrades) {
            appendLog("RISK_GUARD", signal.instrument, "WARNING", "Max open trades (${prof.maxOpenTrades}) reached")
            return
        }

        val dayAgo = System.currentTimeMillis() - 86_400_000L
        val todaysTrades = trades.value.filter { (it.createdAt?.toDate()?.time ?: 0L) >= dayAgo }
        if (todaysTrades.size >= prof.maxDailyTrades) {
            appendLog("RISK_GUARD", signal.instrument, "WARNING", "Daily trade limit (${prof.maxDailyTrades}) reached")
            return
        }
        val todaysLoss = todaysTrades.filter { it.pnlUsd < 0 }.sumOf { abs(it.pnlUsd) }
        if (todaysLoss >= prof.maxDailyLossUsd) {
            appendLog("RISK_GUARD", signal.instrument, "CRITICAL", "Daily loss limit ($${prof.maxDailyLossUsd}) reached")
            return
        }

        val bridgeEndpoint = activeBroker.bridgeEndpoint.ifBlank { prof.cloudEngineUrl }
        cloudClient.dispatchAutoTradeOrder(bridgeEndpoint, activeBroker, signal, prof, instCfg)
            .onSuccess { orderId ->
                val newTrade = TradeRecord(
                    userId = effectiveUserId,
                    signalId = signal.id,
                    instrument = signal.instrument,
                    direction = signal.direction,
                    executionMode = "AUTO_CLOUD",
                    accountMode = if (activeBroker.accountMode == "LIVE") "REAL" else "DEMO",
                    brokerName = activeBroker.brokerName,
                    lotSize = if (prof.lotMode == "FIXED") instCfg.defaultLotSize else prof.fixedLotSize,
                    entryPrice = signal.entryPrice,
                    exitPrice = 0.0,
                    stopLoss = signal.stopLoss,
                    takeProfit = signal.takeProfit2,
                    pnlUsd = 0.0,
                    riskRewardAchieved = 0.0,
                    outcome = "OPEN",
                    timeframe = signal.timeframePrimary,
                    executionNote = "Cloud Order $orderId"
                )
                if (isCloudSignedIn && repository != null) {
                    repository.recordTrade(newTrade)
                } else {
                    guestStore.recordTrade(newTrade)
                }
                appendLog("AUTO_ORDER", signal.instrument, "INFO", "Cloud order $orderId executed on ${activeBroker.brokerName}")
            }
            .onFailure { err ->
                appendLog(
                    "BRIDGE_STATUS",
                    signal.instrument,
                    "WARNING",
                    err.localizedMessage ?: "Cloud bridge unavailable for auto-execution"
                )
            }
    }

    fun updateSignalStatus(signalId: String, newStatus: String, pnlUsd: Double) {
        viewModelScope.launch {
            if (isCloudSignedIn && repository != null) {
                repository.updateSignalStatus(signalId, newStatus, pnlUsd)
                    .onSuccess { _actionBanner.value = "Signal status updated to $newStatus" }
                    .onFailure { e -> _actionBanner.value = "Update blocked: ${e.localizedMessage}" }
            } else {
                guestStore.updateSignalStatus(signalId, newStatus, pnlUsd)
                _actionBanner.value = "Signal status updated to $newStatus"
            }
        }
    }

    fun recordManualTrade(
        instrument: Instrument,
        direction: String,
        accountMode: String,
        lotSize: Double,
        entryPrice: Double,
        exitPrice: Double,
        stopLoss: Double,
        takeProfit: Double,
        outcome: String,
        timeframe: Timeframe,
        note: String
    ) {
        viewModelScope.launch {
            val slDist = abs(entryPrice - stopLoss).coerceAtLeast(instrument.pipSize)
            val pnlMultiplier = if (direction == "BUY") (exitPrice - entryPrice) else (entryPrice - exitPrice)
            val computedPnl = if (outcome == "OPEN") 0.0 else pnlMultiplier * lotSize * instrument.contractSize
            val rr = if (outcome == "OPEN") 0.0 else pnlMultiplier / slDist

            val trade = TradeRecord(
                userId = effectiveUserId,
                signalId = "",
                instrument = instrument.symbol,
                direction = direction,
                executionMode = "MANUAL",
                accountMode = accountMode,
                brokerName = "Manual Journal",
                lotSize = lotSize,
                entryPrice = entryPrice,
                exitPrice = if (outcome == "OPEN") 0.0 else exitPrice,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                pnlUsd = computedPnl,
                riskRewardAchieved = rr,
                outcome = outcome,
                timeframe = timeframe.code,
                executionNote = note.ifBlank { "Recorded in Sniper AI Mobile" }
            )
            if (isCloudSignedIn && repository != null) {
                repository.recordTrade(trade)
                    .onSuccess { _actionBanner.value = "Trade logged ($accountMode • $outcome)" }
                    .onFailure { e -> _actionBanner.value = "Failed to log trade: ${e.localizedMessage}" }
            } else {
                guestStore.recordTrade(trade)
                _actionBanner.value = "Trade logged locally ($accountMode • $outcome)"
            }
        }
    }

    fun finalizeOpenTrade(trade: TradeRecord, exitPrice: Double, outcome: String) {
        viewModelScope.launch {
            val inst = Instrument.fromSymbol(trade.instrument)
            val slDist = abs(trade.entryPrice - trade.stopLoss).coerceAtLeast(inst.pipSize)
            val diff = if (trade.direction == "BUY") (exitPrice - trade.entryPrice) else (trade.entryPrice - exitPrice)
            val pnl = diff * trade.lotSize * inst.contractSize
            val rr = diff / slDist
            val note = "Closed at ${inst.formatPrice(exitPrice)}"
            if (isCloudSignedIn && repository != null) {
                repository.finalizeOpenTrade(
                    tradeId = trade.id,
                    exitPrice = exitPrice,
                    pnlUsd = pnl,
                    riskRewardAchieved = rr,
                    outcome = outcome,
                    note = note
                ).onSuccess {
                    _actionBanner.value = "Trade closed as $outcome ($${String.format("%.2f", pnl)})"
                }.onFailure { e ->
                    _actionBanner.value = "Close failed: ${e.localizedMessage}"
                }
            } else {
                guestStore.finalizeOpenTrade(trade.id, exitPrice, pnl, rr, outcome, note)
                _actionBanner.value = "Trade closed as $outcome ($${String.format("%.2f", pnl)})"
            }
        }
    }

    fun executeQuickScalpTrade(
        instrument: Instrument,
        direction: String
    ) {
        viewModelScope.launch {
            val snapshots = when (val cur = _marketState.value) {
                is MarketUiState.Ready -> cur.snapshots
                is MarketUiState.Error -> cur.partialSnapshots
                else -> emptyMap()
            }
            val quote = snapshots[instrument]?.quote
            val currentPrice = quote?.lastPrice ?: when (instrument) {
                Instrument.XAU_USD -> 2715.40
                Instrument.BTC_USD -> 96500.00
                Instrument.GBP_USD -> 1.2580
                Instrument.EUR_USD -> 1.0450
                Instrument.USD_JPY -> 155.00
            }

            // Tight scalping risk management tailored to instrument pip volatility
            val scalpPips = when (instrument) {
                Instrument.XAU_USD -> 20.0   // 20 pips ($2.00) Gold scalp SL
                Instrument.BTC_USD -> 200.0  // $200 BTC scalp SL
                Instrument.GBP_USD -> 15.0   // 15 pips FX
                Instrument.EUR_USD -> 12.0   // 12 pips FX
                Instrument.USD_JPY -> 15.0   // 15 pips FX
            }
            val slDistance = scalpPips * instrument.pipSize
            val tpDistance = slDistance * 2.0 // 1:2 R:R quick scalp target

            val isBuy = direction.equals("BUY", ignoreCase = true)
            val entryPrice = currentPrice
            val stopLoss = if (isBuy) entryPrice - slDistance else entryPrice + slDistance
            val takeProfit = if (isBuy) entryPrice + tpDistance else entryPrice - tpDistance

            val scalpAction = if (isBuy) "BUY NOW" else "SELL NOW"
            val scalpType = if (isBuy) "Long Scalp" else "Short Scalp"

            val trade = TradeRecord(
                userId = effectiveUserId,
                signalId = "scalp_${System.currentTimeMillis()}",
                instrument = instrument.symbol,
                direction = if (isBuy) "BUY" else "SELL",
                executionMode = "SCALP_FAST",
                accountMode = "LIVE_MARKET",
                brokerName = "Sniper Scalp Engine",
                lotSize = 0.10,
                entryPrice = entryPrice,
                exitPrice = 0.0,
                stopLoss = stopLoss,
                takeProfit = takeProfit,
                pnlUsd = 0.0,
                riskRewardAchieved = 0.0,
                outcome = "OPEN",
                timeframe = "M1",
                executionNote = "⚡ $scalpType $scalpAction: Track market first movement impulse"
            )

            if (isCloudSignedIn && repository != null) {
                repository.recordTrade(trade)
                repository.appendExecutionLog(
                    eventType = "SCALP",
                    instrument = instrument.symbol,
                    severity = "INFO",
                    message = "⚡ $scalpType $scalpAction executed @ ${instrument.formatPrice(entryPrice)} (SL ${instrument.formatPrice(stopLoss)} • TP ${instrument.formatPrice(takeProfit)})"
                )
            } else {
                guestStore.recordTrade(trade)
                guestStore.appendExecutionLog(
                    eventType = "SCALP",
                    instrument = instrument.symbol,
                    severity = "INFO",
                    message = "⚡ $scalpType $scalpAction executed @ ${instrument.formatPrice(entryPrice)} (SL ${instrument.formatPrice(stopLoss)} • TP ${instrument.formatPrice(takeProfit)})"
                )
            }
            _actionBanner.value = "⚡ $scalpType $scalpAction logged! Tracking first movement on ${instrument.symbol}"
        }
    }

    fun setOptionsAccountMode(mode: String) {
        val clean = if (mode.equals("REAL", ignoreCase = true)) "REAL" else "DEMO"
        _optionsAccountMode.value = clean
        _actionBanner.value = "Switched to $clean Options Account"
    }

    fun resetDemoOptionsBalance() {
        _demoOptionsBalance.value = 10_000.0
        _actionBanner.value = "Demo Options Balance reset to $10,000.00"
    }

    fun placeOptionContract(
        instrument: Instrument,
        optionType: String,
        expirySeconds: Int,
        investmentUsd: Double,
        mode: String = _optionsAccountMode.value
    ) {
        viewModelScope.launch {
            val isReal = mode.equals("REAL", ignoreCase = true)
            val currentBal = if (isReal) _realOptionsBalance.value else _demoOptionsBalance.value
            if (currentBal < investmentUsd) {
                _actionBanner.value = "Insufficient $mode balance ($${String.format(java.util.Locale.US, "%.2f", currentBal)}) for $$investmentUsd option"
                return@launch
            }

            // Deduct investment upfront
            if (isReal) {
                _realOptionsBalance.value -= investmentUsd
            } else {
                _demoOptionsBalance.value -= investmentUsd
            }

            val snapshots = when (val cur = _marketState.value) {
                is MarketUiState.Ready -> cur.snapshots
                is MarketUiState.Error -> cur.partialSnapshots
                else -> emptyMap()
            }
            val quote = snapshots[instrument]?.quote
            val strikePrice = quote?.lastPrice ?: when (instrument) {
                Instrument.XAU_USD -> 2715.40
                Instrument.BTC_USD -> 96500.00
                Instrument.GBP_USD -> 1.2580
                Instrument.EUR_USD -> 1.0450
                Instrument.USD_JPY -> 155.00
            }

            val payoutPct = when (instrument) {
                Instrument.XAU_USD -> 88.0
                Instrument.BTC_USD -> 90.0
                Instrument.GBP_USD -> 86.0
                Instrument.EUR_USD -> 85.0
                Instrument.USD_JPY -> 87.0
            }

            val contract = OptionContract(
                instrument = instrument,
                optionType = optionType.uppercase(),
                mode = mode,
                strikePrice = strikePrice,
                expirySeconds = expirySeconds,
                investmentUsd = investmentUsd,
                payoutPercent = payoutPct,
                entryTimeMs = System.currentTimeMillis(),
                expiryTimeMs = System.currentTimeMillis() + expirySeconds * 1000L
            )

            _optionsContracts.value = listOf(contract) + _optionsContracts.value

            val logMsg = "⚡ $mode Options: Placed ${contract.optionType} on ${instrument.symbol} @ ${instrument.formatPrice(strikePrice)} (Expiry ${expirySeconds}s • Invest $$investmentUsd • Payout ${payoutPct}%)"
            if (isCloudSignedIn && repository != null) {
                repository.appendExecutionLog(
                    eventType = "OPTION_ORDER",
                    instrument = instrument.symbol,
                    severity = "INFO",
                    message = logMsg
                )
            } else {
                guestStore.appendExecutionLog(
                    eventType = "OPTION_ORDER",
                    instrument = instrument.symbol,
                    severity = "INFO",
                    message = logMsg
                )
            }
            _actionBanner.value = "$mode ${contract.optionType} Option Placed on ${instrument.symbol} ($$investmentUsd)"
        }
    }

    fun checkAndSettleOptions(nowMs: Long = System.currentTimeMillis()) {
        val active = _optionsContracts.value.filter { it.status == "ACTIVE" }
        if (active.isEmpty()) return

        val snapshots = when (val cur = _marketState.value) {
            is MarketUiState.Ready -> cur.snapshots
            is MarketUiState.Error -> cur.partialSnapshots
            else -> emptyMap()
        }

        val updated = _optionsContracts.value.map { contract ->
            if (contract.status == "ACTIVE" && nowMs >= contract.expiryTimeMs) {
                val quote = snapshots[contract.instrument]?.quote
                val exitPrice = quote?.lastPrice ?: contract.strikePrice

                val won = if (contract.optionType == "CALL") {
                    exitPrice > contract.strikePrice
                } else {
                    exitPrice < contract.strikePrice
                }
                val tie = exitPrice == contract.strikePrice

                val pnl: Double
                val finalStatus: String
                if (won) {
                    finalStatus = "EXPIRED_WIN"
                    val profit = contract.investmentUsd * (contract.payoutPercent / 100.0)
                    pnl = profit
                    val totalReturn = contract.investmentUsd + profit
                    if (contract.mode == "REAL") {
                        _realOptionsBalance.value += totalReturn
                    } else {
                        _demoOptionsBalance.value += totalReturn
                    }
                } else if (tie) {
                    finalStatus = "EXPIRED_TIE"
                    pnl = 0.0
                    if (contract.mode == "REAL") {
                        _realOptionsBalance.value += contract.investmentUsd
                    } else {
                        _demoOptionsBalance.value += contract.investmentUsd
                    }
                } else {
                    finalStatus = "EXPIRED_LOSS"
                    pnl = -contract.investmentUsd
                }

                // Log outcome to trade history record
                val tradeRecord = TradeRecord(
                    userId = effectiveUserId,
                    signalId = contract.id,
                    instrument = contract.instrument.symbol,
                    direction = contract.optionType,
                    executionMode = "OPTIONS_${contract.optionType}",
                    accountMode = contract.mode,
                    brokerName = "Sniper Options Desk",
                    lotSize = contract.investmentUsd / 1000.0,
                    entryPrice = contract.strikePrice,
                    exitPrice = exitPrice,
                    stopLoss = contract.strikePrice,
                    takeProfit = contract.strikePrice,
                    pnlUsd = pnl,
                    riskRewardAchieved = if (won) contract.payoutPercent / 100.0 else -1.0,
                    outcome = if (won) "WIN" else if (tie) "BREAKEVEN" else "LOSS",
                    timeframe = "${contract.expirySeconds}s",
                    executionNote = "Options ${contract.mode} ${contract.optionType}: Strike ${contract.instrument.formatPrice(contract.strikePrice)} -> Exit ${contract.instrument.formatPrice(exitPrice)}"
                )
                if (isCloudSignedIn && repository != null) {
                    viewModelScope.launch { repository.recordTrade(tradeRecord) }
                } else {
                    guestStore.recordTrade(tradeRecord)
                }

                contract.copy(
                    status = finalStatus,
                    exitPrice = exitPrice,
                    pnlUsd = pnl
                )
            } else {
                contract
            }
        }
        _optionsContracts.value = updated
    }

    fun updateProfileSettings(updates: Map<String, Any>) {
        viewModelScope.launch {
            if (isCloudSignedIn && repository != null) {
                repository.updateProfileSettings(updates)
                    .onSuccess { _actionBanner.value = "Trading settings synchronized to cloud" }
                    .onFailure { e -> _actionBanner.value = "Save failed: ${e.localizedMessage}" }
            } else {
                guestStore.updateProfile(updates)
                _actionBanner.value = "Trading settings saved on device"
            }
        }
    }

    fun saveInstrumentTrailingConfig(config: InstrumentTrailingConfig) {
        viewModelScope.launch {
            if (isCloudSignedIn && repository != null) {
                repository.saveInstrumentTrailingConfig(config)
                    .onSuccess {
                        _actionBanner.value = "${config.instrument} trailing settings saved"
                        repository.appendExecutionLog(
                            eventType = "TRAILING_SL",
                            instrument = config.instrument,
                            severity = "INFO",
                            message = "Updated BE=${config.breakEvenEnabled}, ProfitLock=${config.profitLockEnabled}, Step=${config.stepTrailingEnabled}"
                        )
                    }
                    .onFailure { e -> _actionBanner.value = "Failed to save trailing config: ${e.localizedMessage}" }
            } else {
                guestStore.saveInstrumentTrailingConfig(config)
                guestStore.appendExecutionLog(
                    eventType = "TRAILING_SL",
                    instrument = config.instrument,
                    severity = "INFO",
                    message = "Updated BE=${config.breakEvenEnabled}, ProfitLock=${config.profitLockEnabled}, Step=${config.stepTrailingEnabled}"
                )
                _actionBanner.value = "${config.instrument} trailing settings saved"
            }
        }
    }

    fun emergencyStopAllTrading() {
        viewModelScope.launch {
            val stopUpdates = mapOf("autoTradingEnabled" to false, "emergencyStopped" to true)
            if (isCloudSignedIn && repository != null) {
                repository.updateProfileSettings(stopUpdates)
                brokers.value.forEach { broker ->
                    if (broker.autoTradeActive) {
                        repository.updateBrokerStatus(broker.id, broker.connectionStatus, false)
                    }
                }
            } else {
                guestStore.updateProfile(stopUpdates)
                brokers.value.forEach { broker ->
                    if (broker.autoTradeActive) {
                        guestStore.updateBrokerStatus(broker.id, broker.connectionStatus, false)
                    }
                }
            }
            cloudClient.dispatchEmergencyStop(profile.value.cloudEngineUrl)
            appendLog(
                eventType = "EMERGENCY_STOP",
                instrument = "ALL",
                severity = "CRITICAL",
                message = "EMERGENCY STOP ALL TRADING activated by user."
            )
            _actionBanner.value = "EMERGENCY STOP ACTIVE — All cloud auto-trading halted"
        }
    }

    fun resumeFromEmergencyStop() {
        viewModelScope.launch {
            if (isCloudSignedIn && repository != null) {
                repository.updateProfileSettings(mapOf("emergencyStopped" to false))
            } else {
                guestStore.updateProfile(mapOf("emergencyStopped" to false))
            }
            appendLog(
                eventType = "RISK_GUARD",
                instrument = "ALL",
                severity = "INFO",
                message = "Emergency lock cleared by user. Ready to arm auto-trading."
            )
            _actionBanner.value = "Emergency lock cleared"
        }
    }

    fun startAutoBot() {
        viewModelScope.launch {
            val currentBrokers = brokers.value
            if (currentBrokers.isEmpty()) {
                _actionBanner.value = "Connect your MT4/MT5 Server, ID & Password below first"
                appendLog(
                    eventType = "RISK_GUARD",
                    instrument = "ALL",
                    severity = "WARNING",
                    message = "Auto Bot start blocked: no MT4/MT5 broker account connected."
                )
                return@launch
            }
            val activeBroker = currentBrokers.firstOrNull { it.autoTradeActive } ?: currentBrokers.first().also { first ->
                val nextStatus = if (first.bridgeEndpoint.isNotBlank()) "CONNECTED" else first.connectionStatus
                if (isCloudSignedIn && repository != null) {
                    repository.updateBrokerStatus(first.id, nextStatus, true)
                } else {
                    guestStore.updateBrokerStatus(first.id, nextStatus, true)
                }
            }

            val updates = mapOf("autoTradingEnabled" to true, "emergencyStopped" to false)
            if (isCloudSignedIn && repository != null) {
                repository.updateProfileSettings(updates)
            } else {
                guestStore.updateProfile(updates)
            }

            appendLog(
                eventType = "SCAN",
                instrument = "ALL",
                severity = "INFO",
                message = "AUTO BOT STARTED on ${activeBroker.brokerName} (${activeBroker.platformType} • ${activeBroker.serverName} • ID ${activeBroker.accountLogin})"
            )
            _actionBanner.value = "AUTO BOT RUNNING — ${activeBroker.platformType} ${activeBroker.serverName}"
            scanAllMarketsInternal(forceAutoBotActive = true)
        }
    }

    fun stopAutoBot() {
        emergencyStopAllTrading()
    }

    fun connectBrokerAccount(
        brokerName: String,
        platformType: String,
        accountMode: String,
        serverName: String,
        accountLogin: String,
        rawSecretOrPassword: String,
        bridgeEndpoint: String,
        xauSymbol: String,
        btcSymbol: String,
        gbpSymbol: String,
        eurSymbol: String,
        jpySymbol: String
    ) {
        viewModelScope.launch {
            try {
                val cleanServer = serverName.trim()
                val cleanLogin = accountLogin.trim()
                if (cleanServer.isBlank() || cleanLogin.isBlank() || rawSecretOrPassword.isBlank()) {
                    _actionBanner.value = "Enter Broker Server, MT4/MT5 ID, and Password"
                    return@launch
                }

                val encrypted = CredentialCipher.encryptCredential(rawSecretOrPassword)
                val trimmedBridge = bridgeEndpoint.trim()
                val cleanBridge = cloudClient.validatePublicHttpsUrl(trimmedBridge) ?: ""
                if (trimmedBridge.isNotBlank() && cleanBridge.isBlank()) {
                    _actionBanner.value = "Bridge URL must be a public https:// address"
                }

                val status = if (cleanBridge.isNotBlank()) {
                    val health = cloudClient.verifyBridgeHealth(cleanBridge)
                    _bridgeStatus.value = health
                    if (isCloudSignedIn && repository != null) {
                        repository.updateProfileSettings(mapOf("cloudEngineUrl" to cleanBridge))
                    } else {
                        guestStore.updateProfile(mapOf("cloudEngineUrl" to cleanBridge))
                    }
                    if (health.isReachable) "CONNECTED" else "ERROR"
                } else {
                    "PENDING_BRIDGE"
                }

                val account = BrokerAccount(
                    userId = effectiveUserId,
                    brokerName = brokerName.trim().ifBlank { "Custom Broker" },
                    platformType = platformType,
                    accountMode = accountMode,
                    serverName = cleanServer,
                    accountLogin = cleanLogin,
                    encryptedCredential = encrypted,
                    connectionStatus = status,
                    autoTradeActive = true,
                    xauSymbol = xauSymbol.trim().ifBlank { "XAUUSD" },
                    btcSymbol = btcSymbol.trim().ifBlank { "BTCUSD" },
                    gbpSymbol = gbpSymbol.trim().ifBlank { "GBPUSD" },
                    eurSymbol = eurSymbol.trim().ifBlank { "EURUSD" },
                    jpySymbol = jpySymbol.trim().ifBlank { "USDJPY" },
                    bridgeEndpoint = cleanBridge
                )
                if (isCloudSignedIn && repository != null) {
                    repository.addBrokerAccount(account)
                        .onSuccess {
                            repository.appendExecutionLog(
                                eventType = "BRIDGE_STATUS",
                                instrument = "ALL",
                                severity = "INFO",
                                message = "Connected ${account.brokerName} ($platformType • $cleanServer • ID $cleanLogin) [$status]"
                            )
                            _actionBanner.value = "$platformType ID $cleanLogin linked on $cleanServer"
                        }
                        .onFailure { e -> _actionBanner.value = "Failed to save broker: ${e.localizedMessage}" }
                } else {
                    guestStore.addBroker(account)
                    guestStore.appendExecutionLog(
                        eventType = "BRIDGE_STATUS",
                        instrument = "ALL",
                        severity = "INFO",
                        message = "Connected ${account.brokerName} ($platformType • $cleanServer • ID $cleanLogin) [$status]"
                    )
                    _actionBanner.value = "$platformType ID $cleanLogin linked on $cleanServer"
                }
            } catch (e: Exception) {
                _actionBanner.value = e.localizedMessage ?: "Encryption failed"
            }
        }
    }

    fun toggleBrokerAutoTrade(broker: BrokerAccount) {
        viewModelScope.launch {
            val nextActive = !broker.autoTradeActive
            val nextStatus = if (nextActive && broker.bridgeEndpoint.isNotBlank()) "CONNECTED" else broker.connectionStatus
            if (isCloudSignedIn && repository != null) {
                repository.updateBrokerStatus(broker.id, nextStatus, nextActive)
            } else {
                guestStore.updateBrokerStatus(broker.id, nextStatus, nextActive)
            }
        }
    }

    fun disconnectBroker(brokerId: String) {
        viewModelScope.launch {
            if (isCloudSignedIn && repository != null) {
                repository.deleteBrokerAccount(brokerId)
                    .onSuccess { _actionBanner.value = "Broker account disconnected" }
            } else {
                guestStore.deleteBroker(brokerId)
                _actionBanner.value = "Broker account disconnected"
            }
        }
    }

    fun computeStats(accountModeFilter: String): TradingStatisticsSummary {
        val filteredTrades = trades.value.filter {
            it.accountMode == accountModeFilter && it.outcome in setOf("WIN", "LOSS", "BREAKEVEN")
        }
        val verifiedSignals = signals.value.filter {
            it.status in setOf("TP1_HIT", "TP2_HIT", "TP3_HIT", "STOP_LOSS_HIT")
        }

        val wins = filteredTrades.count { it.outcome == "WIN" }
        val losses = filteredTrades.count { it.outcome == "LOSS" }
        val total = filteredTrades.size
        val winRate = if (total > 0) (wins.toDouble() / total) * 100.0 else 0.0

        val grossProfit = filteredTrades.filter { it.pnlUsd > 0 }.sumOf { it.pnlUsd }
        val grossLoss = filteredTrades.filter { it.pnlUsd < 0 }.sumOf { abs(it.pnlUsd) }
        val profitFactor = if (grossLoss > 0.0) grossProfit / grossLoss else if (grossProfit > 0.0) 9.99 else 0.0
        val avgRr = if (total > 0) filteredTrades.map { it.riskRewardAchieved }.average() else 0.0

        var equity = 0.0
        var peak = 0.0
        var maxDd = 0.0
        filteredTrades.reversed().forEach { t ->
            equity += t.pnlUsd
            peak = max(peak, equity)
            maxDd = max(maxDd, peak - equity)
        }

        val now = System.currentTimeMillis()
        val daily = filteredTrades.filter { (it.createdAt?.toDate()?.time ?: 0L) >= now - 86_400_000L }.sumOf { it.pnlUsd }
        val weekly = filteredTrades.filter { (it.createdAt?.toDate()?.time ?: 0L) >= now - 7 * 86_400_000L }.sumOf { it.pnlUsd }
        val monthly = filteredTrades.filter { (it.createdAt?.toDate()?.time ?: 0L) >= now - 30L * 86_400_000L }.sumOf { it.pnlUsd }

        val manual = filteredTrades.filter { it.executionMode == "MANUAL" }
        val auto = filteredTrades.filter { it.executionMode == "AUTO_CLOUD" }

        return TradingStatisticsSummary(
            totalSignals = verifiedSignals.size,
            winningSignals = wins,
            losingSignals = losses,
            winRatePercent = winRate,
            profitFactor = profitFactor,
            avgRiskReward = avgRr,
            maxDrawdownUsd = maxDd,
            totalPnlUsd = filteredTrades.sumOf { it.pnlUsd },
            dailyPnlUsd = daily,
            weeklyPnlUsd = weekly,
            monthlyPnlUsd = monthly,
            manualWins = manual.count { it.outcome == "WIN" },
            manualTotal = manual.size,
            autoWins = auto.count { it.outcome == "WIN" },
            autoTotal = auto.size,
            pnlByInstrument = filteredTrades.groupBy { it.instrument }.mapValues { (_, list) -> list.sumOf { it.pnlUsd } },
            pnlByTimeframe = filteredTrades.groupBy { it.timeframe }.mapValues { (_, list) -> list.sumOf { it.pnlUsd } }
        )
    }

    private fun handleStreamError(streamName: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $streamName", rootError)
        _firestoreError.value = rootError.message ?: "Firestore stream error on $streamName"
    }

    private companion object {
        const val TAG = "SniperViewModel"
    }
}
