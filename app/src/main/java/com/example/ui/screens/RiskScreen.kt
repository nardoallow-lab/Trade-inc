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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.InstrumentCatalog
import com.example.data.model.RiskEvent
import com.example.data.model.RiskEventSeverity
import com.example.data.model.StopLossMode
import com.example.data.model.TradeDirection
import com.example.data.model.TradingEnvironment
import com.example.domain.risk.RiskEngine
import com.example.ui.components.CircuitBreakerBanner
import com.example.ui.components.DrawdownGaugeArc
import com.example.ui.components.MetricPair
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated

@Composable
fun RiskScreen(
    snapshot: TradingSnapshot,
    onUpdateRiskConfig: (Map<String, Any>) -> Unit,
    onResetBreaker: () -> Unit,
    onSimulateBreach: () -> Unit,
    onExecuteSizedOrder: (
        symbol: String,
        direction: TradeDirection,
        riskPercent: Double,
        slMode: StopLossMode,
        fixedSlPips: Double,
        atrMultiplier: Double,
        riskRewardRatio: Double,
        brokerId: String?,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg = snapshot.riskConfig
    val activeBroker = snapshot.activeBroker
    val currSymbol = activeBroker?.currencyEnum?.symbol ?: "$"

    // Interactive Calculator State
    var selectedSymbol by remember { mutableStateOf("EURUSD") }
    var direction by remember { mutableStateOf(TradeDirection.BUY) }
    var calcRiskPct by remember { mutableDoubleStateOf(cfg.defaultRiskPerTradePct) }
    var calcSlMode by remember { mutableStateOf(cfg.defaultStopLossModeEnum) }
    var calcSlPips by remember { mutableDoubleStateOf(cfg.defaultStopLossPips) }
    var calcAtrMult by remember { mutableDoubleStateOf(cfg.atrSlMultiplier) }
    var calcRr by remember { mutableDoubleStateOf(cfg.defaultRiskRewardRatio) }

    // Editable Global Risk Rules State
    var maxDdPct by remember { mutableDoubleStateOf(cfg.maxDailyDrawdownPct) }
    var maxLossUsd by remember { mutableDoubleStateOf(cfg.maxDailyLossUsd) }
    var defaultRiskPct by remember { mutableDoubleStateOf(cfg.defaultRiskPerTradePct) }
    var maxOpenPos by remember { mutableIntStateOf(cfg.maxOpenPositions) }
    var maxConsecLosses by remember { mutableIntStateOf(cfg.maxConsecutiveLosses) }
    var maxSpreadPips by remember { mutableDoubleStateOf(cfg.maxSpreadPips) }
    var maxLot by remember { mutableDoubleStateOf(cfg.maxLotPerTrade) }
    var flattenOnHalt by remember { mutableStateOf(cfg.flattenOnHalt) }
    var breakEvenOn by remember { mutableStateOf(cfg.breakEvenEnabled) }
    var trailingOn by remember { mutableStateOf(cfg.trailingStopEnabled) }
    var showResetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(cfg.updatedAt) {
        maxDdPct = cfg.maxDailyDrawdownPct
        maxLossUsd = cfg.maxDailyLossUsd
        defaultRiskPct = cfg.defaultRiskPerTradePct
        maxOpenPos = cfg.maxOpenPositions
        maxConsecLosses = cfg.maxConsecutiveLosses
        maxSpreadPips = cfg.maxSpreadPips
        maxLot = cfg.maxLotPerTrade
        flattenOnHalt = cfg.flattenOnHalt
        breakEvenOn = cfg.breakEvenEnabled
        trailingOn = cfg.trailingStopEnabled
    }

    val quote = snapshot.quotes[selectedSymbol] ?: snapshot.quotes.values.firstOrNull()
    val plan = if (activeBroker != null && quote != null) {
        RiskEngine.calculatePositionPlan(
            broker = activeBroker,
            quote = quote,
            config = cfg,
            direction = direction,
            riskPercent = calcRiskPct,
            stopLossMode = calcSlMode,
            fixedSlPips = calcSlPips,
            atrMultiplier = calcAtrMult,
            riskRewardRatio = calcRr,
            openPositionsCount = snapshot.openTrades.size,
            usedMarginUsd = snapshot.usedMarginUsd,
        )
    } else null

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Daily Drawdown?") },
            text = {
                Text(
                    "This unlocks trading and sets today's new equity baseline to ${
                        TradeFormat.currency(snapshot.liveEquityUsd, currSymbol)
                    }. Confirm only after reviewing your risk limits.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetBreaker()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                ) {
                    Text("Reset & Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (cfg.tradingHalted) {
            item {
                CircuitBreakerBanner(
                    reason = cfg.haltReason,
                    onResetClicked = { showResetDialog = true },
                )
            }
        }

        // Daily Drawdown Gauge Card
        item {
            TerminalCard(
                borderColor = if (cfg.tradingHalted) SignalCrimson.copy(alpha = 0.6f) else SlateBorder,
            ) {
                SectionHeader(
                    title = "Daily Drawdown Circuit Breaker",
                    subtitle = "Auto-halts bots & blocks orders when limits breach",
                )
                DrawdownGaugeArc(drawdown = snapshot.drawdown)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricPair("Start Equity", TradeFormat.currency(snapshot.drawdown.startingDailyEquity, currSymbol))
                    MetricPair("Current", TradeFormat.currency(snapshot.drawdown.currentEquity, currSymbol))
                    MetricPair(
                        "Loss Buffer",
                        TradeFormat.currency(snapshot.drawdown.remainingAllowanceUsd, currSymbol),
                        valueColor = if (snapshot.drawdown.remainingAllowanceUsd > 0) SignalEmerald else SignalCrimson,
                    )
                    MetricPair(
                        "Streak",
                        "${cfg.consecutiveLossesCount}/${cfg.maxConsecutiveLosses}",
                        valueColor = if (cfg.consecutiveLossesCount >= cfg.maxConsecutiveLosses) SignalCrimson else SignalCyan,
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (activeBroker?.environmentEnum == TradingEnvironment.PAPER_DEMO) {
                        OutlinedButton(
                            onClick = onSimulateBreach,
                            enabled = !cfg.tradingHalted,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("simulate_drawdown_button"),
                        ) {
                            Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Test Auto-Halt")
                        }
                    }
                    Button(
                        onClick = { showResetDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlateElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("reset_baseline_button"),
                    ) {
                        Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Reset Baseline")
                    }
                }
            }
        }

        // Interactive Position Size & SL/TP Calculator
        item {
            TerminalCard(borderColor = SignalCyan.copy(alpha = 0.35f)) {
                SectionHeader(
                    title = "Auto Position Size & SL/TP",
                    subtitle = "Exact lot floor-rounded so risk never exceeds target",
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    InstrumentCatalog.specs.forEach { spec ->
                        FilterChip(
                            selected = selectedSymbol == spec.symbol,
                            onClick = { selectedSymbol = spec.symbol },
                            label = { Text(spec.symbol, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyan.copy(alpha = 0.2f),
                                selectedLabelColor = SignalCyan,
                            ),
                            modifier = Modifier.height(48.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    DirectionToggle(
                        label = "BUY (Long)",
                        selected = direction == TradeDirection.BUY,
                        activeColor = SignalEmerald,
                        onClick = { direction = TradeDirection.BUY },
                        modifier = Modifier.weight(1f).testTag("direction_buy_chip"),
                    )
                    DirectionToggle(
                        label = "SELL (Short)",
                        selected = direction == TradeDirection.SELL,
                        activeColor = SignalCrimson,
                        onClick = { direction = TradeDirection.SELL },
                        modifier = Modifier.weight(1f).testTag("direction_sell_chip"),
                    )
                }

                Spacer(Modifier.height(10.dp))

                LabeledSlider(
                    label = "Risk Per Trade",
                    valueText = TradeFormat.pct(calcRiskPct),
                    value = calcRiskPct.toFloat(),
                    valueRange = 0.25f..5.0f,
                    onValueChange = { calcRiskPct = RiskEngine.roundTo(it.toDouble(), 2) },
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = calcSlMode == StopLossMode.ATR_MULTIPLIER,
                        onClick = { calcSlMode = StopLossMode.ATR_MULTIPLIER },
                        label = { Text("ATR Volatility SL") },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                    FilterChip(
                        selected = calcSlMode == StopLossMode.FIXED_PIPS,
                        onClick = { calcSlMode = StopLossMode.FIXED_PIPS },
                        label = { Text("Fixed Pips SL") },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                }

                if (calcSlMode == StopLossMode.ATR_MULTIPLIER) {
                    LabeledSlider(
                        label = "ATR Multiplier (ATR ${TradeFormat.pips(quote?.atrPips ?: 12.0)}p)",
                        valueText = "${String.format("%.1f", calcAtrMult)}x",
                        value = calcAtrMult.toFloat(),
                        valueRange = 0.5f..4.0f,
                        onValueChange = { calcAtrMult = RiskEngine.roundTo(it.toDouble(), 1) },
                    )
                } else {
                    LabeledSlider(
                        label = "Stop-Loss Distance",
                        valueText = "${TradeFormat.pips(calcSlPips)} pips",
                        value = calcSlPips.toFloat(),
                        valueRange = 5f..120f,
                        onValueChange = { calcSlPips = RiskEngine.roundTo(it.toDouble(), 0) },
                    )
                }

                LabeledSlider(
                    label = "Risk : Reward Target",
                    valueText = "1 : ${String.format("%.1f", calcRr)}",
                    value = calcRr.toFloat(),
                    valueRange = 1.0f..5.0f,
                    onValueChange = { calcRr = RiskEngine.roundTo(it.toDouble(), 1) },
                )

                if (plan != null) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0C1219))
                            .border(
                                1.dp,
                                if (plan.allowed) SignalEmerald.copy(alpha = 0.4f) else SignalCrimson.copy(alpha = 0.5f),
                                RoundedCornerShape(14.dp),
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("CALCULATED LOT SIZE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${TradeFormat.lots(plan.lots)} lots",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = SignalCyan,
                                )
                            }
                            StatusPill(
                                text = if (plan.allowed) "RISK APPROVED" else "BLOCKED",
                                color = if (plan.allowed) SignalEmerald else SignalCrimson,
                                showDot = true,
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricPair("Entry", TradeFormat.price(plan.symbol, plan.entryPrice))
                            MetricPair("SL (${TradeFormat.pips(plan.stopLossPips)}p)", TradeFormat.price(plan.symbol, plan.stopLossPrice), SignalCrimson)
                            MetricPair("TP (${TradeFormat.pips(plan.takeProfitPips)}p)", TradeFormat.price(plan.symbol, plan.takeProfitPrice), SignalEmerald)
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricPair("Risk @ SL", TradeFormat.currency(plan.estimatedLossAtSlUsd, currSymbol), SignalCrimson)
                            MetricPair("Reward @ TP", TradeFormat.currency(plan.estimatedProfitAtTpUsd, currSymbol), SignalEmerald)
                            MetricPair("Margin Req.", TradeFormat.currency(plan.requiredMarginUsd, currSymbol))
                        }

                        if (!plan.blockReason.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SignalCrimson, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(plan.blockReason, style = MaterialTheme.typography.bodySmall, color = SignalCrimson)
                            }
                        }

                        plan.warnings.forEach { warn ->
                            Text("• $warn", style = MaterialTheme.typography.bodySmall, color = SignalAmber)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            onExecuteSizedOrder(
                                selectedSymbol,
                                direction,
                                calcRiskPct,
                                calcSlMode,
                                calcSlPips,
                                calcAtrMult,
                                calcRr,
                                activeBroker?.id,
                            )
                        },
                        enabled = plan.allowed,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (direction == TradeDirection.BUY) SignalEmerald else SignalCrimson,
                            contentColor = if (direction == TradeDirection.BUY) Color(0xFF04130D) else Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("execute_risk_order_button"),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (plan.allowed) {
                                "Place ${direction.name} ${TradeFormat.lots(plan.lots)} $selectedSymbol"
                            } else "Blocked by Risk Guard",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }

        // Editable Circuit Breaker & Guardrails Settings
        item {
            TerminalCard {
                SectionHeader(
                    title = "Global Risk Rules & Limits",
                    subtitle = "Applied automatically to all brokers & strategies",
                )
                Spacer(Modifier.height(10.dp))

                LabeledSlider(
                    label = "Max Daily Drawdown (%)",
                    valueText = TradeFormat.pct(maxDdPct),
                    value = maxDdPct.toFloat(),
                    valueRange = 0.5f..15.0f,
                    onValueChange = { maxDdPct = RiskEngine.roundTo(it.toDouble(), 1) },
                )
                LabeledSlider(
                    label = "Max Daily Loss Cap ($)",
                    valueText = TradeFormat.currency(maxLossUsd),
                    value = maxLossUsd.toFloat(),
                    valueRange = 100f..5000f,
                    onValueChange = { maxLossUsd = RiskEngine.roundTo(it.toDouble(), 0) },
                )
                LabeledSlider(
                    label = "Default Risk Per Trade (%)",
                    valueText = TradeFormat.pct(defaultRiskPct),
                    value = defaultRiskPct.toFloat(),
                    valueRange = 0.25f..5.0f,
                    onValueChange = { defaultRiskPct = RiskEngine.roundTo(it.toDouble(), 2) },
                )
                LabeledSlider(
                    label = "Max Open Positions",
                    valueText = "$maxOpenPos",
                    value = maxOpenPos.toFloat(),
                    valueRange = 1f..10f,
                    onValueChange = { maxOpenPos = it.toInt() },
                )
                LabeledSlider(
                    label = "Max Consecutive Losses",
                    valueText = "$maxConsecLosses losses",
                    value = maxConsecLosses.toFloat(),
                    valueRange = 1f..10f,
                    onValueChange = { maxConsecLosses = it.toInt() },
                )
                LabeledSlider(
                    label = "Max Spread Filter (pips)",
                    valueText = "${TradeFormat.pips(maxSpreadPips)}p",
                    value = maxSpreadPips.toFloat(),
                    valueRange = 0.5f..5.0f,
                    onValueChange = { maxSpreadPips = RiskEngine.roundTo(it.toDouble(), 1) },
                )
                LabeledSlider(
                    label = "Max Lot Per Trade",
                    valueText = "${TradeFormat.lots(maxLot)} lots",
                    value = maxLot.toFloat(),
                    valueRange = 0.1f..20.0f,
                    onValueChange = { maxLot = RiskEngine.roundTo(it.toDouble(), 1) },
                )

                RuleToggleRow("Auto-Flatten on Drawdown Halt", flattenOnHalt) { flattenOnHalt = it }
                RuleToggleRow("Auto Move SL to Break-Even (+1R)", breakEvenOn) { breakEvenOn = it }
                RuleToggleRow("Dynamic Trailing Stop", trailingOn) { trailingOn = it }

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        onUpdateRiskConfig(
                            mapOf(
                                "maxDailyDrawdownPct" to maxDdPct,
                                "maxDailyLossUsd" to maxLossUsd,
                                "defaultRiskPerTradePct" to defaultRiskPct,
                                "maxOpenPositions" to maxOpenPos,
                                "maxConsecutiveLosses" to maxConsecLosses,
                                "maxSpreadPips" to maxSpreadPips,
                                "maxLotPerTrade" to maxLot,
                                "flattenOnHalt" to flattenOnHalt,
                                "breakEvenEnabled" to breakEvenOn,
                                "trailingStopEnabled" to trailingOn,
                            ),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_risk_rules_button"),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Risk Rules", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        // Audit Log
        item {
            SectionHeader(
                title = "Risk Audit Log (${snapshot.riskEvents.size})",
                subtitle = "Immutable record of halts, order blocks & stop moves",
            )
        }

        if (snapshot.riskEvents.isEmpty()) {
            item {
                TerminalCard {
                    Text("No risk events recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(snapshot.riskEvents.take(15), key = { it.id }) { event ->
                RiskEventRow(event)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun DirectionToggle(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) activeColor.copy(alpha = 0.2f) else SlateElevated)
            .border(1.dp, if (selected) activeColor else SlateBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = SignalCyan,
                activeTrackColor = SignalCyan,
                inactiveTrackColor = SlateElevated,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RuleToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04130D),
                checkedTrackColor = SignalEmerald,
            ),
        )
    }
}

@Composable
private fun RiskEventRow(event: RiskEvent) {
    val color = when (event.severityEnum) {
        RiskEventSeverity.CRITICAL -> SignalCrimson
        RiskEventSeverity.WARNING -> SignalAmber
        RiskEventSeverity.INFO -> SignalCyan
    }
    TerminalCard(contentPadding = 12.dp, borderColor = color.copy(alpha = 0.28f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleSmall,
                color = color,
                modifier = Modifier.weight(1f),
            )
            StatusPill(text = event.eventTypeEnum.label, color = color)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = event.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
