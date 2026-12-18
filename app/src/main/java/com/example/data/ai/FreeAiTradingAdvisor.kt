package com.example.data.ai

import android.util.Log
import com.example.domain.model.AiMarketInsight
import com.example.domain.model.MultiTimeframeSnapshot
import com.example.domain.model.Timeframe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class FreeAiTradingAdvisor {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun analyzeSnapshot(snapshot: MultiTimeframeSnapshot): Result<AiMarketInsight> =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject()
                    .put("model", "openai")
                    .put("temperature", 0.2)
                    .put("response_format", JSONObject().put("type", "json_object"))
                    .put(
                        "messages",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("role", "system")
                                    .put(
                                        "content",
                                        "You are an institutional quantitative FX, Gold, and Bitcoin technical analyst. " +
                                            "Analyze ONLY the verified multi-timeframe indicator and market-structure telemetry provided. " +
                                            "Require strong alignment across D1/H4/H1 before describing a directional bias. " +
                                            "Prefer NO TRADE when trends conflict, structure is unclear, spread is elevated, momentum is weak, or risk is not clearly defined. " +
                                            "Distinguish observation from hypothesis. Never invent market levels, guaranteed outcomes, or recent news. " +
                                            "Emphasize higher-timeframe confluence, precise invalidation, spread/volatility risk, and risk-to-reward. " +
                                            "Never claim a guaranteed win rate or use 100% certainty language. " +
                                            "Respond with valid JSON using biasSummary, structureCatalyst, riskCaution, and keyLevelsNote."
                                    )
                            )
                            .put(
                                JSONObject()
                                    .put("role", "user")
                                    .put("content", buildPrompt(snapshot))
                            )
                    )

                val request = Request.Builder()
                    .url(API_URL)
                    .post(
                        payload.toString().toRequestBody(JSON_MEDIA_TYPE)
                    )
                    .header("Accept", "application/json")
                    .build()

                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val detail = runCatching {
                            JSONObject(body).optString("error")
                        }.getOrNull().orEmpty()
                        throw IllegalStateException(
                            "Free AI service returned HTTP ${response.code}" +
                                if (detail.isBlank()) "." else ": $detail"
                        )
                    }

                    val content = extractContent(body)
                    if (content.isBlank()) {
                        throw IllegalStateException("Free AI returned an empty response.")
                    }

                    val obj = parseJsonObject(content)
                    Result.success(
                        AiMarketInsight(
                            biasSummary = obj.optString("biasSummary", "Directional confluence evaluated."),
                            structureCatalyst = obj.optString("structureCatalyst", "Monitoring structure levels."),
                            riskCaution = obj.optString("riskCaution", "Enforce strict stop-loss discipline."),
                            keyLevelsNote = obj.optString("keyLevelsNote", "Await closed-candle confirmation."),
                            generatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Free AI analysis failed", e)
                Result.failure(e)
            }
        }

    private fun extractContent(body: String): String {
        val root = runCatching { JSONObject(body) }.getOrNull()
        val choices = root?.optJSONArray("choices")
        val message = choices?.optJSONObject(0)?.optJSONObject("message")
        val content = message?.optString("content").orEmpty()
        return content.ifBlank { root?.optString("text").orEmpty().ifBlank { body } }
    }

    private fun parseJsonObject(content: String): JSONObject {
        val trimmed = content.trim()
        val direct = runCatching { JSONObject(trimmed) }.getOrNull()
        if (direct != null) return direct

        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return JSONObject(trimmed.substring(start, end + 1))
        }
        throw IllegalStateException("Free AI response was not valid JSON.")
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

    private companion object {
        const val TAG = "FreeAiTradingAdvisor"
        const val API_URL = "https://text.pollinations.ai/openai"
        val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
