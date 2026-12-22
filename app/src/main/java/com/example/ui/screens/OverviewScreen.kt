package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.InkOnSignal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MonoLarge
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder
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
    modifier: Modifier = Modifier,
) {
    val activeBroker = snapshot.activeBroker
    val currSymbol = activeBroker?.currencyEnum?.symbol ?: "$"
    val cfg = snapshot.riskConfig
    val pnlColor = if (snapshot.floatingPnlUsd >= 0.0) SignalEmerald else SignalCrimson

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (cfg.tradingHalted) {
            item {
                CircuitBreakerBanner(
                    reason = cfg.haltReason,
                    onResetClicked = onResetBreaker,
                )
            }
        }

        // Hero Equity & Execution Card
        item {
            TerminalCard(
                borderColor = if (cfg.tradingHalted) SignalCrimson.copy(alpha = 0.55f) else SignalEmerald.copy(alpha = 0.28f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "LIVE EQUITY · ${activeBroker?.displayName ?: "No Broker"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = TradeFormat.currency(snapshot.liveEquityUsd, currSymbol),
                            style = MonoLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (activeBroker?.environmentEnum == TradingEnvironment.PAPER_DEMO) {
                        PaperModeBadge()
                    } else {
                        StatusPill("LIVE API", SignalEmerald, showDot = true)
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = "Open P&L ${TradeFormat.signedCurrency(snapshot.floatingPnlUsd, currSymbol)}",
                        color = pnlColor,
                    )
                    StatusPill(
                        text = "DD ${TradeFormat.pct(snapshot.drawdown.drawdownPct)} / ${TradeFormat.pct(cfg.maxDailyDrawdownPct)}",
                        color = if (snapshot.drawdown.usageRatio >= 0.7f) SignalAmber else SignalCyan,
                    )
                }

                Spacer(Modifier.height(10.dp))
                EquityCurveChart(points = snapshot.equityCurve, lineColor = pnlColor)
                Spacer(Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricPair("Balance", TradeFormat.currency(activeBroker?.balance ?: 0.0, currSymbol))
                    MetricPair("Used Margin", TradeFormat.currency(snapshot.usedMarginUsd, currSymbol))
                    MetricPair("Daily Buffer", TradeFormat.currency(snapshot.drawdown.remainingAllowanceUsd, currSymbol), SignalEmerald)
                    MetricPair("Leverage", "1:${activeBroker?.leverage ?: 500}")
                }
            }
        }

        // Broker Switcher Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Active Broker Desk",
                    subtitle = "Tap any configured broker to switch execution venue",
                    trailing = {
                        OutlinedButton(
                            onClick = onOpenBrokers,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("overview_manage_brokers_button"),
                        ) {
                            Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Brokers")
                        }
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    snapshot.brokers.forEach { broker ->
                        FilterChip(
                            selected = broker.defaultBroker,
                            onClick = { onSelectBroker(broker) },
                            label = { Text(broker.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }
            }
        }

        // Auto-Trading Master Control + Quick Actions
        item {
            TerminalCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (cfg.autoTradingEnabled) "Auto-Trading Armed" else "Auto-Trading Standby",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (cfg.autoTradingEnabled) SignalEmerald else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${snapshot.strategies.count { it.active }} active bot(s) guarded by ${TradeFormat.pct(cfg.maxDailyDrawdownPct)} daily limit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = cfg.autoTradingEnabled,
                        enabled = !cfg.tradingHalted,
                        onCheckedChange = onToggleAutoTrading,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = InkOnSignal,
                            checkedTrackColor = SignalEmerald,
                        ),
                        modifier = Modifier.testTag("auto_trading_switch"),
                    )
                }

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onOpenRiskCalculator,
                        colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = InkOnSignal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("open_risk_calc_button"),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Size & Trade")
                    }
                    Button(
                        onClick = onEmergencyHalt,
                        enabled = !cfg.tradingHalted,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCrimson.copy(alpha = 0.18f),
                            contentColor = SignalCrimson,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("emergency_halt_button"),
                    ) {
                        Icon(Icons.Rounded.Dangerous, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Kill Switch")
                    }
                }
            }
        }

        // Open Positions
        item {
            SectionHeader(
                title = "Open Positions (${snapshot.openTrades.size}/${cfg.maxOpenPositions})",
                subtitle = "Automatic SL, TP & +1R Break-Even monitoring",
                trailing = if (snapshot.openTrades.isNotEmpty()) {
                    {
                        OutlinedButton(
                            onClick = { onFlattenAll("FLATTEN_ALL") },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text("Flatten All", color = SignalCrimson)
                        }
                    }
                } else null,
            )
        }

        if (snapshot.openTrades.isEmpty()) {
            item {
                TerminalCard {
                    Text("No open positions right now.", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Use Size & Trade to place a risk-calculated order, or arm a bot in the Bots tab.",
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
                    onMoveToBreakEven = { onMoveToBreakEven(trade) },
                    onClose = { onClosePosition(trade, "MANUAL_CLOSE") },
                )
            }
        }

        // Live Simulated Market Watch
        item {
            SectionHeader(
                title = "Market Watch (Simulated Feed)",
                subtitle = "Live ticking quotes with spread & ATR volatility",
            )
        }

        items(InstrumentCatalog.specs, key = { it.symbol }) { spec ->
            val quote = snapshot.quotes[spec.symbol]
            if (quote != null) {
                QuoteTickerRow(quote = quote)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun OpenPositionCard(
    trade: TradeRecord,
    floatingPnl: Double,
    currSymbol: String,
    onMoveToBreakEven: () -> Unit,
    onClose: () -> Unit,
) {
    val accent = if (floatingPnl >= 0.0) SignalEmerald else SignalCrimson
    TerminalCard(borderColor = accent.copy(alpha = 0.35f)) {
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
                        "${trade.brokerName} · ${trade.strategyName}",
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
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPair("Entry", TradeFormat.price(trade.symbol, trade.entryPrice))
            MetricPair("Stop Loss", TradeFormat.price(trade.symbol, trade.stopLossPrice), SignalCrimson)
            MetricPair("Take Profit", TradeFormat.price(trade.symbol, trade.takeProfitPrice), SignalEmerald)
            MetricPair("Risk", TradeFormat.currency(trade.riskAmountUsd, currSymbol))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onMoveToBreakEven,
                enabled = !trade.breakEvenTriggered,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (trade.breakEvenTriggered) "BE Locked" else "Move to BE")
            }
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = SignalCrimson.copy(alpha = 0.2f), contentColor = SignalCrimson),
                shape = RoundedCornerShape(10.dp),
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
private fun QuoteTickerRow(quote: MarketQuote) {
    val accent = if (quote.changePct >= 0.0) SignalEmerald else SignalCrimson
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SlateElevated.copy(alpha = 0.55f))
            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(quote.symbol, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
            Text(
                "Spread ${TradeFormat.pips(quote.spreadPips)}p · ATR ${TradeFormat.pips(quote.atrPips)}p",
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
