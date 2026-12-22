package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BrokerAccount
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.data.model.StopLossMode
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import com.example.data.model.TradingEnvironment
import com.example.domain.risk.RiskEngine
import com.example.ui.components.ChartStyle
import com.example.ui.components.CircuitBreakerBanner
import com.example.ui.components.EquityCurveChart
import com.example.ui.components.MetricPair
import com.example.ui.components.MiniSparkline
import com.example.ui.components.PaperModeBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.components.TradeLockerOrderBar
import com.example.ui.components.TradingViewCandleChart
import com.example.ui.components.buildCandlesFromQuote
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun OverviewScreen(
    snapshot: TradingSnapshot,
    onToggleAutoTrading: (Boolean) -> Unit,
    onEmergencyHalt: () -> Unit,
    onResetBreaker: () -> Unit,
    onOpenRiskCalculator: () -> Unit,
    onOpenBrokers: () -> Unit,
    onSelectBroker: (BrokerAccount) -> Unit,
    onClosePosition: (TradeRecord, String) -> Unit,
    onMoveToBreakEven: (TradeRecord) -> Unit,
    onFlattenAll: (String) -> Unit,
    onExecuteQuickOrder: (
        symbol: String,
        direction: TradeDirection,
        riskPercent: Double,
        slMode: StopLossMode,
        fixedSlPips: Double,
        atrMultiplier: Double,
        riskRewardRatio: Double,
        brokerId: String?,
        overrideLots: Double?,
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary
    val crimson = cs.error

    val activeBroker = snapshot.activeBroker
    val currSymbol = activeBroker?.currencyEnum?.symbol ?: "$"
    val cfg = snapshot.riskConfig
    val pnlColor = if (snapshot.floatingPnlUsd >= 0.0) emerald else crimson

    var selectedSymbol by remember { mutableStateOf("EURUSD") }
    var selectedTf by remember { mutableStateOf("15m") }
    var chartStyle by remember { mutableStateOf(ChartStyle.CANDLES) }
    var showEma by remember { mutableStateOf(true) }
    var showEma21 by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(true) }
    var showVolume by remember { mutableStateOf(true) }
    var showTradeLines by remember { mutableStateOf(true) }
    var quickRiskPct by remember { mutableDoubleStateOf(1.0) }
    var useManualLots by remember { mutableStateOf(false) }
    var manualLots by remember { mutableDoubleStateOf(1.0) }

    val activeQuote = snapshot.quotes[selectedSymbol] ?: snapshot.quotes.values.firstOrNull()
    val tfScale = when (selectedTf) {
        "1m" -> 0; "5m" -> 1; "15m" -> 2; "30m" -> 2; "1h" -> 3; "4h" -> 4; else -> 5
    }
    val chartCandles = remember(activeQuote, tfScale) {
        if (activeQuote != null) buildCandlesFromQuote(activeQuote, tfScale) else emptyList()
    }
    val tradesForSymbol = snapshot.openTrades.filter { it.symbol.equals(selectedSymbol, ignoreCase = true) }
    val overrideLotsArg = if (useManualLots) manualLots else null
    val quickPlan = if (activeBroker != null && activeQuote != null) {
        RiskEngine.calculatePositionPlan(
            broker = activeBroker,
            quote = activeQuote,
            config = cfg,
            direction = TradeDirection.BUY,
            riskPercent = quickRiskPct,
            stopLossMode = cfg.defaultStopLossModeEnum,
            fixedSlPips = cfg.defaultStopLossPips,
            atrMultiplier = cfg.atrSlMultiplier,
            riskRewardRatio = cfg.defaultRiskRewardRatio,
            openPositionsCount = snapshot.openTrades.size,
            usedMarginUsd = snapshot.usedMarginUsd,
            overrideLots = overrideLotsArg,
        )
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (cfg.tradingHalted) {
            item {
                CircuitBreakerBanner(
                    reason = cfg.haltReason,
                    onResetClicked = onResetBreaker,
                )
            }
        }

        val belowMinDeposit = minOf(activeBroker?.balance ?: 0.0, snapshot.liveEquityUsd) < RiskEngine.MIN_DEPOSIT_TO_TRADE_USD
        if (belowMinDeposit) {
            item {
                TerminalCard(
                    borderColor = amber.copy(alpha = 0.7f),
                    contentPadding = 12.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Deposit Required ($10.00 Min)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = amber,
                            )
                            Text(
                                text = "Trades will not start until your active broker has at least $10.00 deposited.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenBrokers,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Brokers", color = amber)
                        }
                    }
                }
            }
        }

        // Compact MT5 / TradeLocker Account Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(cs.surfaceVariant)
                    .border(1.dp, if (cfg.tradingHalted) crimson.copy(alpha = 0.6f) else cs.outline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetricPair("Equity", TradeFormat.currency(snapshot.liveEquityUsd, currSymbol))
                MetricPair("Open P&L", TradeFormat.signedCurrency(snapshot.floatingPnlUsd, currSymbol), pnlColor)
                MetricPair(
                    "Daily DD",
                    "${TradeFormat.pct(snapshot.drawdown.drawdownPct)}/${TradeFormat.pct(cfg.maxDailyDrawdownPct)}",
                    if (snapshot.drawdown.usageRatio >= 0.7f) amber else emerald,
                )
                MetricPair("Margin", TradeFormat.currency(snapshot.usedMarginUsd, currSymbol))
            }
        }

        // Symbol Selector + Expanded Timeframes + MT5 Chart Options Toolbar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InstrumentCatalog.specs.forEach { spec ->
                        val q = snapshot.quotes[spec.symbol]
                        val selected = selectedSymbol == spec.symbol
                        val chgColor = if ((q?.changePct ?: 0.0) >= 0.0) emerald else crimson
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) cyan.copy(alpha = 0.18f) else cs.surfaceVariant)
                                .border(1.dp, if (selected) cyan else cs.outline, RoundedCornerShape(8.dp))
                                .clickable { selectedSymbol = spec.symbol }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = spec.symbol,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) cyan else cs.onSurface,
                            )
                            if (q != null) {
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = String.format("%+.2f%%", q.changePct),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chgColor,
                                )
                            }
                        }
                    }
                }

                // Expanded Timeframes
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("1m", "5m", "15m", "30m", "1h", "4h", "1d").forEach { tf ->
                        val selected = selectedTf == tf
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) cyan else cs.surfaceVariant)
                                .border(1.dp, if (selected) cyan else cs.outline, RoundedCornerShape(6.dp))
                                .clickable { selectedTf = tf }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = tf,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) cs.onSecondary else cs.onSurfaceVariant,
                            )
                        }
                    }
                }

                // MT5 Chart Style & Indicator Option Bar
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChartStyleChip("Candles", Icons.Rounded.CandlestickChart, chartStyle == ChartStyle.CANDLES) { chartStyle = ChartStyle.CANDLES }
                    ChartStyleChip("Bars", Icons.Rounded.BarChart, chartStyle == ChartStyle.BARS) { chartStyle = ChartStyle.BARS }
                    ChartStyleChip("Line", Icons.AutoMirrored.Rounded.ShowChart, chartStyle == ChartStyle.LINE) { chartStyle = ChartStyle.LINE }
                    Spacer(Modifier.width(4.dp))
                    ChartToggleChip("EMA 7", showEma, cyan) { showEma = !showEma }
                    ChartToggleChip("EMA 21", showEma21, amber) { showEma21 = !showEma21 }
                    ChartToggleChip("Grid", showGrid, emerald) { showGrid = !showGrid }
                    ChartToggleChip("Vol", showVolume, cyan) { showVolume = !showVolume }
                    ChartToggleChip("SL/TP", showTradeLines, emerald) { showTradeLines = !showTradeLines }
                }
            }
        }

        // Hero MT5 / TradingView Chart + 1-6000 Lots TradeLocker Order Bar
        if (activeQuote != null) {
            item {
                TradingViewCandleChart(
                    quote = activeQuote,
                    candles = chartCandles,
                    openTradesForSymbol = tradesForSymbol,
                    timeframeLabel = selectedTf,
                    chartStyle = chartStyle,
                    showEma = showEma,
                    showEma21 = showEma21,
                    showGrid = showGrid,
                    showVolume = showVolume,
                    showTradeLines = showTradeLines,
                )
            }
            item {
                TradeLockerOrderBar(
                    quote = activeQuote,
                    riskPercent = quickRiskPct,
                    estimatedLots = quickPlan?.lots ?: 0.0,
                    allowed = quickPlan?.allowed == true,
                    blockReason = quickPlan?.blockReason,
                    useManualLots = useManualLots,
                    manualLots = manualLots,
                    onToggleLotMode = { useManualLots = it },
                    onChangeManualLots = { manualLots = it },
                    onSelectRiskPercent = { quickRiskPct = it },
                    onOrderClick = { dir ->
                        onExecuteQuickOrder(
                            selectedSymbol,
                            dir,
                            quickRiskPct,
                            cfg.defaultStopLossModeEnum,
                            cfg.defaultStopLossPips,
                            cfg.atrSlMultiplier,
                            cfg.defaultRiskRewardRatio,
                            activeBroker?.id,
                            overrideLotsArg,
                        )
                    },
                )
            }
        }

        // Docked Positions Panel
        item {
            SectionHeader(
                title = "Positions (${snapshot.openTrades.size}/${cfg.maxOpenPositions})",
                subtitle = "Tap any position to focus its SL/TP lines on chart",
                trailing = if (snapshot.openTrades.isNotEmpty()) {
                    {
                        OutlinedButton(
                            onClick = { onFlattenAll("FLATTEN_ALL") },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Close All", color = crimson)
                        }
                    }
                } else null,
            )
        }

        if (snapshot.openTrades.isEmpty()) {
            item {
                TerminalCard(contentPadding = 12.dp) {
                    Text(
                        "No open positions. Use SELL / BUY above with Auto Risk or 1–6000 manual lots.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(snapshot.openTrades, key = { it.id }) { trade ->
                val quote = snapshot.quotes[trade.symbol]
                val floating = if (quote != null) RiskEngine.calculateFloatingPnlUsd(trade, quote) else 0.0
                val displayPnl = if (RiskEngine.isBotTrade(trade) && activeBroker?.environmentEnum == TradingEnvironment.PAPER_DEMO) {
                    RiskEngine.clampSimulatedBotPnl(floating)
                } else {
                    floating
                }
                OpenPositionCard(
                    trade = trade,
                    floatingPnl = displayPnl,
                    currSymbol = currSymbol,
                    onFocusChart = { selectedSymbol = trade.symbol },
                    onMoveToBreakEven = { onMoveToBreakEven(trade) },
                    onClose = { onClosePosition(trade, "MANUAL_CLOSE") },
                )
            }
        }

        // Broker & Auto-Trading Control Card
        item {
            TerminalCard(contentPadding = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cfg.autoTradingEnabled) "Auto-Trading Armed" else "Auto-Trading Standby",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (cfg.autoTradingEnabled) emerald else cs.onSurface,
                        )
                        Text(
                            text = "${activeBroker?.displayName ?: "No Broker"} · ${snapshot.strategies.count { it.active }} bot(s) · Trend + $0.01 shield",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    if (activeBroker?.environmentEnum == TradingEnvironment.PAPER_DEMO) {
                        PaperModeBadge()
                    }
                    Spacer(Modifier.width(8.dp))
                    val canEnableAuto = !cfg.tradingHalted &&
                        minOf(activeBroker?.balance ?: 0.0, snapshot.liveEquityUsd) >= RiskEngine.MIN_DEPOSIT_TO_TRADE_USD
                    Switch(
                        checked = cfg.autoTradingEnabled,
                        enabled = canEnableAuto || cfg.autoTradingEnabled,
                        onCheckedChange = onToggleAutoTrading,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = cs.onPrimary,
                            checkedTrackColor = emerald,
                        ),
                        modifier = Modifier.testTag("auto_trading_switch"),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    snapshot.brokers.forEach { broker ->
                        FilterChip(
                            selected = broker.defaultBroker,
                            onClick = { onSelectBroker(broker) },
                            label = { Text(broker.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = cyan.copy(alpha = 0.2f),
                                selectedLabelColor = cyan,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onOpenBrokers,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("overview_manage_brokers_button"),
                    ) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Brokers")
                    }
                    Button(
                        onClick = onOpenRiskCalculator,
                        colors = ButtonDefaults.buttonColors(containerColor = cyan, contentColor = cs.onSecondary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_risk_calc_button"),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Risk Desk")
                    }
                    Button(
                        onClick = onEmergencyHalt,
                        enabled = !cfg.tradingHalted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = crimson.copy(alpha = 0.2f),
                            contentColor = crimson,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(48.dp).testTag("emergency_halt_button"),
                    ) {
                        Icon(Icons.Rounded.Dangerous, contentDescription = "Kill switch", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Session Equity Curve
        item {
            TerminalCard(contentPadding = 12.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Session Equity Curve", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
                    Text(
                        "Buffer ${TradeFormat.currency(snapshot.drawdown.remainingAllowanceUsd, currSymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = emerald,
                    )
                }
                Spacer(Modifier.height(6.dp))
                EquityCurveChart(points = snapshot.equityCurve, lineColor = pnlColor, modifier = Modifier.height(82.dp))
            }
        }

        // Market Watchlist
        item {
            SectionHeader(
                title = "Quotes (Simulated Feed)",
                subtitle = "Tap any row to load its chart",
            )
        }

        items(InstrumentCatalog.specs, key = { it.symbol }) { spec ->
            val quote = snapshot.quotes[spec.symbol]
            if (quote != null) {
                QuoteTickerRow(
                    quote = quote,
                    selected = selectedSymbol == spec.symbol,
                    onClick = { selectedSymbol = spec.symbol },
                )
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun ChartStyleChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) cs.primary.copy(alpha = 0.18f) else cs.surfaceVariant)
            .border(1.dp, if (selected) cs.primary else cs.outline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) cs.primary else cs.onSurfaceVariant)
    }
}

@Composable
private fun ChartToggleChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else cs.surfaceVariant)
            .border(1.dp, if (selected) accent else cs.outline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (selected) accent else cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun OpenPositionCard(
    trade: TradeRecord,
    floatingPnl: Double,
    currSymbol: String,
    onFocusChart: () -> Unit,
    onMoveToBreakEven: () -> Unit,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val crimson = cs.error
    val amber = cs.tertiary
    val accent = if (floatingPnl >= 0.0) emerald else crimson
    val isBot = RiskEngine.isBotTrade(trade)

    TerminalCard(
        contentPadding = 12.dp,
        borderColor = accent.copy(alpha = 0.4f),
        modifier = Modifier.clickable(onClick = onFocusChart),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = trade.direction,
                    color = if (trade.directionEnum == TradeDirection.BUY) emerald else crimson,
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            "${trade.symbol} · ${TradeFormat.lots(trade.lots)} lots",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = cs.onSurface,
                        )
                        if (isBot) {
                            StatusPill("$0.01 CAP", amber)
                        }
                    }
                    Text(
                        "Entry ${TradeFormat.price(trade.symbol, trade.entryPrice)} · SL ${TradeFormat.price(trade.symbol, trade.stopLossPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Text(
                TradeFormat.signedCurrency(floatingPnl, currSymbol),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onMoveToBreakEven,
                enabled = !trade.breakEvenTriggered,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (trade.breakEvenTriggered) "BE Locked" else "Break-Even")
            }
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = crimson.copy(alpha = 0.2f), contentColor = crimson),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Close")
            }
        }
    }
}

@Composable
private fun QuoteTickerRow(
    quote: MarketQuote,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val accent = if (quote.changePct >= 0.0) cs.primary else cs.error
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) cs.secondary.copy(alpha = 0.14f) else cs.surfaceVariant)
            .border(1.dp, if (selected) cs.secondary else cs.outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(quote.symbol, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = cs.onSurface)
            Text(
                "SPD ${TradeFormat.pips(quote.spreadPips)} · ATR ${TradeFormat.pips(quote.atrPips)}p",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        }
        MiniSparkline(points = quote.history, color = accent)
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                TradeFormat.price(quote.symbol, quote.bid),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = cs.onSurface,
            )
            Text(
                String.format("%+.2f%%", quote.changePct),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}
