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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.StopLossMode
import com.example.data.model.StrategyType
import com.example.data.model.Timeframe
import com.example.data.model.TradingStrategy
import com.example.domain.risk.RiskEngine
import com.example.ui.components.MetricPair
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder

@Composable
fun StrategiesScreen(
    snapshot: TradingSnapshot,
    onToggleActive: (TradingStrategy) -> Unit,
    onDelete: (TradingStrategy) -> Unit,
    onCreateStrategy: (
        name: String,
        broker: BrokerAccount,
        symbol: String,
        type: StrategyType,
        timeframe: Timeframe,
        riskPerTradePct: Double,
        slMode: StopLossMode,
        slValue: Double,
        rrRatio: Double,
        trailingEnabled: Boolean,
        trailingPips: Double,
        breakEvenEnabled: Boolean,
        fastParam: Int,
        slowParam: Int,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateSheet by remember { mutableStateOf(false) }

    if (showCreateSheet && snapshot.brokers.isNotEmpty()) {
        CreateStrategySheet(
            brokers = snapshot.brokers,
            defaultBroker = snapshot.activeBroker ?: snapshot.brokers.first(),
            onDismiss = { showCreateSheet = false },
            onSave = { name, broker, sym, type, tf, risk, slMode, slVal, rr, trail, trailPips, be, fast, slow ->
                onCreateStrategy(name, broker, sym, type, tf, risk, slMode, slVal, rr, trail, trailPips, be, fast, slow)
                showCreateSheet = false
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeader(
                title = "Automated Bots (${snapshot.strategies.size})",
                subtitle = "Every signal is sized & filtered by the Risk Engine",
                trailing = {
                    Button(
                        onClick = { showCreateSheet = true },
                        enabled = snapshot.brokers.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("create_strategy_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Bot")
                    }
                },
            )
        }

        if (snapshot.strategies.isEmpty()) {
            item {
                TerminalCard {
                    Text("No strategies yet", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Tap New Bot to automate EMA Cross, RSI Reversion, Donchian Breakout, or MACD Momentum on any broker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(snapshot.strategies, key = { it.id }) { strat ->
                StrategyCard(
                    strategy = strat,
                    onToggleActive = { onToggleActive(strat) },
                    onDelete = { onDelete(strat) },
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StrategyCard(
    strategy: TradingStrategy,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    TerminalCard(
        borderColor = if (strategy.active) SignalEmerald.copy(alpha = 0.35f) else SlateBorder,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(strategy.symbol, SignalCyan)
                    StatusPill(strategy.timeframeEnum.label, MaterialTheme.colorScheme.onSurfaceVariant)
                    StatusPill(
                        if (strategy.active) "ARMED" else "PAUSED",
                        if (strategy.active) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        showDot = strategy.active,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(strategy.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "${strategy.strategyTypeEnum.label} · ${strategy.brokerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = strategy.active,
                onCheckedChange = { onToggleActive() },
                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF04130D), checkedTrackColor = SignalEmerald),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPair("Risk / Trade", TradeFormat.pct(strategy.riskPerTradePct))
            MetricPair(
                "Stop Loss",
                if (strategy.stopLossModeEnum == StopLossMode.ATR_MULTIPLIER) "${strategy.stopLossValue}x ATR"
                else "${TradeFormat.pips(strategy.stopLossValue)}p",
            )
            MetricPair("R : R", "1:${String.format("%.1f", strategy.riskRewardRatio)}")
            MetricPair(
                "Net P&L",
                TradeFormat.signedCurrency(strategy.totalPnlUsd),
                valueColor = if (strategy.totalPnlUsd >= 0) SignalEmerald else SignalCrimson,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0C1219))
                .border(1.dp, SlateBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = strategy.lastSignal,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete strategy", tint = SignalCrimson, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateStrategySheet(
    brokers: List<BrokerAccount>,
    defaultBroker: BrokerAccount,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        broker: BrokerAccount,
        symbol: String,
        type: StrategyType,
        timeframe: Timeframe,
        riskPerTradePct: Double,
        slMode: StopLossMode,
        slValue: Double,
        rrRatio: Double,
        trailingEnabled: Boolean,
        trailingPips: Double,
        breakEvenEnabled: Boolean,
        fastParam: Int,
        slowParam: Int,
    ) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("GBPUSD Momentum Guard") }
    var selectedBroker by remember { mutableStateOf(defaultBroker) }
    var symbol by remember { mutableStateOf("GBPUSD") }
    var type by remember { mutableStateOf(StrategyType.EMA_CROSSOVER) }
    var timeframe by remember { mutableStateOf(Timeframe.M15) }
    var riskPct by remember { mutableDoubleStateOf(1.0) }
    var slMode by remember { mutableStateOf(StopLossMode.ATR_MULTIPLIER) }
    var slValue by remember { mutableDoubleStateOf(1.5) }
    var rr by remember { mutableDoubleStateOf(2.0) }
    var trailingEnabled by remember { mutableStateOf(true) }
    var breakEvenEnabled by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Create Automated Bot", style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Strategy Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("strategy_name_input"),
            )

            Text("Execution Broker", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                brokers.forEach { b ->
                    FilterChip(
                        selected = selectedBroker.id == b.id,
                        onClick = { selectedBroker = b },
                        label = { Text(b.displayName) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Text("Instrument", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InstrumentCatalog.specs.forEach { s ->
                    FilterChip(
                        selected = symbol == s.symbol,
                        onClick = { symbol = s.symbol },
                        label = { Text(s.symbol) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Text("Signal Engine", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StrategyType.entries.forEach { st ->
                    FilterChip(
                        selected = type == st,
                        onClick = { type = st },
                        label = { Text(st.label) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }

            Text("Timeframe", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Timeframe.entries.forEach { tf ->
                    FilterChip(
                        selected = timeframe == tf,
                        onClick = { timeframe = tf },
                        label = { Text(tf.label) },
                        modifier = Modifier.weight(1f).height(48.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Risk Per Trade", style = MaterialTheme.typography.bodySmall)
                Text(TradeFormat.pct(riskPct), style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = riskPct.toFloat(),
                onValueChange = { riskPct = RiskEngine.roundTo(it.toDouble(), 2) },
                valueRange = 0.25f..3.0f,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = slMode == StopLossMode.ATR_MULTIPLIER,
                    onClick = { slMode = StopLossMode.ATR_MULTIPLIER; slValue = 1.5 },
                    label = { Text("ATR Stop") },
                    modifier = Modifier.weight(1f).height(48.dp),
                )
                FilterChip(
                    selected = slMode == StopLossMode.FIXED_PIPS,
                    onClick = { slMode = StopLossMode.FIXED_PIPS; slValue = 18.0 },
                    label = { Text("Fixed Pips") },
                    modifier = Modifier.weight(1f).height(48.dp),
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Risk : Reward", style = MaterialTheme.typography.bodySmall)
                Text("1:${String.format("%.1f", rr)}", style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = rr.toFloat(),
                onValueChange = { rr = RiskEngine.roundTo(it.toDouble(), 1) },
                valueRange = 1.0f..4.0f,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto Break-Even (+1R)", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = breakEvenEnabled, onCheckedChange = { breakEvenEnabled = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Trailing Stop", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = trailingEnabled, onCheckedChange = { trailingEnabled = it })
            }

            Button(
                onClick = {
                    onSave(
                        name.trim().ifBlank { "$symbol ${type.label}" },
                        selectedBroker,
                        symbol,
                        type,
                        timeframe,
                        riskPct,
                        slMode,
                        slValue,
                        rr,
                        trailingEnabled,
                        12.0,
                        breakEvenEnabled,
                        9,
                        21,
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SignalEmerald, contentColor = Color(0xFF04130D)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_strategy_button"),
            ) {
                Text("Deploy Strategy Bot", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
