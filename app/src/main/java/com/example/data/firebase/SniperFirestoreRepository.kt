package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.domain.model.Instrument
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SniperFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    suspend fun ensureInitialUserSetup(userId: String, displayName: String?, email: String?): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val userDoc = db.collection("users").document(uid)
            val snap = userDoc.get().await()
            if (!snap.exists()) {
                val profile = UserProfileConfig(
                    userId = uid,
                    displayName = displayName?.ifBlank { "Sniper Trader" } ?: "Sniper Trader",
                    email = email
                )
                userDoc.set(profile.toCreateMap(uid)).await()
            }

            // Ensure separate trailing configurations exist for all 5 instruments
            val configsCol = userDoc.collection("instrumentConfigs")
            val existingConfigs = configsCol.get().await().documents.map { it.id }.toSet()
            for (instrument in Instrument.entries) {
                if (instrument.docKey !in existingConfigs) {
                    val cfg = InstrumentTrailingConfig.defaultsFor(instrument, uid)
                    configsCol.document(instrument.docKey).set(cfg.toCreateMap(uid)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$userId")
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfileConfig?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfileConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId) }
        )
    }

    fun observeInstrumentConfigs(userId: String): Flow<List<InstrumentTrailingConfig>> = flow {
        val path = "users/$userId/instrumentConfigs"
        emitAll(
            db.collection("users").document(userId).collection("instrumentConfigs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(InstrumentTrailingConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeBrokers(userId: String): Flow<List<BrokerAccount>> = flow {
        val path = "users/$userId/brokers"
        emitAll(
            db.collection("users").document(userId).collection("brokers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BrokerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeSignals(userId: String): Flow<List<TradingSignalRecord>> = flow {
        val path = "users/$userId/signals"
        emitAll(
            db.collection("users").document(userId).collection("signals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TradingSignalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeTrades(userId: String): Flow<List<TradeRecord>> = flow {
        val path = "users/$userId/trades"
        emitAll(
            db.collection("users").document(userId).collection("trades")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TradeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    fun observeExecutionLogs(userId: String): Flow<List<ExecutionLogRecord>> = flow {
        val path = "users/$userId/executionLogs"
        emitAll(
            db.collection("users").document(userId).collection("executionLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ExecutionLogRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId) }
        )
    }

    suspend fun updateProfileSettings(updates: Map<String, Any>): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val payload = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveInstrumentTrailingConfig(config: InstrumentTrailingConfig): Result<Unit> {
        var path = "users/unknown/instrumentConfigs"
        return try {
            val uid = requireUserId()
            val instrument = Instrument.fromSymbol(config.instrument)
            val ref = db.collection("users").document(uid)
                .collection("instrumentConfigs").document(instrument.docKey)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(config.toCreateMap(uid)).await()
            } else {
                ref.update(
                    mapOf(
                        "autoTrailingEnabled" to config.autoTrailingEnabled,
                        "breakEvenEnabled" to config.breakEvenEnabled,
                        "breakEvenTriggerPips" to config.breakEvenTriggerPips.coerceIn(1.0, 50000.0),
                        "breakEvenOffsetPips" to config.breakEvenOffsetPips.coerceIn(0.0, 5000.0),
                        "profitLockEnabled" to config.profitLockEnabled,
                        "profitLockTriggerPips" to config.profitLockTriggerPips.coerceIn(1.0, 50000.0),
                        "profitLockAmountPips" to config.profitLockAmountPips.coerceIn(0.5, 50000.0),
                        "stepTrailingEnabled" to config.stepTrailingEnabled,
                        "stepTrailingDistancePips" to config.stepTrailingDistancePips.coerceIn(1.0, 50000.0),
                        "stepTrailingStepPips" to config.stepTrailingStepPips.coerceIn(0.5, 10000.0),
                        "maxSpreadPips" to config.maxSpreadPips.coerceIn(0.5, 1000.0),
                        "defaultLotSize" to config.defaultLotSize.coerceIn(0.01, 100.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBrokerAccount(account: BrokerAccount): Result<String> {
        var path = "users/unknown/brokers"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("brokers").document()
            path = ref.path
            ref.set(account.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBrokerStatus(
        brokerId: String,
        connectionStatus: String,
        autoTradeActive: Boolean
    ): Result<Unit> {
        var path = "users/unknown/brokers/$brokerId"
        return try {
            val uid = requireUserId()
            require(brokerId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("brokers").document(brokerId)
            path = ref.path
            ref.update(
                mapOf(
                    "connectionStatus" to connectionStatus,
                    "autoTradeActive" to autoTradeActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBrokerAccount(brokerId: String): Result<Unit> {
        var path = "users/unknown/brokers/$brokerId"
        return try {
            val uid = requireUserId()
            require(brokerId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("brokers").document(brokerId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun publishSignal(signal: TradingSignalRecord): Result<String> {
        var path = "users/unknown/signals"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("signals").document()
            path = ref.path
            ref.set(signal.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSignalStatus(signalId: String, status: String, pnlUsd: Double): Result<Unit> {
        var path = "users/unknown/signals/$signalId"
        return try {
            val uid = requireUserId()
            require(signalId.isNotBlank())
            val ref = db.collection("users").document(uid).collection("signals").document(signalId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to status,
                    "pnlUsd" to pnlUsd,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordTrade(trade: TradeRecord): Result<String> {
        var path = "users/unknown/trades"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("trades").document()
            path = ref.path
            ref.set(trade.toCreateMap(uid)).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOpenTradeStopLoss(tradeId: String, newStopLoss: Double, note: String): Result<Unit> {
        var path = "users/unknown/trades/$tradeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("trades").document(tradeId)
            path = ref.path
            ref.update(
                mapOf(
                    "stopLoss" to newStopLoss,
                    "executionNote" to note.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finalizeOpenTrade(
        tradeId: String,
        exitPrice: Double,
        pnlUsd: Double,
        riskRewardAchieved: Double,
        outcome: String,
        note: String
    ): Result<Unit> {
        var path = "users/unknown/trades/$tradeId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("trades").document(tradeId)
            path = ref.path
            ref.update(
                mapOf(
                    "exitPrice" to exitPrice.coerceAtLeast(0.0),
                    "pnlUsd" to pnlUsd,
                    "riskRewardAchieved" to riskRewardAchieved,
                    "outcome" to outcome,
                    "executionNote" to note.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendExecutionLog(
        eventType: String,
        instrument: String,
        severity: String,
        message: String
    ): Result<Unit> {
        var path = "users/unknown/executionLogs"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("executionLogs").document()
            path = ref.path
            val record = ExecutionLogRecord(
                userId = uid,
                eventType = eventType,
                instrument = instrument,
                severity = severity,
                message = message
            )
            ref.set(record.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
