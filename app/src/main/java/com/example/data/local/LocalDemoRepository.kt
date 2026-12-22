package com.example.data.local

import com.example.data.TradingDataSource
import com.example.data.firebase.TradingRepository
import com.example.data.model.BaseCurrency
import com.example.data.model.BrokerAccount
import com.example.data.model.BrokerProtocol
import com.example.data.model.RiskConfig
import com.example.data.model.RiskEvent
import com.example.data.model.RiskEventSeverity
import com.example.data.model.RiskEventType
import com.example.data.model.StopLossMode
import com.example.data.model.StrategyType
import com.example.data.model.Timeframe
import com.example.data.model.TradeRecord
import com.example.data.model.TradingEnvironment
import com.example.data.model.TradingStrategy
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Fully functional on-device Paper Demo repository for free no-login usage.
 * Keeps all state in memory without making any unauthenticated Firestore calls.
 */
class LocalDemoRepository : TradingDataSource {

    private val brokers = MutableStateFlow<List<BrokerAccount>>(emptyList())
    private val strategies = MutableStateFlow<List<TradingStrategy>>(emptyList())
    private val trades = MutableStateFlow<List<TradeRecord>>(emptyList())
    private val riskConfig = MutableStateFlow(RiskConfig())
    private val riskEvents = MutableStateFlow<List<RiskEvent>>(emptyList())

    override fun observeBrokers(uid: String): Flow<List<BrokerAccount>> = brokers.asStateFlow()
    override fun observeStrategies(uid: String): Flow<List<TradingStrategy>> = strategies.asStateFlow()
    override fun observeTrades(uid: String): Flow<List<TradeRecord>> = trades.asStateFlow()
    override fun observeRiskConfig(uid: String): Flow<RiskConfig> = riskConfig.asStateFlow()
    override fun observeRiskEvents(uid: String): Flow<List<RiskEvent>> = riskEvents.asStateFlow()

    override suspend fun ensureSeededForNewUser(uid: String): Result<Unit> = runCatching {
        if (brokers.value.isNotEmpty()) return@runCatching
        val now = Timestamp.now()
        val defaultBroker = BrokerAccount(
            id = "ic_markets_demo",
            userId = uid,
            brokerKey = "ic_markets",
            displayName = "IC Markets MT5",
            protocol = BrokerProtocol.MT5_BRIDGE_REST.name,
            environment = TradingEnvironment.PAPER_DEMO.name,
            serverHost = "https://icmarkets-mt5-demo.tradeinc.app/v1",
            accountNumber = "ICM-501928",
            baseCurrency = BaseCurrency.USD.name,
            balance = 10000.0,
            equity = 10000.0,
            leverage = 500,
            commissionPerLot = 7.0,
            connected = true,
            defaultBroker = true,
            hasStoredApiToken = false,
            notes = "Trusted MT5 · Free login paper demo",
            createdAt = now,
            updatedAt = now,
        )
        val justMarketsBroker = BrokerAccount(
            id = "just_markets_demo",
            userId = uid,
            brokerKey = "just_markets",
            displayName = "JustMarkets MT5",
            protocol = BrokerProtocol.MT5_BRIDGE_REST.name,
            environment = TradingEnvironment.PAPER_DEMO.name,
            serverHost = "https://justmarkets-mt5-demo.tradeinc.app/v1",
            accountNumber = "JM-318402",
            baseCurrency = BaseCurrency.USD.name,
            balance = 10000.0,
            equity = 10000.0,
            leverage = 500,
            commissionPerLot = 6.0,
            connected = true,
            defaultBroker = false,
            hasStoredApiToken = false,
            notes = "Trusted MT5 · Free login paper demo",
            createdAt = now,
            updatedAt = now,
        )
        brokers.value = listOf(defaultBroker, justMarketsBroker)
        strategies.value = listOf(
            TradingStrategy(
                id = "starter_dennis_turtle",
                userId = uid,
                brokerId = defaultBroker.id,
                brokerName = defaultBroker.displayName,
                name = "Dennis Turtle Breakout",
                symbol = "XAUUSD",
                strategyType = StrategyType.TURTLE_BREAKOUT.name,
                timeframe = Timeframe.H4.name,
                active = false,
                riskPerTradePct = 0.5,
                stopLossMode = StopLossMode.ATR_MULTIPLIER.name,
                stopLossValue = 1.5,
                riskRewardRatio = 3.0,
                trailingEnabled = true,
                trailingStopPips = 12.0,
                breakEvenEnabled = true,
                fastParam = 10,
                slowParam = 20,
                lastSignal = "Richard Dennis · Trend guard + 0.01 lot / -$0.01 cap",
                createdAt = now,
                updatedAt = now,
            ),
            TradingStrategy(
                id = "starter_seykota_ema",
                userId = uid,
                brokerId = defaultBroker.id,
                brokerName = defaultBroker.displayName,
                name = "Seykota EMA Cross",
                symbol = "USDJPY",
                strategyType = StrategyType.EMA_CROSSOVER.name,
                timeframe = Timeframe.H4.name,
                active = false,
                riskPerTradePct = 0.5,
                stopLossMode = StopLossMode.ATR_MULTIPLIER.name,
                stopLossValue = 1.5,
                riskRewardRatio = 3.0,
                trailingEnabled = true,
                trailingStopPips = 12.0,
                breakEvenEnabled = true,
                fastParam = 5,
                slowParam = 15,
                lastSignal = "Ed Seykota · Trend guard + 0.01 lot / -$0.01 cap",
                createdAt = now,
                updatedAt = now,
            ),
            TradingStrategy(
                id = "starter_ict_fvg",
                userId = uid,
                brokerId = justMarketsBroker.id,
                brokerName = justMarketsBroker.displayName,
                name = "ICT Liquidity & FVG",
                symbol = "GBPUSD",
                strategyType = StrategyType.ICT_FVG_SWEEP.name,
                timeframe = Timeframe.M5.name,
                active = false,
                riskPerTradePct = 0.5,
                stopLossMode = StopLossMode.ATR_MULTIPLIER.name,
                stopLossValue = 1.5,
                riskRewardRatio = 2.5,
                trailingEnabled = true,
                trailingStopPips = 10.0,
                breakEvenEnabled = true,
                fastParam = 3,
                slowParam = 12,
                lastSignal = "ICT Huddleston · Trend guard + 0.01 lot / -$0.01 cap",
                createdAt = now,
                updatedAt = now,
            ),
        )
        riskConfig.value = RiskConfig(
            userId = uid,
            currentTradingDay = TradingRepository.todayUtc(),
            startingDailyEquity = 10000.0,
            updatedAt = now,
        )
        riskEvents.value = listOf(
            RiskEvent(
                id = newId(),
                userId = uid,
                eventType = RiskEventType.SYSTEM.name,
                severity = RiskEventSeverity.INFO.name,
                title = "Free Trusted MT5 Ready",
                detail = "IC Markets MT5 & JustMarkets MT5 paper desks active on-device. Adding other brokers requires Multi-Broker Pro.",
                createdAt = now,
            ),
        )
        Unit
    }

    override suspend fun addBroker(uid: String, broker: BrokerAccount, makeDefault: Boolean): Result<String> = runCatching {
        val id = newId()
        val now = Timestamp.now()
        val created = broker.copy(id = id, userId = uid, defaultBroker = makeDefault, createdAt = now, updatedAt = now)
        brokers.update { list ->
            val updated = if (makeDefault) list.map { it.copy(defaultBroker = false) } else list
            (updated + created).sortedByDescending { it.defaultBroker }
        }
        id
    }

    override suspend fun setDefaultBroker(uid: String, brokerId: String, allBrokerIds: List<String>): Result<Unit> = runCatching {
        val now = Timestamp.now()
        brokers.update { list ->
            list.map { it.copy(defaultBroker = it.id == brokerId, updatedAt = now) }
                .sortedByDescending { it.defaultBroker }
        }
        Unit
    }

    override suspend fun updateBrokerFields(uid: String, brokerId: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val now = Timestamp.now()
        brokers.update { list ->
            list.map { b ->
                if (b.id != brokerId) b else b.copy(
                    connected = (fields["connected"] as? Boolean) ?: b.connected,
                    balance = (fields["balance"] as? Number)?.toDouble() ?: b.balance,
                    equity = (fields["equity"] as? Number)?.toDouble() ?: b.equity,
                    updatedAt = now,
                )
            }
        }
        Unit
    }

    override suspend fun deleteBroker(uid: String, brokerId: String): Result<Unit> = runCatching {
        brokers.update { list -> list.filterNot { it.id == brokerId } }
        Unit
    }

    override suspend fun addStrategy(uid: String, strategy: TradingStrategy): Result<String> = runCatching {
        val id = newId()
        val now = Timestamp.now()
        val created = strategy.copy(id = id, userId = uid, createdAt = now, updatedAt = now)
        strategies.update { list -> (list + created).sortedByDescending { it.active } }
        id
    }

    override suspend fun updateStrategyFields(uid: String, strategyId: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val now = Timestamp.now()
        strategies.update { list ->
            list.map { s ->
                if (s.id != strategyId) s else s.copy(
                    active = (fields["active"] as? Boolean) ?: s.active,
                    lastSignal = (fields["lastSignal"] as? String) ?: s.lastSignal,
                    tradesExecuted = (fields["tradesExecuted"] as? Number)?.toInt() ?: s.tradesExecuted,
                    winsCount = (fields["winsCount"] as? Number)?.toInt() ?: s.winsCount,
                    totalPnlUsd = (fields["totalPnlUsd"] as? Number)?.toDouble() ?: s.totalPnlUsd,
                    updatedAt = now,
                )
            }.sortedByDescending { it.active }
        }
        Unit
    }

    override suspend fun deleteStrategy(uid: String, strategyId: String): Result<Unit> = runCatching {
        strategies.update { list -> list.filterNot { it.id == strategyId } }
        Unit
    }

    override suspend fun createTrade(uid: String, trade: TradeRecord): Result<String> = runCatching {
        val id = newId()
        val now = Timestamp.now()
        val created = trade.copy(id = id, userId = uid, openedAt = now, updatedAt = now)
        trades.update { list -> listOf(created) + list }
        id
    }

    override suspend fun updateTradeStop(
        uid: String,
        tradeId: String,
        newStopLossPrice: Double,
        breakEvenTriggered: Boolean,
    ): Result<Unit> = runCatching {
        val now = Timestamp.now()
        trades.update { list ->
            list.map { t ->
                if (t.id != tradeId || t.status == "CLOSED") t else t.copy(
                    stopLossPrice = newStopLossPrice,
                    breakEvenTriggered = breakEvenTriggered,
                    updatedAt = now,
                )
            }
        }
        Unit
    }

    override suspend fun closeTrade(
        uid: String,
        tradeId: String,
        exitPrice: Double,
        pnlUsd: Double,
        rMultiple: Double,
        closeReason: String,
    ): Result<Unit> = runCatching {
        val now = Timestamp.now()
        trades.update { list ->
            list.map { t ->
                if (t.id != tradeId || t.status == "CLOSED") t else t.copy(
                    status = "CLOSED",
                    exitPrice = exitPrice,
                    pnlUsd = pnlUsd,
                    rMultiple = rMultiple,
                    closeReason = closeReason.take(60),
                    closedAt = now,
                    updatedAt = now,
                )
            }
        }
        Unit
    }

    override suspend fun updateRiskConfig(uid: String, fields: Map<String, Any>): Result<Unit> = runCatching {
        val now = Timestamp.now()
        riskConfig.update { c ->
            c.copy(
                autoTradingEnabled = (fields["autoTradingEnabled"] as? Boolean) ?: c.autoTradingEnabled,
                defaultRiskPerTradePct = (fields["defaultRiskPerTradePct"] as? Number)?.toDouble() ?: c.defaultRiskPerTradePct,
                maxDailyDrawdownPct = (fields["maxDailyDrawdownPct"] as? Number)?.toDouble() ?: c.maxDailyDrawdownPct,
                maxDailyLossUsd = (fields["maxDailyLossUsd"] as? Number)?.toDouble() ?: c.maxDailyLossUsd,
                maxOpenPositions = (fields["maxOpenPositions"] as? Number)?.toInt() ?: c.maxOpenPositions,
                maxConsecutiveLosses = (fields["maxConsecutiveLosses"] as? Number)?.toInt() ?: c.maxConsecutiveLosses,
                maxSpreadPips = (fields["maxSpreadPips"] as? Number)?.toDouble() ?: c.maxSpreadPips,
                maxLotPerTrade = (fields["maxLotPerTrade"] as? Number)?.toDouble() ?: c.maxLotPerTrade,
                defaultStopLossMode = (fields["defaultStopLossMode"] as? String) ?: c.defaultStopLossMode,
                defaultStopLossPips = (fields["defaultStopLossPips"] as? Number)?.toDouble() ?: c.defaultStopLossPips,
                atrSlMultiplier = (fields["atrSlMultiplier"] as? Number)?.toDouble() ?: c.atrSlMultiplier,
                defaultRiskRewardRatio = (fields["defaultRiskRewardRatio"] as? Number)?.toDouble() ?: c.defaultRiskRewardRatio,
                flattenOnHalt = (fields["flattenOnHalt"] as? Boolean) ?: c.flattenOnHalt,
                breakEvenEnabled = (fields["breakEvenEnabled"] as? Boolean) ?: c.breakEvenEnabled,
                trailingStopEnabled = (fields["trailingStopEnabled"] as? Boolean) ?: c.trailingStopEnabled,
                tradingHalted = (fields["tradingHalted"] as? Boolean) ?: c.tradingHalted,
                haltReason = (fields["haltReason"] as? String) ?: c.haltReason,
                startingDailyEquity = (fields["startingDailyEquity"] as? Number)?.toDouble() ?: c.startingDailyEquity,
                currentTradingDay = (fields["currentTradingDay"] as? String) ?: c.currentTradingDay,
                consecutiveLossesCount = (fields["consecutiveLossesCount"] as? Number)?.toInt() ?: c.consecutiveLossesCount,
                updatedAt = now,
            )
        }
        Unit
    }

    override suspend fun logRiskEvent(
        uid: String,
        type: RiskEventType,
        severity: RiskEventSeverity,
        title: String,
        detail: String,
    ): Result<Unit> = runCatching {
        val ev = RiskEvent(
            id = newId(),
            userId = uid,
            eventType = type.name,
            severity = severity.name,
            title = title.take(100),
            detail = detail.take(320),
            createdAt = Timestamp.now(),
        )
        riskEvents.update { list -> (listOf(ev) + list).take(40) }
        Unit
    }

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)
}
