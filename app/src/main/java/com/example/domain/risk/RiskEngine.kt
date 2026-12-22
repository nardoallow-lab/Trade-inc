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
 * - Automatic Stop-Loss & Take-Profit calculation (ATR volatility or Fixed Pips)
 * - Daily drawdown, daily loss cap & consecutive-loss streak circuit breaker evaluation
 * - Floating P&L, break-even & trailing stop management
 */
object RiskEngine {
    const val MIN_DEPOSIT_TO_TRADE_USD = 10.0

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
        val rawLots = if (riskPerLotUsd > 0.0) targetRiskUsd / riskPerLotUsd else 0.0
        // Always FLOOR to 0.01 lot increments so actual risk never exceeds target.
        val flooredLots = floor(rawLots * 100.0) / 100.0
        val cappedLots = flooredLots.coerceAtMost(config.maxLotPerTrade)
        val lots = roundTo(cappedLots.coerceAtLeast(0.0), 2)

        val estimatedLossUsd = roundTo(lots * riskPerLotUsd, 2)
        val estimatedProfitUsd = roundTo(lots * max(0.0, (tpPips * spec.pipValuePerLotUsd) - broker.commissionPerLot), 2)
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
                blockReason = "Insufficient free margin ($${String.format("%.0f", freeMarginUsd)} available)."
        }

        if (flooredLots > config.maxLotPerTrade) {
            warnings += "Position capped at max lot rule (${config.maxLotPerTrade} lots)."
        }
        if (config.consecutiveLossesCount > 0 && blockReason == null) {
            warnings += "Loss streak: ${config.consecutiveLossesCount}/${config.maxConsecutiveLosses}."
        }
        if (safeRiskPct > 2.0) {
            warnings += "Risk per trade (${String.format("%.2f", safeRiskPct)}%) exceeds conservative 2% guideline."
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
            riskPercent = safeRiskPct,
            estimatedLossAtSlUsd = estimatedLossUsd,
            estimatedProfitAtTpUsd = estimatedProfitUsd,
            requiredMarginUsd = requiredMarginUsd,
            allowed = blockReason == null && lots >= 0.01,
            blockReason = blockReason,
            warnings = warnings,
        )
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
        val risk = max(abs(trade.riskAmountUsd), 1.0)
        return roundTo(pnlUsd / risk, 2)
    }

    fun roundTo(value: Double, decimals: Int): Double {
        val factor = 10.0.pow(decimals.coerceIn(0, 6))
        return (value * factor).roundToInt() / factor
    }
}
