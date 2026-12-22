package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BaseCurrency(val symbol: String) {
    USD("$"),
    EUR("€"),
    GBP("£"),
    AUD("A$"),
}

enum class BrokerProtocol(
    val label: String,
    val shortLabel: String,
    val defaultHost: String,
) {
    CTRADER_OPEN_API("cTrader Open API", "cTrader", "demo.ctraderapi.com"),
    MT5_BRIDGE_REST("MT5 Bridge REST", "MT5 REST", "https://mt5-bridge.example.com/v1"),
    OANDA_V20_REST("OANDA v20 REST", "OANDA v20", "https://api-fxpractice.oanda.com"),
    IBKR_CPAPI("IBKR Client Portal", "IBKR", "https://localhost:5000/v1/api"),
    CUSTOM_WEBHOOK("Custom REST / Webhook", "Webhook", "https://api.your-broker.com/orders"),
}

enum class TradingEnvironment(val label: String) {
    PAPER_DEMO("Paper Demo"),
    LIVE_API("Live API"),
}

enum class StopLossMode(val label: String) {
    ATR_MULTIPLIER("ATR Volatility"),
    FIXED_PIPS("Fixed Pips"),
}

enum class TradeDirection {
    BUY,
    SELL,
}

enum class StrategyType(val label: String) {
    EMA_CROSSOVER("EMA Cross"),
    RSI_REVERSION("RSI Reversion"),
    DONCHIAN_BREAKOUT("Donchian Break"),
    MACD_MOMENTUM("MACD Momentum"),
    TURTLE_BREAKOUT("Turtle 20-Bar"),
    PTJ_ASYMMETRIC("PTJ Asymmetric"),
    SCHWARTZ_EMA10("Schwartz 10-EMA"),
    BOLLINGER_SQUEEZE("Bollinger Squeeze"),
    ELDER_TRIPLE_SCREEN("Elder 3-Screen"),
    WILLIAMS_R("Williams %R"),
    RASCHKE_HOLY_GRAIL("Holy Grail Pullback"),
    MINERVINI_VCP("Minervini VCP"),
    DARVAS_BOX("Darvas Box"),
    LIVERMORE_PIVOT("Livermore Pivot"),
    WEINSTEIN_STAGE("Weinstein Stage"),
    SIMONS_ZSCORE("Simons Z-Score"),
    ICT_FVG_SWEEP("ICT Sweep & FVG"),
    KOVNER_DEFENSE("Kovner Defense"),
    BASSO_VOL_PARITY("Basso Vol Parity"),
    ONEIL_BREAKOUT("O'Neil Handle"),
    THARP_EXPECTANCY("Tharp R-Multiple"),
}

enum class Timeframe(val label: String) {
    M5("5m"),
    M15("15m"),
    H1("1h"),
    H4("4h"),
}

enum class RiskEventType(val label: String) {
    DRAWDOWN_HALT("DD HALT"),
    MANUAL_HALT("MANUAL"),
    BREAKER_RESET("RESET"),
    ORDER_BLOCKED("BLOCKED"),
    BREAK_EVEN_SET("BE MOVE"),
    TRAILING_STOP_MOVED("TRAIL"),
    BROKER_EVENT("BROKER"),
    SYSTEM("SYSTEM"),
}

enum class RiskEventSeverity {
    INFO,
    WARNING,
    CRITICAL,
}

@Keep
@IgnoreExtraProperties
data class BrokerAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerKey: String = "ic_markets",
    val displayName: String = "IC Markets Raw",
    val protocol: String = BrokerProtocol.CTRADER_OPEN_API.name,
    val environment: String = TradingEnvironment.PAPER_DEMO.name,
    val serverHost: String = "demo.ctraderapi.com",
    val accountNumber: String = "ICM-501928",
    val baseCurrency: String = BaseCurrency.USD.name,
    val balance: Double = 10000.0,
    val equity: Double = 10000.0,
    val leverage: Int = 500,
    val commissionPerLot: Double = 7.0,
    val connected: Boolean = true,
    val defaultBroker: Boolean = false,
    val hasStoredApiToken: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val protocolEnum: BrokerProtocol
        get() = runCatching { BrokerProtocol.valueOf(protocol) }.getOrDefault(BrokerProtocol.CTRADER_OPEN_API)

    val environmentEnum: TradingEnvironment
        get() = runCatching { TradingEnvironment.valueOf(environment) }.getOrDefault(TradingEnvironment.PAPER_DEMO)

    val currencyEnum: BaseCurrency
        get() = runCatching { BaseCurrency.valueOf(baseCurrency) }.getOrDefault(BaseCurrency.USD)
}

@Keep
@IgnoreExtraProperties
data class TradingStrategy(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerId: String = "",
    val brokerName: String = "IC Markets Raw",
    val name: String = "",
    val symbol: String = "EURUSD",
    val strategyType: String = StrategyType.EMA_CROSSOVER.name,
    val timeframe: String = Timeframe.M15.name,
    val active: Boolean = false,
    val riskPerTradePct: Double = 1.0,
    val stopLossMode: String = StopLossMode.ATR_MULTIPLIER.name,
    val stopLossValue: Double = 1.5,
    val riskRewardRatio: Double = 2.0,
    val trailingEnabled: Boolean = true,
    val trailingStopPips: Double = 12.0,
    val breakEvenEnabled: Boolean = true,
    val fastParam: Int = 9,
    val slowParam: Int = 21,
    val lastSignal: String = "Scanning market ticks…",
    val tradesExecuted: Int = 0,
    val winsCount: Int = 0,
    val totalPnlUsd: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val strategyTypeEnum: StrategyType
        get() = runCatching { StrategyType.valueOf(strategyType) }.getOrDefault(StrategyType.EMA_CROSSOVER)

    val timeframeEnum: Timeframe
        get() = runCatching { Timeframe.valueOf(timeframe) }.getOrDefault(Timeframe.M15)

    val stopLossModeEnum: StopLossMode
        get() = runCatching { StopLossMode.valueOf(stopLossMode) }.getOrDefault(StopLossMode.ATR_MULTIPLIER)
}

@Keep
@IgnoreExtraProperties
data class TradeRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerId: String = "",
    val brokerName: String = "",
    val strategyId: String = "manual",
    val strategyName: String = "Risk Desk",
    val symbol: String = "EURUSD",
    val direction: String = TradeDirection.BUY.name,
    val lots: Double = 0.1,
    val entryPrice: Double = 1.0,
    val stopLossPrice: Double = 0.99,
    val takeProfitPrice: Double = 1.02,
    val initialStopLossPrice: Double = 0.99,
    val exitPrice: Double? = null,
    val riskAmountUsd: Double = 100.0,
    val riskPercent: Double = 1.0,
    val status: String = "OPEN",
    val pnlUsd: Double = 0.0,
    val rMultiple: Double = 0.0,
    val closeReason: String? = null,
    val breakEvenTriggered: Boolean = false,
    @ServerTimestamp val openedAt: Timestamp? = null,
    val closedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val directionEnum: TradeDirection
        get() = runCatching { TradeDirection.valueOf(direction) }.getOrDefault(TradeDirection.BUY)
}

@Keep
@IgnoreExtraProperties
data class RiskConfig(
    @DocumentId val id: String = "risk_config",
    val userId: String = "",
    val autoTradingEnabled: Boolean = false,
    val defaultRiskPerTradePct: Double = 1.0,
    val maxDailyDrawdownPct: Double = 3.0,
    val maxDailyLossUsd: Double = 300.0,
    val maxOpenPositions: Int = 4,
    val maxConsecutiveLosses: Int = 3,
    val maxSpreadPips: Double = 1.8,
    val maxLotPerTrade: Double = 6000.0,
    val defaultStopLossMode: String = StopLossMode.ATR_MULTIPLIER.name,
    val defaultStopLossPips: Double = 18.0,
    val atrSlMultiplier: Double = 1.5,
    val defaultRiskRewardRatio: Double = 2.0,
    val flattenOnHalt: Boolean = true,
    val breakEvenEnabled: Boolean = true,
    val trailingStopEnabled: Boolean = true,
    val tradingHalted: Boolean = false,
    val haltReason: String = "",
    val startingDailyEquity: Double = 10000.0,
    val currentTradingDay: String = "2026-12-22",
    val consecutiveLossesCount: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val defaultStopLossModeEnum: StopLossMode
        get() = runCatching { StopLossMode.valueOf(defaultStopLossMode) }.getOrDefault(StopLossMode.ATR_MULTIPLIER)
}

@Keep
@IgnoreExtraProperties
data class RiskEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = RiskEventType.SYSTEM.name,
    val severity: String = RiskEventSeverity.INFO.name,
    val title: String = "",
    val detail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val eventTypeEnum: RiskEventType
        get() = runCatching { RiskEventType.valueOf(eventType) }.getOrDefault(RiskEventType.SYSTEM)

    val severityEnum: RiskEventSeverity
        get() = runCatching { RiskEventSeverity.valueOf(severity) }.getOrDefault(RiskEventSeverity.INFO)
}

data class BrokerPreset(
    val key: String,
    val name: String,
    val subtitle: String,
    val protocol: BrokerProtocol,
    val demoHost: String,
    val liveHost: String,
    val defaultLeverage: Int,
    val defaultCommission: Double,
    val accentHex: Long,
    val trustedFreeMt5: Boolean = false,
)

object BrokerCatalog {
    val freeTrustedMt5Keys: Set<String> = setOf("ic_markets", "just_markets")

    val presets: List<BrokerPreset> = listOf(
        BrokerPreset(
            key = "ic_markets",
            name = "IC Markets MT5",
            subtitle = "Trusted MT5 · Raw spreads from 0.0 pips (Free login)",
            protocol = BrokerProtocol.MT5_BRIDGE_REST,
            demoHost = "https://icmarkets-mt5-demo.tradeinc.app/v1",
            liveHost = "https://icmarkets-mt5-live.tradeinc.app/v1",
            defaultLeverage = 500,
            defaultCommission = 7.0,
            accentHex = 0xFF089981,
            trustedFreeMt5 = true,
        ),
        BrokerPreset(
            key = "just_markets",
            name = "JustMarkets MT5",
            subtitle = "Trusted MT5 · Low-spread FX & metals (Free login)",
            protocol = BrokerProtocol.MT5_BRIDGE_REST,
            demoHost = "https://justmarkets-mt5-demo.tradeinc.app/v1",
            liveHost = "https://justmarkets-mt5-live.tradeinc.app/v1",
            defaultLeverage = 500,
            defaultCommission = 6.0,
            accentHex = 0xFF2962FF,
            trustedFreeMt5 = true,
        ),
        BrokerPreset(
            key = "pepperstone",
            name = "Pepperstone Razor",
            subtitle = "Low-latency FX & CFDs · Paid Pro plan required",
            protocol = BrokerProtocol.CTRADER_OPEN_API,
            demoHost = "demo.pepperstone.ctraderapi.com",
            liveHost = "live.pepperstone.ctraderapi.com",
            defaultLeverage = 500,
            defaultCommission = 7.0,
            accentHex = 0xFF22D3EE,
        ),
        BrokerPreset(
            key = "oanda",
            name = "OANDA v20",
            subtitle = "Direct REST v20 execution · Paid Pro plan required",
            protocol = BrokerProtocol.OANDA_V20_REST,
            demoHost = "https://api-fxpractice.oanda.com",
            liveHost = "https://api-fxtrade.oanda.com",
            defaultLeverage = 50,
            defaultCommission = 0.0,
            accentHex = 0xFF818CF8,
        ),
        BrokerPreset(
            key = "eightcap",
            name = "Eightcap",
            subtitle = "MT5 REST Bridge · Paid Pro plan required",
            protocol = BrokerProtocol.MT5_BRIDGE_REST,
            demoHost = "https://eightcap-demo-bridge.example.com/v1",
            liveHost = "https://eightcap-live-bridge.example.com/v1",
            defaultLeverage = 500,
            defaultCommission = 7.0,
            accentHex = 0xFFF59E0B,
        ),
        BrokerPreset(
            key = "ibkr",
            name = "Interactive Brokers",
            subtitle = "Client Portal API · Paid Pro plan required",
            protocol = BrokerProtocol.IBKR_CPAPI,
            demoHost = "https://localhost:5000/v1/api",
            liveHost = "https://api.ibkr.com/v1/api",
            defaultLeverage = 50,
            defaultCommission = 4.0,
            accentHex = 0xFFF23645,
        ),
        BrokerPreset(
            key = "custom",
            name = "Custom Broker",
            subtitle = "Any REST / MT5 / webhook endpoint · Paid Pro plan required",
            protocol = BrokerProtocol.CUSTOM_WEBHOOK,
            demoHost = "https://api.your-broker.com/orders",
            liveHost = "https://api.your-broker.com/orders",
            defaultLeverage = 100,
            defaultCommission = 6.0,
            accentHex = 0xFF94A3B8,
        ),
    )

    fun isFreeTrustedMt5(key: String): Boolean = key in freeTrustedMt5Keys

    fun presetForKey(key: String): BrokerPreset {
        return presets.firstOrNull { it.key == key } ?: presets.last()
    }
}

data class InstrumentSpec(
    val symbol: String,
    val description: String,
    val basePrice: Double,
    val pipSize: Double,
    val pipValuePerLotUsd: Double,
    val typicalSpreadPips: Double,
    val defaultAtrPips: Double,
    val digits: Int,
    val contractSize: Double,
    val tickVolatility: Double,
)

object InstrumentCatalog {
    val specs: List<InstrumentSpec> = listOf(
        InstrumentSpec("EURUSD", "Euro / US Dollar", 1.08420, 0.0001, 10.0, 0.2, 11.5, 5, 100_000.0, 0.00018),
        InstrumentSpec("GBPUSD", "British Pound / US Dollar", 1.26840, 0.0001, 10.0, 0.4, 15.2, 5, 100_000.0, 0.00024),
        InstrumentSpec("USDJPY", "US Dollar / Japanese Yen", 154.320, 0.01, 6.48, 0.3, 18.0, 3, 100_000.0, 0.025),
        InstrumentSpec("AUDUSD", "Australian Dollar / USD", 0.65480, 0.0001, 10.0, 0.3, 10.4, 5, 100_000.0, 0.00016),
        InstrumentSpec("XAUUSD", "Gold Spot / US Dollar", 2642.50, 0.10, 10.0, 1.1, 24.5, 2, 100.0, 0.42),
        InstrumentSpec("US30", "Wall Street 30 CFD", 43120.0, 1.0, 1.0, 1.4, 65.0, 1, 1.0, 9.5),
    )

    fun specFor(symbol: String): InstrumentSpec {
        return specs.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) } ?: specs.first()
    }
}

data class MarketQuote(
    val symbol: String,
    val bid: Double,
    val ask: Double,
    val spreadPips: Double,
    val atrPips: Double,
    val changePct: Double,
    val history: List<Double>,
) {
    val mid: Double get() = (bid + ask) / 2.0
}

data class DrawdownStatus(
    val startingDailyEquity: Double,
    val currentEquity: Double,
    val dailyPnlUsd: Double,
    val drawdownUsd: Double,
    val drawdownPct: Double,
    val maxDrawdownPct: Double,
    val maxDailyLossUsd: Double,
    val remainingAllowanceUsd: Double,
    val usageRatio: Float,
    val breached: Boolean,
    val breachReason: String?,
)

data class PositionPlan(
    val symbol: String,
    val direction: TradeDirection,
    val lots: Double,
    val entryPrice: Double,
    val stopLossPrice: Double,
    val takeProfitPrice: Double,
    val stopLossPips: Double,
    val takeProfitPips: Double,
    val riskPercent: Double,
    val estimatedLossAtSlUsd: Double,
    val estimatedProfitAtTpUsd: Double,
    val requiredMarginUsd: Double,
    val allowed: Boolean,
    val blockReason: String?,
    val warnings: List<String>,
)
