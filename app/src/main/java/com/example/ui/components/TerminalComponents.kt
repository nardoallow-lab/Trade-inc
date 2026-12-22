package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.DrawdownStatus
import com.example.data.model.InstrumentCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalIsDarkTheme
import java.util.Locale

object TradeFormat {
    fun currency(value: Double, symbol: String = "$"): String {
        val absStr = String.format(Locale.US, "%,.2f", kotlin.math.abs(value))
        return if (value < 0) "-$symbol$absStr" else "$symbol$absStr"
    }

    fun signedCurrency(value: Double, symbol: String = "$"): String {
        val absStr = String.format(Locale.US, "%,.2f", kotlin.math.abs(value))
        return when {
            value > 0 -> "+$symbol$absStr"
            value < 0 -> "-$symbol$absStr"
            else -> "${symbol}0.00"
        }
    }

    fun pct(value: Double): String = String.format(Locale.US, "%.2f%%", value)
    fun lots(value: Double): String = String.format(Locale.US, "%,.2f", value)
    fun pips(value: Double): String = String.format(Locale.US, "%.1f", value)

    fun price(symbol: String, value: Double): String {
        val digits = InstrumentCatalog.specFor(symbol).digits
        return String.format(Locale.US, "%.${digits}f", value)
    }
}

@Composable
fun TerminalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val bgBrush = if (isDark) {
        Brush.verticalGradient(colors = listOf(Color(0xFF111C33), Color(0xFF090F1E)))
    } else {
        Brush.verticalGradient(colors = listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    showDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun PaperModeBadge() {
    StatusPill(text = "SIMULATION", color = MaterialTheme.colorScheme.tertiary, showDot = true)
}

@Composable
fun MetricPair(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
fun CircuitBreakerBanner(
    reason: String,
    onResetClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val crimson = MaterialTheme.colorScheme.error
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(crimson.copy(alpha = 0.14f))
            .border(1.dp, crimson.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = "Trading halted",
                tint = crimson,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TRADING HALTED — CIRCUIT BREAKER",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = crimson,
                )
                Text(
                    text = reason.ifBlank { "Daily drawdown limit exceeded." },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Button(
            onClick = onResetClicked,
            colors = ButtonDefaults.buttonColors(containerColor = crimson, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("banner_reset_breaker_button"),
        ) {
            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Review & Reset Daily Baseline")
        }
    }
}

@Composable
fun EquityCurveChart(
    points: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(110.dp)) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: return@Canvas
        val maxVal = points.maxOrNull() ?: return@Canvas
        val span = (maxVal - minVal).coerceAtLeast(1.0)
        val w = size.width
        val h = size.height
        val stepX = w / (points.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = h - (((v - minVal) / span).toFloat() * (h * 0.84f) + h * 0.08f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
        val lastY = h - (((points.last() - minVal) / span).toFloat() * (h * 0.84f) + h * 0.08f)
        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(w, lastY))
    }
}

@Composable
fun MiniSparkline(
    points: List<Double>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.width(64.dp).height(26.dp)) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: return@Canvas
        val maxVal = points.maxOrNull() ?: return@Canvas
        val span = (maxVal - minVal).coerceAtLeast(1e-6)
        val stepX = size.width / (points.size - 1).coerceAtLeast(1)
        val path = Path()
        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = size.height - (((v - minVal) / span).toFloat() * size.height * 0.8f + size.height * 0.1f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun DrawdownGaugeArc(
    drawdown: DrawdownStatus,
    modifier: Modifier = Modifier,
) {
    val emerald = MaterialTheme.colorScheme.primary
    val amber = MaterialTheme.colorScheme.tertiary
    val crimson = MaterialTheme.colorScheme.error
    val cyan = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val gaugeColor = when {
        drawdown.breached || drawdown.usageRatio >= 0.9f -> crimson
        drawdown.usageRatio >= 0.6f -> amber
        else -> emerald
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(144.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(180.dp, 128.dp)) {
            val strokeW = 14.dp.toPx()
            val arcSize = Size(size.width - strokeW, (size.width - strokeW))
            val topLeft = Offset(strokeW / 2f, strokeW / 2f)
            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            drawArc(
                color = gaugeColor,
                startAngle = 180f,
                sweepAngle = 180f * drawdown.usageRatio.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 34.dp),
        ) {
            Text(
                text = TradeFormat.pct(drawdown.drawdownPct),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = gaugeColor,
            )
            Text(
                text = "of ${TradeFormat.pct(drawdown.maxDrawdownPct)} daily max",
                style = MaterialTheme.typography.labelSmall,
                color = cyan,
            )
        }
    }
}
