package com.example.domain.engine

import com.example.domain.model.*
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Deterministic calculation engine for all 16 technical indicators.
 * Computes exact mathematical values from OHLC candles without random/simulated data.
 */
object TechnicalIndicatorsEngine {

    private const val CAT_MA = "Moving Averages"
    private const val CAT_OSC = "Oscillators & Trend"

    fun calculateAll(candles: List<Candle>, decimals: Int): List<IndicatorResult> {
        if (candles.size < 30) return emptyList()
        val closes = candles.map { it.close }
        val highs = candles.map { it.high }
        val lows = candles.map { it.low }
        val lastPrice = closes.last()
        val prevPrice = closes[closes.lastIndex - 1]

        val results = mutableListOf<IndicatorResult>()

        // 1-4: EMAs (9, 20, 50, 200)
        listOf(9, 20, 50, 200).forEach { period ->
            val emaSeries = calculateEmaSeries(closes, period)
            val curr = emaSeries.last()
            val prev = emaSeries[emaSeries.lastIndex - 1]
            val action = when {
                lastPrice > curr && curr >= prev -> TradeAction.BUY
                lastPrice < curr && curr <= prev -> TradeAction.SELL
                else -> TradeAction.NEUTRAL
            }
            results += IndicatorResult(
                name = "EMA $period",
                category = CAT_MA,
                currentValue = curr,
                formattedValue = fmt(curr, decimals),
                previousValue = prev,
                formattedPrevValue = fmt(prev, decimals),
                action = action,
                movement = movement(curr, prev),
                detail = if (lastPrice >= curr) "Price above EMA$period" else "Price below EMA$period"
            )
        }

        // 5-8: SMAs (10, 20, 50, 200)
        listOf(10, 20, 50, 200).forEach { period ->
            val (curr, prev) = calculateSmaPair(closes, period)
            val action = when {
                lastPrice > curr && curr >= prev -> TradeAction.BUY
                lastPrice < curr && curr <= prev -> TradeAction.SELL
                else -> TradeAction.NEUTRAL
            }
            results += IndicatorResult(
                name = "SMA $period",
                category = CAT_MA,
                currentValue = curr,
                formattedValue = fmt(curr, decimals),
                previousValue = prev,
                formattedPrevValue = fmt(prev, decimals),
                action = action,
                movement = movement(curr, prev),
                detail = if (lastPrice >= curr) "Price above SMA$period" else "Price below SMA$period"
            )
        }

        // 9. RSI (14) - Wilder smoothing
        val (rsiCurr, rsiPrev) = calculateRsiPair(closes, 14)
        val rsiAction = when {
            rsiCurr > 52.0 && rsiCurr < 75.0 && rsiCurr >= rsiPrev -> TradeAction.BUY
            rsiCurr < 48.0 && rsiCurr > 25.0 && rsiCurr <= rsiPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "RSI (14)",
            category = CAT_OSC,
            currentValue = rsiCurr,
            formattedValue = fmt(rsiCurr, 2),
            previousValue = rsiPrev,
            formattedPrevValue = fmt(rsiPrev, 2),
            action = rsiAction,
            movement = movement(rsiCurr, rsiPrev),
            detail = when {
                rsiCurr >= 70.0 -> "Overbought (>70)"
                rsiCurr <= 30.0 -> "Oversold (<30)"
                rsiCurr > 50.0 -> "Bullish momentum"
                else -> "Bearish momentum"
            }
        )

        // 10. MACD (12, 26, 9)
        val (macdLine, macdPrev, signalLine, histCurr, histPrev) = calculateMacd(closes)
        val macdAction = when {
            macdLine > signalLine && histCurr >= histPrev -> TradeAction.BUY
            macdLine < signalLine && histCurr <= histPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "MACD (12,26,9)",
            category = CAT_OSC,
            currentValue = macdLine,
            formattedValue = fmt(macdLine, max(2, decimals - 1)),
            previousValue = macdPrev,
            formattedPrevValue = fmt(macdPrev, max(2, decimals - 1)),
            action = macdAction,
            movement = movement(macdLine, macdPrev),
            detail = "Signal ${fmt(signalLine, max(2, decimals - 1))} | Hist ${fmt(histCurr, max(2, decimals - 1))}"
        )

        // 11. Stochastic (14, 3, 3)
        val (kCurr, kPrev, dCurr) = calculateStochastic(highs, lows, closes, 14, 3, 3)
        val stochAction = when {
            kCurr > dCurr && kCurr < 82.0 && kCurr >= kPrev -> TradeAction.BUY
            kCurr < dCurr && kCurr > 18.0 && kCurr <= kPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "Stochastic (14,3,3)",
            category = CAT_OSC,
            currentValue = kCurr,
            formattedValue = fmt(kCurr, 2),
            previousValue = kPrev,
            formattedPrevValue = fmt(kPrev, 2),
            action = stochAction,
            movement = movement(kCurr, kPrev),
            detail = "%K ${fmt(kCurr, 1)} / %D ${fmt(dCurr, 1)}"
        )

        // 12. ROC (12)
        val (rocCurr, rocPrev) = calculateRocPair(closes, 12)
        val rocAction = when {
            rocCurr > 0.05 && rocCurr >= rocPrev -> TradeAction.BUY
            rocCurr < -0.05 && rocCurr <= rocPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "ROC (12)",
            category = CAT_OSC,
            currentValue = rocCurr,
            formattedValue = "${fmt(rocCurr, 2)}%",
            previousValue = rocPrev,
            formattedPrevValue = "${fmt(rocPrev, 2)}%",
            action = rocAction,
            movement = movement(rocCurr, rocPrev),
            detail = if (rocCurr >= 0) "Positive velocity" else "Negative velocity"
        )

        // 13. CCI (20)
        val (cciCurr, cciPrev) = calculateCciPair(highs, lows, closes, 20)
        val cciAction = when {
            cciCurr > 50.0 && cciCurr < 200.0 && cciCurr >= cciPrev -> TradeAction.BUY
            cciCurr < -50.0 && cciCurr > -200.0 && cciCurr <= cciPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "CCI (20)",
            category = CAT_OSC,
            currentValue = cciCurr,
            formattedValue = fmt(cciCurr, 1),
            previousValue = cciPrev,
            formattedPrevValue = fmt(cciPrev, 1),
            action = cciAction,
            movement = movement(cciCurr, cciPrev),
            detail = when {
                cciCurr > 100.0 -> "Strong upside expansion"
                cciCurr < -100.0 -> "Strong downside expansion"
                else -> "Mean reversion range"
            }
        )

        // 14. Williams %R (14)
        val (wrCurr, wrPrev) = calculateWilliamsRPair(highs, lows, closes, 14)
        val wrAction = when {
            wrCurr > -50.0 && wrCurr < -15.0 && wrCurr >= wrPrev -> TradeAction.BUY
            wrCurr < -50.0 && wrCurr > -85.0 && wrCurr <= wrPrev -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "Williams %R (14)",
            category = CAT_OSC,
            currentValue = wrCurr,
            formattedValue = fmt(wrCurr, 1),
            previousValue = wrPrev,
            formattedPrevValue = fmt(wrPrev, 1),
            action = wrAction,
            movement = movement(wrCurr, wrPrev),
            detail = when {
                wrCurr > -20.0 -> "Overbought zone"
                wrCurr < -80.0 -> "Oversold zone"
                else -> "Mid-channel impulse"
            }
        )

        // 15. ADX (14)
        val (adxCurr, adxPrev, plusDi, minusDi) = calculateAdx(highs, lows, closes, 14)
        val adxAction = when {
            adxCurr >= 22.0 && plusDi > minusDi -> TradeAction.BUY
            adxCurr >= 22.0 && minusDi > plusDi -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "ADX (14)",
            category = CAT_OSC,
            currentValue = adxCurr,
            formattedValue = fmt(adxCurr, 1),
            previousValue = adxPrev,
            formattedPrevValue = fmt(adxPrev, 1),
            action = adxAction,
            movement = movement(adxCurr, adxPrev),
            detail = "+DI ${fmt(plusDi, 1)} / -DI ${fmt(minusDi, 1)}"
        )

        // 16. Ichimoku Cloud (9, 26, 52)
        val (tenkan, prevTenkan, kijun, spanA, spanB) = calculateIchimoku(highs, lows)
        val cloudTop = max(spanA, spanB)
        val cloudBottom = min(spanA, spanB)
        val ichimokuAction = when {
            lastPrice > cloudTop && tenkan >= kijun -> TradeAction.BUY
            lastPrice < cloudBottom && tenkan <= kijun -> TradeAction.SELL
            else -> TradeAction.NEUTRAL
        }
        results += IndicatorResult(
            name = "Ichimoku (9,26,52)",
            category = CAT_OSC,
            currentValue = tenkan,
            formattedValue = fmt(tenkan, decimals),
            previousValue = prevTenkan,
            formattedPrevValue = fmt(prevTenkan, decimals),
            action = ichimokuAction,
            movement = movement(tenkan, prevTenkan),
            detail = when {
                lastPrice > cloudTop && prevPrice <= cloudTop -> "Bullish Kumo breakout"
                lastPrice > cloudTop -> "Above Cloud (Kijun ${fmt(kijun, decimals)})"
                lastPrice < cloudBottom -> "Below Cloud (Kijun ${fmt(kijun, decimals)})"
                else -> "Inside Cloud consolidation"
            }
        )

        return results
    }

    fun calculateAtr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size < 2) return 0.0
        val trs = mutableListOf<Double>()
        for (i in 1 until candles.size) {
            val curr = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(
                curr.high - curr.low,
                max(abs(curr.high - prevClose), abs(curr.low - prevClose))
            )
            trs += tr
        }
        if (trs.isEmpty()) return 0.0
        val effectivePeriod = min(period, trs.size)
        var atr = trs.take(effectivePeriod).average()
        for (i in effectivePeriod until trs.size) {
            atr = ((atr * (effectivePeriod - 1)) + trs[i]) / effectivePeriod
        }
        return atr
    }

    fun calculateEmaSeries(values: List<Double>, period: Int): List<Double> {
        if (values.isEmpty()) return emptyList()
        val effectivePeriod = min(period, values.size)
        val k = 2.0 / (effectivePeriod + 1.0)
        val result = MutableList(values.size) { values[0] }
        var ema = values.take(effectivePeriod).average()
        for (i in 0 until effectivePeriod) result[i] = ema
        for (i in effectivePeriod until values.size) {
            ema = (values[i] - ema) * k + ema
            result[i] = ema
        }
        return result
    }

    private fun calculateSmaPair(values: List<Double>, period: Int): Pair<Double, Double> {
        val n = values.size
        val currSlice = values.takeLast(min(period, n))
        val prevValues = if (n > 1) values.dropLast(1) else values
        val prevSlice = prevValues.takeLast(min(period, prevValues.size))
        return currSlice.average() to prevSlice.average()
    }

    private fun calculateRsiPair(closes: List<Double>, period: Int): Pair<Double, Double> {
        if (closes.size <= period + 1) return 50.0 to 50.0
        var avgGain = 0.0
        var avgLoss = 0.0
        for (i in 1..period) {
            val change = closes[i] - closes[i - 1]
            if (change >= 0) avgGain += change else avgLoss += -change
        }
        avgGain /= period
        avgLoss /= period

        var prevRsi = 50.0
        var currRsi = 50.0
        for (i in (period + 1) until closes.size) {
            prevRsi = currRsi
            val change = closes[i] - closes[i - 1]
            val gain = if (change > 0) change else 0.0
            val loss = if (change < 0) -change else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            val rs = if (avgLoss == 0.0) 100.0 else avgGain / avgLoss
            currRsi = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + rs))
        }
        return currRsi to prevRsi
    }

    private data class MacdResult(
        val macd: Double,
        val prevMacd: Double,
        val signal: Double,
        val hist: Double,
        val prevHist: Double
    )

    private fun calculateMacd(closes: List<Double>): MacdResult {
        val ema12 = calculateEmaSeries(closes, 12)
        val ema26 = calculateEmaSeries(closes, 26)
        val macdSeries = ema12.indices.map { ema12[it] - ema26[it] }
        val signalSeries = calculateEmaSeries(macdSeries, 9)
        val last = macdSeries.lastIndex
        val prev = max(0, last - 1)
        val histCurr = macdSeries[last] - signalSeries[last]
        val histPrev = macdSeries[prev] - signalSeries[prev]
        return MacdResult(macdSeries[last], macdSeries[prev], signalSeries[last], histCurr, histPrev)
    }

    private fun calculateStochastic(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        kPeriod: Int,
        smoothK: Int,
        dPeriod: Int
    ): Triple<Double, Double, Double> {
        val rawK = mutableListOf<Double>()
        for (i in closes.indices) {
            val start = max(0, i - kPeriod + 1)
            val hh = highs.subList(start, i + 1).maxOrNull() ?: closes[i]
            val ll = lows.subList(start, i + 1).minOrNull() ?: closes[i]
            val denom = hh - ll
            val k = if (denom <= 0.0) 50.0 else ((closes[i] - ll) / denom) * 100.0
            rawK += k
        }
        val slowK = rawK.indices.map { i ->
            val start = max(0, i - smoothK + 1)
            rawK.subList(start, i + 1).average()
        }
        val slowD = slowK.indices.map { i ->
            val start = max(0, i - dPeriod + 1)
            slowK.subList(start, i + 1).average()
        }
        val last = slowK.lastIndex
        val prev = max(0, last - 1)
        return Triple(slowK[last], slowK[prev], slowD[last])
    }

    private fun calculateRocPair(closes: List<Double>, period: Int): Pair<Double, Double> {
        if (closes.size <= period + 1) return 0.0 to 0.0
        val last = closes.lastIndex
        val prev = last - 1
        val rocCurr = ((closes[last] - closes[last - period]) / max(1e-9, closes[last - period])) * 100.0
        val rocPrev = ((closes[prev] - closes[prev - period]) / max(1e-9, closes[prev - period])) * 100.0
        return rocCurr to rocPrev
    }

    private fun calculateCciPair(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        period: Int
    ): Pair<Double, Double> {
        val tp = closes.indices.map { (highs[it] + lows[it] + closes[it]) / 3.0 }
        fun cciAt(idx: Int): Double {
            val start = max(0, idx - period + 1)
            val window = tp.subList(start, idx + 1)
            val sma = window.average()
            val meanDev = window.map { abs(it - sma) }.average()
            return if (meanDev <= 1e-9) 0.0 else (tp[idx] - sma) / (0.015 * meanDev)
        }
        val last = tp.lastIndex
        return cciAt(last) to cciAt(max(0, last - 1))
    }

    private fun calculateWilliamsRPair(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        period: Int
    ): Pair<Double, Double> {
        fun wrAt(idx: Int): Double {
            val start = max(0, idx - period + 1)
            val hh = highs.subList(start, idx + 1).maxOrNull() ?: closes[idx]
            val ll = lows.subList(start, idx + 1).minOrNull() ?: closes[idx]
            val denom = hh - ll
            return if (denom <= 1e-9) -50.0 else ((hh - closes[idx]) / denom) * -100.0
        }
        val last = closes.lastIndex
        return wrAt(last) to wrAt(max(0, last - 1))
    }

    private data class AdxResult(val adx: Double, val prevAdx: Double, val plusDi: Double, val minusDi: Double)

    private fun calculateAdx(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        period: Int
    ): AdxResult {
        if (closes.size < period * 2) return AdxResult(20.0, 20.0, 20.0, 20.0)
        val trList = mutableListOf<Double>()
        val plusDmList = mutableListOf<Double>()
        val minusDmList = mutableListOf<Double>()

        for (i in 1 until closes.size) {
            val upMove = highs[i] - highs[i - 1]
            val downMove = lows[i - 1] - lows[i]
            plusDmList += if (upMove > downMove && upMove > 0) upMove else 0.0
            minusDmList += if (downMove > upMove && downMove > 0) downMove else 0.0
            trList += max(
                highs[i] - lows[i],
                max(abs(highs[i] - closes[i - 1]), abs(lows[i] - closes[i - 1]))
            )
        }

        var smTr = trList.take(period).sum()
        var smPlus = plusDmList.take(period).sum()
        var smMinus = minusDmList.take(period).sum()

        val dxList = mutableListOf<Double>()
        var lastPlusDi = 20.0
        var lastMinusDi = 20.0

        for (i in period until trList.size) {
            smTr = smTr - (smTr / period) + trList[i]
            smPlus = smPlus - (smPlus / period) + plusDmList[i]
            smMinus = smMinus - (smMinus / period) + minusDmList[i]
            lastPlusDi = if (smTr <= 1e-9) 0.0 else 100.0 * (smPlus / smTr)
            lastMinusDi = if (smTr <= 1e-9) 0.0 else 100.0 * (smMinus / smTr)
            val diSum = lastPlusDi + lastMinusDi
            dxList += if (diSum <= 1e-9) 0.0 else 100.0 * abs(lastPlusDi - lastMinusDi) / diSum
        }

        if (dxList.size < period) return AdxResult(20.0, 20.0, lastPlusDi, lastMinusDi)
        var adx = dxList.take(period).average()
        var prevAdx = adx
        for (i in period until dxList.size) {
            prevAdx = adx
            adx = ((adx * (period - 1)) + dxList[i]) / period
        }
        return AdxResult(adx, prevAdx, lastPlusDi, lastMinusDi)
    }

    private data class IchimokuResult(
        val tenkan: Double,
        val prevTenkan: Double,
        val kijun: Double,
        val spanA: Double,
        val spanB: Double
    )

    private fun calculateIchimoku(highs: List<Double>, lows: List<Double>): IchimokuResult {
        fun mid(endIdx: Int, length: Int): Double {
            val start = max(0, endIdx - length + 1)
            val hh = highs.subList(start, endIdx + 1).maxOrNull() ?: 0.0
            val ll = lows.subList(start, endIdx + 1).minOrNull() ?: 0.0
            return (hh + ll) / 2.0
        }
        val last = highs.lastIndex
        val prev = max(0, last - 1)
        val tenkan = mid(last, 9)
        val prevTenkan = mid(prev, 9)
        val kijun = mid(last, 26)
        val spanA = (tenkan + kijun) / 2.0
        val spanB = mid(last, 52)
        return IchimokuResult(tenkan, prevTenkan, kijun, spanA, spanB)
    }

    private fun movement(curr: Double, prev: Double): MovementDirection = when {
        curr > prev -> MovementDirection.UP
        curr < prev -> MovementDirection.DOWN
        else -> MovementDirection.FLAT
    }

    private fun fmt(v: Double, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", v)
}
