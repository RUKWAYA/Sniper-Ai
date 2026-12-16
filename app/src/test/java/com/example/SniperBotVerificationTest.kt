package com.example

import com.example.data.broker.CloudExecutionClient
import com.example.data.firebase.InstrumentTrailingConfig
import com.example.data.firebase.TradeRecord
import com.example.domain.engine.StrategyAndScoringEngine
import com.example.domain.engine.TechnicalIndicatorsEngine
import com.example.domain.engine.TrailingStopEngine
import com.example.domain.model.*
import com.example.ui.components.calculateCandleCloseRemainingMs
import com.example.ui.components.calculateSignalWindowRemainingMs
import com.example.ui.components.formatCountdownMs
import com.example.ui.components.formatSignalTimestamp
import org.junit.Assert.*
import org.junit.Test

class SniperBotVerificationTest {

    private fun buildTrendCandles(
        count: Int = 240,
        startPrice: Double = 2600.0,
        step: Double = 0.65,
        pullbackEvery: Int = 12,
        engulfLastClosed: Boolean = true
    ): List<Candle> {
        val list = mutableListOf<Candle>()
        var price = startPrice
        val baseTs = 1_765_800_000_000L
        for (i in 0 until count) {
            val isPullback = i > 10 && i < count - 4 && (i % pullbackEvery == 0)
            val delta = if (isPullback) -step * 1.1 else step
            val open = price
            var close = open + delta
            var high = maxOf(open, close) + kotlin.math.abs(step) * 0.45
            var low = minOf(open, close) - kotlin.math.abs(step) * 0.35

            // Craft clean closed bullish engulfing on candles[count - 2] (last closed candle)
            if (engulfLastClosed && step > 0) {
                if (i == count - 3) {
                    close = open - step * 0.6
                    high = open + step * 0.2
                    low = close - step * 0.2
                } else if (i == count - 2) {
                    val prevOpen = list.last().open
                    close = prevOpen + kotlin.math.abs(step) * 1.8
                    high = close + kotlin.math.abs(step) * 0.2
                    low = open - kotlin.math.abs(step) * 0.2
                }
            }
            list += Candle(
                timestampMs = baseTs + i * 60_000L,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 1200.0 + i * 5.0
            )
            price = close
        }
        return list
    }

    @Test
    fun all16TechnicalIndicatorsComputeDeterministically() {
        val candles = buildTrendCandles(count = 240, startPrice = 2600.0, step = 0.7)
        val results = TechnicalIndicatorsEngine.calculateAll(candles, decimals = 2)

        assertEquals("Must calculate exactly 16 indicators", 16, results.size)
        val expectedNames = setOf(
            "EMA 9", "EMA 20", "EMA 50", "EMA 200",
            "SMA 10", "SMA 20", "SMA 50", "SMA 200",
            "RSI (14)", "MACD (12,26,9)", "Stochastic (14,3,3)",
            "ROC (12)", "CCI (20)", "Williams %R (14)", "ADX (14)", "Ichimoku (9,26,52)"
        )
        assertEquals(expectedNames, results.map { it.name }.toSet())
        results.forEach { ind ->
            assertFalse("${ind.name} currentValue NaN", ind.currentValue.isNaN())
            assertFalse("${ind.name} previousValue NaN", ind.previousValue.isNaN())
            assertTrue("${ind.name} formattedValue blank", ind.formattedValue.isNotBlank())
            assertTrue("${ind.name} formattedPrevValue blank", ind.formattedPrevValue.isNotBlank())
        }
        assertTrue("Uptrend should yield majority BUY indicators", results.count { it.action == TradeAction.BUY } >= 8)
    }

    @Test
    fun eightTimeframesGenerate128CalculationsAndStrongBuySignal() {
        val bullCandles = buildTrendCandles(count = 240, startPrice = 2600.0, step = 0.8)
        val lastClose = bullCandles.last().close
        val quote = MarketQuote(
            instrument = Instrument.XAU_USD,
            bid = lastClose,
            ask = lastClose + 0.30,
            lastPrice = lastClose,
            spreadPips = 3.0,
            changePercent24h = 1.45,
            sessionName = "London / NY",
            providerName = "TestFeed",
            timestampMs = System.currentTimeMillis()
        )

        val tfMap = Timeframe.entries.associateWith { tf ->
            StrategyAndScoringEngine.analyzeTimeframe(
                instrument = Instrument.XAU_USD,
                timeframe = tf,
                candles = bullCandles,
                quote = quote,
                maxSpreadPips = 35.0
            )
        }
        assertEquals(8, tfMap.size)
        assertEquals(128, tfMap.values.sumOf { it.indicators.size })

        val snapshot = StrategyAndScoringEngine.buildSnapshot(
            instrument = Instrument.XAU_USD,
            quote = quote,
            tfAnalyses = tfMap,
            confidenceThreshold = 85,
            maxSpreadPips = 35.0
        )
        assertTrue("BUY score (${snapshot.buyScore}) should outrank SELL score (${snapshot.sellScore})", snapshot.buyScore > snapshot.sellScore)
        assertNotNull("High confluence uptrend must generate signal candidate", snapshot.generatedSignalCandidate)
        val cand = snapshot.generatedSignalCandidate!!
        assertEquals(TradeAction.BUY, cand.direction)
        assertTrue(cand.stopLoss < cand.entryPrice)
        assertTrue(cand.takeProfit1 > cand.entryPrice)
        assertTrue(cand.takeProfit2 > cand.takeProfit1)
        assertTrue(cand.takeProfit3 > cand.takeProfit2)
        assertTrue(cand.detectedAtMs > 0L)
    }

    @Test
    fun higherTimeframeVetoBlocksLowerTimeframeCounterTrendOverride() {
        val bearCandles = buildTrendCandles(count = 240, startPrice = 2800.0, step = -0.9, engulfLastClosed = false)
        val bullCandles = buildTrendCandles(count = 240, startPrice = 2600.0, step = 0.8)
        val lastClose = bearCandles.last().close
        val quote = MarketQuote(
            instrument = Instrument.XAU_USD,
            bid = lastClose,
            ask = lastClose + 0.30,
            lastPrice = lastClose,
            spreadPips = 3.0,
            changePercent24h = -1.2,
            sessionName = "NY",
            providerName = "TestFeed",
            timestampMs = System.currentTimeMillis()
        )

        val tfMap = Timeframe.entries.associateWith { tf ->
            val src = if (tf == Timeframe.M1 || tf == Timeframe.M5) bullCandles else bearCandles
            StrategyAndScoringEngine.analyzeTimeframe(
                instrument = Instrument.XAU_USD,
                timeframe = tf,
                candles = src,
                quote = quote,
                maxSpreadPips = 35.0
            )
        }
        val snapshot = StrategyAndScoringEngine.buildSnapshot(
            instrument = Instrument.XAU_USD,
            quote = quote,
            tfAnalyses = tfMap,
            confidenceThreshold = 85,
            maxSpreadPips = 35.0
        )
        assertTrue("HTF bearish veto must cap BUY score <= 64 (was ${snapshot.buyScore})", snapshot.buyScore <= 64)
        assertNotEquals(SignalStrength.STRONG_BUY, snapshot.signalStrength)
    }

    @Test
    fun perInstrumentTrailingStopBreakEvenProfitLockAndStepTrailingWork() {
        // Test separate rules for XAU/USD and EUR/USD
        val xauConfig = InstrumentTrailingConfig.defaultsFor(Instrument.XAU_USD, "u1")
        val eurConfig = InstrumentTrailingConfig.defaultsFor(Instrument.EUR_USD, "u1")
        assertNotEquals(xauConfig.breakEvenTriggerPips, eurConfig.breakEvenTriggerPips, 0.01)

        // XAU/USD BUY trade at 2650.0, SL at 2640.0; price moves +45 pips (+4.50) -> 2654.50
        val xauTrade = TradeRecord(
            id = "t1",
            instrument = "XAU/USD",
            direction = "BUY",
            entryPrice = 2650.0,
            stopLoss = 2640.0,
            takeProfit = 2675.0,
            outcome = "OPEN"
        )
        val xauQuote = MarketQuote(Instrument.XAU_USD, 2654.50, 2654.80, 2654.50, 3.0, 0.5, "LDN", "Test", 1000L)
        val step1 = TrailingStopEngine.evaluate(xauTrade, xauQuote, xauConfig)
        assertNotNull("Expected break-even/profit-lock trigger", step1)
        assertTrue("New SL ${step1!!.newStopLoss} must be >= entry+offset", step1.newStopLoss >= 2650.2)

        // Price advances further to +120 pips (2662.00) -> Step trailing secures even higher SL
        val advancedTrade = xauTrade.copy(stopLoss = step1.newStopLoss)
        val xauQuoteHigher = xauQuote.copy(bid = 2662.00, ask = 2662.30, lastPrice = 2662.00)
        val step2 = TrailingStopEngine.evaluate(advancedTrade, xauQuoteHigher, xauConfig)
        assertNotNull("Expected step trailing stop update", step2)
        assertTrue("Step trailing must tighten SL (${step2!!.newStopLoss} > ${advancedTrade.stopLoss})", step2.newStopLoss > advancedTrade.stopLoss)

        // Pullback must NEVER widen stop loss
        val lockedTrade = advancedTrade.copy(stopLoss = step2.newStopLoss)
        val pullbackQuote = xauQuote.copy(bid = 2656.00, ask = 2656.30, lastPrice = 2656.00)
        val pullbackEval = TrailingStopEngine.evaluate(lockedTrade, pullbackQuote, xauConfig)
        assertNull("Trailing engine must never widen SL on pullback", pullbackEval)
    }

    @Test
    fun signalTimestampFormatterIncludesExactDateAndRelativeAge() {
        val now = 1_765_880_000_000L
        val fiveMinAgo = now - 5 * 60_000L
        val formatted = formatSignalTimestamp(fiveMinAgo, nowMs = now)
        assertTrue("Should show relative age (5m ago)", formatted.contains("(5m ago)"))
        assertTrue("Should include formatted time separator", formatted.contains("•"))
    }

    @Test
    fun cloudExecutionClientBlocksUnsafeBridgeUrls() {
        val client = CloudExecutionClient()
        assertNull(client.validatePublicHttpsUrl("http://insecure.example.com"))
        assertNull(client.validatePublicHttpsUrl("https://localhost:8080"))
        assertNull(client.validatePublicHttpsUrl("https://127.0.0.1/api"))
        assertNull(client.validatePublicHttpsUrl("https://169.254.169.254/latest"))
        assertEquals(
            "https://sniper-mt5-bridge.run.app",
            client.validatePublicHttpsUrl("https://sniper-mt5-bridge.run.app")
        )
    }

    @Test
    fun countdownTimersFormatAndTrackCandleCloseAndSignalWindow() {
        assertEquals("00:25", formatCountdownMs(25_000L))
        assertEquals("00:00", formatCountdownMs(-5_000L))
        assertEquals("01:05:09", formatCountdownMs((3600L + 5 * 60L + 9L) * 1000L))

        // 15-minute candle at minute 10:00 elapsed -> 05:00 remaining
        val m15Period = 15L * 60_000L
        val nowAt10Min = m15Period * 1000L + 10L * 60_000L
        val m15Remaining = calculateCandleCloseRemainingMs(Timeframe.M15, nowAt10Min)
        assertEquals("05:00", formatCountdownMs(m15Remaining))

        // Signal published 12 minutes ago on a 60m validity window -> 48:00 remaining
        val publishedAt = nowAt10Min - 12L * 60_000L
        val windowRemaining = calculateSignalWindowRemainingMs(publishedAt, nowMs = nowAt10Min, windowMinutes = 60)
        assertEquals("48:00", formatCountdownMs(windowRemaining))

        // Expired signal clamps to 00:00
        val expiredRemaining = calculateSignalWindowRemainingMs(nowAt10Min - 90L * 60_000L, nowMs = nowAt10Min, windowMinutes = 60)
        assertEquals("00:00", formatCountdownMs(expiredRemaining))
    }
}
