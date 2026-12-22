package com.example

import com.example.data.model.BrokerAccount
import com.example.data.model.MarketQuote
import com.example.data.model.RiskConfig
import com.example.data.model.StopLossMode
import com.example.data.model.TradeDirection
import com.example.domain.risk.RiskEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskEngineTest {

    private val demoBroker = BrokerAccount(
        id = "icm-1",
        displayName = "IC Markets Raw",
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
