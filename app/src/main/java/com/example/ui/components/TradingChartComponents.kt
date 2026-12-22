package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.Obsidian
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateBorderSubtle
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class OhlcCandle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
)

/**
 * Derives realistic OHLC candlesticks from the rolling MarketQuote price history,
 * keeping the final candle anchored to the live bid price.
 */
fun buildCandlesFromQuote(quote: MarketQuote, timeframeScale: Int = 1): List<OhlcCandle> {
    val prices = quote.history
    if (prices.size < 2) {
        return listOf(OhlcCandle(quote.bid, quote.ask, quote.bid, quote.bid))
    }
    val spec = InstrumentCatalog.specFor(quote.symbol)
    val wickBase = spec.tickVolatility * (0.65 + timeframeScale * 0.18)
    val out = mutableListOf<OhlcCandle>()
    for (i in 1 until prices.size) {
        val open = prices[i - 1]
        val close = if (i == prices.lastIndex) quote.bid else prices[i]
        val seed = abs((open * 100000.0 + i * 37.0).toInt() % 100) / 100.0
        val high = max(open, close) + wickBase * (0.35 + seed * 0.85)
        val low = min(open, close) - wickBase * (0.35 + (1.0 - seed) * 0.85)
        out.add(OhlcCandle(open, high, low, close))
    }
    return out
}

@Composable
fun TradingViewCandleChart(
    quote: MarketQuote,
    candles: List<OhlcCandle>,
    openTradesForSymbol: List<TradeRecord>,
    timeframeLabel: String,
    showEma: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val spec = InstrumentCatalog.specFor(quote.symbol)
    val lastCandle = candles.lastOrNull()
    val isLastBull = lastCandle == null || lastCandle.close >= lastCandle.open
    val liveColor = if (isLastBull) SignalEmerald else SignalCrimson

    // Compute visible price range including open position Entry / SL / TP overlays
    val (minPrice, maxPrice) = remember(candles, openTradesForSymbol, quote.bid) {
        var lo = candles.minOfOrNull { it.low } ?: quote.bid
        var hi = candles.maxOfOrNull { it.high } ?: quote.ask
        openTradesForSymbol.forEach { t ->
            lo = min(lo, min(t.entryPrice, min(t.stopLossPrice, t.takeProfitPrice)))
            hi = max(hi, max(t.entryPrice, max(t.stopLossPrice, t.takeProfitPrice)))
        }
        val pad = ((hi - lo).coerceAtLeast(spec.pipSize * 8.0)) * 0.14
        (lo - pad) to (hi + pad)
    }

    val priceSpan = (maxPrice - minPrice).coerceAtLeast(spec.pipSize)
    val emaValues = remember(candles) { computeEmaSeries(candles.map { it.close }, 7) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Obsidian)
            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp)),
    ) {
        // TradingView OHLC readout bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SlateCard)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${quote.symbol} · $timeframeLabel",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (lastCandle != null) {
                    Text(
                        text = "O ${TradeFormat.price(quote.symbol, lastCandle.open)}  " +
                            "H ${TradeFormat.price(quote.symbol, lastCandle.high)}  " +
                            "L ${TradeFormat.price(quote.symbol, lastCandle.low)}  " +
                            "C ${TradeFormat.price(quote.symbol, lastCandle.close)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                        ),
                        color = liveColor,
                        maxLines = 1,
                    )
                }
            }
        }

        // Main Candlestick Plot + Right Price Axis
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(238.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 64.dp, top = 8.dp, bottom = 10.dp),
            ) {
                val w = size.width
                val h = size.height
                fun priceToY(p: Double): Float = (h - (((p - minPrice) / priceSpan).toFloat() * h)).coerceIn(0f, h)

                // Horizontal grid lines
                val gridRows = 4
                for (i in 0..gridRows) {
                    val y = h * (i.toFloat() / gridRows)
                    drawLine(
                        color = SlateBorderSubtle,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // Vertical grid lines
                val gridCols = 5
                for (i in 1 until gridCols) {
                    val x = w * (i.toFloat() / gridCols)
                    drawLine(
                        color = SlateBorderSubtle,
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                // Candlesticks
                val count = candles.size.coerceAtLeast(1)
                val step = w / count
                val bodyW = (step * 0.62f).coerceIn(3f, 16f)
                candles.forEachIndexed { idx, c ->
                    val cx = idx * step + step / 2f
                    val bull = c.close >= c.open
                    val color = if (bull) SignalEmerald else SignalCrimson
                    val wickTop = priceToY(c.high)
                    val wickBot = priceToY(c.low)
                    val bodyTop = priceToY(max(c.open, c.close))
                    val bodyBot = priceToY(min(c.open, c.close))

                    drawLine(
                        color = color,
                        start = Offset(cx, wickTop),
                        end = Offset(cx, wickBot),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                    drawRect(
                        color = color,
                        topLeft = Offset(cx - bodyW / 2f, bodyTop),
                        size = Size(bodyW, (bodyBot - bodyTop).coerceAtLeast(2.dp.toPx())),
                    )
                }

                // EMA overlay line
                if (showEma && emaValues.size > 1) {
                    val emaPath = Path()
                    emaValues.forEachIndexed { idx, v ->
                        val cx = idx * step + step / 2f
                        val cy = priceToY(v)
                        if (idx == 0) emaPath.moveTo(cx, cy) else emaPath.lineTo(cx, cy)
                    }
                    drawPath(
                        path = emaPath,
                        color = SignalCyan.copy(alpha = 0.85f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Open position Entry / SL / TP horizontal TradeLocker lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                openTradesForSymbol.forEach { t ->
                    drawLine(
                        color = SignalCyan,
                        start = Offset(0f, priceToY(t.entryPrice)),
                        end = Offset(w, priceToY(t.entryPrice)),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = dash,
                    )
                    drawLine(
                        color = SignalCrimson,
                        start = Offset(0f, priceToY(t.stopLossPrice)),
                        end = Offset(w, priceToY(t.stopLossPrice)),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                    drawLine(
                        color = SignalEmerald,
                        start = Offset(0f, priceToY(t.takeProfitPrice)),
                        end = Offset(w, priceToY(t.takeProfitPrice)),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                }

                // Live current price dashed line
                val liveY = priceToY(quote.bid)
                drawLine(
                    color = liveColor.copy(alpha = 0.9f),
                    start = Offset(0f, liveY),
                    end = Offset(w, liveY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                )
            }

            // Right-hand Price Scale Axis
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(62.dp)
                    .fillMaxSize()
                    .background(SlateCard.copy(alpha = 0.7f))
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                for (i in 0..4) {
                    val p = maxPrice - (priceSpan * (i / 4.0))
                    Text(
                        text = TradeFormat.price(quote.symbol, p),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 9.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            // Live Price Tag Badge overlaid on right scale
            val liveRatio = (1.0 - ((quote.bid - minPrice) / priceSpan)).toFloat().coerceIn(0.06f, 0.9f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (liveRatio * 204f).dp, end = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(liveColor)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text(
                    text = TradeFormat.price(quote.symbol, quote.bid),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                    ),
                    color = if (isLastBull) Color(0xFF03140D) else Color.White,
                )
            }

            // Subtle TradeLocker chart legend chips for active overlays
            if (openTradesForSymbol.isNotEmpty()) {
                val first = openTradesForSymbol.first()
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ChartOverlayTag("SL ${TradeFormat.price(first.symbol, first.stopLossPrice)}", SignalCrimson)
                    ChartOverlayTag("TP ${TradeFormat.price(first.symbol, first.takeProfitPrice)}", SignalEmerald)
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SlateCard.copy(alpha = 0.85f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = if (showEma) "EMA 7 · ATR ${TradeFormat.pips(quote.atrPips)}p" else "ATR ${TradeFormat.pips(quote.atrPips)}p",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = SignalCyan,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartOverlayTag(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.22f))
            .border(1.dp, color.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
            ),
            color = Color.White,
        )
    }
}

/**
 * TradeLocker-style one-tap SELL (Bid) / Spread / BUY (Ask) execution bar
 * wired directly into the RiskEngine for automatic lot sizing, SL, and TP.
 */
@Composable
fun TradeLockerOrderBar(
    quote: MarketQuote,
    riskPercent: Double,
    estimatedLots: Double,
    allowed: Boolean,
    onSelectRiskPercent: (Double) -> Unit,
    onOrderClick: (TradeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlateCard)
            .border(1.dp, SlateBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "RISK",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf(0.5, 1.0, 2.0).forEach { pct ->
                    val selected = abs(riskPercent - pct) < 0.05
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) SignalCyan.copy(alpha = 0.22f) else SlateElevated)
                            .border(1.dp, if (selected) SignalCyan else SlateBorder, RoundedCornerShape(6.dp))
                            .clickable { onSelectRiskPercent(pct) }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "${pct}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Text(
                text = "AUTO ${TradeFormat.lots(estimatedLots)} LOTS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (allowed) SignalAmber else SignalCrimson,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // SELL (Bid) Button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (allowed) SignalCrimson else SlateElevated)
                    .clickable(enabled = allowed) { onOrderClick(TradeDirection.SELL) }
                    .testTag("chart_sell_button"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "SELL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White.copy(alpha = 0.85f),
                )
                Text(
                    text = TradeFormat.price(quote.symbol, quote.bid),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Color.White,
                )
            }

            // Live Spread Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Obsidian)
                    .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "SPD",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = TradeFormat.pips(quote.spreadPips),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // BUY (Ask) Button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (allowed) SignalEmerald else SlateElevated)
                    .clickable(enabled = allowed) { onOrderClick(TradeDirection.BUY) }
                    .testTag("chart_buy_button"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "BUY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (allowed) Color(0xFF03140D).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.6f),
                )
                Text(
                    text = TradeFormat.price(quote.symbol, quote.ask),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (allowed) Color(0xFF03140D) else Color.White.copy(alpha = 0.7f),
                )
            }
        }
    }
}

private fun computeEmaSeries(values: List<Double>, period: Int): List<Double> {
    if (values.isEmpty()) return emptyList()
    val k = 2.0 / (period + 1.0)
    var acc = values.first()
    return values.mapIndexed { idx, v ->
        if (idx == 0) acc else {
            acc = v * k + acc * (1.0 - k)
            acc
        }
    }
}
