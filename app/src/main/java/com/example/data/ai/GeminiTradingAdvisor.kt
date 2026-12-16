package com.example.data.ai

import android.util.Log
import com.example.domain.model.GeminiMarketInsight
import com.example.domain.model.MultiTimeframeSnapshot
import com.example.domain.model.Timeframe
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiTradingAdvisor {

    private val insightSchema = Schema.obj(
        properties = mapOf(
            "biasSummary" to Schema.string(description = "Concise directional synthesis across W1/D1/H4/H1"),
            "structureCatalyst" to Schema.string(description = "Key market structure, BOS/CHOCH, or liquidity driver"),
            "riskCaution" to Schema.string(description = "Objective invalidation and spread/volatility risk warning"),
            "keyLevelsNote" to Schema.string(description = "Actionable support/resistance and execution discipline note")
        )
    )

    private fun createInsightConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val systemPrompt = content {
        text(
            "You are an institutional quantitative FX, Gold, and Bitcoin technical analyst. " +
                "Analyze ONLY the verified multi-timeframe indicator and market-structure telemetry provided. " +
                "Never guarantee 100% win rates. Emphasize confluence, risk-to-reward, and higher-timeframe alignment."
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createInsightConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createInsightConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun analyzeSnapshot(snapshot: MultiTimeframeSnapshot): Result<GeminiMarketInsight> {
        return try {
            val prompt = buildPrompt(snapshot)
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }

            val obj = JSONObject(jsonString)
            Result.success(
                GeminiMarketInsight(
                    biasSummary = obj.optString("biasSummary", "Directional confluence evaluated."),
                    structureCatalyst = obj.optString("structureCatalyst", "Monitoring structure levels."),
                    riskCaution = obj.optString("riskCaution", "Enforce strict stop-loss discipline."),
                    keyLevelsNote = obj.optString("keyLevelsNote", "Await closed-candle confirmation."),
                    generatedAtMs = System.currentTimeMillis()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini analysis timed out after fallback", e)
            Result.failure(IllegalStateException("AI analysis timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini analysis failed", e)
            Result.failure(e)
        }
    }

    private fun buildPrompt(s: MultiTimeframeSnapshot): String {
        val tfSummary = Timeframe.entries.joinToString("\n") { tf ->
            val a = s.timeframeAnalyses[tf]
            if (a == null) {
                "${tf.code}: Unavailable"
            } else {
                val l = a.layerAnalysis
                "${tf.code} (${tf.roleDescription}): Action=${a.overallAction}, Trend=${l.trendDirection}, " +
                    "Buy=${a.buyCount}/16, Sell=${a.sellCount}/16, ADX=${String.format("%.1f", l.trendStrengthAdx)}, " +
                    "Structure=${l.marketStructureSummary}, S=${s.instrument.formatPrice(l.supportZone)}, " +
                    "R=${s.instrument.formatPrice(l.resistanceZone)}, Mom=${l.momentumSummary}, Safe=${l.isSafeToTrade}"
            }
        }

        return """
            Instrument: ${s.instrument.symbol} (${s.instrument.displayName})
            Live Price: ${s.instrument.formatPrice(s.quote.lastPrice)} (Bid ${s.instrument.formatPrice(s.quote.bid)} / Ask ${s.instrument.formatPrice(s.quote.ask)})
            Spread: ${String.format("%.1f", s.quote.spreadPips)} pips | Session: ${s.quote.sessionName} | Feed: ${s.quote.providerName}
            Weighted Scores: BUY=${s.buyScore}/100 | SELL=${s.sellScore}/100 | Status=${s.signalStrength.label}
            
            8-Timeframe Telemetry:
            $tfSummary
            
            Provide a concise institutional technical assessment JSON.
        """.trimIndent()
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private companion object {
        const val TAG = "GeminiTradingAdvisor"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
