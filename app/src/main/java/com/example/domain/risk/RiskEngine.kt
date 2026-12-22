package com.example.domain.risk

import com.example.data.model.BrokerAccount
import com.example.data.model.DrawdownStatus
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.data.model.PositionPlan
import com.example.data.model.RiskConfig
import com.example.data.model.StopLossMode
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure institutional risk management engine:
 * - Floor-rounded Forex/CFD position sizing (never exceeds requested risk %)
 * - Optional manual lot sizing override (1–6000 lots, still guarded by margin, spread & min deposit)
 * - Strict bot micro-lot & $0.01 loss-cap shield (demo fills capped at -$0.01; live slippage warning)
 * - Automatic Stop-Loss & Take-Profit calculation (ATR volatility or Fixed Pips)
 * - Daily drawdown, daily loss cap & consecutive-loss streak circuit breaker evaluation
 */
object RiskEngine {
    const val MIN_DEPOSIT_TO_TRADE_USD = 10.0
    const val MAX_MANUAL_LOT = 6000.0
    const val MAX_BOT_LOSS_USD = 0.01
    const val BOT_MICRO_LOT = 0.01

    fun calculatePositionPlan(
        broker: BrokerAccount,
        quote: MarketQuote,
        config: RiskConfig,
        direction: TradeDirection,
        riskPercent: Double,
        stopLossMode: StopLossMode,
        fixedSlPips: Double,
        atrMultiplier: Double,
        riskRewardRatio: Double,
        openPositionsCount: Int,
        usedMarginUsd: Double,
        overrideLots: Double? = null,
    ): PositionPlan {
        val spec = InstrumentCatalog.specFor(quote.symbol)
        val equity = broker.equity.coerceAtLeast(0.0)
        val safeRiskPct = riskPercent.coerceIn(0.1, 5.0)
        val targetRiskUsd = equity * (safeRiskPct / 100.0)

        val slPipsRaw = when (stopLossMode) {
            StopLossMode.ATR_MULTIPLIER -> max(quote.atrPips * atrMultiplier.coerceIn(0.5, 10.0), 4.0)
            StopLossMode.FIXED_PIPS -> fixedSlPips.coerceIn(4.0, 500.0)
        }
        val slPips = roundTo(slPipsRaw, 1)
        val tpPips = roundTo(slPips * riskRewardRatio.coerceIn(0.5, 10.0), 1)

        val entry = if (direction == TradeDirection.BUY) quote.ask else quote.bid
        val slPrice = if (direction == TradeDirection.BUY) {
            roundTo(entry - slPips * spec.pipSize, spec.digits)
        } else {
            roundTo(entry + slPips * spec.pipSize, spec.digits)
        }
        val tpPrice = if (direction == TradeDirection.BUY) {
            roundTo(entry + tpPips * spec.pipSize, spec.digits)
        } else {
            roundTo(entry - tpPips * spec.pipSize, spec.digits)
        }

        val riskPerLotUsd = (slPips * spec.pipValuePerLotUsd) + broker.commissionPerLot
        val rawLots = if (overrideLots != null) {
            overrideLots.coerceIn(0.01, MAX_MANUAL_LOT)
        } else {
            if (riskPerLotUsd > 0.0) targetRiskUsd / riskPerLotUsd else 0.0
        }
        // Always FLOOR to 0.01 lot increments so actual risk never exceeds target / manual selection.
        val flooredLots = floor(rawLots * 100.0) / 100.0
        val effectiveMaxLot = config.maxLotPerTrade.coerceIn(0.01, MAX_MANUAL_LOT)
        val cappedLots = flooredLots.coerceAtMost(effectiveMaxLot)
        val lots = roundTo(cappedLots.coerceAtLeast(0.0), 2)

        val estimatedLossUsd = roundTo(lots * riskPerLotUsd, 2)
        val estimatedProfitUsd = roundTo(lots * max(0.0, (tpPips * spec.pipValuePerLotUsd) - broker.commissionPerLot), 2)
        val effectiveRiskPct = if (equity > 0.0 && overrideLots != null) {
            roundTo((estimatedLossUsd / equity) * 100.0, 2)
        } else {
            safeRiskPct
        }
        val notionalUsd = lots * spec.contractSize * (if (spec.symbol.startsWith("USD")) 1.0 else entry)
        val requiredMarginUsd = roundTo(notionalUsd / broker.leverage.coerceAtLeast(1).toDouble(), 2)
        val freeMarginUsd = equity - usedMarginUsd

        val warnings = mutableListOf<String>()
        var blockReason: String? = null
        val availableBalance = minOf(broker.balance, equity).coerceAtLeast(0.0)

        when {
            config.tradingHalted ->
                blockReason = "Trading halted: ${config.haltReason.ifBlank { "Daily circuit breaker active." }}"
            !broker.connected ->
                blockReason = "${broker.displayName} is disabled in Brokers."
            availableBalance < MIN_DEPOSIT_TO_TRADE_USD ->
                blockReason = "Minimum $${String.format("%.2f", MIN_DEPOSIT_TO_TRADE_USD)} deposit required before trades can start (current: $${String.format("%.2f", availableBalance)})."
            openPositionsCount >= config.maxOpenPositions ->
                blockReason = "Max open positions (${config.maxOpenPositions}) reached."
            quote.spreadPips > config.maxSpreadPips ->
                blockReason = "Spread ${String.format("%.1f", quote.spreadPips)}p exceeds filter (${String.format("%.1f", config.maxSpreadPips)}p)."
            lots < 0.01 ->
                blockReason = "Equity or SL distance yields < 0.01 lot minimum."
            requiredMarginUsd > freeMarginUsd ->
                blockReason = "Insufficient free margin ($${String.format("%.0f", freeMarginUsd)} available, $${String.format("%.0f", requiredMarginUsd)} required)."
        }

        if (overrideLots != null && overrideLots > MAX_MANUAL_LOT) {
            warnings += "Manual lot clamped to maximum ${MAX_MANUAL_LOT.toInt()} lots."
        }
        if (flooredLots > effectiveMaxLot) {
            warnings += "Position capped at max lot rule ($effectiveMaxLot lots)."
        }
        if (config.consecutiveLossesCount > 0 && blockReason == null) {
            warnings += "Loss streak: ${config.consecutiveLossesCount}/${config.maxConsecutiveLosses}."
        }
        if (effectiveRiskPct > 2.0) {
            warnings += "Risk per trade (${String.format("%.2f", effectiveRiskPct)}%) exceeds conservative 2% guideline."
        }

        return PositionPlan(
            symbol = spec.symbol,
            direction = direction,
            lots = if (lots >= 0.01) lots else 0.0,
            entryPrice = entry,
            stopLossPrice = slPrice,
            takeProfitPrice = tpPrice,
            stopLossPips = slPips,
            takeProfitPips = tpPips,
            riskPercent = effectiveRiskPct,
            estimatedLossAtSlUsd = estimatedLossUsd,
            estimatedProfitAtTpUsd = estimatedProfitUsd,
            requiredMarginUsd = requiredMarginUsd,
            allowed = blockReason == null && lots >= 0.01,
            blockReason = blockReason,
            warnings = warnings,
        )
    }

    /**
     * Strict bot order planner:
     * - Locks bot trades to 0.01 micro-lot max
     * - Tightens stop-loss shield and caps nominal loss budget at $0.01
     * - Enforces halted circuit breaker, broker enabled, $10 min deposit, spread & margin checks
     */
    fun calculateBotPositionPlan(
        broker: BrokerAccount,
        quote: MarketQuote,
        config: RiskConfig,
        direction: TradeDirection,
        riskRewardRatio: Double,
        openPositionsCount: Int,
        usedMarginUsd: Double,
    ): PositionPlan {
        val spec = InstrumentCatalog.specFor(quote.symbol)
        val equity = broker.equity.coerceAtLeast(0.0)
        val lots = BOT_MICRO_LOT
        val entry = if (direction == TradeDirection.BUY) quote.ask else quote.bid

        // Tightest practical stop distance for the $0.01 micro-lot shield (min 0.2 pip visual offset)
        val pipValueForMicro = (spec.pipValuePerLotUsd * lots).coerceAtLeast(0.001)
        val capSlPips = roundTo((MAX_BOT_LOSS_USD / pipValueForMicro).coerceIn(0.2, 4.0), 1)
        val tpPips = roundTo((capSlPips * riskRewardRatio.coerceIn(1.5, 6.0)).coerceAtLeast(2.0), 1)

        val slPrice = if (direction == TradeDirection.BUY) {
            roundTo(entry - capSlPips * spec.pipSize, spec.digits)
        } else {
            roundTo(entry + capSlPips * spec.pipSize, spec.digits)
        }
        val tpPrice = if (direction == TradeDirection.BUY) {
            roundTo(entry + tpPips * spec.pipSize, spec.digits)
        } else {
            roundTo(entry - tpPips * spec.pipSize, spec.digits)
        }

        val notionalUsd = lots * spec.contractSize * (if (spec.symbol.startsWith("USD")) 1.0 else entry)
        val requiredMarginUsd = roundTo(notionalUsd / broker.leverage.coerceAtLeast(1).toDouble(), 2)
        val freeMarginUsd = equity - usedMarginUsd
        val availableBalance = minOf(broker.balance, equity).coerceAtLeast(0.0)

        var blockReason: String? = null
        when {
            config.tradingHalted ->
                blockReason = "Trading halted: ${config.haltReason.ifBlank { "Daily circuit breaker active." }}"
            !broker.connected ->
                blockReason = "${broker.displayName} is disabled in Brokers."
            availableBalance < MIN_DEPOSIT_TO_TRADE_USD ->
                blockReason = "Minimum $${String.format("%.2f", MIN_DEPOSIT_TO_TRADE_USD)} deposit required before bots can trade (current: $${String.format("%.2f", availableBalance)})."
            openPositionsCount >= config.maxOpenPositions ->
                blockReason = "Max open positions (${config.maxOpenPositions}) reached."
            quote.spreadPips > config.maxSpreadPips ->
                blockReason = "Spread ${String.format("%.1f", quote.spreadPips)}p exceeds filter (${String.format("%.1f", config.maxSpreadPips)}p)."
            requiredMarginUsd > freeMarginUsd ->
                blockReason = "Insufficient free margin ($${String.format("%.2f", freeMarginUsd)} available)."
        }

        val estProfit = roundTo(tpPips * pipValueForMicro, 2)
        return PositionPlan(
            symbol = spec.symbol,
            direction = direction,
            lots = lots,
            entryPrice = entry,
            stopLossPrice = slPrice,
            takeProfitPrice = tpPrice,
            stopLossPips = capSlPips,
            takeProfitPips = tpPips,
            riskPercent = if (equity > 0.0) roundTo((MAX_BOT_LOSS_USD / equity) * 100.0, 4) else 0.01,
            estimatedLossAtSlUsd = MAX_BOT_LOSS_USD,
            estimatedProfitAtTpUsd = estProfit,
            requiredMarginUsd = requiredMarginUsd,
            allowed = blockReason == null,
            blockReason = blockReason,
            warnings = listOf("Bot loss shield active: 0.01 micro-lot & -$0.01 cap (live slippage/gaps cannot be eliminated)."),
        )
    }

    /**
     * Checks whether a trade is an automated bot trade (not manual Desk / Risk Desk).
     */
    fun isBotTrade(trade: TradeRecord): Boolean {
        return trade.strategyId != "manual" && trade.strategyId != "chart" && trade.strategyId.isNotBlank()
    }

    /**
     * In Paper Demo simulation, caps closed bot losses strictly at -$0.01.
     */
    fun clampSimulatedBotPnl(rawPnlUsd: Double): Double {
        return if (rawPnlUsd < -MAX_BOT_LOSS_USD) -MAX_BOT_LOSS_USD else roundTo(rawPnlUsd, 2)
    }

    fun evaluateDrawdown(
        startingDailyEquity: Double,
        currentEquity: Double,
        config: RiskConfig,
    ): DrawdownStatus {
        val startEq = startingDailyEquity.coerceAtLeast(1.0)
        val dailyPnl = roundTo(currentEquity - startEq, 2)
        val drawdownUsd = roundTo(max(0.0, startEq - currentEquity), 2)
        val drawdownPct = roundTo((drawdownUsd / startEq) * 100.0, 2)
        val maxPctUsd = startEq * (config.maxDailyDrawdownPct / 100.0)
        val effectiveCapUsd = minOf(maxPctUsd, config.maxDailyLossUsd).coerceAtLeast(1.0)
        val remaining = roundTo(max(0.0, effectiveCapUsd - drawdownUsd), 2)
        val ratio = (drawdownUsd / effectiveCapUsd).toFloat().coerceIn(0f, 1f)

        val reason = when {
            drawdownPct >= config.maxDailyDrawdownPct ->
                "Daily drawdown ${String.format("%.2f", drawdownPct)}% hit ${String.format("%.1f", config.maxDailyDrawdownPct)}% limit."
            drawdownUsd >= config.maxDailyLossUsd ->
                "Daily loss $${String.format("%.2f", drawdownUsd)} hit $${String.format("%.0f", config.maxDailyLossUsd)} cap."
            config.consecutiveLossesCount >= config.maxConsecutiveLosses ->
                "Consecutive loss limit (${config.maxConsecutiveLosses}) reached."
            else -> null
        }

        return DrawdownStatus(
            startingDailyEquity = startEq,
            currentEquity = roundTo(currentEquity, 2),
            dailyPnlUsd = dailyPnl,
            drawdownUsd = drawdownUsd,
            drawdownPct = drawdownPct,
            maxDrawdownPct = config.maxDailyDrawdownPct,
            maxDailyLossUsd = config.maxDailyLossUsd,
            remainingAllowanceUsd = remaining,
            usageRatio = ratio,
            breached = reason != null,
            breachReason = reason,
        )
    }

    fun calculateFloatingPnlUsd(trade: TradeRecord, quote: MarketQuote): Double {
        val spec = InstrumentCatalog.specFor(trade.symbol)
        val exitPrice = if (trade.directionEnum == TradeDirection.BUY) quote.bid else quote.ask
        val priceDelta = if (trade.directionEnum == TradeDirection.BUY) {
            exitPrice - trade.entryPrice
        } else {
            trade.entryPrice - exitPrice
        }
        val pips = priceDelta / spec.pipSize
        return roundTo(pips * spec.pipValuePerLotUsd * trade.lots, 2)
    }

    fun estimateUsedMarginUsd(openTrades: List<TradeRecord>, leverage: Int): Double {
        val lev = leverage.coerceAtLeast(1).toDouble()
        val total = openTrades.sumOf { trade ->
            val spec = InstrumentCatalog.specFor(trade.symbol)
            val notional = trade.lots * spec.contractSize * (if (spec.symbol.startsWith("USD")) 1.0 else trade.entryPrice)
            notional / lev
        }
        return roundTo(total, 2)
    }

    fun calculateBreakEvenStop(trade: TradeRecord): Double {
        val spec = InstrumentCatalog.specFor(trade.symbol)
        val buffer = spec.pipSize * 1.0
        return if (trade.directionEnum == TradeDirection.BUY) {
            roundTo(trade.entryPrice + buffer, spec.digits)
        } else {
            roundTo(trade.entryPrice - buffer, spec.digits)
        }
    }

    fun evaluateTrailingStop(
        trade: TradeRecord,
        quote: MarketQuote,
        trailingPips: Double,
    ): Double? {
        if (trailingPips <= 0.0) return null
        val spec = InstrumentCatalog.specFor(trade.symbol)
        val dist = trailingPips * spec.pipSize
        return if (trade.directionEnum == TradeDirection.BUY) {
            val candidate = roundTo(quote.bid - dist, spec.digits)
            if (candidate > trade.entryPrice && candidate > trade.stopLossPrice + spec.pipSize * 2.0) candidate else null
        } else {
            val candidate = roundTo(quote.ask + dist, spec.digits)
            if (candidate < trade.entryPrice && candidate < trade.stopLossPrice - spec.pipSize * 2.0) candidate else null
        }
    }

    fun rMultiple(trade: TradeRecord, pnlUsd: Double): Double {
        val risk = max(abs(trade.riskAmountUsd), 0.01)
        return roundTo(pnlUsd / risk, 2)
    }

    fun roundTo(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals.coerceIn(0, 6))
        return (value * factor).roundToInt() / factor
    }
}
