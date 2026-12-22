package com.example.data

import com.example.data.model.BrokerAccount
import com.example.data.model.RiskConfig
import com.example.data.model.RiskEvent
import com.example.data.model.RiskEventSeverity
import com.example.data.model.RiskEventType
import com.example.data.model.TradeRecord
import com.example.data.model.TradingStrategy
import kotlinx.coroutines.flow.Flow

/**
 * Shared contract implemented by both the cloud Firestore TradingRepository
 * and the on-device LocalDemoRepository (no-login free demo mode).
 */
interface TradingDataSource {
    fun observeBrokers(uid: String): Flow<List<BrokerAccount>>
    fun observeStrategies(uid: String): Flow<List<TradingStrategy>>
    fun observeTrades(uid: String): Flow<List<TradeRecord>>
    fun observeRiskConfig(uid: String): Flow<RiskConfig>
    fun observeRiskEvents(uid: String): Flow<List<RiskEvent>>

    suspend fun ensureSeededForNewUser(uid: String): Result<Unit>

    suspend fun addBroker(uid: String, broker: BrokerAccount, makeDefault: Boolean): Result<String>
    suspend fun setDefaultBroker(uid: String, brokerId: String, allBrokerIds: List<String>): Result<Unit>
    suspend fun updateBrokerFields(uid: String, brokerId: String, fields: Map<String, Any>): Result<Unit>
    suspend fun deleteBroker(uid: String, brokerId: String): Result<Unit>

    suspend fun addStrategy(uid: String, strategy: TradingStrategy): Result<String>
    suspend fun updateStrategyFields(uid: String, strategyId: String, fields: Map<String, Any>): Result<Unit>
    suspend fun deleteStrategy(uid: String, strategyId: String): Result<Unit>

    suspend fun createTrade(uid: String, trade: TradeRecord): Result<String>
    suspend fun updateTradeStop(
        uid: String,
        tradeId: String,
        newStopLossPrice: Double,
        breakEvenTriggered: Boolean,
    ): Result<Unit>
    suspend fun closeTrade(
        uid: String,
        tradeId: String,
        exitPrice: Double,
        pnlUsd: Double,
        rMultiple: Double,
        closeReason: String,
    ): Result<Unit>

    suspend fun updateRiskConfig(uid: String, fields: Map<String, Any>): Result<Unit>
    suspend fun logRiskEvent(
        uid: String,
        type: RiskEventType,
        severity: RiskEventSeverity,
        title: String,
        detail: String,
    ): Result<Unit>
}
