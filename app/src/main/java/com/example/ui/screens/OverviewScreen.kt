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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dangerous
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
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
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated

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
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val activeBroker = snapshot.activeBroker
    val currSymbol = activeBroker?.currencyEnum?.symbol ?: "$"
    val cfg = snapshot.riskConfig
    val pnlColor = if (snapshot.floatingPnlUsd >= 0.0) SignalEmerald else SignalCrimson

    var selectedSymbol by remember { mutableStateOf("EURUSD") }
    var selectedTf by remember { mutableStateOf("15m") }
    var showEma by remember { mutableStateOf(true) }
    var quickRiskPct by remember { mutableDoubleStateOf(1.0) }

    val activeQuote = snapshot.quotes[selectedSymbol] ?: snapshot.quotes.values.firstOrNull()
    val tfScale = when (selectedTf) { "1m" -> 0; "5m" -> 1; "15m" -> 2; "1h" -> 3; else -> 4 }
    val chartCandles = remember(activeQuote, tfScale) {
        if (activeQuote != null) buildCandlesFromQuote(activeQuote, tfScale) else emptyList()
    }
    val tradesForSymbol = snapshot.openTrades.filter { it.symbol.equals(selectedSymbol, ignoreCase = true) }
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
                    borderColor = SignalAmber.copy(alpha = 0.7f),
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
                                color = SignalAmber,
                            )
                            Text(
                                text = "Trades will not start until your active broker has at least $10.00 deposited.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = onOpenBrokers,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Brokers", color = SignalAmber)
                        }
                    }
                }
            }
        }

        // TradeLocker Compact Account Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateCard)
                    .border(1.dp, if (cfg.tradingHalted) SignalCrimson.copy(alpha = 0.6f) else SlateBorder, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetricPair("Equity", TradeFormat.currency(snapshot.liveEquityUsd, currSymbol))
                MetricPair("Open P&L", TradeFormat.signedCurrency(snapshot.floatingPnlUsd, currSymbol), pnlColor)
                MetricPair(
                    "Daily DD",
                    "${TradeFormat.pct(snapshot.drawdown.drawdownPct)}/${TradeFormat.pct(cfg.maxDailyDrawdownPct)}",
                    if (snapshot.drawdown.usageRatio >= 0.7f) SignalAmber else SignalEmerald,
                )
                MetricPair("Margin", TradeFormat.currency(snapshot.usedMarginUsd, currSymbol))
            }
        }

        // TradingView Symbol + Timeframe Toolbar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InstrumentCatalog.specs.forEach { spec ->
                        val q = snapshot.quotes[spec.symbol]
                        val selected = selectedSymbol == spec.symbol
                        val chgColor = if ((q?.changePct ?: 0.0) >= 0.0) SignalEmerald else SignalCrimson
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) SignalCyan.copy(alpha = 0.2f) else SlateCard)
                                .border(1.dp, if (selected) SignalCyan else SlateBorder, RoundedCornerShape(8.dp))
                                .clickable { selectedSymbol = spec.symbol }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = spec.symbol,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("1m", "5m", "15m", "1h", "4h").forEach { tf ->
                            val selected = selectedTf == tf
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) SignalCyan else SlateCard)
                                    .clickable { selectedTf = tf }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = tf,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (showEma) SignalCyan.copy(alpha = 0.2f) else SlateCard)
                            .border(1.dp, if (showEma) SignalCyan else SlateBorder, RoundedCornerShape(6.dp))
                            .clickable { showEma = !showEma }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Icon(Icons.Rounded.ShowChart, contentDescription = null, tint = SignalCyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("EMA", style = MaterialTheme.typography.labelSmall, color = SignalCyan)
                    }
                }
            }
        }

        // Hero TradingView Candlestick Chart + TradeLocker Order Bar
        if (activeQuote != null) {
            item {
                TradingViewCandleChart(
                    quote = activeQuote,
                    candles = chartCandles,
                    openTradesForSymbol = tradesForSymbol,
                    timeframeLabel = selectedTf,
                    showEma = showEma,
                )
            }
            item {
                TradeLockerOrderBar(
                    quote = activeQuote,
                    riskPercent = quickRiskPct,
                    estimatedLots = quickPlan?.lots ?: 0.0,
                    allowed = quickPlan?.allowed == true,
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
                        )
                    },
                )
            }
        }

        // Docked Positions Panel
        item {
            SectionHeader(
                title = "Positions (${snapshot.openTrades.size}/${cfg.maxOpenPositions})",
                subtitle = "Tap any symbol in Watchlist to focus its SL/TP lines on chart",
                trailing = if (snapshot.openTrades.isNotEmpty()) {
                    {
                        OutlinedButton(
                            onClick = { onFlattenAll("FLATTEN_ALL") },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Close All", color = SignalCrimson)
                        }
                    }
                } else null,
            )
        }

        if (snapshot.openTrades.isEmpty()) {
            item {
                TerminalCard(contentPadding = 12.dp) {
                    Text(
                        "No open positions. Use SELL / BUY above to execute a risk-sized order with automatic SL & TP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(snapshot.openTrades, key = { it.id }) { trade ->
                val quote = snapshot.quotes[trade.symbol]
                val floating = if (quote != null) RiskEngine.calculateFloatingPnlUsd(trade, quote) else 0.0
                OpenPositionCard(
                    trade = trade,
                    floatingPnl = floating,
                    currSymbol = currSymbol,
                    onFocusChart = { selectedSymbol = trade.symbol },
                    onMoveToBreakEven = { onMoveToBreakEven(trade) },
                    onClose = { onClosePosition(trade, "MANUAL_CLOSE") },
                )
            }
        }

        // Broker & Auto-Trading Control Drawer Card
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
                            color = if (cfg.autoTradingEnabled) SignalEmerald else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${activeBroker?.displayName ?: "No Broker"} · ${snapshot.strategies.count { it.active }} active bot(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SignalEmerald,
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
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = Color.White,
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
                        colors = ButtonDefaults.buttonColors(containerColor = SignalCyan, contentColor = Color(0xFF03140D)),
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
                            containerColor = SignalCrimson.copy(alpha = 0.22f),
                            contentColor = SignalCrimson,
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
                    Text("Session Equity Curve", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Buffer ${TradeFormat.currency(snapshot.drawdown.remainingAllowanceUsd, currSymbol)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalEmerald,
                    )
                }
                Spacer(Modifier.height(6.dp))
                EquityCurveChart(points = snapshot.equityCurve, lineColor = pnlColor, modifier = Modifier.height(82.dp))
            }
        }

        // Market Watchlist
        item {
            SectionHeader(
                title = "Watchlist (Simulated Feed)",
                subtitle = "Tap any row to load its candlestick chart",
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
private fun OpenPositionCard(
    trade: TradeRecord,
    floatingPnl: Double,
    currSymbol: String,
    onFocusChart: () -> Unit,
    onMoveToBreakEven: () -> Unit,
    onClose: () -> Unit,
) {
    val accent = if (floatingPnl >= 0.0) SignalEmerald else SignalCrimson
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
                    color = if (trade.directionEnum == TradeDirection.BUY) SignalEmerald else SignalCrimson,
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "${trade.symbol} · ${TradeFormat.lots(trade.lots)} lots",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    )
                    Text(
                        "Entry ${TradeFormat.price(trade.symbol, trade.entryPrice)} · SL ${TradeFormat.price(trade.symbol, trade.stopLossPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson.copy(alpha = 0.22f), contentColor = SignalCrimson),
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
    val accent = if (quote.changePct >= 0.0) SignalEmerald else SignalCrimson
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SignalCyan.copy(alpha = 0.14f) else SlateCard)
            .border(1.dp, if (selected) SignalCyan else SlateBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(quote.symbol, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
            Text(
                "SPD ${TradeFormat.pips(quote.spreadPips)} · ATR ${TradeFormat.pips(quote.atrPips)}p",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            )
            Text(
                String.format("%+.2f%%", quote.changePct),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}
