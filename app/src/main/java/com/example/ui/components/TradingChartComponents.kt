package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.InstrumentCatalog
import com.example.data.model.MarketQuote
import com.example.data.model.TradeDirection
import com.example.data.model.TradeRecord
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ChartStyle(val label: String) {
    CANDLES("Candles"),
    BARS("Bars"),
    LINE("Line"),
}

data class OhlcCandle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
)

/**
 * Derives realistic OHLC candlesticks and synthetic tick volume from rolling MarketQuote history,
 * keeping the final candle anchored to the live bid price.
 */
fun buildCandlesFromQuote(quote: MarketQuote, timeframeScale: Int = 1): List<OhlcCandle> {
    val prices = quote.history
    if (prices.size < 2) {
        return listOf(OhlcCandle(quote.bid, quote.ask, quote.bid, quote.bid, 100.0))
    }
    val spec = InstrumentCatalog.specFor(quote.symbol)
    val wickBase = spec.tickVolatility * (0.65 + timeframeScale * 0.16)
    val out = mutableListOf<OhlcCandle>()
    for (i in 1 until prices.size) {
        val open = prices[i - 1]
        val close = if (i == prices.lastIndex) quote.bid else prices[i]
        val seed = abs((open * 100000.0 + i * 37.0).toInt() % 100) / 100.0
        val high = max(open, close) + wickBase * (0.35 + seed * 0.85)
        val low = min(open, close) - wickBase * (0.35 + (1.0 - seed) * 0.85)
        val range = (high - low).coerceAtLeast(spec.pipSize * 0.2)
        val vol = (range / spec.tickVolatility) * (35.0 + seed * 65.0)
        out.add(OhlcCandle(open, high, low, close, vol))
    }
    return out
}

@Composable
fun TradingViewCandleChart(
    quote: MarketQuote,
    candles: List<OhlcCandle>,
    openTradesForSymbol: List<TradeRecord>,
    timeframeLabel: String,
    chartStyle: ChartStyle = ChartStyle.CANDLES,
    showEma: Boolean = true,
    showEma21: Boolean = false,
    showGrid: Boolean = true,
    showVolume: Boolean = true,
    showTradeLines: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary
    val crimson = cs.error

    val spec = InstrumentCatalog.specFor(quote.symbol)
    val lastCandle = candles.lastOrNull()
    val isLastBull = lastCandle == null || lastCandle.close >= lastCandle.open
    val liveColor = if (isLastBull) emerald else crimson
    val liveTextOnBadge = if (isLastBull) cs.onPrimary else Color.White

    // Compute visible price range including open position Entry / SL / TP overlays when shown
    val (minPrice, maxPrice) = remember(candles, openTradesForSymbol, quote.bid, showTradeLines) {
        var lo = candles.minOfOrNull { it.low } ?: quote.bid
        var hi = candles.maxOfOrNull { it.high } ?: quote.ask
        if (showTradeLines) {
            openTradesForSymbol.forEach { t ->
                lo = min(lo, min(t.entryPrice, min(t.stopLossPrice, t.takeProfitPrice)))
                hi = max(hi, max(t.entryPrice, max(t.stopLossPrice, t.takeProfitPrice)))
            }
        }
        val pad = ((hi - lo).coerceAtLeast(spec.pipSize * 8.0)) * 0.14
        (lo - pad) to (hi + pad)
    }

    val priceSpan = (maxPrice - minPrice).coerceAtLeast(spec.pipSize)
    val ema7 = remember(candles) { computeEmaSeries(candles.map { it.close }, 7) }
    val ema21 = remember(candles) { computeEmaSeries(candles.map { it.close }, 21) }
    val maxVol = remember(candles) { candles.maxOfOrNull { it.volume }?.coerceAtLeast(1.0) ?: 1.0 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.background)
            .border(1.dp, cs.outline, RoundedCornerShape(12.dp)),
    ) {
        // TradingView / MT5 OHLC readout bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cs.surface)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "${quote.symbol} · $timeframeLabel",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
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

        // Main Chart Plot + Right Price Axis
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(242.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 64.dp, top = 8.dp, bottom = 10.dp),
            ) {
                val w = size.width
                val h = size.height
                val plotH = if (showVolume) h * 0.80f else h
                fun priceToY(p: Double): Float = (plotH - (((p - minPrice) / priceSpan).toFloat() * plotH)).coerceIn(0f, plotH)

                if (showGrid) {
                    val gridRows = 4
                    for (i in 0..gridRows) {
                        val y = plotH * (i.toFloat() / gridRows)
                        drawLine(
                            color = cs.outlineVariant,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    val gridCols = 5
                    for (i in 1 until gridCols) {
                        val x = w * (i.toFloat() / gridCols)
                        drawLine(
                            color = cs.outlineVariant,
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }

                val count = candles.size.coerceAtLeast(1)
                val step = w / count
                val bodyW = (step * 0.62f).coerceIn(3f, 16f)

                // Optional bottom volume histogram
                if (showVolume) {
                    val volMaxH = h * 0.22f
                    candles.forEachIndexed { idx, c ->
                        val cx = idx * step + step / 2f
                        val bull = c.close >= c.open
                        val barH = ((c.volume / maxVol).toFloat() * volMaxH).coerceAtLeast(2f)
                        drawRect(
                            color = (if (bull) emerald else crimson).copy(alpha = 0.28f),
                            topLeft = Offset(cx - bodyW / 2f, h - barH),
                            size = Size(bodyW, barH),
                        )
                    }
                }

                // Price series according to selected MT5 ChartStyle
                when (chartStyle) {
                    ChartStyle.CANDLES -> {
                        candles.forEachIndexed { idx, c ->
                            val cx = idx * step + step / 2f
                            val bull = c.close >= c.open
                            val color = if (bull) emerald else crimson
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
                    }

                    ChartStyle.BARS -> {
                        val tickW = (step * 0.34f).coerceIn(3f, 9f)
                        candles.forEachIndexed { idx, c ->
                            val cx = idx * step + step / 2f
                            val bull = c.close >= c.open
                            val color = if (bull) emerald else crimson
                            val openY = priceToY(c.open)
                            val closeY = priceToY(c.close)
                            drawLine(color, Offset(cx, priceToY(c.high)), Offset(cx, priceToY(c.low)), strokeWidth = 1.6.dp.toPx())
                            drawLine(color, Offset(cx - tickW, openY), Offset(cx, openY), strokeWidth = 1.6.dp.toPx())
                            drawLine(color, Offset(cx, closeY), Offset(cx + tickW, closeY), strokeWidth = 1.6.dp.toPx())
                        }
                    }

                    ChartStyle.LINE -> {
                        if (candles.size > 1) {
                            val linePath = Path()
                            val areaPath = Path()
                            candles.forEachIndexed { idx, c ->
                                val cx = idx * step + step / 2f
                                val cy = priceToY(c.close)
                                if (idx == 0) {
                                    linePath.moveTo(cx, cy)
                                    areaPath.moveTo(cx, plotH)
                                    areaPath.lineTo(cx, cy)
                                } else {
                                    linePath.lineTo(cx, cy)
                                    areaPath.lineTo(cx, cy)
                                }
                            }
                            areaPath.lineTo((candles.lastIndex) * step + step / 2f, plotH)
                            areaPath.close()
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(liveColor.copy(alpha = 0.25f), Color.Transparent),
                                    endY = plotH,
                                ),
                            )
                            drawPath(
                                path = linePath,
                                color = liveColor,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }
                }

                // EMA 7 overlay
                if (showEma && ema7.size > 1) {
                    val emaPath = Path()
                    ema7.forEachIndexed { idx, v ->
                        val cx = idx * step + step / 2f
                        val cy = priceToY(v)
                        if (idx == 0) emaPath.moveTo(cx, cy) else emaPath.lineTo(cx, cy)
                    }
                    drawPath(
                        path = emaPath,
                        color = cyan.copy(alpha = 0.9f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // EMA 21 overlay
                if (showEma21 && ema21.size > 1) {
                    val emaPath = Path()
                    ema21.forEachIndexed { idx, v ->
                        val cx = idx * step + step / 2f
                        val cy = priceToY(v)
                        if (idx == 0) emaPath.moveTo(cx, cy) else emaPath.lineTo(cx, cy)
                    }
                    drawPath(
                        path = emaPath,
                        color = amber.copy(alpha = 0.9f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // Open position Entry / SL / TP lines
                if (showTradeLines) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    openTradesForSymbol.forEach { t ->
                        drawLine(cyan, Offset(0f, priceToY(t.entryPrice)), Offset(w, priceToY(t.entryPrice)), strokeWidth = 1.4.dp.toPx(), pathEffect = dash)
                        drawLine(crimson, Offset(0f, priceToY(t.stopLossPrice)), Offset(w, priceToY(t.stopLossPrice)), strokeWidth = 1.4.dp.toPx())
                        drawLine(emerald, Offset(0f, priceToY(t.takeProfitPrice)), Offset(w, priceToY(t.takeProfitPrice)), strokeWidth = 1.4.dp.toPx())
                    }
                }

                // Live price dashed line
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
                    .background(cs.surface.copy(alpha = 0.85f))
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
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            // Live Price Tag Badge overlaid on right scale
            val liveRatio = (1.0 - ((quote.bid - minPrice) / priceSpan)).toFloat().coerceIn(0.06f, 0.84f)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = (liveRatio * 194f).dp, end = 2.dp)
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
                    color = liveTextOnBadge,
                )
            }

            // Overlay legend chip
            if (showTradeLines && openTradesForSymbol.isNotEmpty()) {
                val first = openTradesForSymbol.first()
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ChartOverlayTag("SL ${TradeFormat.price(first.symbol, first.stopLossPrice)}", crimson)
                    ChartOverlayTag("TP ${TradeFormat.price(first.symbol, first.takeProfitPrice)}", emerald)
                }
            } else {
                val parts = buildList {
                    if (showEma) add("EMA 7")
                    if (showEma21) add("EMA 21")
                    add("ATR ${TradeFormat.pips(quote.atrPips)}p")
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 10.dp, top = 8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(cs.surface.copy(alpha = 0.88f))
                        .border(1.dp, cs.outlineVariant, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = parts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = cyan,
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
            .background(color.copy(alpha = 0.86f))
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
 * supporting BOTH Auto Risk % sizing AND Manual Lot sizing (1–6000 lots).
 */
@Composable
fun TradeLockerOrderBar(
    quote: MarketQuote,
    riskPercent: Double,
    estimatedLots: Double,
    allowed: Boolean,
    blockReason: String? = null,
    useManualLots: Boolean = false,
    manualLots: Double = 1.0,
    onToggleLotMode: (Boolean) -> Unit = {},
    onChangeManualLots: (Double) -> Unit = {},
    onSelectRiskPercent: (Double) -> Unit,
    onOrderClick: (TradeDirection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val emerald = cs.primary
    val cyan = cs.secondary
    val amber = cs.tertiary
    val crimson = cs.error

    var lotInputText by remember { mutableStateOf(manualLots.toInt().toString()) }
    LaunchedEffect(manualLots) {
        val parsed = lotInputText.toDoubleOrNull()
        if (parsed == null || abs(parsed - manualLots) >= 0.5) {
            lotInputText = manualLots.toInt().toString()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cs.surfaceVariant)
            .border(1.dp, cs.outline, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Mode switcher: AUTO RISK vs LOTS (1–6000)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ModePill(
                    text = "AUTO RISK",
                    selected = !useManualLots,
                    accent = cyan,
                    onClick = { onToggleLotMode(false) },
                    modifier = Modifier.testTag("mode_auto_risk"),
                )
                ModePill(
                    text = "LOTS 1–6000",
                    selected = useManualLots,
                    accent = amber,
                    onClick = { onToggleLotMode(true) },
                    modifier = Modifier.testTag("mode_manual_lots"),
                )
            }
            Text(
                text = "${TradeFormat.lots(if (useManualLots) manualLots else estimatedLots)} LOTS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (allowed) amber else crimson,
            )
        }

        if (!useManualLots) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RISK",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurfaceVariant,
                )
                listOf(0.5, 1.0, 2.0).forEach { pct ->
                    val selected = abs(riskPercent - pct) < 0.05
                    ModePill(
                        text = "$pct%",
                        selected = selected,
                        accent = cyan,
                        onClick = { onSelectRiskPercent(pct) },
                    )
                }
            }
        } else {
            // Manual 1–6000 lots preset chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                listOf(1, 10, 100, 500, 1000, 3000, 6000).forEach { preset ->
                    val selected = abs(manualLots - preset) < 0.5
                    ModePill(
                        text = "$preset",
                        selected = selected,
                        accent = amber,
                        onClick = {
                            val v = preset.toDouble()
                            lotInputText = preset.toString()
                            onChangeManualLots(v)
                        },
                    )
                }
            }

            // Stepper + Numeric input + Range slider (1..6000)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = {
                        val next = (manualLots - if (manualLots > 100) 50.0 else if (manualLots > 10) 10.0 else 1.0).coerceIn(1.0, 6000.0)
                        onChangeManualLots(next)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceContainerHigh)
                        .testTag("lot_minus_button"),
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease lots", tint = cs.onSurface)
                }

                OutlinedTextField(
                    value = lotInputText,
                    onValueChange = { raw ->
                        val clean = raw.filter { it.isDigit() }.take(4)
                        lotInputText = clean
                        val parsed = clean.toDoubleOrNull()
                        if (parsed != null) {
                            onChangeManualLots(parsed.coerceIn(1.0, 6000.0))
                        }
                    },
                    label = { Text("Lots (1–6000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("manual_lots_input"),
                )

                IconButton(
                    onClick = {
                        val next = (manualLots + if (manualLots >= 100) 50.0 else if (manualLots >= 10) 10.0 else 1.0).coerceIn(1.0, 6000.0)
                        onChangeManualLots(next)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceContainerHigh)
                        .testTag("lot_plus_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase lots", tint = cs.onSurface)
                }
            }

            Slider(
                value = manualLots.toFloat().coerceIn(1f, 6000f),
                onValueChange = { onChangeManualLots(it.toInt().toDouble().coerceIn(1.0, 6000.0)) },
                valueRange = 1f..6000f,
                colors = SliderDefaults.colors(
                    thumbColor = amber,
                    activeTrackColor = amber,
                    inactiveTrackColor = cs.surfaceContainerHigh,
                ),
                modifier = Modifier.fillMaxWidth().testTag("manual_lots_slider"),
            )
        }

        if (!allowed && !blockReason.isNullOrBlank()) {
            Text(
                text = blockReason,
                style = MaterialTheme.typography.labelSmall,
                color = crimson,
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
                    .background(if (allowed) crimson else cs.surfaceContainerHigh)
                    .clickable(enabled = allowed) { onOrderClick(TradeDirection.SELL) }
                    .testTag("chart_sell_button"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "SELL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (allowed) Color.White.copy(alpha = 0.88f) else cs.onSurfaceVariant,
                )
                Text(
                    text = TradeFormat.price(quote.symbol, quote.bid),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (allowed) Color.White else cs.onSurfaceVariant,
                )
            }

            // Live Spread Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(cs.background)
                    .border(1.dp, cs.outline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "SPD",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = cs.onSurfaceVariant,
                )
                Text(
                    text = TradeFormat.pips(quote.spreadPips),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = cs.onSurface,
                )
            }

            // BUY (Ask) Button
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (allowed) emerald else cs.surfaceContainerHigh)
                    .clickable(enabled = allowed) { onOrderClick(TradeDirection.BUY) }
                    .testTag("chart_buy_button"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "BUY",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (allowed) cs.onPrimary.copy(alpha = 0.88f) else cs.onSurfaceVariant,
                )
                Text(
                    text = TradeFormat.price(quote.symbol, quote.ask),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (allowed) cs.onPrimary else cs.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    text: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else cs.surfaceContainerHigh)
            .border(1.dp, if (selected) accent else cs.outline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = if (selected) accent else cs.onSurfaceVariant,
        )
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
