package com.example.data.firebase

import com.example.data.TradingDataSource
import com.example.data.model.BrokerAccount
import com.example.data.model.RiskConfig
import com.example.data.model.RiskEvent
import com.example.data.model.RiskEventSeverity
import com.example.data.model.RiskEventType
import com.example.data.model.StopLossMode
import com.example.data.model.StrategyType
import com.example.data.model.Timeframe
import com.example.data.model.TradeRecord
import com.example.data.model.TradingStrategy
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TradingRepository(private val db: FirebaseFirestore) : TradingDataSource {

    private fun userRoot(uid: String) = db.collection("users").document(uid)
    private fun brokersCol(uid: String) = userRoot(uid).collection("brokers")
    private fun strategiesCol(uid: String) = userRoot(uid).collection("strategies")
    private fun tradesCol(uid: String) = userRoot(uid).collection("trades")
    private fun settingsDoc(uid: String) = userRoot(uid).collection("settings").document(RISK_DOC_ID)
    private fun eventsCol(uid: String) = userRoot(uid).collection("risk_events")

    override fun observeBrokers(uid: String): Flow<List<BrokerAccount>> = callbackFlow {
        val path = "users/$uid/brokers"
        val reg: ListenerRegistration = brokersCol(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, path), err))
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(BrokerAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    ?.sortedByDescending { it.defaultBroker }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeStrategies(uid: String): Flow<List<TradingStrategy>> = callbackFlow {
        val path = "users/$uid/strategies"
        val reg: ListenerRegistration = strategiesCol(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, path), err))
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(TradingStrategy::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    ?.sortedByDescending { it.active }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeTrades(uid: String): Flow<List<TradeRecord>> = callbackFlow {
        val path = "users/$uid/trades"
        val reg: ListenerRegistration = tradesCol(uid)
            .orderBy("openedAt", Query.Direction.DESCENDING)
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, path), err))
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(TradeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override fun observeRiskConfig(uid: String): Flow<RiskConfig> = callbackFlow {
        val path = "users/$uid/settings/$RISK_DOC_ID"
        val reg: ListenerRegistration = settingsDoc(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.GET, path), err))
                    return@addSnapshotListener
                }
                val cfg = snap?.toObject(RiskConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: RiskConfig(userId = uid, currentTradingDay = todayUtc())
                trySend(cfg)
            }
        awaitClose { reg.remove() }
    }

    override fun observeRiskEvents(uid: String): Flow<List<RiskEvent>> = callbackFlow {
        val path = "users/$uid/risk_events"
        val reg: ListenerRegistration = eventsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(IllegalStateException(FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.LIST, path), err))
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(RiskEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    override suspend fun ensureSeededForNewUser(uid: String): Result<Unit> = runCatching {
        val cfgSnap = settingsDoc(uid).get().await()
        val brokerSnap = brokersCol(uid).limit(1).get().await()
        val batch = db.batch()
        var wroteAnything = false

        if (brokerSnap.isEmpty) {
            val defaultBrokerRef = brokersCol(uid).document("ic_markets_default")
            batch.set(
                defaultBrokerRef,
                mapOf(
                    "userId" to uid,
                    "brokerKey" to "ic_markets",
                    "displayName" to "IC Markets MT5",
                    "protocol" to "MT5_BRIDGE_REST",
                    "environment" to "PAPER_DEMO",
                    "serverHost" to "https://icmarkets-mt5-demo.tradeinc.app/v1",
                    "accountNumber" to "ICM-501928",
                    "baseCurrency" to "USD",
                    "balance" to 10000.0,
                    "equity" to 10000.0,
                    "leverage" to 500,
                    "commissionPerLot" to 7.0,
                    "connected" to true,
                    "defaultBroker" to true,
                    "hasStoredApiToken" to false,
                    "notes" to "Trusted MT5 · Free login paper demo",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val justMarketsRef = brokersCol(uid).document("just_markets_default")
            batch.set(
                justMarketsRef,
                mapOf(
                    "userId" to uid,
                    "brokerKey" to "just_markets",
                    "displayName" to "JustMarkets MT5",
                    "protocol" to "MT5_BRIDGE_REST",
                    "environment" to "PAPER_DEMO",
                    "serverHost" to "https://justmarkets-mt5-demo.tradeinc.app/v1",
                    "accountNumber" to "JM-318402",
                    "baseCurrency" to "USD",
                    "balance" to 10000.0,
                    "equity" to 10000.0,
                    "leverage" to 500,
                    "commissionPerLot" to 6.0,
                    "connected" to true,
                    "defaultBroker" to false,
                    "hasStoredApiToken" to false,
                    "notes" to "Trusted MT5 · Free login paper demo",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val starterTurtleRef = strategiesCol(uid).document("starter_dennis_turtle")
            batch.set(
                starterTurtleRef,
                mapOf(
                    "userId" to uid,
                    "brokerId" to defaultBrokerRef.id,
                    "brokerName" to "IC Markets MT5",
                    "name" to "Dennis Turtle Breakout",
                    "symbol" to "XAUUSD",
                    "strategyType" to StrategyType.TURTLE_BREAKOUT.name,
                    "timeframe" to Timeframe.H4.name,
                    "active" to false,
                    "riskPerTradePct" to 0.5,
                    "stopLossMode" to StopLossMode.ATR_MULTIPLIER.name,
                    "stopLossValue" to 1.5,
                    "riskRewardRatio" to 3.0,
                    "trailingEnabled" to true,
                    "trailingStopPips" to 12.0,
                    "breakEvenEnabled" to true,
                    "fastParam" to 10,
                    "slowParam" to 20,
                    "lastSignal" to "Richard Dennis · Trend guard + 0.01 lot / -$0.01 cap",
                    "tradesExecuted" to 0,
                    "winsCount" to 0,
                    "totalPnlUsd" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val starterSeykotaRef = strategiesCol(uid).document("starter_seykota_ema")
            batch.set(
                starterSeykotaRef,
                mapOf(
                    "userId" to uid,
                    "brokerId" to defaultBrokerRef.id,
                    "brokerName" to "IC Markets MT5",
                    "name" to "Seykota EMA Cross",
                    "symbol" to "USDJPY",
                    "strategyType" to StrategyType.EMA_CROSSOVER.name,
                    "timeframe" to Timeframe.H4.name,
                    "active" to false,
                    "riskPerTradePct" to 0.5,
                    "stopLossMode" to StopLossMode.ATR_MULTIPLIER.name,
                    "stopLossValue" to 1.5,
                    "riskRewardRatio" to 3.0,
                    "trailingEnabled" to true,
                    "trailingStopPips" to 12.0,
                    "breakEvenEnabled" to true,
                    "fastParam" to 5,
                    "slowParam" to 15,
                    "lastSignal" to "Ed Seykota · Trend guard + 0.01 lot / -$0.01 cap",
                    "tradesExecuted" to 0,
                    "winsCount" to 0,
                    "totalPnlUsd" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val starterIctRef = strategiesCol(uid).document("starter_ict_fvg")
            batch.set(
                starterIctRef,
                mapOf(
                    "userId" to uid,
                    "brokerId" to justMarketsRef.id,
                    "brokerName" to "JustMarkets MT5",
                    "name" to "ICT Liquidity & FVG",
                    "symbol" to "GBPUSD",
                    "strategyType" to StrategyType.ICT_FVG_SWEEP.name,
                    "timeframe" to Timeframe.M5.name,
                    "active" to false,
                    "riskPerTradePct" to 0.5,
                    "stopLossMode" to StopLossMode.ATR_MULTIPLIER.name,
                    "stopLossValue" to 1.5,
                    "riskRewardRatio" to 2.5,
                    "trailingEnabled" to true,
                    "trailingStopPips" to 10.0,
                    "breakEvenEnabled" to true,
                    "fastParam" to 3,
                    "slowParam" to 12,
                    "lastSignal" to "ICT Huddleston · Trend guard + 0.01 lot / -$0.01 cap",
                    "tradesExecuted" to 0,
                    "winsCount" to 0,
                    "totalPnlUsd" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val eventRef = eventsCol(uid).document()
            batch.set(
                eventRef,
                mapOf(
                    "userId" to uid,
                    "eventType" to RiskEventType.SYSTEM.name,
                    "severity" to RiskEventSeverity.INFO.name,
                    "title" to "Trade Inc Guard Initialized",
                    "detail" to "IC Markets MT5 & JustMarkets MT5 free desks ready with 3.0% daily drawdown circuit breaker.",
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
            wroteAnything = true
        }

        if (!cfgSnap.exists()) {
            batch.set(
                settingsDoc(uid),
                mapOf(
                    "userId" to uid,
                    "autoTradingEnabled" to false,
                    "defaultRiskPerTradePct" to 1.0,
                    "maxDailyDrawdownPct" to 3.0,
                    "maxDailyLossUsd" to 300.0,
                    "maxOpenPositions" to 4,
                    "maxConsecutiveLosses" to 3,
                    "maxSpreadPips" to 1.8,
                    "maxLotPerTrade" to 6000.0,
                    "defaultStopLossMode" to StopLossMode.ATR_MULTIPLIER.name,
                    "defaultStopLossPips" to 18.0,
                    "atrSlMultiplier" to 1.5,
                    "defaultRiskRewardRatio" to 2.0,
                    "flattenOnHalt" to true,
                    "breakEvenEnabled" to true,
                    "trailingStopEnabled" to true,
                    "tradingHalted" to false,
                    "haltReason" to "",
                    "startingDailyEquity" to 10000.0,
                    "currentTradingDay" to todayUtc(),
                    "consecutiveLossesCount" to 0,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            wroteAnything = true
        }

        if (wroteAnything) batch.commit().await()
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.WRITE, "users/$uid/seed")
    }

    override suspend fun addBroker(uid: String, broker: BrokerAccount, makeDefault: Boolean): Result<String> = runCatching {
        val col = brokersCol(uid)
        val newRef = col.document()
        val existing = if (makeDefault) col.get().await().documents else emptyList()
        val batch = db.batch()
        if (makeDefault) {
            existing.forEach { doc ->
                if (doc.getBoolean("defaultBroker") == true) {
                    batch.update(doc.reference, mapOf("defaultBroker" to false, "updatedAt" to FieldValue.serverTimestamp()))
                }
            }
        }
        batch.set(
            newRef,
            mapOf(
                "userId" to uid,
                "brokerKey" to broker.brokerKey,
                "displayName" to broker.displayName.take(60),
                "protocol" to broker.protocol,
                "environment" to broker.environment,
                "serverHost" to broker.serverHost.take(160),
                "accountNumber" to broker.accountNumber.take(64),
                "baseCurrency" to broker.baseCurrency,
                "balance" to broker.balance.coerceAtLeast(0.0),
                "equity" to broker.equity.coerceAtLeast(0.0),
                "leverage" to broker.leverage.coerceIn(1, 1000),
                "commissionPerLot" to broker.commissionPerLot.coerceIn(0.0, 100.0),
                "connected" to broker.connected,
                "defaultBroker" to makeDefault,
                "hasStoredApiToken" to broker.hasStoredApiToken,
                "notes" to broker.notes.take(240),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        newRef.id
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.CREATE, "users/$uid/brokers")
    }

    override suspend fun setDefaultBroker(uid: String, brokerId: String, allBrokerIds: List<String>): Result<Unit> = runCatching {
        val batch = db.batch()
        allBrokerIds.forEach { id ->
            batch.update(
                brokersCol(uid).document(id),
                mapOf(
                    "defaultBroker" to (id == brokerId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
        }
        batch.commit().await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/brokers/$brokerId")
    }

    override suspend fun updateBrokerFields(uid: String, brokerId: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val payload = fields.toMutableMap().apply {
            remove("id")
            put("updatedAt", FieldValue.serverTimestamp())
        }
        brokersCol(uid).document(brokerId).update(payload).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/brokers/$brokerId")
    }

    override suspend fun deleteBroker(uid: String, brokerId: String): Result<Unit> = runCatching {
        brokersCol(uid).document(brokerId).delete().await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.DELETE, "users/$uid/brokers/$brokerId")
    }

    override suspend fun addStrategy(uid: String, strategy: TradingStrategy): Result<String> = runCatching {
        val ref = strategiesCol(uid).document()
        ref.set(
            mapOf(
                "userId" to uid,
                "brokerId" to strategy.brokerId,
                "brokerName" to strategy.brokerName.take(60),
                "name" to strategy.name.take(60),
                "symbol" to strategy.symbol.take(16),
                "strategyType" to strategy.strategyType,
                "timeframe" to strategy.timeframe,
                "active" to strategy.active,
                "riskPerTradePct" to strategy.riskPerTradePct.coerceIn(0.1, 5.0),
                "stopLossMode" to strategy.stopLossMode,
                "stopLossValue" to strategy.stopLossValue.coerceIn(0.5, 500.0),
                "riskRewardRatio" to strategy.riskRewardRatio.coerceIn(0.5, 10.0),
                "trailingEnabled" to strategy.trailingEnabled,
                "trailingStopPips" to strategy.trailingStopPips.coerceIn(0.0, 200.0),
                "breakEvenEnabled" to strategy.breakEvenEnabled,
                "fastParam" to strategy.fastParam.coerceIn(1, 200),
                "slowParam" to strategy.slowParam.coerceIn(2, 400),
                "lastSignal" to strategy.lastSignal.take(160),
                "tradesExecuted" to 0,
                "winsCount" to 0,
                "totalPnlUsd" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        ref.id
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.CREATE, "users/$uid/strategies")
    }

    override suspend fun updateStrategyFields(uid: String, strategyId: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val payload = fields.toMutableMap().apply {
            remove("id")
            put("updatedAt", FieldValue.serverTimestamp())
        }
        strategiesCol(uid).document(strategyId).update(payload).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/strategies/$strategyId")
    }

    override suspend fun deleteStrategy(uid: String, strategyId: String): Result<Unit> = runCatching {
        strategiesCol(uid).document(strategyId).delete().await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.DELETE, "users/$uid/strategies/$strategyId")
    }

    override suspend fun createTrade(uid: String, trade: TradeRecord): Result<String> = runCatching {
        val ref = tradesCol(uid).document()
        ref.set(
            mapOf(
                "userId" to uid,
                "brokerId" to trade.brokerId,
                "brokerName" to trade.brokerName.take(60),
                "strategyId" to trade.strategyId.take(80),
                "strategyName" to trade.strategyName.take(60),
                "symbol" to trade.symbol.take(16),
                "direction" to trade.direction,
                "lots" to trade.lots.coerceIn(0.01, 6000.0),
                "entryPrice" to trade.entryPrice,
                "stopLossPrice" to trade.stopLossPrice,
                "takeProfitPrice" to trade.takeProfitPrice,
                "initialStopLossPrice" to trade.initialStopLossPrice,
                "exitPrice" to trade.exitPrice,
                "riskAmountUsd" to trade.riskAmountUsd.coerceAtLeast(0.0),
                "riskPercent" to trade.riskPercent.coerceIn(0.0, 10.0),
                "status" to trade.status,
                "pnlUsd" to trade.pnlUsd,
                "rMultiple" to trade.rMultiple,
                "closeReason" to trade.closeReason?.take(60),
                "breakEvenTriggered" to trade.breakEvenTriggered,
                "openedAt" to FieldValue.serverTimestamp(),
                "closedAt" to if (trade.status == "CLOSED") FieldValue.serverTimestamp() else null,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        ref.id
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.CREATE, "users/$uid/trades")
    }

    override suspend fun updateTradeStop(
        uid: String,
        tradeId: String,
        newStopLossPrice: Double,
        breakEvenTriggered: Boolean,
    ): Result<Unit> = runCatching {
        tradesCol(uid).document(tradeId).update(
            mapOf(
                "stopLossPrice" to newStopLossPrice,
                "breakEvenTriggered" to breakEvenTriggered,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/trades/$tradeId")
    }

    override suspend fun closeTrade(
        uid: String,
        tradeId: String,
        exitPrice: Double,
        pnlUsd: Double,
        rMultiple: Double,
        closeReason: String,
    ): Result<Unit> = runCatching {
        tradesCol(uid).document(tradeId).update(
            mapOf(
                "status" to "CLOSED",
                "exitPrice" to exitPrice,
                "pnlUsd" to pnlUsd,
                "rMultiple" to rMultiple,
                "closeReason" to closeReason.take(60),
                "closedAt" to Timestamp.now(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/trades/$tradeId")
    }

    override suspend fun updateRiskConfig(uid: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val payload = fields.toMutableMap().apply {
            remove("id")
            put("updatedAt", FieldValue.serverTimestamp())
        }
        settingsDoc(uid).update(payload).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.UPDATE, "users/$uid/settings/$RISK_DOC_ID")
    }

    override suspend fun logRiskEvent(
        uid: String,
        type: RiskEventType,
        severity: RiskEventSeverity,
        title: String,
        detail: String,
    ): Result<Unit> = runCatching {
        eventsCol(uid).document().set(
            mapOf(
                "userId" to uid,
                "eventType" to type.name,
                "severity" to severity.name,
                "title" to title.take(100),
                "detail" to detail.take(320),
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { err ->
        FirestoreErrorHandler.handleFirestoreError(err, FirestoreOperationType.CREATE, "users/$uid/risk_events")
    }

    companion object {
        const val RISK_DOC_ID = "risk_config"

        fun todayUtc(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date())
        }
    }
}
