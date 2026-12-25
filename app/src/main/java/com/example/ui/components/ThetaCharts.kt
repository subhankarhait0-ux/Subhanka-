package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.PayoffPoint
import com.example.data.model.ThetaPoint
import com.example.ui.theme.BtcAmber
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceInset
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SignalOchre
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * 24-hour IST settlement & short straddle timing timeline showing BTC/ETH (17:30 IST)
 * and Gold XAUT (21:30 IST) optimal entry windows and gamma danger zones.
 */
@Composable
fun IstThetaClockCard(
    currentIstHour: Float,
    modifier: Modifier = Modifier
) {
    val clampedNow = currentIstHour.coerceIn(0f, 24f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianSurfaceInset)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "24H IST THETA TIMING MAP",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            val nowH = clampedNow.toInt()
            val nowM = ((clampedNow - nowH) * 60).toInt().coerceIn(0, 59)
            Text(
                text = String.format(Locale.US, "NOW %02d:%02d IST", nowH, nowM),
                style = MonoStyles.MetricMicro,
                color = GoldChampagne
            )
        }

        IstWindowRow(
            label = "BTC / ETH",
            settleLabel = "17:30",
            nowHour = clampedNow,
            primeWindows = listOf(0f to 13f, 21f to 24f),
            cautionWindows = listOf(13f to 16f),
            dangerWindows = listOf(16f to 17.5f),
            settleHour = 17.5f,
            accent = BtcAmber
        )

        IstWindowRow(
            label = "GOLD XAUT",
            settleLabel = "21:30",
            nowHour = clampedNow,
            primeWindows = listOf(1f to 17.5f),
            cautionWindows = listOf(17.5f to 20f),
            dangerWindows = listOf(20f to 21.5f),
            settleHour = 21.5f,
            accent = GoldChampagne
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00:00", "06:00", "12:00", "18:00", "24:00").forEach { tick ->
                Text(text = tick, style = MonoStyles.MetricMicro, color = TextMuted)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = SignalMint, text = "Entry Window")
            LegendDot(color = SignalOchre, text = "Monitor")
            LegendDot(color = SignalCoral, text = "Gamma Cutoff")
        }
    }
}

@Composable
private fun IstWindowRow(
    label: String,
    settleLabel: String,
    nowHour: Float,
    primeWindows: List<Pair<Float, Float>>,
    cautionWindows: List<Pair<Float, Float>>,
    dangerWindows: List<Pair<Float, Float>>,
    settleHour: Float,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MonoStyles.MetricMicro, color = accent)
            Text(text = "Settle $settleLabel IST", style = MonoStyles.MetricMicro, color = TextMuted)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .semantics { contentDescription = "$label 24 hour IST theta timing bar" }
        ) {
            val h = size.height
            val w = size.width
            drawRoundRect(
                color = ObsidianBorder.copy(alpha = 0.55f),
                size = Size(w, h),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            fun drawBand(startH: Float, endH: Float, color: Color) {
                val x0 = (startH / 24f) * w
                val x1 = (endH / 24f) * w
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x0, 1.5.dp.toPx()),
                    size = Size((x1 - x0).coerceAtLeast(2f), h - 3.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
            primeWindows.forEach { (s, e) -> drawBand(s, e, SignalMint.copy(alpha = 0.42f)) }
            cautionWindows.forEach { (s, e) -> drawBand(s, e, SignalOchre.copy(alpha = 0.48f)) }
            dangerWindows.forEach { (s, e) -> drawBand(s, e, SignalCoral.copy(alpha = 0.65f)) }

            val settleX = (settleHour / 24f) * w
            drawLine(
                color = SignalCoral,
                start = Offset(settleX, 0f),
                end = Offset(settleX, h),
                strokeWidth = 2.dp.toPx()
            )

            val nowX = (nowHour / 24f) * w
            drawLine(
                color = TextPrimary,
                start = Offset(nowX, -1.dp.toPx()),
                end = Offset(nowX, h + 1.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = TextPrimary,
                radius = 3.5.dp.toPx(),
                center = Offset(nowX, h / 2f)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(text = text, style = MonoStyles.MetricMicro, color = TextSecondary)
    }
}

@Composable
fun ThetaDecayCurveChart(
    points: List<ThetaPoint>,
    targetProfitCredit: Double,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSurfaceInset),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Decay curve available for active unexpired strikes",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        return
    }

    val maxHours = points.maxOf { it.hoursRemaining }.coerceAtLeast(1.0)
    val maxVal = points.maxOf { it.projectedStraddlePerUnit }.coerceAtLeast(1.0)
    val minVal = 0.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceInset)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PROJECTED STRADDLE DECAY",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = "TARGET ${PriceFormat.usd(targetProfitCredit)}",
                style = MonoStyles.MetricMicro,
                color = SignalMint
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .semantics { contentDescription = "Short straddle theta decay curve over hours remaining" }
        ) {
            val padLeft = 6.dp.toPx()
            val padRight = 6.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val chartW = size.width - padLeft - padRight
            val chartH = size.height - padTop - padBottom

            // Grid lines
            for (i in 0..3) {
                val y = padTop + chartH * (i / 3f)
                drawLine(
                    color = ObsidianBorder.copy(alpha = 0.6f),
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            fun xFor(hoursRem: Double): Float {
                val progress = ((maxHours - hoursRem) / maxHours).coerceIn(0.0, 1.0)
                return padLeft + (progress * chartW).toFloat()
            }

            fun yFor(value: Double): Float {
                val frac = ((value - minVal) / (maxVal - minVal)).coerceIn(0.0, 1.0)
                return padTop + ((1.0 - frac) * chartH).toFloat()
            }

            // Target Profit Horizontal Line
            val targetY = yFor(targetProfitCredit)
            drawLine(
                color = SignalMint.copy(alpha = 0.75f),
                start = Offset(padLeft, targetY),
                end = Offset(size.width - padRight, targetY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            // Gamma cutoff band (final 1.5h)
            val cutoffX = xFor(min(1.5, maxHours * 0.2))
            drawRect(
                color = SignalCoral.copy(alpha = 0.14f),
                topLeft = Offset(cutoffX, padTop),
                size = Size((size.width - padRight - cutoffX).coerceAtLeast(0f), chartH)
            )

            // Decay line + gradient area
            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = xFor(pt.hoursRemaining)
                val y = yFor(pt.projectedStraddlePerUnit)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + chartH)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            val lastX = xFor(points.last().hoursRemaining)
            fillPath.lineTo(lastX, padTop + chartH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + chartH
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Now dot
            val first = points.first()
            drawCircle(
                color = TextPrimary,
                radius = 4.5.dp.toPx(),
                center = Offset(xFor(first.hoursRemaining), yFor(first.projectedStraddlePerUnit))
            )
            drawCircle(
                color = accentColor,
                radius = 2.5.dp.toPx(),
                center = Offset(xFor(first.hoursRemaining), yFor(first.projectedStraddlePerUnit))
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "Now (%.1fh)", maxHours),
                style = MonoStyles.MetricMicro,
                color = TextSecondary
            )
            Text(
                text = String.format(Locale.US, "Mid (%.1fh)", maxHours / 2.0),
                style = MonoStyles.MetricMicro,
                color = TextMuted
            )
            Text(
                text = "Settle (0h)",
                style = MonoStyles.MetricMicro,
                color = SignalCoral
            )
        }
    }
}

@Composable
fun StraddlePayoffChart(
    points: List<PayoffPoint>,
    spotPrice: Double,
    lowerBreakeven: Double,
    upperBreakeven: Double,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return

    val minSpot = points.minOf { it.spot }
    val maxSpot = points.maxOf { it.spot }
    val minPnl = min(points.minOf { it.expiryPnlPerUnit }, points.minOf { it.nowPnlPerUnit }).coerceAtMost(-1.0)
    val maxPnl = max(points.maxOf { it.expiryPnlPerUnit }, points.maxOf { it.nowPnlPerUnit }).coerceAtLeast(1.0)
    val pnlSpan = (maxPnl - minPnl).coerceAtLeast(1.0)
    val spotSpan = (maxSpot - minSpot).coerceAtLeast(1.0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurfaceInset)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SHORT STRADDLE PAYOFF",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LegendDot(color = SignalMint, text = "Expiry")
                LegendDot(color = GoldChampagne, text = "Live T+0")
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .semantics { contentDescription = "Short straddle payoff diagram showing expiry profit tent and breakevens" }
        ) {
            val pad = 8.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2

            fun xFor(s: Double): Float = pad + (((s - minSpot) / spotSpan) * w).toFloat()
            fun yFor(p: Double): Float = pad + ((1.0 - (p - minPnl) / pnlSpan) * h).toFloat()

            val zeroY = yFor(0.0).coerceIn(pad, pad + h)

            // Zero line
            drawLine(
                color = ObsidianBorder.copy(alpha = 0.9f),
                start = Offset(pad, zeroY),
                end = Offset(pad + w, zeroY),
                strokeWidth = 1.2.dp.toPx()
            )

            // Profit shaded tent between BEs
            val profitPath = Path()
            val beL = xFor(lowerBreakeven).coerceIn(pad, pad + w)
            val beR = xFor(upperBreakeven).coerceIn(pad, pad + w)
            profitPath.moveTo(beL, zeroY)
            points.filter { it.spot in lowerBreakeven..upperBreakeven && it.expiryPnlPerUnit >= 0.0 }
                .forEach { profitPath.lineTo(xFor(it.spot), yFor(it.expiryPnlPerUnit)) }
            profitPath.lineTo(beR, zeroY)
            profitPath.close()
            drawPath(profitPath, color = SignalMint.copy(alpha = 0.14f))

            // Expiry payoff line
            val expPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = xFor(pt.spot)
                val y = yFor(pt.expiryPnlPerUnit)
                if (idx == 0) expPath.moveTo(x, y) else expPath.lineTo(x, y)
            }
            drawPath(
                path = expPath,
                color = SignalMint,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // T+0 live curved line
            val nowPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = xFor(pt.spot)
                val y = yFor(pt.nowPnlPerUnit)
                if (idx == 0) nowPath.moveTo(x, y) else nowPath.lineTo(x, y)
            }
            drawPath(
                path = nowPath,
                color = GoldChampagne,
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                )
            )

            // Spot vertical marker
            val spotX = xFor(spotPrice).coerceIn(pad, pad + w)
            drawLine(
                color = TextPrimary.copy(alpha = 0.5f),
                start = Offset(spotX, pad),
                end = Offset(spotX, pad + h),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
            )
            drawCircle(
                color = TextPrimary,
                radius = 3.5.dp.toPx(),
                center = Offset(spotX, zeroY)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "BE ↓ ${PriceFormat.strike(lowerBreakeven)}",
                style = MonoStyles.MetricMicro,
                color = SignalCoral
            )
            Text(
                text = "Spot ${PriceFormat.strike(spotPrice)}",
                style = MonoStyles.MetricMicro,
                color = TextPrimary
            )
            Text(
                text = "BE ↑ ${PriceFormat.strike(upperBreakeven)}",
                style = MonoStyles.MetricMicro,
                color = SignalCoral
            )
        }
    }
}
