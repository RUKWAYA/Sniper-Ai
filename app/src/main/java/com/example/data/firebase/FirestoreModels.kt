package com.example.data.firebase

import androidx.annotation.Keep
import com.example.domain.model.Instrument
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Trader",
    val email: String? = null,
    val autoTradingEnabled: Boolean = false,
    val lotMode: String = "RISK_PERCENT",
    val fixedLotSize: Double = 0.05,
    val riskPercent: Double = 1.0,
    val maxOpenTrades: Long = 3L,
    val maxDailyLossUsd: Double = 500.0,
    val maxDailyTrades: Long = 10L,
    val maxAllowedSpreadPips: Double = 35.0,
    val breakEvenEnabled: Boolean = true,
    val trailingStopEnabled: Boolean = true,
    val partialTpEnabled: Boolean = true,
    val confidenceThreshold: Long = 85L,
    val emergencyStopped: Boolean = false,
    val cloudEngineUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "displayName" to displayName.ifBlank { "Trader" }.take(100),
            "email" to email?.take(150),
            "autoTradingEnabled" to autoTradingEnabled,
            "lotMode" to lotMode,
            "fixedLotSize" to fixedLotSize.coerceIn(0.01, 100.0),
            "riskPercent" to riskPercent.coerceIn(0.1, 10.0),
            "maxOpenTrades" to maxOpenTrades.coerceIn(1L, 20L),
            "maxDailyLossUsd" to maxDailyLossUsd.coerceIn(10.0, 100000.0),
            "maxDailyTrades" to maxDailyTrades.coerceIn(1L, 100L),
            "maxAllowedSpreadPips" to maxAllowedSpreadPips.coerceIn(0.5, 500.0),
            "breakEvenEnabled" to breakEvenEnabled,
            "trailingStopEnabled" to trailingStopEnabled,
            "partialTpEnabled" to partialTpEnabled,
            "confidenceThreshold" to confidenceThreshold.coerceIn(50L, 95L),
            "emergencyStopped" to emergencyStopped,
            "cloudEngineUrl" to cloudEngineUrl.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class InstrumentTrailingConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val instrument: String = "XAU/USD",
    val autoTrailingEnabled: Boolean = true,
    val breakEvenEnabled: Boolean = true,
    val breakEvenTriggerPips: Double = 25.0,
    val breakEvenOffsetPips: Double = 2.0,
    val profitLockEnabled: Boolean = true,
    val profitLockTriggerPips: Double = 45.0,
    val profitLockAmountPips: Double = 20.0,
    val stepTrailingEnabled: Boolean = true,
    val stepTrailingDistancePips: Double = 30.0,
    val stepTrailingStepPips: Double = 10.0,
    val maxSpreadPips: Double = 35.0,
    val defaultLotSize: Double = 0.05,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "instrument" to instrument,
        "autoTrailingEnabled" to autoTrailingEnabled,
        "breakEvenEnabled" to breakEvenEnabled,
        "breakEvenTriggerPips" to breakEvenTriggerPips.coerceIn(1.0, 50000.0),
        "breakEvenOffsetPips" to breakEvenOffsetPips.coerceIn(0.0, 5000.0),
        "profitLockEnabled" to profitLockEnabled,
        "profitLockTriggerPips" to profitLockTriggerPips.coerceIn(1.0, 50000.0),
        "profitLockAmountPips" to profitLockAmountPips.coerceIn(0.5, 50000.0),
        "stepTrailingEnabled" to stepTrailingEnabled,
        "stepTrailingDistancePips" to stepTrailingDistancePips.coerceIn(1.0, 50000.0),
        "stepTrailingStepPips" to stepTrailingStepPips.coerceIn(0.5, 10000.0),
        "maxSpreadPips" to maxSpreadPips.coerceIn(0.5, 1000.0),
        "defaultLotSize" to defaultLotSize.coerceIn(0.01, 100.0),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        fun defaultsFor(instrument: Instrument, uid: String = ""): InstrumentTrailingConfig = when (instrument) {
            Instrument.XAU_USD -> InstrumentTrailingConfig(
                id = instrument.docKey, userId = uid, instrument = instrument.symbol,
                autoTrailingEnabled = true, breakEvenEnabled = true,
                breakEvenTriggerPips = 25.0, breakEvenOffsetPips = 3.0,
                profitLockEnabled = true, profitLockTriggerPips = 50.0, profitLockAmountPips = 25.0,
                stepTrailingEnabled = true, stepTrailingDistancePips = 35.0, stepTrailingStepPips = 10.0,
                maxSpreadPips = 35.0, defaultLotSize = 0.05
            )
            Instrument.BTC_USD -> InstrumentTrailingConfig(
                id = instrument.docKey, userId = uid, instrument = instrument.symbol,
                autoTrailingEnabled = true, breakEvenEnabled = true,
                breakEvenTriggerPips = 250.0, breakEvenOffsetPips = 30.0,
                profitLockEnabled = true, profitLockTriggerPips = 500.0, profitLockAmountPips = 250.0,
                stepTrailingEnabled = true, stepTrailingDistancePips = 350.0, stepTrailingStepPips = 100.0,
                maxSpreadPips = 80.0, defaultLotSize = 0.02
            )
            Instrument.GBP_USD -> InstrumentTrailingConfig(
                id = instrument.docKey, userId = uid, instrument = instrument.symbol,
                autoTrailingEnabled = true, breakEvenEnabled = true,
                breakEvenTriggerPips = 15.0, breakEvenOffsetPips = 2.0,
                profitLockEnabled = true, profitLockTriggerPips = 30.0, profitLockAmountPips = 15.0,
                stepTrailingEnabled = true, stepTrailingDistancePips = 20.0, stepTrailingStepPips = 5.0,
                maxSpreadPips = 3.0, defaultLotSize = 0.10
            )
            Instrument.EUR_USD -> InstrumentTrailingConfig(
                id = instrument.docKey, userId = uid, instrument = instrument.symbol,
                autoTrailingEnabled = true, breakEvenEnabled = true,
                breakEvenTriggerPips = 12.0, breakEvenOffsetPips = 2.0,
                profitLockEnabled = true, profitLockTriggerPips = 25.0, profitLockAmountPips = 12.0,
                stepTrailingEnabled = true, stepTrailingDistancePips = 18.0, stepTrailingStepPips = 5.0,
                maxSpreadPips = 2.5, defaultLotSize = 0.10
            )
            Instrument.USD_JPY -> InstrumentTrailingConfig(
                id = instrument.docKey, userId = uid, instrument = instrument.symbol,
                autoTrailingEnabled = true, breakEvenEnabled = true,
                breakEvenTriggerPips = 15.0, breakEvenOffsetPips = 2.0,
                profitLockEnabled = true, profitLockTriggerPips = 30.0, profitLockAmountPips = 15.0,
                stepTrailingEnabled = true, stepTrailingDistancePips = 20.0, stepTrailingStepPips = 5.0,
                maxSpreadPips = 3.0, defaultLotSize = 0.10
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class BrokerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerName: String = "",
    val platformType: String = "MT5",
    val accountMode: String = "DEMO",
    val serverName: String = "",
    val accountLogin: String = "",
    val encryptedCredential: String = "",
    val connectionStatus: String = "PENDING_BRIDGE",
    val autoTradeActive: Boolean = false,
    val xauSymbol: String = "XAUUSD",
    val btcSymbol: String = "BTCUSD",
    val gbpSymbol: String = "GBPUSD",
    val eurSymbol: String = "EURUSD",
    val jpySymbol: String = "USDJPY",
    val minLot: Double = 0.01,
    val lotStep: Double = 0.01,
    val maxLot: Double = 100.0,
    val contractSizeXau: Double = 100.0,
    val minStopDistancePts: Double = 15.0,
    val bridgeEndpoint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "brokerName" to brokerName.take(60),
        "platformType" to platformType,
        "accountMode" to accountMode,
        "serverName" to serverName.take(120),
        "accountLogin" to accountLogin.take(60),
        "encryptedCredential" to encryptedCredential.take(1000),
        "connectionStatus" to connectionStatus,
        "autoTradeActive" to autoTradeActive,
        "xauSymbol" to xauSymbol.take(24),
        "btcSymbol" to btcSymbol.take(24),
        "gbpSymbol" to gbpSymbol.take(24),
        "eurSymbol" to eurSymbol.take(24),
        "jpySymbol" to jpySymbol.take(24),
        "minLot" to minLot.coerceIn(0.001, 10.0),
        "lotStep" to lotStep.coerceIn(0.001, 10.0),
        "maxLot" to maxLot.coerceIn(0.01, 1000.0),
        "contractSizeXau" to contractSizeXau.coerceIn(1.0, 1000.0),
        "minStopDistancePts" to minStopDistancePts.coerceIn(0.0, 5000.0),
        "bridgeEndpoint" to bridgeEndpoint.take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TradingSignalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val instrument: String = "XAU/USD",
    val direction: String = "BUY",
    val entryPrice: Double = 0.0,
    val entryZoneLow: Double = 0.0,
    val entryZoneHigh: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit1: Double = 0.0,
    val takeProfit2: Double = 0.0,
    val takeProfit3: Double = 0.0,
    val riskRewardRatio: Double = 2.0,
    val confidenceScore: Long = 85L,
    val h4Trend: String = "NEUTRAL",
    val d1Trend: String = "NEUTRAL",
    val h1Trend: String = "NEUTRAL",
    val m15Confirmation: String = "",
    val indicatorAgreement: String = "",
    val structureExplanation: String = "",
    val executionMode: String = "MANUAL",
    val accountMode: String = "LIVE_MARKET",
    val status: String = "ACTIVE",
    val pnlUsd: Double = 0.0,
    val timeframePrimary: String = "H1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isTerminal(): Boolean = status in setOf("TP3_HIT", "STOP_LOSS_HIT", "CANCELLED")

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "instrument" to instrument,
        "direction" to direction,
        "entryPrice" to entryPrice,
        "entryZoneLow" to entryZoneLow,
        "entryZoneHigh" to entryZoneHigh,
        "stopLoss" to stopLoss,
        "takeProfit1" to takeProfit1,
        "takeProfit2" to takeProfit2,
        "takeProfit3" to takeProfit3,
        "riskRewardRatio" to riskRewardRatio.coerceIn(0.1, 50.0),
        "confidenceScore" to confidenceScore.coerceIn(0L, 100L),
        "h4Trend" to h4Trend,
        "d1Trend" to d1Trend,
        "h1Trend" to h1Trend,
        "m15Confirmation" to m15Confirmation.ifBlank { "Closed candle confirmation" }.take(120),
        "indicatorAgreement" to indicatorAgreement.ifBlank { "Multi-indicator confluence" }.take(200),
        "structureExplanation" to structureExplanation.ifBlank { "Higher-timeframe structure alignment" }.take(1000),
        "executionMode" to executionMode,
        "accountMode" to accountMode,
        "status" to status,
        "pnlUsd" to pnlUsd,
        "timeframePrimary" to timeframePrimary.take(10),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class TradeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val signalId: String = "",
    val instrument: String = "XAU/USD",
    val direction: String = "BUY",
    val executionMode: String = "MANUAL",
    val accountMode: String = "DEMO",
    val brokerName: String = "Manual Journal",
    val lotSize: Double = 0.05,
    val entryPrice: Double = 0.0,
    val exitPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double = 0.0,
    val pnlUsd: Double = 0.0,
    val riskRewardAchieved: Double = 0.0,
    val outcome: String = "OPEN",
    val timeframe: String = "H1",
    val executionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "signalId" to signalId.take(128),
        "instrument" to instrument,
        "direction" to direction,
        "executionMode" to executionMode,
        "accountMode" to accountMode,
        "brokerName" to brokerName.ifBlank { "Manual" }.take(60),
        "lotSize" to lotSize.coerceIn(0.01, 1000.0),
        "entryPrice" to entryPrice,
        "exitPrice" to exitPrice.coerceAtLeast(0.0),
        "stopLoss" to stopLoss,
        "takeProfit" to takeProfit,
        "pnlUsd" to pnlUsd,
        "riskRewardAchieved" to riskRewardAchieved,
        "outcome" to outcome,
        "timeframe" to timeframe.take(10),
        "executionNote" to executionNote.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ExecutionLogRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = "SCAN",
    val instrument: String = "XAU/USD",
    val severity: String = "INFO",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "eventType" to eventType,
        "instrument" to instrument.ifBlank { "ALL" }.take(20),
        "severity" to severity,
        "message" to message.ifBlank { "Event recorded" }.take(500),
        "createdAt" to FieldValue.serverTimestamp()
    )
}
