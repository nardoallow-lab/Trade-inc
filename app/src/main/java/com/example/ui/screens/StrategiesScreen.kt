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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.example.domain.strategy.FamousTraderBot
import com.example.domain.strategy.FamousTraderCatalog
import com.example.domain.strategy.PrecisionMode
import com.example.domain.strategy.StrategyEvaluator
import com.example.domain.strategy.TraderCategory
import com.example.domain.strategy.TrendDirection
import com.example.ui.components.MetricPair
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily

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
    onDeployLegendBot: (FamousTraderBot) -> Unit = {},
    onDeployStarterPack: () -> Unit = {},
    precisionMode: PrecisionMode = PrecisionMode.PINPOINT,
    onSetPrecisionMode: (PrecisionMode) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary
    val crimson = cs.error

    var showCreateSheet by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(TraderCategory.ALL) }
    var inspectedSymbol by remember { mutableStateOf("EURUSD") }

    val filteredLegends = remember(selectedCategory) {
        if (selectedCategory == TraderCategory.ALL) {
            FamousTraderCatalog.bots
        } else {
            FamousTraderCatalog.bots.filter { it.category == selectedCategory }
        }
    }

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
                subtitle = "Reads live trend before trading · 0.01 micro-lot & $0.01 cap",
                trailing = {
                    Button(
                        onClick = { showCreateSheet = true },
                        enabled = snapshot.brokers.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = cs.onPrimary),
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

        // 6-Pillar Pinpoint Judgment & Strict $0.01 Bot Loss Shield Card
        item {
            val inspectedQuote = snapshot.quotes[inspectedSymbol]
            val inspectedJudgment = if (inspectedQuote != null) {
                StrategyEvaluator.judgeMarket(
                    quote = inspectedQuote,
                    maxSpreadPips = snapshot.riskConfig.maxSpreadPips,
                    minScorePct = precisionMode.minScore,
                )
            } else null

            TerminalCard(borderColor = cyan.copy(alpha = 0.55f), contentPadding = 12.dp) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = emerald, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Pinpoint Judgment & $0.01 Loss Shield",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurface,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    StatusPill("6-PILLAR CONFLUENCE", cyan, showDot = true)
                    StatusPill("SMART EXIT", emerald)
                    StatusPill("0.01 LOT / -$0.01 CAP", amber)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Before any bot buys or sells, it scores 6 confirmations (EMA Stack, Slope, HH/HL Structure, Bar Conviction, RSI Zone, Vol/Spread), blocks overextended chases, and exits early on opposite reversals (TREND_FLIP). Filtering sharpens timing and cuts false entries, though no algorithm can guarantee 100% accuracy in live markets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Judgment Precision Gate",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrecisionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = precisionMode == mode,
                            onClick = { onSetPrecisionMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.height(48.dp).testTag("precision_mode_${mode.name.lowercase()}"),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    InstrumentCatalog.specs.forEach { spec ->
                        val q = snapshot.quotes[spec.symbol]
                        if (q != null) {
                            val j = StrategyEvaluator.judgeMarket(q, snapshot.riskConfig.maxSpreadPips, precisionMode.minScore)
                            val jColor = when {
                                j.qualified && j.verdictLabel == "BUY" -> emerald
                                j.qualified && j.verdictLabel == "SELL" -> crimson
                                else -> cs.onSurfaceVariant
                            }
                            FilterChip(
                                selected = inspectedSymbol == spec.symbol,
                                onClick = { inspectedSymbol = spec.symbol },
                                label = {
                                    Text(
                                        "${spec.symbol} ${j.verdictLabel} ${j.scorePct}%",
                                        color = jColor,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                }

                if (inspectedJudgment != null && inspectedJudgment.factors.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.background)
                            .border(1.dp, cs.outline, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "$inspectedSymbol Verdict: ${inspectedJudgment.verdictLabel} (${inspectedJudgment.scorePct}%/${precisionMode.minScore}%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                color = if (inspectedJudgment.qualified) emerald else amber,
                            )
                        }
                        inspectedJudgment.blockReason?.let { reason ->
                            Text(
                                "Gate: $reason",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        inspectedJudgment.factors.forEach { f ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "${if (f.passed) "✓" else "○"} ${f.name} (${f.detail})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (f.passed) cs.onSurface else cs.onSurfaceVariant,
                                )
                                Text(
                                    "${f.score}/${f.maxScore}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (f.passed) emerald else amber,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (snapshot.strategies.isEmpty()) {
            item {
                TerminalCard {
                    Text("No active bots yet", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Deploy any legend from the Famous Traders Bot Library below or tap New Bot.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(snapshot.strategies, key = { it.id }) { strat ->
                val quote = snapshot.quotes[strat.symbol]
                val liveJudge = if (quote != null) {
                    StrategyEvaluator.judgeMarket(quote, snapshot.riskConfig.maxSpreadPips, precisionMode.minScore)
                } else null
                StrategyCard(
                    strategy = strat,
                    liveTrendLabel = liveJudge?.let { "${it.verdictLabel} ${it.scorePct}%" } ?: "SYNCING",
                    liveTrendDirection = when {
                        liveJudge?.qualified == true && liveJudge.verdictLabel == "BUY" -> TrendDirection.BULLISH
                        liveJudge?.qualified == true && liveJudge.verdictLabel == "SELL" -> TrendDirection.BEARISH
                        else -> TrendDirection.SIDEWAYS
                    },
                    onToggleActive = { onToggleActive(strat) },
                    onDelete = { onDelete(strat) },
                )
            }
        }

        // Famous Traders Bot Library
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Famous Traders Bots (${FamousTraderCatalog.bots.size})",
                subtitle = "Researched systematic rules guarded by trend & -$0.01 cap",
                trailing = {
                    OutlinedButton(
                        onClick = onDeployStarterPack,
                        enabled = snapshot.brokers.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp).testTag("deploy_starter_pack_button"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = cyan)
                        Spacer(Modifier.width(4.dp))
                        Text("Top 5 Pack")
                    }
                },
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TraderCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.height(48.dp).testTag("legend_cat_${cat.name.lowercase()}"),
                    )
                }
            }
        }

        items(filteredLegends, key = { "legend_${it.id}" }) { preset ->
            val deployed = snapshot.strategies.any {
                it.name.equals(preset.botName, ignoreCase = true)
            }
            FamousTraderCard(
                preset = preset,
                deployed = deployed,
                enabled = snapshot.brokers.isNotEmpty(),
                onDeploy = { onDeployLegendBot(preset) },
            )
        }

        item {
            TerminalCard(borderColor = cs.outline, contentPadding = 12.dp) {
                Text(
                    text = "Long-Term Fundamental Legends (Reference)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "These investors use multi-year fundamentals or cross-asset macro allocation rather than short-term FX chart bots:",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FamousTraderCatalog.fundamentalNotes.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        StatusPill(item.style, cyan)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.traderName, style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                            Text(item.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun FamousTraderCard(
    preset: FamousTraderBot,
    deployed: Boolean,
    enabled: Boolean,
    onDeploy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary

    TerminalCard(
        borderColor = if (deployed) emerald.copy(alpha = 0.45f) else cs.outline,
        contentPadding = 12.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    StatusPill(preset.category.label.uppercase(), cyan)
                    StatusPill(preset.defaultSymbol, emerald)
                    StatusPill(preset.defaultTimeframe.label, amber)
                    StatusPill("1:${String.format("%.1f", preset.riskRewardRatio)}", cs.onSurfaceVariant)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${preset.traderName} · ${preset.era}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                )
                Text(
                    text = "${preset.botName} — ${preset.nickname}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = cyan,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (deployed) {
                StatusPill("DEPLOYED", emerald, showDot = true)
            } else {
                Button(
                    onClick = onDeploy,
                    enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = cs.onPrimary),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp).testTag("deploy_legend_${preset.id}"),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Deploy")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = preset.ruleSummary,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "\"${preset.corePrinciple}\"",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun StrategyCard(
    strategy: TradingStrategy,
    liveTrendLabel: String,
    liveTrendDirection: TrendDirection,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary
    val crimson = cs.error
    val trendColor = when (liveTrendDirection) {
        TrendDirection.BULLISH -> emerald
        TrendDirection.BEARISH -> crimson
        TrendDirection.SIDEWAYS -> cs.onSurfaceVariant
    }

    TerminalCard(
        borderColor = if (strategy.active) emerald.copy(alpha = 0.4f) else cs.outline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    StatusPill(strategy.symbol, cyan)
                    StatusPill(liveTrendLabel, trendColor, showDot = liveTrendDirection != TrendDirection.SIDEWAYS)
                    StatusPill(
                        if (strategy.active) "ARMED" else "PAUSED",
                        if (strategy.active) emerald else cs.onSurfaceVariant,
                        showDot = strategy.active,
                    )
                    StatusPill("-$0.01 CAP", amber)
                }
                Spacer(Modifier.height(6.dp))
                Text(strategy.name, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(
                    "${strategy.strategyTypeEnum.label} · ${strategy.timeframeEnum.label} · ${strategy.brokerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            Switch(
                checked = strategy.active,
                onCheckedChange = { onToggleActive() },
                colors = SwitchDefaults.colors(checkedThumbColor = cs.onPrimary, checkedTrackColor = emerald),
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPair("Bot Lot", "0.01 fixed")
            MetricPair("Loss Cap", "$0.01 max", amber)
            MetricPair("R : R", "1:${String.format("%.1f", strategy.riskRewardRatio)}")
            MetricPair(
                "Net P&L",
                TradeFormat.signedCurrency(strategy.totalPnlUsd),
                valueColor = if (strategy.totalPnlUsd >= 0) emerald else crimson,
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(cs.background)
                .border(1.dp, cs.outline, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = strategy.lastSignal,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = cs.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete strategy", tint = crimson, modifier = Modifier.size(18.dp))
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
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("GBPUSD Trend Guard") }
    var selectedBroker by remember { mutableStateOf(defaultBroker) }
    var symbol by remember { mutableStateOf("GBPUSD") }
    var type by remember { mutableStateOf(StrategyType.EMA_CROSSOVER) }
    var timeframe by remember { mutableStateOf(Timeframe.M15) }
    var riskPct by remember { mutableDoubleStateOf(0.5) }
    var slMode by remember { mutableStateOf(StopLossMode.ATR_MULTIPLIER) }
    var slValue by remember { mutableDoubleStateOf(1.5) }
    var rr by remember { mutableDoubleStateOf(2.0) }
    var trailingEnabled by remember { mutableStateOf(true) }
    var breakEvenEnabled by remember { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Create Trend-Guarded Bot", style = MaterialTheme.typography.headlineMedium, color = cs.onSurface)
            Text(
                "Locked to 0.01 micro-lots with strict -$0.01 demo loss shield and mandatory trend check.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.tertiary,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Strategy Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("strategy_name_input"),
            )

            Text("Execution Broker", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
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

            Text("Instrument", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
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

            Text("Signal Engine (${StrategyType.entries.size} engines)", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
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

            Text("Timeframe", style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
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
                Text("Risk : Reward", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Text("1:${String.format("%.1f", rr)}", style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
            }
            Slider(
                value = rr.toFloat(),
                onValueChange = { rr = RiskEngine.roundTo(it.toDouble(), 1) },
                valueRange = 1.5f..5.0f,
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Auto Break-Even (+1R)", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                Switch(checked = breakEvenEnabled, onCheckedChange = { breakEvenEnabled = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Trailing Stop", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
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
                colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_strategy_button"),
            ) {
                Text("Deploy Trend-Guarded Bot", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
