package com.example.data.broker

import android.util.Log
import com.example.data.firebase.BrokerAccount
import com.example.data.firebase.InstrumentTrailingConfig
import com.example.data.firebase.TradingSignalRecord
import com.example.data.firebase.UserProfileConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

data class CloudBridgeStatus(
    val isReachable: Boolean,
    val message: String,
    val engineMode: String = "UNCONFIGURED"
)

/**
 * Communicates with the user's Google Cloud Run Sniper Execution Service or hosted MT4/MT5 bridge.
 * Authenticates requests with the signed-in user's Firebase ID token and blocks unsafe non-HTTPS/private URLs.
 */
class CloudExecutionClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun verifyBridgeHealth(endpointUrl: String): CloudBridgeStatus = withContext(Dispatchers.IO) {
        val cleanUrl = validatePublicHttpsUrl(endpointUrl)
            ?: return@withContext CloudBridgeStatus(
                isReachable = false,
                message = "MT4/MT5 local guard ready. Add a hosted Cloud Run / MT4-MT5 HTTPS bridge URL to route live broker orders.",
                engineMode = "CLIENT_ANALYSIS_ONLY"
            )
        try {
            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()

            val reqBuilder = Request.Builder()
                .url("${cleanUrl.trimEnd('/')}/health")
                .get()
            if (!idToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $idToken")
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    CloudBridgeStatus(true, "MT4/MT5 Cloud Bridge online (HTTP ${resp.code})", "CLOUD_RUN_CONNECTED")
                } else {
                    CloudBridgeStatus(false, "Cloud bridge returned HTTP ${resp.code}. Verify bridge deployment.", "BRIDGE_ERROR")
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Bridge health check failed", e)
            CloudBridgeStatus(false, "Cloud bridge unreachable: ${e.localizedMessage ?: "Connection failed"}", "OFFLINE")
        }
    }

    suspend fun dispatchAutoTradeOrder(
        endpointUrl: String,
        broker: BrokerAccount,
        signal: TradingSignalRecord,
        profile: UserProfileConfig,
        trailingConfig: InstrumentTrailingConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = validatePublicHttpsUrl(endpointUrl)
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "Hosted MT4/MT5 Cloud Bridge HTTPS URL is not set. Signal queued locally; enter your bridge URL to dispatch orders to ${broker.serverName}."
                )
            )
        if (profile.emergencyStopped) {
            return@withContext Result.failure(IllegalStateException("Auto Bot is STOPPED."))
        }
        try {
            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()

            val payload = JSONObject().apply {
                put("brokerId", broker.id)
                put("brokerName", broker.brokerName)
                put("platformType", broker.platformType)
                put("accountMode", broker.accountMode)
                put("serverName", broker.serverName)
                put("accountLogin", broker.accountLogin)
                put("instrument", signal.instrument)
                put("direction", signal.direction)
                put("entryPrice", signal.entryPrice)
                put("stopLoss", signal.stopLoss)
                put("tp1", signal.takeProfit1)
                put("tp2", signal.takeProfit2)
                put("tp3", signal.takeProfit3)
                put("lotMode", profile.lotMode)
                put("fixedLotSize", profile.fixedLotSize)
                put("riskPercent", profile.riskPercent)
                put("trailingConfig", JSONObject().apply {
                    put("autoTrailingEnabled", trailingConfig.autoTrailingEnabled)
                    put("breakEvenEnabled", trailingConfig.breakEvenEnabled)
                    put("breakEvenTriggerPips", trailingConfig.breakEvenTriggerPips)
                    put("breakEvenOffsetPips", trailingConfig.breakEvenOffsetPips)
                    put("profitLockEnabled", trailingConfig.profitLockEnabled)
                    put("profitLockTriggerPips", trailingConfig.profitLockTriggerPips)
                    put("profitLockAmountPips", trailingConfig.profitLockAmountPips)
                    put("stepTrailingEnabled", trailingConfig.stepTrailingEnabled)
                    put("stepTrailingDistancePips", trailingConfig.stepTrailingDistancePips)
                    put("stepTrailingStepPips", trailingConfig.stepTrailingStepPips)
                })
            }

            val reqBuilder = Request.Builder()
                .url("${cleanUrl.trimEnd('/')}/orders/execute")
                .post(payload.toString().toRequestBody(jsonMediaType))
            if (!idToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $idToken")
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Cloud bridge rejected order (HTTP ${resp.code}): $body")
                    )
                }
                val orderId = runCatching { JSONObject(body).optString("orderId", "CLOUD-ORD") }.getOrDefault("CLOUD-ORD")
                Result.success(orderId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Cloud order dispatch failed", e)
            Result.failure(e)
        }
    }

    suspend fun dispatchEmergencyStop(endpointUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUrl = validatePublicHttpsUrl(endpointUrl) ?: return@withContext Result.success(Unit)
        try {
            val idToken = runCatching {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }.getOrNull()
            val reqBuilder = Request.Builder()
                .url("${cleanUrl.trimEnd('/')}/trading/emergency-stop")
                .post("{\"action\":\"STOP_ALL\"}".toRequestBody(jsonMediaType))
            if (!idToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $idToken")
            }
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Bridge returned HTTP ${resp.code}"))
                }
                Result.success(Unit)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun validatePublicHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        return try {
            val uri = URI(trimmed)
            if (!uri.scheme.equals("https", ignoreCase = true)) return null
            val host = uri.host ?: return null
            val lowerHost = host.lowercase()
            if (lowerHost == "localhost" || lowerHost == "127.0.0.1" || lowerHost == "::1" || lowerHost == "169.254.169.254") {
                return null
            }
            val addr = runCatching { InetAddress.getByName(host) }.getOrNull()
            if (addr != null && (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress || addr.isAnyLocalAddress)) {
                return null
            }
            trimmed
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val TAG = "CloudExecutionClient"
    }
}
