package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import com.example.ui.components.MetricPair
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalCard
import com.example.ui.components.TradeFormat
import com.example.ui.state.TradingSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs

private enum class JournalFilter(val label: String) {
    ALL("All"),
    WINS("Wins"),
    LOSSES("Losses"),
}

@Composable
fun JournalScreen(
    snapshot: TradingSnapshot,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val crimson = cs.error

    var filter by remember { mutableStateOf(JournalFilter.ALL) }
    val currSymbol = snapshot.activeBroker?.currencyEnum?.symbol ?: "$"

    val closed = snapshot.closedTrades
    val filtered = remember(closed, filter) {
        when (filter) {
            JournalFilter.ALL -> closed
            JournalFilter.WINS -> closed.filter { it.pnlUsd >= 0.0 }
            JournalFilter.LOSSES -> closed.filter { it.pnlUsd < 0.0 }
        }
    }

    val totalNet = closed.sumOf { it.pnlUsd }
    val winsCount = closed.count { it.pnlUsd >= 0.0 }
    val winRate = if (closed.isEmpty()) 0.0 else (winsCount.toDouble() / closed.size) * 100.0
    val grossWin = closed.filter { it.pnlUsd > 0 }.sumOf { it.pnlUsd }
    val grossLoss = abs(closed.filter { it.pnlUsd < 0 }.sumOf { it.pnlUsd })
    val profitFactor = if (grossLoss > 0.0) grossWin / grossLoss else if (grossWin > 0.0) 9.99 else 0.0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TerminalCard {
                SectionHeader(
                    title = "Trade History",
                    subtitle = "Cloud-synced performance across all brokers",
                )
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricPair(
                        "Net P&L",
                        TradeFormat.signedCurrency(totalNet, currSymbol),
                        valueColor = if (totalNet >= 0) emerald else crimson,
                    )
                    MetricPair("Win Rate", TradeFormat.pct(winRate), valueColor = cyan)
                    MetricPair("Profit Factor", String.format("%.2f", profitFactor))
                    MetricPair("Trades", "${closed.size}")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JournalFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label) },
                        modifier = Modifier.height(48.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                TerminalCard {
                    Text("No closed trades matching this filter yet.", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Executed trades appear here automatically when TP/SL triggers, the $0.01 bot shield closes, or positions are closed manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { trade ->
                ClosedTradeCard(trade, currSymbol)
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ClosedTradeCard(trade: TradeRecord, currSymbol: String) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val crimson = cs.error
    val isWin = trade.pnlUsd >= 0.0
    val accent = if (isWin) emerald else crimson

    TerminalCard(borderColor = accent.copy(alpha = 0.25f)) {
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
                    Text(
                        "${trade.symbol} · ${TradeFormat.lots(trade.lots)} lots",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = cs.onSurface,
                    )
                    Text(
                        "${trade.brokerName} · ${trade.strategyName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    TradeFormat.signedCurrency(trade.pnlUsd, currSymbol),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = accent,
                )
                Text(
                    String.format("%+.2fR", trade.rMultiple),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent.copy(alpha = 0.85f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            MetricPair("Entry", TradeFormat.price(trade.symbol, trade.entryPrice))
            MetricPair("Exit", TradeFormat.price(trade.symbol, trade.exitPrice ?: trade.entryPrice))
            MetricPair("Risk", TradeFormat.currency(trade.riskAmountUsd, currSymbol))
            MetricPair("Close", trade.closeReason ?: "CLOSED")
        }
    }
}
