package com.example.domain.strategy

import com.example.data.model.MarketQuote
import com.example.data.model.StrategyType
import com.example.data.model.TradeDirection
import com.example.data.model.TradingStrategy

data class StrategySignal(
    val direction: TradeDirection,
    val summary: String,
)

/**
 * Evaluates lightweight real-time signals from the rolling quote buffer.
 */
object StrategyEvaluator {

    fun evaluate(strategy: TradingStrategy, quote: MarketQuote): StrategySignal? {
        val prices = quote.history
        if (prices.size < 14) return null
        return when (strategy.strategyTypeEnum) {
            StrategyType.EMA_CROSSOVER -> evalEmaCross(prices, strategy.fastParam, strategy.slowParam)
            StrategyType.RSI_REVERSION -> evalRsiReversion(prices)
            StrategyType.DONCHIAN_BREAKOUT -> evalDonchianBreakout(prices)
            StrategyType.MACD_MOMENTUM -> evalMacdMomentum(prices)
        }
    }

    private fun evalEmaCross(prices: List<Double>, fast: Int, slow: Int): StrategySignal? {
        val f = fast.coerceIn(3, 10)
        val s = slow.coerceIn(f + 2, 20)
        if (prices.size < s + 2) return null
        val prevFast = ema(prices.dropLast(1), f)
        val prevSlow = ema(prices.dropLast(1), s)
        val curFast = ema(prices, f)
        val curSlow = ema(prices, s)
        return when {
            prevFast <= prevSlow && curFast > curSlow ->
                StrategySignal(TradeDirection.BUY, "EMA($f/$s) bullish cross")
            prevFast >= prevSlow && curFast < curSlow ->
                StrategySignal(TradeDirection.SELL, "EMA($f/$s) bearish cross")
            else -> null
        }
    }

    private fun evalRsiReversion(prices: List<Double>): StrategySignal? {
        val rsiVal = rsi(prices.takeLast(15))
        return when {
            rsiVal <= 30.0 -> StrategySignal(TradeDirection.BUY, "RSI oversold (${String.format("%.1f", rsiVal)})")
            rsiVal >= 70.0 -> StrategySignal(TradeDirection.SELL, "RSI overbought (${String.format("%.1f", rsiVal)})")
            else -> null
        }
    }

    private fun evalDonchianBreakout(prices: List<Double>): StrategySignal? {
        val window = prices.dropLast(1).takeLast(12)
        val high = window.maxOrNull() ?: return null
        val low = window.minOrNull() ?: return null
        val last = prices.last()
        return when {
            last > high -> StrategySignal(TradeDirection.BUY, "Donchian 12-bar breakout high")
            last < low -> StrategySignal(TradeDirection.SELL, "Donchian 12-bar breakout low")
            else -> null
        }
    }

    private fun evalMacdMomentum(prices: List<Double>): StrategySignal? {
        val macdNow = ema(prices, 6) - ema(prices, 13)
        val macdPrev = ema(prices.dropLast(1), 6) - ema(prices.dropLast(1), 13)
        return when {
            macdPrev <= 0.0 && macdNow > 0.0 -> StrategySignal(TradeDirection.BUY, "MACD crossed above zero")
            macdPrev >= 0.0 && macdNow < 0.0 -> StrategySignal(TradeDirection.SELL, "MACD crossed below zero")
            else -> null
        }
    }

    private fun ema(values: List<Double>, period: Int): Double {
        if (values.isEmpty()) return 0.0
        val k = 2.0 / (period + 1.0)
        var acc = values.first()
        values.drop(1).forEach { v -> acc = v * k + acc * (1.0 - k) }
        return acc
    }

    private fun rsi(values: List<Double>): Double {
        if (values.size < 2) return 50.0
        var gains = 0.0
        var losses = 0.0
        for (i in 1 until values.size) {
            val diff = values[i] - values[i - 1]
            if (diff > 0) gains += diff else losses -= diff
        }
        if (losses == 0.0) return 100.0
        val rs = gains / losses
        return 100.0 - (100.0 / (1.0 + rs))
    }
}
