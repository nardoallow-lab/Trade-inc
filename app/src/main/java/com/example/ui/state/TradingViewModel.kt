package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TradingDataSource
import com.example.data.firebase.TradingRepository
import com.example.data.model.BaseCurrency
import com.example.data.model.BrokerAccount
import com.example.data.model.BrokerCatalog
import com.example.data.model.BrokerProtocol
import com.example.data.model.DrawdownStatus
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.data.model.RiskConfig
import com.example.data.model.RiskEvent
import com.example.data.model.RiskEventSeverity
import com.example.data.model.RiskEventType
import com.example.data.model.StopLossMode
import com.example.data.model.StrategyType
import com.example.data.model.Timeframe
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import com.example.data.model.TradingEnvironment
import com.example.data.model.TradingStrategy
import com.example.data.security.BrokerSecretVault
import com.example.domain.market.BrokerPingResult
import com.example.domain.market.MarketFeedEngine
import com.example.domain.risk.RiskEngine
import com.example.domain.strategy.FamousTraderBot
import com.example.domain.strategy.FamousTraderCatalog
import com.example.domain.strategy.PrecisionMode
import com.example.domain.strategy.StrategyEvaluator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class TradingSnapshot(
    val brokers: List<BrokerAccount>,
    val activeBroker: BrokerAccount?,
    val strategies: List<TradingStrategy>,
    val openTrades: List<TradeRecord>,
    val closedTrades: List<TradeRecord>,
    val riskConfig: RiskConfig,
    val riskEvents: List<RiskEvent>,
    val quotes: Map<String, MarketQuote>,
    val drawdown: DrawdownStatus,
    val liveEquityUsd: Double,
    val floatingPnlUsd: Double,
    val usedMarginUsd: Double,
    val equityCurve: List<Double>,
)

class TradingViewModel(
    private val repository: TradingDataSource,
    private val secretVault: BrokerSecretVault,
    private val currentUserId: String,
    private val isLocalDemo: Boolean = false,
    private val hasProBrokerAccess: Boolean = false,
    private val marketEngine: MarketFeedEngine = MarketFeedEngine(),
) : ViewModel() {

    private val _quotes = MutableStateFlow(marketEngine.initialQuotes())
    private val _equityCurve = MutableStateFlow(listOf(10000.0))
    private val _pingResults = MutableStateFlow<Map<String, BrokerPingResult>>(emptyMap())
    val pingResults: StateFlow<Map<String, BrokerPingResult>> = _pingResults.asStateFlow()

    private val _testingBrokerId = MutableStateFlow<String?>(null)
    val testingBrokerId: StateFlow<String?> = _testingBrokerId.asStateFlow()

    private val _precisionMode = MutableStateFlow(PrecisionMode.PINPOINT)
    val precisionMode: StateFlow<PrecisionMode> = _precisionMode.asStateFlow()

    fun setPrecisionMode(mode: PrecisionMode) {
        _precisionMode.value = mode
        emitSnackbar("Bot Judgment set to ${mode.label} (${mode.description})")
    }

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val lastSignalAtMs = mutableMapOf<String, Long>()
    private var latestSnapshot: TradingSnapshot? = null
    private var haltTriggeredInFlight = false

    private val brokersFlow = repository.observeBrokers(currentUserId)
    private val strategiesFlow = repository.observeStrategies(currentUserId)
    private val tradesFlow = repository.observeTrades(currentUserId)
    private val riskConfigFlow = repository.observeRiskConfig(currentUserId)
    private val riskEventsFlow = repository.observeRiskEvents(currentUserId)

    val uiState: StateFlow<UiState<TradingSnapshot>> = combine(
        brokersFlow,
        strategiesFlow,
        tradesFlow,
        riskConfigFlow,
        combine(riskEventsFlow, _quotes, _equityCurve) { events, quotes, curve -> Triple(events, quotes, curve) },
    ) { brokers, strategies, trades, riskConfig, extras ->
        val (events, quotes, curve) = extras
        val activeBroker = brokers.firstOrNull { it.defaultBroker } ?: brokers.firstOrNull()
        val openTrades = trades.filter { it.status == "OPEN" }
        val closedTrades = trades.filter { it.status == "CLOSED" }
        val floatingPnl = RiskEngine.roundTo(
            openTrades.sumOf { trade ->
                val quote = quotes[trade.symbol]
                if (quote != null) RiskEngine.calculateFloatingPnlUsd(trade, quote) else 0.0
            },
            2,
        )
        val baseEquity = activeBroker?.balance ?: riskConfig.startingDailyEquity
        val liveEquity = RiskEngine.roundTo(baseEquity + floatingPnl, 2)
        val usedMargin = RiskEngine.estimateUsedMarginUsd(openTrades, activeBroker?.leverage ?: 500)
        val drawdown = RiskEngine.evaluateDrawdown(
            startingDailyEquity = riskConfig.startingDailyEquity,
            currentEquity = liveEquity,
            config = riskConfig,
        )
        val snap = TradingSnapshot(
            brokers = brokers,
            activeBroker = activeBroker,
            strategies = strategies,
            openTrades = openTrades,
            closedTrades = closedTrades,
            riskConfig = riskConfig,
            riskEvents = events,
            quotes = quotes,
            drawdown = drawdown,
            liveEquityUsd = liveEquity,
            floatingPnlUsd = floatingPnl,
            usedMarginUsd = usedMargin,
            equityCurve = if (curve.size > 1) curve else listOf(baseEquity, liveEquity),
        )
        latestSnapshot = snap
        snap
    }
        .map<TradingSnapshot, UiState<TradingSnapshot>> { UiState.Success(it) }
        .catch { err ->
            emit(UiState.Error(err.message ?: "Failed to sync cloud trading terminal."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading,
        )

    init {
        viewModelScope.launch {
            repository.ensureSeededForNewUser(currentUserId)
                .onFailure { emitSnackbar(it.message ?: "Unable to initialize starter workspace.") }
        }
        startMarketLoop()
    }

    private fun startMarketLoop() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_800L)
                val nextQuotes = marketEngine.tickQuotes(_quotes.value)
                _quotes.value = nextQuotes
                val snap = latestSnapshot ?: continue

                // Append live equity point to rolling chart curve
                val floating = snap.openTrades.sumOf { t ->
                    val q = nextQuotes[t.symbol]
                    if (q != null) RiskEngine.calculateFloatingPnlUsd(t, q) else 0.0
                }
                val liveEq = RiskEngine.roundTo((snap.activeBroker?.balance ?: 10000.0) + floating, 2)
                _equityCurve.value = (_equityCurve.value + liveEq).takeLast(32)

                runAutomatedRiskAndBots(snap, nextQuotes, liveEq)
            }
        }
    }

    private suspend fun runAutomatedRiskAndBots(
        snap: TradingSnapshot,
        quotes: Map<String, MarketQuote>,
        liveEquity: Double,
    ) {
        val cfg = snap.riskConfig
        val dd = RiskEngine.evaluateDrawdown(cfg.startingDailyEquity, liveEquity, cfg)

        // 1. Daily drawdown auto-halt circuit breaker
        if (!cfg.tradingHalted && dd.breached && !haltTriggeredInFlight) {
            haltTriggeredInFlight = true
            val reason = dd.breachReason ?: "Daily drawdown limit exceeded."
            repository.updateRiskConfig(
                currentUserId,
                mapOf(
                    "tradingHalted" to true,
                    "autoTradingEnabled" to false,
                    "haltReason" to reason,
                ),
            )
            repository.logRiskEvent(
                currentUserId,
                RiskEventType.DRAWDOWN_HALT,
                RiskEventSeverity.CRITICAL,
                "Auto-Halt Triggered",
                reason,
            )
            if (cfg.flattenOnHalt && snap.openTrades.isNotEmpty()) {
                flattenAllPositions("DD_HALT")
            }
            emitSnackbar("CIRCUIT BREAKER: $reason")
            haltTriggeredInFlight = false
            return
        }

        // 2. Manage open positions (SL, TP, Break-Even +1R, Trailing Stop)
        for (trade in snap.openTrades) {
            val quote = quotes[trade.symbol] ?: continue
            val isBuy = trade.directionEnum == TradeDirection.BUY
            val checkPrice = if (isBuy) quote.bid else quote.ask
            val hitSl = if (isBuy) checkPrice <= trade.stopLossPrice else checkPrice >= trade.stopLossPrice
            val hitTp = if (isBuy) checkPrice >= trade.takeProfitPrice else checkPrice <= trade.takeProfitPrice

            val pnl = RiskEngine.calculateFloatingPnlUsd(trade, quote)
            val isBot = RiskEngine.isBotTrade(trade)
            if (isBot && pnl <= -RiskEngine.MAX_BOT_LOSS_USD) {
                closePosition(trade, "BOT_CAP_0.01", quote)
                repository.logRiskEvent(
                    currentUserId,
                    RiskEventType.ORDER_BLOCKED,
                    RiskEventSeverity.WARNING,
                    "Bot $0.01 Loss Shield (${trade.symbol})",
                    "Auto-closed ${trade.strategyName} at simulated -$0.01 cap to protect balance.",
                )
                continue
            }
            if (hitSl) {
                closePosition(trade, if (isBot) "BOT_CAP_0.01" else if (trade.breakEvenTriggered) "BE_STOP" else "SL_HIT", quote)
                continue
            }
            if (hitTp) {
                closePosition(trade, "TP_HIT", quote)
                continue
            }

            // Smart Reversal Auto-Exit: exit bot trade early if opposite-direction confluence flips cleanly
            if (isBot) {
                val liveJudge = StrategyEvaluator.judgeMarket(
                    quote = quote,
                    maxSpreadPips = cfg.maxSpreadPips,
                    minScorePct = _precisionMode.value.minScore,
                )
                if (liveJudge.qualified && liveJudge.action != null && liveJudge.action != trade.directionEnum) {
                    closePosition(trade, "TREND_FLIP", quote)
                    repository.logRiskEvent(
                        currentUserId,
                        RiskEventType.SYSTEM,
                        RiskEventSeverity.INFO,
                        "Smart Reversal Exit (${trade.symbol})",
                        "Closed ${trade.strategyName} on ${liveJudge.scorePct}% opposite confluence (${liveJudge.verdictLabel}).",
                    )
                    continue
                }
            }

            if (cfg.breakEvenEnabled && !trade.breakEvenTriggered && pnl >= trade.riskAmountUsd && trade.riskAmountUsd > 0.0) {
                val bePrice = RiskEngine.calculateBreakEvenStop(trade)
                repository.updateTradeStop(currentUserId, trade.id, bePrice, true)
                repository.logRiskEvent(
                    currentUserId,
                    RiskEventType.BREAK_EVEN_SET,
                    RiskEventSeverity.INFO,
                    "Break-Even Locked (${trade.symbol})",
                    "Moved SL to $bePrice after reaching +1.0R.",
                )
            } else if (cfg.trailingStopEnabled && trade.breakEvenTriggered) {
                val newTrail = RiskEngine.evaluateTrailingStop(trade, quote, 12.0)
                if (newTrail != null) {
                    repository.updateTradeStop(currentUserId, trade.id, newTrail, true)
                }
            }
        }

        // 3. Evaluate active automated strategy bots (only in Paper Demo when not halted)
        val activeBroker = snap.activeBroker ?: return
        if (!cfg.autoTradingEnabled || cfg.tradingHalted || activeBroker.environmentEnum != TradingEnvironment.PAPER_DEMO) {
            return
        }
        val minScore = _precisionMode.value.minScore
        val nowMs = System.currentTimeMillis()
        for (strat in snap.strategies.filter { it.active }) {
            val lastMs = lastSignalAtMs[strat.id] ?: 0L
            if (nowMs - lastMs < 14_000L) continue
            val quote = quotes[strat.symbol] ?: continue
            val judgment = StrategyEvaluator.judgeMarket(quote, cfg.maxSpreadPips, minScore)
            val signal = StrategyEvaluator.evaluate(strat, quote, cfg.maxSpreadPips, minScore)
            if (signal == null) {
                val reason = judgment.blockReason ?: "Waiting for ${strat.strategyTypeEnum.label} trigger"
                repository.updateStrategyFields(
                    currentUserId,
                    strat.id,
                    mapOf("lastSignal" to "HOLD ${judgment.scorePct}%/${minScore}% — $reason"),
                )
                continue
            }
            lastSignalAtMs[strat.id] = nowMs

            val broker = snap.brokers.firstOrNull { it.id == strat.brokerId } ?: activeBroker
            val plan = RiskEngine.calculateBotPositionPlan(
                broker = broker,
                quote = quote,
                config = cfg,
                direction = signal.direction,
                riskRewardRatio = strat.riskRewardRatio,
                openPositionsCount = snap.openTrades.size,
                usedMarginUsd = snap.usedMarginUsd,
            )
            if (plan.allowed) {
                val trade = TradeRecord(
                    userId = currentUserId,
                    brokerId = broker.id,
                    brokerName = broker.displayName,
                    strategyId = strat.id,
                    strategyName = strat.name,
                    symbol = plan.symbol,
                    direction = plan.direction.name,
                    lots = plan.lots,
                    entryPrice = plan.entryPrice,
                    stopLossPrice = plan.stopLossPrice,
                    takeProfitPrice = plan.takeProfitPrice,
                    initialStopLossPrice = plan.stopLossPrice,
                    riskAmountUsd = plan.estimatedLossAtSlUsd,
                    riskPercent = plan.riskPercent,
                    status = "OPEN",
                )
                repository.createTrade(currentUserId, trade)
                repository.updateStrategyFields(
                    currentUserId,
                    strat.id,
                    mapOf("lastSignal" to "${signal.summary} → ${plan.direction.name} ${plan.lots} lots"),
                )
                emitSnackbar("${strat.name}: ${plan.direction.name} ${plan.lots} ${plan.symbol}")
            } else {
                repository.updateStrategyFields(
                    currentUserId,
                    strat.id,
                    mapOf("lastSignal" to "Blocked: ${plan.blockReason}"),
                )
                repository.logRiskEvent(
                    currentUserId,
                    RiskEventType.ORDER_BLOCKED,
                    RiskEventSeverity.WARNING,
                    "Bot Order Blocked (${strat.symbol})",
                    plan.blockReason ?: "Risk rule rejected trade.",
                )
            }
        }
    }

    fun toggleAutoTrading(enabled: Boolean) {
        val snap = latestSnapshot ?: return
        if (enabled && snap.riskConfig.tradingHalted) {
            emitSnackbar("Reset the Daily Drawdown circuit breaker before arming auto-trading.")
            return
        }
        val availableBalance = minOf(snap.activeBroker?.balance ?: 0.0, snap.liveEquityUsd)
        if (enabled && availableBalance < RiskEngine.MIN_DEPOSIT_TO_TRADE_USD) {
            emitSnackbar("Minimum $${String.format("%.2f", RiskEngine.MIN_DEPOSIT_TO_TRADE_USD)} deposit required before trades can start.")
            return
        }
        viewModelScope.launch {
            repository.updateRiskConfig(currentUserId, mapOf("autoTradingEnabled" to enabled))
                .onSuccess {
                    emitSnackbar(if (enabled) "Auto-trading armed with Risk Guard." else "Auto-trading paused.")
                }
                .onFailure { emitSnackbar(it.message ?: "Failed to update auto-trading.") }
        }
    }

    fun manualEmergencyHalt() {
        val snap = latestSnapshot ?: return
        viewModelScope.launch {
            repository.updateRiskConfig(
                currentUserId,
                mapOf(
                    "tradingHalted" to true,
                    "autoTradingEnabled" to false,
                    "haltReason" to "Manual emergency kill switch activated.",
                ),
            )
            repository.logRiskEvent(
                currentUserId,
                RiskEventType.MANUAL_HALT,
                RiskEventSeverity.CRITICAL,
                "Emergency Halt Activated",
                "User halted all automated trading & order entry.",
            )
            if (snap.openTrades.isNotEmpty()) flattenAllPositions("MANUAL_HALT")
            emitSnackbar("Emergency halt activated — trading locked.")
        }
    }

    fun resetCircuitBreakerAndStartNewDay() {
        val snap = latestSnapshot ?: return
        val newBaseline = RiskEngine.roundTo(snap.liveEquityUsd.coerceAtLeast(100.0), 2)
        viewModelScope.launch {
            repository.updateRiskConfig(
                currentUserId,
                mapOf(
                    "tradingHalted" to false,
                    "haltReason" to "",
                    "startingDailyEquity" to newBaseline,
                    "currentTradingDay" to TradingRepository.todayUtc(),
                    "consecutiveLossesCount" to 0,
                ),
            ).onSuccess {
                repository.logRiskEvent(
                    currentUserId,
                    RiskEventType.BREAKER_RESET,
                    RiskEventSeverity.INFO,
                    "Circuit Breaker Reset",
                    "Daily equity baseline reset to $${String.format("%.2f", newBaseline)}.",
                )
                emitSnackbar("Circuit breaker reset. New baseline $${String.format("%.2f", newBaseline)}.")
            }.onFailure {
                emitSnackbar(it.message ?: "Could not reset circuit breaker.")
            }
        }
    }

    fun simulateDailyDrawdownBreach() {
        val snap = latestSnapshot ?: return
        val broker = snap.activeBroker ?: return
        if (broker.environmentEnum != TradingEnvironment.PAPER_DEMO) return
        val cfg = snap.riskConfig
        val simulatedLoss = RiskEngine.roundTo(cfg.startingDailyEquity * ((cfg.maxDailyDrawdownPct + 0.4) / 100.0), 2)
        val reason = "Simulated breach: daily drawdown hit ${String.format("%.1f", cfg.maxDailyDrawdownPct + 0.4)}% (limit ${String.format("%.1f", cfg.maxDailyDrawdownPct)}%)."
        viewModelScope.launch {
            val newBal = (broker.balance - simulatedLoss).coerceAtLeast(0.0)
            repository.updateBrokerFields(currentUserId, broker.id, mapOf("balance" to newBal, "equity" to newBal))
            repository.updateRiskConfig(
                currentUserId,
                mapOf(
                    "tradingHalted" to true,
                    "autoTradingEnabled" to false,
                    "haltReason" to reason,
                ),
            )
            repository.logRiskEvent(
                currentUserId,
                RiskEventType.DRAWDOWN_HALT,
                RiskEventSeverity.CRITICAL,
                "Daily Drawdown Auto-Halt (Test)",
                reason,
            )
            emitSnackbar("Auto-halt verified! Trading is now locked.")
        }
    }

    fun updateRiskConfig(fields: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateRiskConfig(currentUserId, fields)
                .onSuccess { emitSnackbar("Risk rules saved to cloud.") }
                .onFailure { emitSnackbar(it.message ?: "Failed to save risk rules.") }
        }
    }

    fun executeQuickOrder(
        symbol: String,
        direction: TradeDirection,
        riskPercent: Double,
        slMode: StopLossMode,
        fixedSlPips: Double,
        atrMultiplier: Double,
        riskRewardRatio: Double,
        brokerId: String?,
        overrideLots: Double? = null,
    ) {
        val snap = latestSnapshot ?: return
        val broker = snap.brokers.firstOrNull { it.id == brokerId } ?: snap.activeBroker ?: return
        val quote = snap.quotes[symbol] ?: return
        val plan = RiskEngine.calculatePositionPlan(
            broker = broker,
            quote = quote,
            config = snap.riskConfig,
            direction = direction,
            riskPercent = riskPercent,
            stopLossMode = slMode,
            fixedSlPips = fixedSlPips,
            atrMultiplier = atrMultiplier,
            riskRewardRatio = riskRewardRatio,
            openPositionsCount = snap.openTrades.size,
            usedMarginUsd = snap.usedMarginUsd,
            overrideLots = overrideLots,
        )
        viewModelScope.launch {
            if (!plan.allowed) {
                repository.logRiskEvent(
                    currentUserId,
                    RiskEventType.ORDER_BLOCKED,
                    RiskEventSeverity.WARNING,
                    "Order Blocked ($symbol)",
                    plan.blockReason ?: "Risk limits rejected order.",
                )
                emitSnackbar("Blocked: ${plan.blockReason}")
                return@launch
            }
            val trade = TradeRecord(
                userId = currentUserId,
                brokerId = broker.id,
                brokerName = broker.displayName,
                strategyId = "manual",
                strategyName = "Risk Desk",
                symbol = plan.symbol,
                direction = plan.direction.name,
                lots = plan.lots,
                entryPrice = plan.entryPrice,
                stopLossPrice = plan.stopLossPrice,
                takeProfitPrice = plan.takeProfitPrice,
                initialStopLossPrice = plan.stopLossPrice,
                riskAmountUsd = plan.estimatedLossAtSlUsd,
                riskPercent = plan.riskPercent,
                status = "OPEN",
            )
            repository.createTrade(currentUserId, trade)
                .onSuccess { emitSnackbar("Placed ${plan.direction.name} ${plan.lots} ${plan.symbol} @ ${plan.entryPrice}") }
                .onFailure { emitSnackbar(it.message ?: "Order failed.") }
        }
    }

    fun closePosition(trade: TradeRecord, reason: String) {
        val quote = latestSnapshot?.quotes?.get(trade.symbol) ?: return
        viewModelScope.launch { closePosition(trade, reason, quote) }
    }

    private suspend fun closePosition(trade: TradeRecord, reason: String, quote: MarketQuote) {
        val snap = latestSnapshot ?: return
        val exitPrice = if (trade.directionEnum == TradeDirection.BUY) quote.bid else quote.ask
        val rawPnl = RiskEngine.calculateFloatingPnlUsd(trade, quote)
        val brokerForMode = snap.brokers.firstOrNull { it.id == trade.brokerId } ?: snap.activeBroker
        val pnlUsd = if (RiskEngine.isBotTrade(trade) && brokerForMode?.environmentEnum == TradingEnvironment.PAPER_DEMO) {
            RiskEngine.clampSimulatedBotPnl(rawPnl)
        } else {
            rawPnl
        }
        val rMult = RiskEngine.rMultiple(trade, pnlUsd)
        repository.closeTrade(currentUserId, trade.id, exitPrice, pnlUsd, rMult, reason)
            .onSuccess {
                val broker = snap.brokers.firstOrNull { it.id == trade.brokerId } ?: snap.activeBroker
                if (broker != null) {
                    val nextBal = RiskEngine.roundTo((broker.balance + pnlUsd).coerceAtLeast(0.0), 2)
                    repository.updateBrokerFields(currentUserId, broker.id, mapOf("balance" to nextBal, "equity" to nextBal))
                }
                val newStreak = if (pnlUsd < 0.0) snap.riskConfig.consecutiveLossesCount + 1 else 0
                repository.updateRiskConfig(currentUserId, mapOf("consecutiveLossesCount" to newStreak))
                val strat = snap.strategies.firstOrNull { it.id == trade.strategyId }
                if (strat != null) {
                    repository.updateStrategyFields(
                        currentUserId,
                        strat.id,
                        mapOf(
                            "tradesExecuted" to strat.tradesExecuted + 1,
                            "winsCount" to strat.winsCount + (if (pnlUsd >= 0.0) 1 else 0),
                            "totalPnlUsd" to RiskEngine.roundTo(strat.totalPnlUsd + pnlUsd, 2),
                        ),
                    )
                }
                emitSnackbar("Closed ${trade.symbol} (${String.format("%+.2f", pnlUsd)} · $reason)")
            }
            .onFailure { emitSnackbar(it.message ?: "Failed to close position.") }
    }

    fun moveStopToBreakEven(trade: TradeRecord) {
        val bePrice = RiskEngine.calculateBreakEvenStop(trade)
        viewModelScope.launch {
            repository.updateTradeStop(currentUserId, trade.id, bePrice, true)
                .onSuccess {
                    repository.logRiskEvent(
                        currentUserId,
                        RiskEventType.BREAK_EVEN_SET,
                        RiskEventSeverity.INFO,
                        "Manual Break-Even (${trade.symbol})",
                        "Stop moved to $bePrice.",
                    )
                    emitSnackbar("${trade.symbol} SL moved to Break-Even ($bePrice).")
                }
                .onFailure { emitSnackbar(it.message ?: "Could not update stop loss.") }
        }
    }

    fun flattenAllPositions(reason: String) {
        val snap = latestSnapshot ?: return
        viewModelScope.launch {
            snap.openTrades.forEach { trade ->
                val quote = snap.quotes[trade.symbol]
                if (quote != null) closePosition(trade, reason, quote)
            }
            if (snap.openTrades.isNotEmpty()) emitSnackbar("Flattened ${snap.openTrades.size} open position(s).")
        }
    }

    fun setDefaultBroker(broker: BrokerAccount) {
        val snap = latestSnapshot ?: return
        viewModelScope.launch {
            repository.setDefaultBroker(currentUserId, broker.id, snap.brokers.map { it.id })
                .onSuccess { emitSnackbar("Active broker switched to ${broker.displayName}.") }
                .onFailure { emitSnackbar(it.message ?: "Failed to switch broker.") }
        }
    }

    fun toggleBrokerConnected(broker: BrokerAccount) {
        viewModelScope.launch {
            repository.updateBrokerFields(currentUserId, broker.id, mapOf("connected" to !broker.connected))
                .onFailure { emitSnackbar(it.message ?: "Failed to toggle broker.") }
        }
    }

    fun testBrokerConnection(broker: BrokerAccount) {
        viewModelScope.launch {
            _testingBrokerId.value = broker.id
            val result = marketEngine.pingBroker(broker)
            _pingResults.value = _pingResults.value + (broker.id to result)
            _testingBrokerId.value = null
            emitSnackbar("${broker.displayName}: ${result.message}")
        }
    }

    fun deleteBroker(broker: BrokerAccount) {
        viewModelScope.launch {
            secretVault.deleteToken(broker.id)
            repository.deleteBroker(currentUserId, broker.id)
                .onSuccess { emitSnackbar("Removed ${broker.displayName}.") }
                .onFailure { emitSnackbar(it.message ?: "Failed to remove broker.") }
        }
    }

    fun addBrokerConnection(
        brokerKey: String,
        displayName: String,
        protocol: BrokerProtocol,
        environment: TradingEnvironment,
        serverHost: String,
        accountNumber: String,
        baseCurrency: BaseCurrency,
        startingBalance: Double,
        leverage: Int,
        commissionPerLot: Double,
        apiToken: String,
        notes: String,
        makeDefault: Boolean,
    ) {
        if (!BrokerCatalog.isFreeTrustedMt5(brokerKey) && !hasProBrokerAccess) {
            emitSnackbar("Only IC Markets MT5 and JustMarkets MT5 are free. Upgrade to Multi-Broker Pro to add other brokers.")
            return
        }
        viewModelScope.launch {
            val hasToken = apiToken.isNotBlank()
            val broker = BrokerAccount(
                userId = currentUserId,
                brokerKey = brokerKey,
                displayName = displayName,
                protocol = protocol.name,
                environment = environment.name,
                serverHost = serverHost,
                accountNumber = accountNumber,
                baseCurrency = baseCurrency.name,
                balance = startingBalance,
                equity = startingBalance,
                leverage = leverage,
                commissionPerLot = commissionPerLot,
                connected = true,
                defaultBroker = makeDefault,
                hasStoredApiToken = hasToken,
                notes = notes,
            )
            repository.addBroker(currentUserId, broker, makeDefault)
                .onSuccess { newId ->
                    if (hasToken) secretVault.saveToken(newId, apiToken)
                    repository.logRiskEvent(
                        currentUserId,
                        RiskEventType.BROKER_EVENT,
                        RiskEventSeverity.INFO,
                        "Broker Added: $displayName",
                        "${protocol.shortLabel} (${environment.label}) configured on $serverHost.",
                    )
                    emitSnackbar("Added $displayName.")
                }
                .onFailure { emitSnackbar(it.message ?: "Failed to add broker.") }
        }
    }

    fun toggleStrategyActive(strategy: TradingStrategy) {
        viewModelScope.launch {
            repository.updateStrategyFields(currentUserId, strategy.id, mapOf("active" to !strategy.active))
                .onFailure { emitSnackbar(it.message ?: "Failed to update strategy.") }
        }
    }

    fun deleteStrategy(strategy: TradingStrategy) {
        viewModelScope.launch {
            repository.deleteStrategy(currentUserId, strategy.id)
                .onSuccess { emitSnackbar("Removed ${strategy.name}.") }
                .onFailure { emitSnackbar(it.message ?: "Failed to remove strategy.") }
        }
    }

    fun addStrategy(
        name: String,
        broker: BrokerAccount,
        symbol: String,
        type: StrategyType,
        timeframe: Timeframe,
        riskPerTradePct: Double,
        slMode: StopLossMode,
        slValue: Double,
        rrRatio: Double,
        trailingEnabled: Boolean,
        trailingPips: Double,
        breakEvenEnabled: Boolean,
        fastParam: Int,
        slowParam: Int,
    ) {
        viewModelScope.launch {
            val strat = TradingStrategy(
                userId = currentUserId,
                brokerId = broker.id,
                brokerName = broker.displayName,
                name = name,
                symbol = symbol,
                strategyType = type.name,
                timeframe = timeframe.name,
                active = true,
                riskPerTradePct = riskPerTradePct,
                stopLossMode = slMode.name,
                stopLossValue = slValue,
                riskRewardRatio = rrRatio,
                trailingEnabled = trailingEnabled,
                trailingStopPips = trailingPips,
                breakEvenEnabled = breakEvenEnabled,
                fastParam = fastParam,
                slowParam = slowParam,
                lastSignal = "Armed on ${broker.displayName} (${InstrumentCatalog.specFor(symbol).symbol})",
            )
            repository.addStrategy(currentUserId, strat)
                .onSuccess { emitSnackbar("Deployed bot: $name") }
                .onFailure { emitSnackbar(it.message ?: "Failed to deploy strategy.") }
        }
    }

    fun deployFamousTraderBot(preset: FamousTraderBot) {
        val snap = latestSnapshot ?: return
        val broker = snap.activeBroker ?: snap.brokers.firstOrNull()
        if (broker == null) {
            emitSnackbar("Add a broker first before deploying legend bots.")
            return
        }
        val alreadyExists = snap.strategies.any {
            it.name.equals(preset.botName, ignoreCase = true) ||
                (it.strategyType == preset.strategyType.name && it.symbol == preset.defaultSymbol)
        }
        if (alreadyExists) {
            emitSnackbar("${preset.botName} is already in your bots list.")
            return
        }
        viewModelScope.launch {
            val strat = TradingStrategy(
                userId = currentUserId,
                brokerId = broker.id,
                brokerName = broker.displayName,
                name = preset.botName.take(60),
                symbol = preset.defaultSymbol,
                strategyType = preset.strategyType.name,
                timeframe = preset.defaultTimeframe.name,
                active = true,
                riskPerTradePct = 0.5,
                stopLossMode = StopLossMode.ATR_MULTIPLIER.name,
                stopLossValue = 1.5,
                riskRewardRatio = preset.riskRewardRatio.coerceIn(1.0, 10.0),
                trailingEnabled = true,
                trailingStopPips = 12.0,
                breakEvenEnabled = true,
                fastParam = preset.fastParam,
                slowParam = preset.slowParam,
                lastSignal = "${preset.traderName} armed · Trend guard + 0.01 lot / -$0.01 cap",
            )
            repository.addStrategy(currentUserId, strat)
                .onSuccess { emitSnackbar("Deployed ${preset.traderName} (${preset.botName})") }
                .onFailure { emitSnackbar(it.message ?: "Failed to deploy ${preset.botName}.") }
        }
    }

    fun deployStarterLegendsPack() {
        val snap = latestSnapshot ?: return
        val broker = snap.activeBroker ?: snap.brokers.firstOrNull()
        if (broker == null) {
            emitSnackbar("Add a broker first before deploying legend bots.")
            return
        }
        val pack = FamousTraderCatalog.bots.filter { it.id in FamousTraderCatalog.starterPackIds }
        val toAdd = pack.filter { preset ->
            snap.strategies.none { it.name.equals(preset.botName, ignoreCase = true) }
        }
        if (toAdd.isEmpty()) {
            emitSnackbar("All 5 starter legend bots are already deployed.")
            return
        }
        viewModelScope.launch {
            var added = 0
            for (preset in toAdd) {
                val strat = TradingStrategy(
                    userId = currentUserId,
                    brokerId = broker.id,
                    brokerName = broker.displayName,
                    name = preset.botName.take(60),
                    symbol = preset.defaultSymbol,
                    strategyType = preset.strategyType.name,
                    timeframe = preset.defaultTimeframe.name,
                    active = true,
                    riskPerTradePct = 0.5,
                    stopLossMode = StopLossMode.ATR_MULTIPLIER.name,
                    stopLossValue = 1.5,
                    riskRewardRatio = preset.riskRewardRatio.coerceIn(1.0, 10.0),
                    trailingEnabled = true,
                    trailingStopPips = 12.0,
                    breakEvenEnabled = true,
                    fastParam = preset.fastParam,
                    slowParam = preset.slowParam,
                    lastSignal = "${preset.traderName} armed · Trend guard + 0.01 lot / -$0.01 cap",
                )
                if (repository.addStrategy(currentUserId, strat).isSuccess) added++
            }
            emitSnackbar("Deployed $added famous trader bot(s) with -$0.01 shield.")
        }
    }

    private fun emitSnackbar(message: String) {
        _snackbarMessage.tryEmit(message)
    }
}
