package com.example.domain.model

import java.util.Locale

enum class Instrument(
    val symbol: String,
    val displayName: String,
    val pipSize: Double,
    val decimals: Int,
    val contractSize: Double,
    val docKey: String
) {
    XAU_USD("XAU/USD", "Gold Spot", 0.1, 2, 100.0, "XAU_USD"),
    BTC_USD("BTC/USD", "Bitcoin", 1.0, 2, 1.0, "BTC_USD"),
    GBP_USD("GBP/USD", "GBP / USD", 0.0001, 5, 100000.0, "GBP_USD"),
    EUR_USD("EUR/USD", "EUR / USD", 0.0001, 5, 100000.0, "EUR_USD"),
    USD_JPY("USD/JPY", "USD / JPY", 0.01, 3, 100000.0, "USD_JPY");

    fun formatPrice(price: Double): String =
        String.format(Locale.US, "%.${decimals}f", price)

    companion object {
        fun fromSymbol(raw: String): Instrument =
            entries.firstOrNull { it.symbol.equals(raw, ignoreCase = true) || it.docKey == raw }
                ?: XAU_USD
    }
}

enum class Timeframe(
    val code: String,
    val label: String,
    val roleDescription: String,
    val weight: Double,
    val minutes: Int
) {
    M1("M1", "1 Min", "Optional execution refinement", 0.03, 1),
    M5("M5", "5 Min", "Precise entry timing", 0.05, 5),
    M15("M15", "15 Min", "Entry confirmation", 0.10, 15),
    M30("M30", "30 Min", "Entry preparation", 0.10, 30),
    H1("H1", "1 Hour", "Trading setup confirmation", 0.15, 60),
    H4("H4", "4 Hour", "Strong trend & market structure", 0.22, 240),
    D1("D1", "Daily", "Main trend confirmation", 0.20, 1440),
    W1("W1", "Weekly", "Major market direction", 0.15, 10080)
}

fun Instrument.tradingViewSymbol(): String = when (this) {
    Instrument.XAU_USD -> "OANDA:XAUUSD"
    Instrument.BTC_USD -> "BINANCE:BTCUSDT"
    Instrument.GBP_USD -> "FX:GBPUSD"
    Instrument.EUR_USD -> "FX:EURUSD"
    Instrument.USD_JPY -> "FX:USDJPY"
}

fun Timeframe.tradingViewInterval(): String = when (this) {
    Timeframe.M1 -> "1"
    Timeframe.M5 -> "5"
    Timeframe.M15 -> "15"
    Timeframe.M30 -> "30"
    Timeframe.H1 -> "60"
    Timeframe.H4 -> "240"
    Timeframe.D1 -> "D"
    Timeframe.W1 -> "W"
}

enum class TradeAction { BUY, SELL, NEUTRAL }
enum class MovementDirection { UP, DOWN, FLAT }
enum class SignalStrength(val label: String) {
    STRONG_BUY("STRONG BUY"),
    BUY("BUY"),
    WAIT("WAIT"),
    SELL("SELL"),
    STRONG_SELL("STRONG SELL")
}

data class Candle(
    val timestampMs: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class MarketQuote(
    val instrument: Instrument,
    val bid: Double,
    val ask: Double,
    val lastPrice: Double,
    val spreadPips: Double,
    val changePercent24h: Double,
    val sessionName: String,
    val providerName: String,
    val timestampMs: Long
)

data class IndicatorResult(
    val name: String,
    val category: String, // "Moving Averages" or "Oscillators & Trend"
    val currentValue: Double,
    val formattedValue: String,
    val previousValue: Double,
    val formattedPrevValue: String,
    val action: TradeAction,
    val movement: MovementDirection,
    val detail: String = ""
)

data class LayerAnalysisResult(
    val trendDirection: String, // BULLISH, BEARISH, SIDEWAYS
    val trendStrengthAdx: Double,
    val emaSmaAligned: Boolean,
    val marketStructureSummary: String,
    val bosDetected: Boolean,
    val chochDetected: Boolean,
    val liquiditySweep: Boolean,
    val supportZone: Double,
    val resistanceZone: Double,
    val momentumSummary: String,
    val divergenceDetected: String?,
    val entryConfirmed: Boolean,
    val entryNotes: String,
    val volatilityRegime: String,
    val isSafeToTrade: Boolean,
    val riskWarnings: List<String>
)

data class TimeframeAnalysis(
    val timeframe: Timeframe,
    val candles: List<Candle>,
    val indicators: List<IndicatorResult>,
    val buyCount: Int,
    val sellCount: Int,
    val neutralCount: Int,
    val overallAction: TradeAction,
    val layerAnalysis: LayerAnalysisResult
)

data class GeneratedSignalCandidate(
    val instrument: Instrument,
    val direction: TradeAction,
    val entryPrice: Double,
    val entryZoneLow: Double,
    val entryZoneHigh: Double,
    val stopLoss: Double,
    val takeProfit1: Double,
    val takeProfit2: Double,
    val takeProfit3: Double,
    val riskRewardRatio: Double,
    val confidenceScore: Int,
    val h4Trend: String,
    val d1Trend: String,
    val h1Trend: String,
    val m15Confirmation: String,
    val indicatorAgreement: String,
    val structureExplanation: String,
    val primaryTimeframe: Timeframe,
    val detectedAtMs: Long = System.currentTimeMillis()
)

data class MultiTimeframeSnapshot(
    val instrument: Instrument,
    val quote: MarketQuote,
    val timeframeAnalyses: Map<Timeframe, TimeframeAnalysis>,
    val buyScore: Int,
    val sellScore: Int,
    val signalStrength: SignalStrength,
    val generatedSignalCandidate: GeneratedSignalCandidate?,
    val lastScanTimestampMs: Long
)

data class GeminiMarketInsight(
    val biasSummary: String,
    val structureCatalyst: String,
    val riskCaution: String,
    val keyLevelsNote: String,
    val generatedAtMs: Long
)

data class OptionContract(
    val id: String = java.util.UUID.randomUUID().toString(),
    val instrument: Instrument,
    val optionType: String, // "CALL" or "PUT"
    val mode: String, // "REAL" or "DEMO"
    val strikePrice: Double,
    val expirySeconds: Int,
    val investmentUsd: Double,
    val payoutPercent: Double = 88.0,
    val entryTimeMs: Long = System.currentTimeMillis(),
    val expiryTimeMs: Long = System.currentTimeMillis() + expirySeconds * 1000L,
    val exitPrice: Double? = null,
    val status: String = "ACTIVE", // "ACTIVE", "EXPIRED_WIN", "EXPIRED_LOSS", "EXPIRED_TIE"
    val pnlUsd: Double = 0.0
) {
    fun isExpired(nowMs: Long): Boolean = nowMs >= expiryTimeMs
    fun remainingSeconds(nowMs: Long): Long = maxOf(0L, (expiryTimeMs - nowMs) / 1000L)
}
