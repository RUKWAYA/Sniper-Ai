package com.example.domain.engine

import com.example.data.firebase.InstrumentTrailingConfig
import com.example.data.firebase.TradeRecord
import com.example.domain.model.Instrument
import com.example.domain.model.MarketQuote
import kotlin.math.abs
import kotlin.math.floor

data class TrailingEvaluationResult(
    val newStopLoss: Double,
    val reason: String,
    val shouldNotify: Boolean
)

/**
 * Evaluates Break-Even Protection, Profit-Locking Trailing Stop,
 * and Step Trailing using per-instrument trailing settings.
 * Never widens Stop Loss (only tightens in the profitable direction).
 */
object TrailingStopEngine {

    fun evaluate(
        trade: TradeRecord,
        quote: MarketQuote,
        config: InstrumentTrailingConfig,
        minStopDistancePts: Double = 0.0
    ): TrailingEvaluationResult? {
        if (trade.outcome != "OPEN" || !config.autoTrailingEnabled) return null

        val instrument = Instrument.fromSymbol(trade.instrument)
        val pip = instrument.pipSize
        val isBuy = trade.direction == "BUY"
        val currentPrice = if (isBuy) quote.bid else quote.ask
        val profitPips = if (isBuy) {
            (currentPrice - trade.entryPrice) / pip
        } else {
            (trade.entryPrice - currentPrice) / pip
        }

        if (profitPips <= 0.0) return null

        var candidateSl = trade.stopLoss
        var reason = ""

        // 1. Break-Even Protection
        if (config.breakEvenEnabled && profitPips >= config.breakEvenTriggerPips) {
            val beSl = if (isBuy) {
                trade.entryPrice + (config.breakEvenOffsetPips * pip)
            } else {
                trade.entryPrice - (config.breakEvenOffsetPips * pip)
            }
            if (isBetterSl(isBuy, beSl, candidateSl)) {
                candidateSl = beSl
                reason = "Break-Even protection (+${config.breakEvenOffsetPips.toInt()} pips)"
            }
        }

        // 2. Profit-Locking Trailing Stop
        if (config.profitLockEnabled && profitPips >= config.profitLockTriggerPips) {
            val lockSl = if (isBuy) {
                trade.entryPrice + (config.profitLockAmountPips * pip)
            } else {
                trade.entryPrice - (config.profitLockAmountPips * pip)
            }
            if (isBetterSl(isBuy, lockSl, candidateSl)) {
                candidateSl = lockSl
                reason = "Profit-Lock SL secured (+${config.profitLockAmountPips.toInt()} pips)"
            }
        }

        // 3. Step Trailing Stop (quantized step increments)
        if (config.stepTrailingEnabled && profitPips >= config.stepTrailingDistancePips + config.stepTrailingStepPips) {
            val stepsCompleted = floor((profitPips - config.stepTrailingDistancePips) / config.stepTrailingStepPips)
            val lockedPips = stepsCompleted * config.stepTrailingStepPips
            val stepSl = if (isBuy) {
                trade.entryPrice + (lockedPips * pip)
            } else {
                trade.entryPrice - (lockedPips * pip)
            }
            if (isBetterSl(isBuy, stepSl, candidateSl)) {
                candidateSl = stepSl
                reason = "Step Trailing SL (${stepsCompleted.toInt()}x ${config.stepTrailingStepPips.toInt()}p step)"
            }
        }

        // 4. General Automatic Trailing Stop (smooth trailing distance if step trailing is off)
        if (!config.stepTrailingEnabled && profitPips >= config.stepTrailingDistancePips) {
            val trailSl = if (isBuy) {
                currentPrice - (config.stepTrailingDistancePips * pip)
            } else {
                currentPrice + (config.stepTrailingDistancePips * pip)
            }
            if (isBetterSl(isBuy, trailSl, candidateSl)) {
                candidateSl = trailSl
                reason = "Auto Trailing SL (${config.stepTrailingDistancePips.toInt()}p trail)"
            }
        }

        // Respect broker minimum stop distance & ensure strictly meaningful improvement
        val minStopPriceDist = minStopDistancePts * pip
        val distFromCurrent = abs(currentPrice - candidateSl)
        if (distFromCurrent < minStopPriceDist) return null

        if (!isBetterSl(isBuy, candidateSl, trade.stopLoss)) return null
        if (abs(candidateSl - trade.stopLoss) < pip * 0.5) return null

        return TrailingEvaluationResult(
            newStopLoss = candidateSl,
            reason = reason,
            shouldNotify = reason.isNotBlank()
        )
    }

    private fun isBetterSl(isBuy: Boolean, candidate: Double, currentSl: Double): Boolean {
        return if (isBuy) candidate > currentSl else candidate < currentSl
    }
}
