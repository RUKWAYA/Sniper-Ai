package com.example.domain.engine

import com.example.domain.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 5-Layer Institutional Strategy & Weighted Scoring Engine.
 * Evaluates all 8 timeframes and produces independent BUY and SELL scores (0..100).
 */
object StrategyAndScoringEngine {

    fun analyzeTimeframe(
        instrument: Instrument,
        timeframe: Timeframe,
        candles: List<Candle>,
        quote: MarketQuote,
        maxSpreadPips: Double
    ): TimeframeAnalysis {
        val indicators = TechnicalIndicatorsEngine.calculateAll(candles, instrument.decimals)
        val buyCount = indicators.count { it.action == TradeAction.BUY }
        val sellCount = indicators.count { it.action == TradeAction.SELL }
        val neutralCount = indicators.count { it.action == TradeAction.NEUTRAL }

        val overallAction = when {
            buyCount >= sellCount + 3 -> TradeAction.BUY
            sellCount >= buyCount + 3 -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }

        val layerAnalysis = evaluateFiveLayers(
            instrument = instrument,
            candles = candles,
            indicators = indicators,
            quote = quote,
            maxSpreadPips = maxSpreadPips
        )

        return TimeframeAnalysis(
            timeframe = timeframe,
            candles = candles,
            indicators = indicators,
            buyCount = buyCount,
            sellCount = sellCount,
            neutralCount = neutralCount,
            overallAction = overallAction,
            layerAnalysis = layerAnalysis
        )
    }

    private fun evaluateFiveLayers(
        instrument: Instrument,
        candles: List<Candle>,
        indicators: List<IndicatorResult>,
        quote: MarketQuote,
        maxSpreadPips: Double
    ): LayerAnalysisResult {
        if (candles.size < 30 || indicators.isEmpty()) {
            return LayerAnalysisResult(
                trendDirection = "SIDEWAYS",
                trendStrengthAdx = 15.0,
                emaSmaAligned = false,
                marketStructureSummary = "Insufficient candle history for structure scan",
                bosDetected = false,
                chochDetected = false,
                liquiditySweep = false,
                supportZone = quote.lastPrice,
                resistanceZone = quote.lastPrice,
                momentumSummary = "Neutral",
                divergenceDetected = null,
                entryConfirmed = false,
                entryNotes = "Awaiting closed candle data",
                volatilityRegime = "UNKNOWN",
                isSafeToTrade = false,
                riskWarnings = listOf("Insufficient historical bars")
            )
        }

        val last = candles[candles.lastIndex - 1] // last CLOSED candle
        val prev = candles[candles.lastIndex - 2]
        val lookback = candles.dropLast(1).takeLast(min(40, candles.size - 1))

        // LAYER A: Trend Detection (Swing HH/HL, LH/LL + EMA/SMA Alignment + ADX)
        val midIdx = lookback.size / 2
        val firstHalfHigh = lookback.take(midIdx).maxOf { it.high }
        val secondHalfHigh = lookback.drop(midIdx).maxOf { it.high }
        val firstHalfLow = lookback.take(midIdx).minOf { it.low }
        val secondHalfLow = lookback.drop(midIdx).minOf { it.low }

        val higherHighsHigherLows = secondHalfHigh > firstHalfHigh && secondHalfLow >= firstHalfLow
        val lowerHighsLowerLows = secondHalfHigh <= firstHalfHigh && secondHalfLow < firstHalfLow

        val ema9 = indicators.firstOrNull { it.name == "EMA 9" }?.currentValue ?: last.close
        val ema20 = indicators.firstOrNull { it.name == "EMA 20" }?.currentValue ?: last.close
        val ema50 = indicators.firstOrNull { it.name == "EMA 50" }?.currentValue ?: last.close
        val sma50 = indicators.firstOrNull { it.name == "SMA 50" }?.currentValue ?: last.close
        val adx = indicators.firstOrNull { it.name == "ADX (14)" }?.currentValue ?: 20.0

        val bullEmaAligned = ema9 > ema20 && ema20 > ema50 && last.close > sma50
        val bearEmaAligned = ema9 < ema20 && ema20 < ema50 && last.close < sma50
        val emaSmaAligned = bullEmaAligned || bearEmaAligned

        val trendDirection = when {
            adx < 18.0 && !emaSmaAligned -> "SIDEWAYS"
            (higherHighsHigherLows || bullEmaAligned) && !bearEmaAligned -> "BULLISH"
            (lowerHighsLowerLows || bearEmaAligned) && !bullEmaAligned -> "BEARISH"
            else -> "SIDEWAYS"
        }

        // LAYER B: Momentum Confirmation (deduplicated oscillator signals + divergence)
        val rsi = indicators.firstOrNull { it.name == "RSI (14)" }
        val macd = indicators.firstOrNull { it.name == "MACD (12,26,9)" }
        val stoch = indicators.firstOrNull { it.name == "Stochastic (14,3,3)" }
        val roc = indicators.firstOrNull { it.name == "ROC (12)" }
        val cci = indicators.firstOrNull { it.name == "CCI (20)" }
        val wr = indicators.firstOrNull { it.name == "Williams %R (14)" }

        val rsiVal = rsi?.currentValue ?: 50.0
        val rsiPrev = rsi?.previousValue ?: 50.0

        // Divergence check: price makes new swing low while RSI makes higher low (or vice versa)
        val divergence = when {
            last.low <= firstHalfLow && rsiVal > rsiPrev && rsiVal < 45.0 ->
                "Bullish RSI divergence near demand"
            last.high >= firstHalfHigh && rsiVal < rsiPrev && rsiVal > 55.0 ->
                "Bearish RSI divergence near supply"
            else -> null
        }

        val momBull = listOfNotNull(rsi, macd, roc).count { it.action == TradeAction.BUY }
        val momBear = listOfNotNull(rsi, macd, roc).count { it.action == TradeAction.SELL }
        val oscExtremes = listOfNotNull(stoch, cci, wr)
        val momentumSummary = when {
            momBull >= 2 && rsiVal < 72.0 -> "Bullish momentum expanding"
            momBear >= 2 && rsiVal > 28.0 -> "Bearish momentum expanding"
            rsiVal >= 72.0 -> "Overbought (${rsi?.formattedValue}) — await pullback"
            rsiVal <= 28.0 -> "Oversold (${rsi?.formattedValue}) — await structure shift"
            oscExtremes.count { it.action == TradeAction.BUY } >= 2 -> "Short-term bullish impulse"
            oscExtremes.count { it.action == TradeAction.SELL } >= 2 -> "Short-term bearish impulse"
            else -> "Balanced / consolidating momentum"
        }

        // LAYER C: Market Structure (BOS, CHOCH, S/R, Liquidity Sweep, SMC Order Block, FVG, Fibonacci Golden Pocket)
        val recentSwingHigh = lookback.dropLast(2).maxOf { it.high }
        val recentSwingLow = lookback.dropLast(2).minOf { it.low }
        val bosBull = last.close > recentSwingHigh && prev.close <= recentSwingHigh
        val bosBear = last.close < recentSwingLow && prev.close >= recentSwingLow
        val chochBull = trendDirection == "BEARISH" && last.close > recentSwingHigh
        val chochBear = trendDirection == "BULLISH" && last.close < recentSwingLow

        val bodySize = abs(last.close - last.open).coerceAtLeast(instrument.pipSize * 0.1)
        val upperWick = last.high - max(last.open, last.close)
        val lowerWick = min(last.open, last.close) - last.low
        val bullSweep = last.low < recentSwingLow && last.close > recentSwingLow && lowerWick > bodySize * 1.4
        val bearSweep = last.high > recentSwingHigh && last.close < recentSwingHigh && upperWick > bodySize * 1.4

        // Fibonacci Retracement & SMC Buy / Sell Order Blocks
        val impulseHigh = lookback.maxOf { it.high }
        val impulseLow = lookback.minOf { it.low }
        val rangeSpan = (impulseHigh - impulseLow).coerceAtLeast(instrument.pipSize * 10.0)

        val fib618Bull = impulseHigh - rangeSpan * 0.618
        val fib786Bull = impulseHigh - rangeSpan * 0.786
        val fib618Bear = impulseLow + rangeSpan * 0.618
        val fib786Bear = impulseLow + rangeSpan * 0.786

        val atFibBuyRetracement = abs(last.close - fib618Bull) <= rangeSpan * 0.25 || abs(last.low - fib618Bull) <= rangeSpan * 0.25 ||
            abs(last.close - fib786Bull) <= rangeSpan * 0.25 || abs(last.low - fib786Bull) <= rangeSpan * 0.25
        val atFibSellRetracement = abs(last.close - fib618Bear) <= rangeSpan * 0.25 || abs(last.high - fib618Bear) <= rangeSpan * 0.25 ||
            abs(last.close - fib786Bear) <= rangeSpan * 0.25 || abs(last.high - fib786Bear) <= rangeSpan * 0.25

        val buyOrderBlock = lookback.takeLast(12).any { it.close < it.open } && last.close >= recentSwingLow
        val sellOrderBlock = lookback.takeLast(12).any { it.close > it.open } && last.close <= recentSwingHigh
        val fvgDetected = lookback.zipWithNext().any { (c1, c2) -> abs(c2.open - c1.close) >= instrument.pipSize * 3.0 }

        val smcBuyFibConfluence = atFibBuyRetracement && buyOrderBlock
        val smcSellFibConfluence = atFibSellRetracement && sellOrderBlock

        val structureParts = buildList {
            if (bosBull) add("Bullish BOS")
            if (bosBear) add("Bearish BOS")
            if (chochBull) add("Bullish CHOCH")
            if (chochBear) add("Bearish CHOCH")
            if (bullSweep) add("Sell-side liquidity sweep")
            if (bearSweep) add("Buy-side liquidity sweep")
            if (buyOrderBlock) add("SMC Buy Order Block (OB)")
            if (sellOrderBlock) add("SMC Sell Order Block (OB)")
            if (fvgDetected) add("Fair Value Gap (FVG)")
            if (atFibBuyRetracement || atFibSellRetracement) add("Fibonacci 0.618/0.786 Retracement")
            if (smcBuyFibConfluence) add("SMC Buy Order Block + Fib Retracement Confluence")
            if (smcSellFibConfluence) add("SMC Sell Order Block + Fib Retracement Confluence")
            if (isEmpty()) {
                add(
                    when (trendDirection) {
                        "BULLISH" -> "HH/HL Demand structure"
                        "BEARISH" -> "LH/LL Supply structure"
                        else -> "Range bound S/R"
                    }
                )
            }
        }

        // LAYER D: Closed-Candle Entry Confirmation with Fibonacci & SMC Buy/Sell Confluence
        val atr = TechnicalIndicatorsEngine.calculateAtr(candles, 14)
        val bullEngulf = last.close > last.open && prev.close < prev.open &&
            last.close > prev.open && (last.close - last.open) > atr * 0.35
        val bearEngulf = last.close < last.open && prev.close > prev.open &&
            last.close < prev.open && (last.open - last.close) > atr * 0.35
        val bullRejection = last.close > last.open && lowerWick > bodySize * 1.5 &&
            abs(last.low - recentSwingLow) <= atr * 1.2
        val bearRejection = last.close < last.open && upperWick > bodySize * 1.5 &&
            abs(last.high - recentSwingHigh) <= atr * 1.2

        val entryConfirmed = bullEngulf || bearEngulf || bullRejection || bearRejection || bosBull || bosBear || smcBuyFibConfluence || smcSellFibConfluence
        val entryNotes = when {
            smcBuyFibConfluence -> "SMC Buy Order Block + Fibonacci Golden Pocket confirmation entry"
            smcSellFibConfluence -> "SMC Sell Order Block + Fibonacci Golden Pocket confirmation entry"
            bullEngulf -> "Closed bullish engulfing confirmation"
            bearEngulf -> "Closed bearish engulfing confirmation"
            bullRejection -> "Demand zone rejection candle closed"
            bearRejection -> "Supply zone rejection candle closed"
            bosBull -> "Closed candle Break of Structure upward"
            bosBear -> "Closed candle Break of Structure downward"
            else -> "Waiting for closed-candle confirmation"
        }

        // LAYER E: Market Conditions & Safety Guards
        val avgAtr = TechnicalIndicatorsEngine.calculateAtr(candles.dropLast(5), 14).coerceAtLeast(1e-9)
        val atrRatio = atr / avgAtr
        val lastRange = last.high - last.low
        val riskWarnings = mutableListOf<String>()

        if (quote.spreadPips > maxSpreadPips) {
            riskWarnings += "Spread ${String.format("%.1f", quote.spreadPips)} exceeds limit ${String.format("%.1f", maxSpreadPips)}"
        }
        if (atrRatio > 2.3 || lastRange > atr * 2.8) {
            riskWarnings += "Sudden volatility spike detected (news/impulse guard)"
        }
        if (adx < 14.0 && atrRatio < 0.55) {
            riskWarnings += "Low-liquidity sideways chop"
        }

        val volatilityRegime = when {
            atrRatio > 1.8 -> "HIGH VOLATILITY"
            atrRatio < 0.6 -> "LOW VOLATILITY"
            adx >= 24.0 -> "STRONG DIRECTIONAL"
            else -> "NORMAL"
        }

        return LayerAnalysisResult(
            trendDirection = trendDirection,
            trendStrengthAdx = adx,
            emaSmaAligned = emaSmaAligned,
            marketStructureSummary = structureParts.joinToString(" • "),
            bosDetected = bosBull || bosBear,
            chochDetected = chochBull || chochBear,
            liquiditySweep = bullSweep || bearSweep,
            supportZone = recentSwingLow,
            resistanceZone = recentSwingHigh,
            momentumSummary = momentumSummary,
            divergenceDetected = divergence,
            entryConfirmed = entryConfirmed,
            entryNotes = entryNotes,
            volatilityRegime = volatilityRegime,
            isSafeToTrade = riskWarnings.isEmpty(),
            riskWarnings = riskWarnings
        )
    }

    /**
     * Weighted 5-layer scoring across all 8 timeframes:
     * 40% HTF Trend | 25% Structure | 20% Momentum | 10% Entry | 5% Market Conditions
     */
    fun buildSnapshot(
        instrument: Instrument,
        quote: MarketQuote,
        tfAnalyses: Map<Timeframe, TimeframeAnalysis>,
        confidenceThreshold: Int,
        maxSpreadPips: Double
    ): MultiTimeframeSnapshot {
        val w1 = tfAnalyses[Timeframe.W1]
        val d1 = tfAnalyses[Timeframe.D1]
        val h4 = tfAnalyses[Timeframe.H4]
        val h1 = tfAnalyses[Timeframe.H1]
        val m30 = tfAnalyses[Timeframe.M30]
        val m15 = tfAnalyses[Timeframe.M15]
        val m5 = tfAnalyses[Timeframe.M5]

        // 1. 40% Higher-Timeframe Trend Agreement (W1, D1, H4, H1)
        fun htfPoints(tf: TimeframeAnalysis?, maxPts: Double, target: String): Double {
            if (tf == null) return 0.0
            val layer = tf.layerAnalysis
            return when {
                layer.trendDirection == target && layer.emaSmaAligned -> maxPts
                layer.trendDirection == target -> maxPts * 0.75
                tf.overallAction.name == target.replace("ISH", "") -> maxPts * 0.5
                else -> 0.0
            }
        }

        val htfBuy = htfPoints(w1, 8.0, "BULLISH") +
            htfPoints(d1, 13.0, "BULLISH") +
            htfPoints(h4, 13.0, "BULLISH") +
            htfPoints(h1, 6.0, "BULLISH")

        val htfSell = htfPoints(w1, 8.0, "BEARISH") +
            htfPoints(d1, 13.0, "BEARISH") +
            htfPoints(h4, 13.0, "BEARISH") +
            htfPoints(h1, 6.0, "BEARISH")

        // 2. 25% Market Structure Confirmation (H4 + H1 + M15)
        fun structurePoints(targetBull: Boolean): Double {
            var pts = 0.0
            val dir = if (targetBull) "BULLISH" else "BEARISH"
            listOfNotNull(h4, h1, m15).forEach { tf ->
                val l = tf.layerAnalysis
                if (l.trendDirection == dir) pts += 4.5
                if (l.bosDetected || l.chochDetected || l.liquiditySweep) pts += 3.5
            }
            return min(25.0, pts)
        }

        val structBuy = structurePoints(true)
        val structSell = structurePoints(false)

        // 3. 20% Momentum Confirmation (deduplicated core oscillators on H1/M30/M15)
        fun momentumPoints(targetAction: TradeAction): Double {
            var pts = 0.0
            listOfNotNull(h1, m30, m15).forEach { tf ->
                val coreMom = tf.indicators.filter {
                    it.name.startsWith("RSI") || it.name.startsWith("MACD") || it.name.startsWith("ROC")
                }
                val agrees = coreMom.count { it.action == targetAction }
                pts += when (agrees) {
                    3 -> 6.6
                    2 -> 4.5
                    1 -> 1.8
                    else -> 0.0
                }
            }
            return min(20.0, pts)
        }

        val momBuy = momentumPoints(TradeAction.BUY)
        val momSell = momentumPoints(TradeAction.SELL)

        // 4. 10% Entry Confirmation (M15 & M5 closed-candle confirmation)
        fun entryPoints(target: TradeAction): Double {
            var pts = 0.0
            listOfNotNull(m15, m5).forEach { tf ->
                val l = tf.layerAnalysis
                val dirMatch = (target == TradeAction.BUY && l.trendDirection == "BULLISH") ||
                    (target == TradeAction.SELL && l.trendDirection == "BEARISH")
                if (l.entryConfirmed && (dirMatch || tf.overallAction == target)) {
                    pts += 5.0
                } else if (tf.overallAction == target) {
                    pts += 2.5
                }
            }
            return min(10.0, pts)
        }

        val entryBuy = entryPoints(TradeAction.BUY)
        val entrySell = entryPoints(TradeAction.SELL)

        // 5. 5% Volatility & Market Conditions
        val h1Safe = h1?.layerAnalysis?.isSafeToTrade ?: false
        val m15Safe = m15?.layerAnalysis?.isSafeToTrade ?: false
        val spreadOk = quote.spreadPips <= maxSpreadPips
        val condPts = when {
            h1Safe && m15Safe && spreadOk -> 5.0
            spreadOk && (h1Safe || m15Safe) -> 3.0
            else -> 0.0
        }

        var rawBuyScore = (htfBuy + structBuy + momBuy + entryBuy + condPts).roundToInt().coerceIn(0, 100)
        var rawSellScore = (htfSell + structSell + momSell + entrySell + condPts).roundToInt().coerceIn(0, 100)

        // Higher-timeframe veto: M1/M5 never override opposing H4 & D1 trend without confirmed reversal (CHOCH)
        val h4Dir = h4?.layerAnalysis?.trendDirection ?: "SIDEWAYS"
        val d1Dir = d1?.layerAnalysis?.trendDirection ?: "SIDEWAYS"
        val h4Choch = h4?.layerAnalysis?.chochDetected == true

        if (h4Dir == "BEARISH" && d1Dir == "BEARISH" && !h4Choch) {
            rawBuyScore = min(rawBuyScore, 64)
        }
        if (h4Dir == "BULLISH" && d1Dir == "BULLISH" && !h4Choch) {
            rawSellScore = min(rawSellScore, 64)
        }

        val h4BullConfirmed = h4Dir == "BULLISH" || (h4?.overallAction == TradeAction.BUY && d1Dir != "BEARISH")
        val d1BullConfirmed = d1Dir == "BULLISH" || (d1?.overallAction == TradeAction.BUY && h4Dir != "BEARISH")
        val h4BearConfirmed = h4Dir == "BEARISH" || (h4?.overallAction == TradeAction.SELL && d1Dir != "BULLISH")
        val d1BearConfirmed = d1Dir == "BEARISH" || (d1?.overallAction == TradeAction.SELL && h4Dir != "BULLISH")

        val noCriticalRisk = spreadOk && (h1Safe || m15Safe)
        val m15EntryOk = m15?.layerAnalysis?.entryConfirmed == true

        val signalStrength = when {
            rawBuyScore >= confidenceThreshold && h4BullConfirmed && d1BullConfirmed && m15EntryOk && noCriticalRisk ->
                SignalStrength.STRONG_BUY
            rawSellScore >= confidenceThreshold && h4BearConfirmed && d1BearConfirmed && m15EntryOk && noCriticalRisk ->
                SignalStrength.STRONG_SELL
            rawBuyScore >= 72 && h4BullConfirmed && noCriticalRisk ->
                SignalStrength.BUY
            rawSellScore >= 72 && h4BearConfirmed && noCriticalRisk ->
                SignalStrength.SELL
            else -> SignalStrength.WAIT
        }

        val candidate = buildSignalCandidate(
            instrument = instrument,
            quote = quote,
            strength = signalStrength,
            buyScore = rawBuyScore,
            sellScore = rawSellScore,
            tfAnalyses = tfAnalyses
        )

        return MultiTimeframeSnapshot(
            instrument = instrument,
            quote = quote,
            timeframeAnalyses = tfAnalyses,
            buyScore = rawBuyScore,
            sellScore = rawSellScore,
            signalStrength = signalStrength,
            generatedSignalCandidate = candidate,
            lastScanTimestampMs = System.currentTimeMillis()
        )
    }

    private fun buildSignalCandidate(
        instrument: Instrument,
        quote: MarketQuote,
        strength: SignalStrength,
        buyScore: Int,
        sellScore: Int,
        tfAnalyses: Map<Timeframe, TimeframeAnalysis>
    ): GeneratedSignalCandidate? {
        if (strength == SignalStrength.WAIT) return null
        val isBuy = strength == SignalStrength.STRONG_BUY || strength == SignalStrength.BUY
        val h1 = tfAnalyses[Timeframe.H1] ?: return null
        val m15 = tfAnalyses[Timeframe.M15] ?: h1
        val h4 = tfAnalyses[Timeframe.H4] ?: h1
        val d1 = tfAnalyses[Timeframe.D1] ?: h4

        val atr = TechnicalIndicatorsEngine.calculateAtr(h1.candles, 14)
            .coerceAtLeast(instrument.pipSize * 12.0)

        val entry = if (isBuy) quote.ask else quote.bid
        val zoneHalf = atr * 0.25
        val slDist = atr * 1.35

        val stopLoss = if (isBuy) entry - slDist else entry + slDist
        val tp1 = if (isBuy) entry + slDist * 1.2 else entry - slDist * 1.2
        val tp2 = if (isBuy) entry + slDist * 2.2 else entry - slDist * 2.2
        val tp3 = if (isBuy) entry + slDist * 3.4 else entry - slDist * 3.4
        val rr = ((abs(tp2 - entry)) / max(1e-9, slDist) * 100.0).roundToInt() / 100.0

        val refTf = m15
        val agreeCount = if (isBuy) refTf.buyCount else refTf.sellCount

        return GeneratedSignalCandidate(
            instrument = instrument,
            direction = if (isBuy) TradeAction.BUY else TradeAction.SELL,
            entryPrice = entry,
            entryZoneLow = entry - zoneHalf,
            entryZoneHigh = entry + zoneHalf,
            stopLoss = stopLoss,
            takeProfit1 = tp1,
            takeProfit2 = tp2,
            takeProfit3 = tp3,
            riskRewardRatio = rr,
            confidenceScore = if (isBuy) buyScore else sellScore,
            h4Trend = h4.layerAnalysis.trendDirection,
            d1Trend = d1.layerAnalysis.trendDirection,
            h1Trend = h1.layerAnalysis.trendDirection,
            m15Confirmation = m15.layerAnalysis.entryNotes,
            indicatorAgreement = "$agreeCount/16 M15 & ${if (isBuy) h1.buyCount else h1.sellCount}/16 H1 ${if (isBuy) "Bullish" else "Bearish"}",
            structureExplanation = "${h4.layerAnalysis.marketStructureSummary}. ${m15.layerAnalysis.momentumSummary}.",
            primaryTimeframe = Timeframe.H1
        )
    }
}
