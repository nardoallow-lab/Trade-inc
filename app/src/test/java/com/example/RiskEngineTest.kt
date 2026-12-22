package com.example

import com.example.data.model.BrokerAccount
import com.example.data.model.MarketQuote
import com.example.data.model.RiskConfig
import com.example.data.model.StopLossMode
import com.example.data.model.StrategyType
import com.example.data.model.TradeDirection
import com.example.data.model.TradingStrategy
import com.example.domain.risk.RiskEngine
import com.example.domain.strategy.FamousTraderCatalog
import com.example.domain.strategy.PrecisionMode
import com.example.domain.strategy.StrategyEvaluator
import com.example.domain.strategy.TrendDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {

    private val demoBroker = BrokerAccount(
        id = "icm-1",
        displayName = "IC Markets MT5",
        balance = 10000.0,
        equity = 10000.0,
        leverage = 500,
        commissionPerLot = 7.0,
        connected = true,
        defaultBroker = true,
    )

    private val eurQuote = MarketQuote(
        symbol = "EURUSD",
        bid = 1.08400,
        ask = 1.08402,
        spreadPips = 0.2,
        atrPips = 12.0,
        changePct = 0.1,
        history = listOf(1.0835, 1.0840),
    )

    @Test
    fun positionSizingFloorsLotsSoRiskNeverExceedsTarget() {
        val cfg = RiskConfig(defaultRiskPerTradePct = 1.0, maxLotPerTrade = 5.0)
        val plan = RiskEngine.calculatePositionPlan(
            broker = demoBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskPercent = 1.0,
            stopLossMode = StopLossMode.FIXED_PIPS,
            fixedSlPips = 20.0,
            atrMultiplier = 1.5,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
        )
        assertTrue(plan.allowed)
        // $100 target / ($200 pip risk + $7 comm) = 0.483 lots -> floored to 0.48
        assertEquals(0.48, plan.lots, 0.001)
        assertTrue(plan.estimatedLossAtSlUsd <= 100.0)
        assertEquals(1.08202, plan.stopLossPrice, 0.00002)
        assertEquals(1.08802, plan.takeProfitPrice, 0.00002)
    }

    @Test
    fun manualLotOverrideSupportsUpTo6000AndClampsAbove() {
        val whaleBroker = demoBroker.copy(balance = 5_000_000.0, equity = 5_000_000.0)
        val cfg = RiskConfig(maxLotPerTrade = 6000.0)
        val exact6000 = RiskEngine.calculatePositionPlan(
            broker = whaleBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskPercent = 1.0,
            stopLossMode = StopLossMode.FIXED_PIPS,
            fixedSlPips = 10.0,
            atrMultiplier = 1.0,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
            overrideLots = 6000.0,
        )
        assertTrue(exact6000.allowed)
        assertEquals(6000.0, exact6000.lots, 0.01)

        val clamped = RiskEngine.calculatePositionPlan(
            broker = whaleBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.SELL,
            riskPercent = 1.0,
            stopLossMode = StopLossMode.FIXED_PIPS,
            fixedSlPips = 10.0,
            atrMultiplier = 1.0,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
            overrideLots = 9999.0,
        )
        assertTrue(clamped.allowed)
        assertEquals(6000.0, clamped.lots, 0.01)
    }

    @Test
    fun botPlanLocksMicroLotAndOneCentLossCap() {
        val cfg = RiskConfig(maxLotPerTrade = 6000.0)
        val botPlan = RiskEngine.calculateBotPositionPlan(
            broker = demoBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
        )
        assertTrue(botPlan.allowed)
        assertEquals(0.01, botPlan.lots, 0.0001)
        assertEquals(0.01, botPlan.estimatedLossAtSlUsd, 0.0001)
        assertEquals(-0.01, RiskEngine.clampSimulatedBotPnl(-12.50), 0.0001)
        assertEquals(4.25, RiskEngine.clampSimulatedBotPnl(4.25), 0.0001)
    }

    @Test
    fun trendAnalyzerDetectsBullishAndBlocksChoppyMarkets() {
        val upHistory = (0..24).map { 1.0800 + it * 0.0004 }
        val upQuote = eurQuote.copy(history = upHistory, bid = upHistory.last(), ask = upHistory.last() + 0.00002)
        val upTrend = StrategyEvaluator.analyzeTrend(upQuote)
        assertEquals(TrendDirection.BULLISH, upTrend.direction)

        val downHistory = (0..24).map { 1.0900 - it * 0.0004 }
        val downQuote = eurQuote.copy(history = downHistory, bid = downHistory.last(), ask = downHistory.last() + 0.00002)
        val downTrend = StrategyEvaluator.analyzeTrend(downQuote)
        assertEquals(TrendDirection.BEARISH, downTrend.direction)

        val choppyHistory = (0..24).map { if (it % 2 == 0) 1.0840 else 1.0841 }
        val choppyQuote = eurQuote.copy(history = choppyHistory, bid = 1.0840, ask = 1.08402)
        val choppyTrend = StrategyEvaluator.analyzeTrend(choppyQuote)
        assertEquals(TrendDirection.SIDEWAYS, choppyTrend.direction)

        val strat = TradingStrategy(symbol = "EURUSD", active = true)
        assertNull(StrategyEvaluator.evaluate(strat, choppyQuote))
    }

    @Test
    fun famousTraderCatalogIsValidAndEveryEngineBlocksSideways() {
        assertEquals(20, FamousTraderCatalog.bots.size)
        val ids = FamousTraderCatalog.bots.map { it.id }.toSet()
        assertEquals(FamousTraderCatalog.bots.size, ids.size)
        assertTrue(FamousTraderCatalog.starterPackIds.all { it in ids })

        val choppyHistory = (0..24).map { if (it % 2 == 0) 1.0840 else 1.0841 }
        val choppyQuote = eurQuote.copy(history = choppyHistory, bid = 1.0840, ask = 1.08402)
        for (preset in FamousTraderCatalog.bots) {
            assertTrue("Bot name too long: ${preset.botName}", preset.botName.length in 1..60)
            assertTrue("R:R out of rules range: ${preset.riskRewardRatio}", preset.riskRewardRatio in 0.5..10.0)
            assertTrue("fastParam out of range", preset.fastParam in 1..200)
            assertTrue("slowParam out of range", preset.slowParam in 2..400)
            val strat = TradingStrategy(
                name = preset.botName,
                symbol = "EURUSD",
                strategyType = preset.strategyType.name,
                timeframe = preset.defaultTimeframe.name,
                fastParam = preset.fastParam,
                slowParam = preset.slowParam,
                riskRewardRatio = preset.riskRewardRatio,
                active = true,
            )
            assertNull("${preset.botName} must block sideways markets", StrategyEvaluator.evaluate(strat, choppyQuote))
        }

        // Also ensure every StrategyType enum entry runs cleanly in a strong uptrend
        val upHistory = (0..28).map { 1.0800 + it * 0.0005 }
        val upQuote = eurQuote.copy(history = upHistory, bid = upHistory.last(), ask = upHistory.last() + 0.00002)
        for (type in StrategyType.entries) {
            val strat = TradingStrategy(symbol = "EURUSD", strategyType = type.name, active = true)
            val sig = StrategyEvaluator.evaluate(strat, upQuote)
            if (sig != null) {
                assertEquals(TradeDirection.BUY, sig.direction)
            }
        }
    }

    @Test
    fun pinpointJudgmentScoresTrendAndBlocksWeakSetups() {
        // Steady healthy uptrend with realistic pullbacks (HH/HL structure, healthy RSI ~65-70)
        val healthyUp = listOf(
            1.0800, 1.0803, 1.0801, 1.0804, 1.0802, 1.0805, 1.0804, 1.0807,
            1.0805, 1.0808, 1.0807, 1.0810, 1.0808, 1.0811, 1.0810, 1.0813,
            1.0811, 1.0814, 1.0813, 1.0816, 1.0814, 1.0817, 1.0815, 1.0818,
            1.0819,
        )
        val healthyQuote = eurQuote.copy(
            history = healthyUp,
            bid = healthyUp.last(),
            ask = healthyUp.last() + 0.00002,
            spreadPips = 0.2,
        )
        val jBalanced = StrategyEvaluator.judgeMarket(healthyQuote, maxSpreadPips = 1.8, minScorePct = PrecisionMode.BALANCED.minScore)
        assertEquals(6, jBalanced.factors.size)
        assertTrue("Expected high confluence score, got ${jBalanced.scorePct} (${jBalanced.blockReason})", jBalanced.scorePct >= 75)
        assertTrue("Expected qualified BUY, got ${jBalanced.blockReason}", jBalanced.qualified)
        assertEquals(TradeDirection.BUY, jBalanced.action)

        // Wide spread must block entry even on a strong trend
        val wideSpreadQuote = healthyQuote.copy(spreadPips = 3.5)
        val jWide = StrategyEvaluator.judgeMarket(wideSpreadQuote, maxSpreadPips = 1.8, minScorePct = PrecisionMode.PINPOINT.minScore)
        assertFalse(jWide.qualified)
        assertNull(jWide.action)
        assertTrue(jWide.blockReason?.contains("Spread") == true)

        // Choppy market must return HOLD
        val choppy = (0..24).map { if (it % 2 == 0) 1.0840 else 1.0841 }
        val choppyQuote = eurQuote.copy(history = choppy, bid = 1.0840, ask = 1.08402)
        val jChoppy = StrategyEvaluator.judgeMarket(choppyQuote, maxSpreadPips = 1.8, minScorePct = PrecisionMode.PINPOINT.minScore)
        assertFalse(jChoppy.qualified)
        assertEquals("HOLD", jChoppy.verdictLabel)
    }

    @Test
    fun dailyDrawdownBreachTriggersAutoHaltStatus() {
        val cfg = RiskConfig(maxDailyDrawdownPct = 3.0, maxDailyLossUsd = 300.0)
        val status = RiskEngine.evaluateDrawdown(
            startingDailyEquity = 10000.0,
            currentEquity = 9680.0,
            config = cfg,
        )
        assertTrue(status.breached)
        assertEquals(3.2, status.drawdownPct, 0.01)
        assertEquals(0.0, status.remainingAllowanceUsd, 0.01)
    }

    @Test
    fun haltedConfigBlocksNewOrders() {
        val cfg = RiskConfig(tradingHalted = true, haltReason = "Daily drawdown hit 3.0%")
        val plan = RiskEngine.calculatePositionPlan(
            broker = demoBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.SELL,
            riskPercent = 1.0,
            stopLossMode = StopLossMode.ATR_MULTIPLIER,
            fixedSlPips = 15.0,
            atrMultiplier = 1.5,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
        )
        assertFalse(plan.allowed)
    }

    @Test
    fun depositBelowTenDollarsBlocksTrades() {
        val lowBroker = demoBroker.copy(balance = 9.99, equity = 9.99)
        val cfg = RiskConfig(defaultRiskPerTradePct = 1.0, maxLotPerTrade = 5.0)
        val blockedPlan = RiskEngine.calculatePositionPlan(
            broker = lowBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskPercent = 1.0,
            stopLossMode = StopLossMode.FIXED_PIPS,
            fixedSlPips = 10.0,
            atrMultiplier = 1.0,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
        )
        assertFalse(blockedPlan.allowed)
        assertTrue(blockedPlan.blockReason?.contains("10.00") == true)

        val exactBroker = demoBroker.copy(balance = 10.0, equity = 10.0)
        val exactPlan = RiskEngine.calculatePositionPlan(
            broker = exactBroker,
            quote = eurQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskPercent = 5.0,
            stopLossMode = StopLossMode.FIXED_PIPS,
            fixedSlPips = 4.0,
            atrMultiplier = 1.0,
            riskRewardRatio = 2.0,
            openPositionsCount = 0,
            usedMarginUsd = 0.0,
        )
        // Passes the $10.00 minimum deposit gate (never shows minimum deposit error)
        assertFalse(exactPlan.blockReason?.contains("10.00") == true)
    }
}
