package com.example.domain.strategy

import com.example.data.model.MarketQuote
import com.example.data.model.StrategyType
import com.example.data.model.TradeDirection
import com.example.data.model.TradingStrategy
import kotlin.math.abs
import kotlin.math.sqrt

enum class TrendDirection(val label: String) {
    BULLISH("BULLISH"),
    BEARISH("BEARISH"),
    SIDEWAYS("SIDEWAYS"),
}

enum class PrecisionMode(
    val label: String,
    val minScore: Int,
    val description: String,
) {
    BALANCED("Balanced 65%", 65, "More setups · moderate filtering"),
    PINPOINT("Pinpoint 75%", 75, "High confluence · recommended"),
    SNIPER("Sniper 85%", 85, "Ultra-selective · strictest confirmation"),
}

data class MarketTrend(
    val direction: TrendDirection,
    val strengthPct: Int,
    val summary: String,
    val fastEma: Double,
    val slowEma: Double,
    val slopeBps: Double,
)

data class ConfluenceFactor(
    val name: String,
    val passed: Boolean,
    val score: Int,
    val maxScore: Int,
    val detail: String,
)

data class MarketJudgment(
    val action: TradeDirection?, // null = HOLD
    val verdictLabel: String, // "BUY", "SELL", or "HOLD"
    val scorePct: Int, // 0..100
    val minRequiredPct: Int,
    val qualified: Boolean,
    val trend: MarketTrend,
    val rsiValue: Double,
    val factors: List<ConfluenceFactor>,
    val blockReason: String?,
)

data class StrategySignal(
    val direction: TradeDirection,
    val summary: String,
    val trend: MarketTrend,
    val judgment: MarketJudgment,
)

/**
 * Evaluates live market trend structure & 6-pillar confluence BEFORE any bot buys or sells:
 * 1. EMA Alignment (20 pts): Price vs EMA(7) vs EMA(21) stack
 * 2. Slope & Acceleration (18 pts): Fast EMA slope and momentum direction
 * 3. Market Structure (18 pts): Higher-highs/higher-lows (BUY) or lower-highs/lower-lows (SELL)
 * 4. Bar Conviction (16 pts): Directional dominance across recent ticks
 * 5. RSI Sweet-Spot (14 pts): Blocks chasing overbought tops (>72) or oversold bottoms (<28)
 * 6. Volatility & Spread Efficiency (14 pts): Skips abnormal spike whipsaws and wide spreads
 *
 * Also enforces an anti-exhaustion check so bots avoid buying extended peaks or selling troughs.
 */
object StrategyEvaluator {

    fun analyzeTrend(quote: MarketQuote): MarketTrend {
        val prices = quote.history
        if (prices.size < 10) {
            return MarketTrend(
                direction = TrendDirection.SIDEWAYS,
                strengthPct = 0,
                summary = "Warming up trend buffer (${prices.size}/10 ticks)",
                fastEma = quote.mid,
                slowEma = quote.mid,
                slopeBps = 0.0,
            )
        }
        val fast = ema(prices, 7)
        val slow = ema(prices, 21.coerceAtMost(prices.size))
        val prevFast = ema(prices.dropLast(3.coerceAtMost(prices.size - 2)), 7)
        val emaSpreadRatio = (fast - slow) / slow.coerceAtLeast(1e-6)
        val slopeRatio = (fast - prevFast) / prevFast.coerceAtLeast(1e-6)
        val slopeBps = slopeRatio * 10_000.0

        val tail = prices.takeLast(9)
        var upMoves = 0
        var downMoves = 0
        for (i in 1 until tail.size) {
            if (tail[i] > tail[i - 1]) upMoves++
            else if (tail[i] < tail[i - 1]) downMoves++
        }
        val movesTotal = (upMoves + downMoves).coerceAtLeast(1)
        val dominance = abs(upMoves - downMoves).toDouble() / movesTotal.toDouble()
        val strength = ((dominance * 65.0) + (abs(emaSpreadRatio) * 38_000.0).coerceAtMost(45.0))
            .toInt()
            .coerceIn(0, 100)

        val bullish = fast > slow && slopeRatio >= 0.0 && upMoves >= downMoves
        val bearish = fast < slow && slopeRatio <= 0.0 && downMoves >= upMoves

        return when {
            bullish && strength >= 30 -> MarketTrend(
                direction = TrendDirection.BULLISH,
                strengthPct = strength,
                summary = "Uptrend confirmed ($strength% · EMA7>EMA21)",
                fastEma = fast,
                slowEma = slow,
                slopeBps = slopeBps,
            )
            bearish && strength >= 30 -> MarketTrend(
                direction = TrendDirection.BEARISH,
                strengthPct = strength,
                summary = "Downtrend confirmed ($strength% · EMA7<EMA21)",
                fastEma = fast,
                slowEma = slow,
                slopeBps = slopeBps,
            )
            else -> MarketTrend(
                direction = TrendDirection.SIDEWAYS,
                strengthPct = strength,
                summary = "Sideways/choppy ($strength%) — bots holding",
                fastEma = fast,
                slowEma = slow,
                slopeBps = slopeBps,
            )
        }
    }

    /**
     * Scores both BUY and SELL directions across 6 independent confirmations and selects
     * the higher-conviction bias only if it clears [minScorePct] and passes anti-exhaustion.
     */
    fun judgeMarket(
        quote: MarketQuote,
        maxSpreadPips: Double = 1.8,
        minScorePct: Int = PrecisionMode.PINPOINT.minScore,
    ): MarketJudgment {
        val trend = analyzeTrend(quote)
        val prices = quote.history
        if (prices.size < 14) {
            return MarketJudgment(
                action = null,
                verdictLabel = "HOLD",
                scorePct = 0,
                minRequiredPct = minScorePct,
                qualified = false,
                trend = trend,
                rsiValue = 50.0,
                factors = emptyList(),
                blockReason = "Collecting market history (${prices.size}/14 ticks)",
            )
        }

        val buyScore = scoreDirection(quote, prices, trend, TradeDirection.BUY, maxSpreadPips)
        val sellScore = scoreDirection(quote, prices, trend, TradeDirection.SELL, maxSpreadPips)
        val bestDir = if (buyScore.first >= sellScore.first) TradeDirection.BUY else TradeDirection.SELL
        val best = if (bestDir == TradeDirection.BUY) buyScore else sellScore
        val total = best.first.coerceIn(0, 100)
        val factors = best.second
        val rsiVal = best.third

        val spreadBlocked = quote.spreadPips > maxSpreadPips
        val rsiExtremeBlocked = (bestDir == TradeDirection.BUY && rsiVal >= 78.0) ||
            (bestDir == TradeDirection.SELL && rsiVal <= 22.0)

        // Anti-exhaustion check: skip chasing spikes stretched far from EMA(21)
        val avgStep = prices.takeLast(12).zipWithNext { a, b -> abs(b - a) }.average().coerceAtLeast(1e-9)
        val distFromSlow = abs(prices.last() - trend.slowEma)
        val overextended = distFromSlow > avgStep * 9.5 && abs(prices.last() - prices[prices.size - 2]) > avgStep * 2.1

        val blockReason = when {
            trend.direction == TrendDirection.SIDEWAYS -> "Sideways/choppy regime"
            spreadBlocked -> "Spread ${String.format("%.1f", quote.spreadPips)}p > max ${String.format("%.1f", maxSpreadPips)}p"
            rsiExtremeBlocked -> "RSI extreme (${String.format("%.0f", rsiVal)}) — avoiding chase"
            overextended -> "Price overextended from EMA21 — waiting for pullback"
            total < minScorePct -> "Confluence $total% below ${minScorePct}% gate"
            (trend.direction == TrendDirection.BULLISH && bestDir != TradeDirection.BUY) ||
                (trend.direction == TrendDirection.BEARISH && bestDir != TradeDirection.SELL) ->
                "Signal conflicts with primary trend"
            else -> null
        }
        val qualified = blockReason == null
        return MarketJudgment(
            action = if (qualified) bestDir else null,
            verdictLabel = if (qualified) bestDir.name else "HOLD",
            scorePct = total,
            minRequiredPct = minScorePct,
            qualified = qualified,
            trend = trend,
            rsiValue = rsiVal,
            factors = factors,
            blockReason = blockReason,
        )
    }

    private fun scoreDirection(
        quote: MarketQuote,
        prices: List<Double>,
        trend: MarketTrend,
        dir: TradeDirection,
        maxSpreadPips: Double,
    ): Triple<Int, List<ConfluenceFactor>, Double> {
        val isBuy = dir == TradeDirection.BUY
        val last = prices.last()
        val prev = prices[prices.size - 2]
        val fastNow = ema(prices, 7)
        val fastPrev = ema(prices.dropLast(2), 7)
        val fastOlder = ema(prices.dropLast(4.coerceAtMost(prices.size - 3)), 7)
        val slowNow = ema(prices, 21.coerceAtMost(prices.size))

        // 1. EMA Alignment (20 pts)
        val fullStack = if (isBuy) last > fastNow && fastNow > slowNow else last < fastNow && fastNow < slowNow
        val partialStack = if (isBuy) fastNow > slowNow else fastNow < slowNow
        val emaPts = when {
            fullStack -> 20
            partialStack -> 12
            else -> 0
        }

        // 2. Slope & Acceleration (18 pts)
        val slope1 = fastNow - fastPrev
        val slope2 = fastPrev - fastOlder
        val slopeAligned = if (isBuy) slope1 > 0.0 else slope1 < 0.0
        val accelerating = if (isBuy) slope1 >= slope2 && slope1 > 0.0 else slope1 <= slope2 && slope1 < 0.0
        val slopePts = when {
            accelerating -> 18
            slopeAligned -> 12
            else -> 0
        }

        // 3. Market Structure: HH/HL or LH/LL across two swing halves (18 pts)
        val halfA = prices.takeLast(14).take(7)
        val halfB = prices.takeLast(7)
        val hh = halfB.max() >= halfA.max()
        val hl = halfB.min() >= halfA.min()
        val lh = halfB.max() <= halfA.max()
        val ll = halfB.min() <= halfA.min()
        val structPts = when {
            isBuy && hh && hl -> 18
            isBuy && (hh || hl) -> 10
            !isBuy && lh && ll -> 18
            !isBuy && (lh || ll) -> 10
            else -> 0
        }

        // 4. Bar Conviction across recent 8 moves (16 pts)
        val tail = prices.takeLast(9)
        var alignedMoves = 0
        var totalMoves = 0
        for (i in 1 until tail.size) {
            if (tail[i] != tail[i - 1]) {
                totalMoves++
                if ((isBuy && tail[i] > tail[i - 1]) || (!isBuy && tail[i] < tail[i - 1])) alignedMoves++
            }
        }
        val ratio = alignedMoves.toDouble() / totalMoves.coerceAtLeast(1).toDouble()
        val convPts = when {
            ratio >= 0.72 -> 16
            ratio >= 0.58 -> 11
            ratio >= 0.45 -> 6
            else -> 0
        }

        // 5. RSI Sweet-Spot (14 pts) — trend continuation without chasing extremes
        val rsiVal = rsi(prices.takeLast(15))
        val rsiPts = if (isBuy) {
            when {
                rsiVal in 45.0..69.0 -> 14
                rsiVal in 38.0..76.0 -> 9
                rsiVal >= 80.0 -> 0
                else -> 3
            }
        } else {
            when {
                rsiVal in 31.0..55.0 -> 14
                rsiVal in 24.0..62.0 -> 9
                rsiVal <= 20.0 -> 0
                else -> 3
            }
        }

        // 6. Volatility & Spread Efficiency (14 pts)
        val recentSteps = prices.takeLast(10).zipWithNext { a, b -> abs(b - a) }
        val avgStep = recentSteps.average().coerceAtLeast(1e-9)
        val lastStep = abs(last - prev)
        val cleanVol = lastStep <= avgStep * 2.1 && avgStep > 0.0
        val tightSpread = quote.spreadPips <= maxSpreadPips * 0.85
        val spreadOk = quote.spreadPips <= maxSpreadPips
        val volPts = (if (cleanVol) 8 else 2) + (if (tightSpread) 6 else if (spreadOk) 3 else 0)

        val factors = listOf(
            ConfluenceFactor("EMA Stack", emaPts >= 12, emaPts, 20, if (fullStack) "Price·EMA7·EMA21 aligned" else if (partialStack) "EMA7/21 aligned" else "Unaligned"),
            ConfluenceFactor("Slope", slopePts >= 12, slopePts, 18, if (accelerating) "Accelerating" else if (slopeAligned) "Aligned" else "Flat/opposed"),
            ConfluenceFactor("Structure", structPts >= 10, structPts, 18, if (isBuy) { if (hh && hl) "HH + HL" else "Partial" } else { if (lh && ll) "LH + LL" else "Partial" }),
            ConfluenceFactor("Conviction", convPts >= 11, convPts, 16, "${(ratio * 100).toInt()}% aligned bars"),
            ConfluenceFactor("RSI Zone", rsiPts >= 9, rsiPts, 14, "RSI ${String.format("%.0f", rsiVal)}"),
            ConfluenceFactor("Vol/Spread", volPts >= 11, volPts, 14, "${String.format("%.1f", quote.spreadPips)}p · ${if (cleanVol) "Clean" else "Spike"}"),
        )

        val sum = emaPts + slopePts + structPts + convPts + rsiPts + volPts
        return Triple(sum, factors, rsiVal)
    }

    fun evaluate(
        strategy: TradingStrategy,
        quote: MarketQuote,
        maxSpreadPips: Double = 1.8,
        minConfluenceScore: Int = PrecisionMode.PINPOINT.minScore,
    ): StrategySignal? {
        val prices = quote.history
        if (prices.size < 14) return null

        // Mandatory pre-trade 6-pillar precision gate
        val judgment = judgeMarket(quote, maxSpreadPips = maxSpreadPips, minScorePct = minConfluenceScore)
        val trend = judgment.trend
        if (!judgment.qualified || judgment.action == null) return null

        val raw = when (strategy.strategyTypeEnum) {
            StrategyType.EMA_CROSSOVER -> evalEmaCross(prices, strategy.fastParam, strategy.slowParam)
            StrategyType.RSI_REVERSION -> evalRsiReversion(prices)
            StrategyType.DONCHIAN_BREAKOUT -> evalDonchianBreakout(prices, lookback = 12, label = "Donchian 12-bar")
            StrategyType.MACD_MOMENTUM -> evalMacdMomentum(prices)
            StrategyType.TURTLE_BREAKOUT -> evalDonchianBreakout(prices, lookback = 20, label = "Turtle 20-bar")
            StrategyType.PTJ_ASYMMETRIC -> evalPtjAsymmetric(prices, trend)
            StrategyType.SCHWARTZ_EMA10 -> evalSchwartzEma10(prices)
            StrategyType.BOLLINGER_SQUEEZE -> evalBollingerSqueeze(prices)
            StrategyType.ELDER_TRIPLE_SCREEN -> evalElderTripleScreen(prices, trend)
            StrategyType.WILLIAMS_R -> evalWilliamsR(prices)
            StrategyType.RASCHKE_HOLY_GRAIL -> evalRaschkeHolyGrail(prices, trend)
            StrategyType.MINERVINI_VCP -> evalMinerviniVcp(prices)
            StrategyType.DARVAS_BOX -> evalDarvasBox(prices)
            StrategyType.LIVERMORE_PIVOT -> evalLivermorePivot(prices)
            StrategyType.WEINSTEIN_STAGE -> evalWeinsteinStage(prices)
            StrategyType.SIMONS_ZSCORE -> evalSimonsZScore(prices)
            StrategyType.ICT_FVG_SWEEP -> evalIctFvgSweep(prices)
            StrategyType.KOVNER_DEFENSE -> evalKovnerDefense(prices, trend)
            StrategyType.BASSO_VOL_PARITY -> evalBassoVolParity(prices, trend)
            StrategyType.ONEIL_BREAKOUT -> evalOneilHandleBreakout(prices)
            StrategyType.THARP_EXPECTANCY -> evalTharpExpectancy(prices, trend)
        } ?: return null

        // Strict double-alignment: strategy signal MUST agree with both trend AND 6-pillar judgment
        if (raw.first != judgment.action) return null

        return StrategySignal(
            direction = raw.first,
            summary = "${raw.second} · Precision ${judgment.scorePct}%",
            trend = trend,
            judgment = judgment,
        )
    }

    private fun evalEmaCross(prices: List<Double>, fast: Int, slow: Int): Pair<TradeDirection, String>? {
        val f = fast.coerceIn(3, 10)
        val s = slow.coerceIn(f + 2, 20)
        if (prices.size < s + 2) return null
        val prevFast = ema(prices.dropLast(1), f)
        val prevSlow = ema(prices.dropLast(1), s)
        val curFast = ema(prices, f)
        val curSlow = ema(prices, s)
        return when {
            prevFast <= prevSlow && curFast > curSlow ->
                TradeDirection.BUY to "EMA($f/$s) bullish cross"
            prevFast >= prevSlow && curFast < curSlow ->
                TradeDirection.SELL to "EMA($f/$s) bearish cross"
            else -> null
        }
    }

    private fun evalRsiReversion(prices: List<Double>): Pair<TradeDirection, String>? {
        val rsiVal = rsi(prices.takeLast(15))
        return when {
            rsiVal <= 35.0 -> TradeDirection.BUY to "RSI pullback (${String.format("%.1f", rsiVal)})"
            rsiVal >= 65.0 -> TradeDirection.SELL to "RSI rally (${String.format("%.1f", rsiVal)})"
            else -> null
        }
    }

    private fun evalDonchianBreakout(prices: List<Double>, lookback: Int, label: String): Pair<TradeDirection, String>? {
        val n = lookback.coerceAtMost(prices.size - 1).coerceAtLeast(8)
        val window = prices.dropLast(1).takeLast(n)
        val high = window.maxOrNull() ?: return null
        val low = window.minOrNull() ?: return null
        val last = prices.last()
        return when {
            last > high -> TradeDirection.BUY to "$label breakout high"
            last < low -> TradeDirection.SELL to "$label breakout low"
            else -> null
        }
    }

    private fun evalMacdMomentum(prices: List<Double>): Pair<TradeDirection, String>? {
        val macdNow = ema(prices, 6) - ema(prices, 13)
        val macdPrev = ema(prices.dropLast(1), 6) - ema(prices.dropLast(1), 13)
        return when {
            macdPrev <= 0.0 && macdNow > 0.0 -> TradeDirection.BUY to "MACD crossed above zero"
            macdPrev >= 0.0 && macdNow < 0.0 -> TradeDirection.SELL to "MACD crossed below zero"
            macdNow > 0.0 && macdNow > macdPrev -> TradeDirection.BUY to "Reflexive MACD thrust up"
            macdNow < 0.0 && macdNow < macdPrev -> TradeDirection.SELL to "Reflexive MACD thrust down"
            else -> null
        }
    }

    private fun evalPtjAsymmetric(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        val slowMa = ema(prices, 21.coerceAtMost(prices.size))
        val prev = prices[prices.size - 2]
        val prev2 = prices[prices.size - 3]
        val last = prices.last()
        return when {
            trend.direction == TrendDirection.BULLISH && last > slowMa && prev <= prev2 && last > prev ->
                TradeDirection.BUY to "PTJ 4:1 asymmetric rebound"
            trend.direction == TrendDirection.BEARISH && last < slowMa && prev >= prev2 && last < prev ->
                TradeDirection.SELL to "PTJ 4:1 asymmetric reject"
            else -> null
        }
    }

    private fun evalSchwartzEma10(prices: List<Double>): Pair<TradeDirection, String>? {
        val ema10Now = ema(prices, 10)
        val ema10Prev = ema(prices.dropLast(1), 10)
        val last = prices.last()
        val prev = prices[prices.size - 2]
        return when {
            last > ema10Now && prev <= ema10Prev -> TradeDirection.BUY to "Schwartz 10-EMA reclaim"
            last < ema10Now && prev >= ema10Prev -> TradeDirection.SELL to "Schwartz 10-EMA breakdown"
            else -> null
        }
    }

    private fun evalBollingerSqueeze(prices: List<Double>): Pair<TradeDirection, String>? {
        if (prices.size < 18) return null
        val recent = prices.takeLast(18)
        val mean = recent.average()
        val sd = stdDev(recent, mean)
        val prevSlice = prices.dropLast(1).takeLast(14)
        val prevSd = stdDev(prevSlice, prevSlice.average())
        val last = prices.last()
        val expanding = sd >= prevSd * 0.92
        val upper = mean + 1.8 * sd
        val lower = mean - 1.8 * sd
        return when {
            expanding && last >= upper -> TradeDirection.BUY to "Bollinger squeeze break up"
            expanding && last <= lower -> TradeDirection.SELL to "Bollinger squeeze break down"
            else -> null
        }
    }

    private fun evalElderTripleScreen(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        val rsiVal = rsi(prices.takeLast(14))
        val last = prices.last()
        val prev = prices[prices.size - 2]
        return when {
            trend.direction == TrendDirection.BULLISH && rsiVal in 32.0..66.0 && last > prev ->
                TradeDirection.BUY to "Elder 3-Screen hook (RSI ${String.format("%.0f", rsiVal)})"
            trend.direction == TrendDirection.BEARISH && rsiVal in 34.0..68.0 && last < prev ->
                TradeDirection.SELL to "Elder 3-Screen hook (RSI ${String.format("%.0f", rsiVal)})"
            else -> null
        }
    }

    private fun evalWilliamsR(prices: List<Double>): Pair<TradeDirection, String>? {
        val wNow = williamsR(prices.takeLast(14))
        val wPrev = williamsR(prices.dropLast(1).takeLast(14))
        return when {
            wPrev <= -65.0 && wNow > wPrev -> TradeDirection.BUY to "Williams %R hook (${String.format("%.0f", wNow)})"
            wPrev >= -35.0 && wNow < wPrev -> TradeDirection.SELL to "Williams %R drop (${String.format("%.0f", wNow)})"
            else -> null
        }
    }

    private fun evalRaschkeHolyGrail(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        val ema20 = ema(prices, 20.coerceAtMost(prices.size))
        val prev = prices[prices.size - 2]
        val last = prices.last()
        val tol = abs(prices.max() - prices.min()) * 0.22
        val kissedEma = abs(prev - ema20) <= tol
        return when {
            trend.direction == TrendDirection.BULLISH && kissedEma && last > prev ->
                TradeDirection.BUY to "Holy Grail 20-EMA bounce"
            trend.direction == TrendDirection.BEARISH && kissedEma && last < prev ->
                TradeDirection.SELL to "Holy Grail 20-EMA fade"
            else -> null
        }
    }

    private fun evalMinerviniVcp(prices: List<Double>): Pair<TradeDirection, String>? {
        if (prices.size < 16) return null
        val tight = prices.dropLast(1).takeLast(5)
        val prior = prices.dropLast(6).takeLast(10)
        val tightRange = (tight.max() - tight.min())
        val priorRange = (prior.max() - prior.min()).coerceAtLeast(1e-9)
        val last = prices.last()
        return when {
            tightRange <= priorRange * 0.72 && last > tight.max() ->
                TradeDirection.BUY to "Minervini VCP pivot up"
            tightRange <= priorRange * 0.72 && last < tight.min() ->
                TradeDirection.SELL to "Minervini VCP pivot down"
            else -> null
        }
    }

    private fun evalDarvasBox(prices: List<Double>): Pair<TradeDirection, String>? {
        if (prices.size < 14) return null
        val box = prices.dropLast(1).takeLast(8)
        val boxHigh = box.max()
        val boxLow = box.min()
        val fullRange = (prices.max() - prices.min()).coerceAtLeast(1e-9)
        val isCompactBox = (boxHigh - boxLow) <= fullRange * 0.55
        val last = prices.last()
        return when {
            isCompactBox && last > boxHigh -> TradeDirection.BUY to "Darvas box break high"
            isCompactBox && last < boxLow -> TradeDirection.SELL to "Darvas box break low"
            else -> null
        }
    }

    private fun evalLivermorePivot(prices: List<Double>): Pair<TradeDirection, String>? {
        val window = prices.dropLast(1).takeLast(10)
        val pivotHigh = window.maxOrNull() ?: return null
        val pivotLow = window.minOrNull() ?: return null
        val last = prices.last()
        val prev = prices[prices.size - 2]
        return when {
            last > pivotHigh && last > prev -> TradeDirection.BUY to "Livermore pivotal break up"
            last < pivotLow && last < prev -> TradeDirection.SELL to "Livermore pivotal break down"
            else -> null
        }
    }

    private fun evalWeinsteinStage(prices: List<Double>): Pair<TradeDirection, String>? {
        val ma = ema(prices, 20.coerceAtMost(prices.size))
        val prevMa = ema(prices.dropLast(3), 20.coerceAtMost(prices.size - 3))
        val last = prices.last()
        val priorBase = prices.dropLast(1).takeLast(10)
        return when {
            ma > prevMa && last > priorBase.max() -> TradeDirection.BUY to "Weinstein Stage 2 breakout"
            ma < prevMa && last < priorBase.min() -> TradeDirection.SELL to "Weinstein Stage 4 breakdown"
            else -> null
        }
    }

    private fun evalSimonsZScore(prices: List<Double>): Pair<TradeDirection, String>? {
        val win = prices.takeLast(20.coerceAtMost(prices.size))
        val mean = win.average()
        val sd = stdDev(win, mean).coerceAtLeast(1e-9)
        val z = (prices.last() - mean) / sd
        return when {
            z <= -1.25 -> TradeDirection.BUY to "Simons Z-score dip (${String.format("%.2f", z)})"
            z >= 1.25 -> TradeDirection.SELL to "Simons Z-score pop (+${String.format("%.2f", z)})"
            else -> null
        }
    }

    private fun evalIctFvgSweep(prices: List<Double>): Pair<TradeDirection, String>? {
        if (prices.size < 14) return null
        val priorSwings = prices.dropLast(3).takeLast(10)
        val sweepLow = priorSwings.min()
        val sweepHigh = priorSwings.max()
        val c3 = prices[prices.size - 3]
        val c2 = prices[prices.size - 2]
        val c1 = prices.last()
        val bullDisplacement = c1 > c2 && c2 > c3
        val bearDisplacement = c1 < c2 && c2 < c3
        return when {
            c3 <= sweepLow * 1.0004 && bullDisplacement -> TradeDirection.BUY to "ICT low sweep + FVG up"
            c3 >= sweepHigh * 0.9996 && bearDisplacement -> TradeDirection.SELL to "ICT high sweep + FVG down"
            bullDisplacement && c1 > priorSwings.average() -> TradeDirection.BUY to "ICT bullish FVG displacement"
            bearDisplacement && c1 < priorSwings.average() -> TradeDirection.SELL to "ICT bearish FVG displacement"
            else -> null
        }
    }

    private fun evalKovnerDefense(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        if (trend.strengthPct < 50) return null
        val last = prices.last()
        val prev = prices[prices.size - 2]
        return when {
            trend.direction == TrendDirection.BULLISH && last > prev ->
                TradeDirection.BUY to "Kovner high-conviction long"
            trend.direction == TrendDirection.BEARISH && last < prev ->
                TradeDirection.SELL to "Kovner high-conviction short"
            else -> null
        }
    }

    private fun evalBassoVolParity(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        val recent = prices.takeLast(10)
        val avgStep = recent.zipWithNext { a, b -> abs(b - a) }.average().coerceAtLeast(1e-9)
        val lastStep = abs(prices.last() - prices[prices.size - 2])
        if (lastStep > avgStep * 2.2) return null
        return when (trend.direction) {
            TrendDirection.BULLISH -> TradeDirection.BUY to "Basso steady-vol long"
            TrendDirection.BEARISH -> TradeDirection.SELL to "Basso steady-vol short"
            TrendDirection.SIDEWAYS -> null
        }
    }

    private fun evalOneilHandleBreakout(prices: List<Double>): Pair<TradeDirection, String>? {
        if (prices.size < 16) return null
        val cup = prices.dropLast(1).takeLast(14)
        val handle = prices.dropLast(1).takeLast(4)
        val last = prices.last()
        return when {
            handle.min() >= cup.average() && last > handle.max() ->
                TradeDirection.BUY to "O'Neil handle breakout"
            handle.max() <= cup.average() && last < handle.min() ->
                TradeDirection.SELL to "O'Neil handle breakdown"
            else -> null
        }
    }

    private fun evalTharpExpectancy(prices: List<Double>, trend: MarketTrend): Pair<TradeDirection, String>? {
        if (trend.strengthPct < 45) return null
        val prev = prices[prices.size - 2]
        val last = prices.last()
        return when {
            trend.direction == TrendDirection.BULLISH && last > prev ->
                TradeDirection.BUY to "Tharp 3.5R trend entry"
            trend.direction == TrendDirection.BEARISH && last < prev ->
                TradeDirection.SELL to "Tharp 3.5R trend entry"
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

    private fun williamsR(values: List<Double>): Double {
        if (values.size < 2) return -50.0
        val hi = values.max()
        val lo = values.min()
        val range = (hi - lo).coerceAtLeast(1e-9)
        return ((hi - values.last()) / range) * -100.0
    }

    private fun stdDev(values: List<Double>, mean: Double): Double {
        if (values.isEmpty()) return 0.0
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size
        return sqrt(variance)
    }
}
