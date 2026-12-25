package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.PositionAction
import com.example.data.model.SignalVerdict
import com.example.data.model.SupportedAsset
import com.example.ui.theme.BtcAmber
import com.example.ui.theme.BtcAmberContainer
import com.example.ui.theme.EthCobalt
import com.example.ui.theme.EthCobaltContainer
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldChampagneContainer
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceInset
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCoralContainer
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SignalMintContainer
import com.example.ui.theme.SignalOchre
import com.example.ui.theme.SignalOchreContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

fun SupportedAsset.accentColor(): Color = when (this) {
    SupportedAsset.BTC -> BtcAmber
    SupportedAsset.ETH -> EthCobalt
    SupportedAsset.GOLD -> GoldChampagne
}

fun SupportedAsset.containerColor(): Color = when (this) {
    SupportedAsset.BTC -> BtcAmberContainer
    SupportedAsset.ETH -> EthCobaltContainer
    SupportedAsset.GOLD -> GoldChampagneContainer
}

fun SignalVerdict.accentColor(): Color = when (this) {
    SignalVerdict.STRONG_ENTRY -> SignalMint
    SignalVerdict.WAIT_MONITOR -> SignalOchre
    SignalVerdict.AVOID_EXIT -> SignalCoral
}

fun SignalVerdict.containerColor(): Color = when (this) {
    SignalVerdict.STRONG_ENTRY -> SignalMintContainer
    SignalVerdict.WAIT_MONITOR -> SignalOchreContainer
    SignalVerdict.AVOID_EXIT -> SignalCoralContainer
}

fun PositionAction.accentColor(): Color = when (this) {
    PositionAction.HOLD_THETA -> EthCobalt
    PositionAction.BOOK_PROFIT -> SignalMint
    PositionAction.ROLL_ADJUST -> SignalOchre
    PositionAction.STOP_EXIT, PositionAction.TIME_EXIT -> SignalCoral
}

fun PositionAction.containerColor(): Color = when (this) {
    PositionAction.HOLD_THETA -> EthCobaltContainer
    PositionAction.BOOK_PROFIT -> SignalMintContainer
    PositionAction.ROLL_ADJUST -> SignalOchreContainer
    PositionAction.STOP_EXIT, PositionAction.TIME_EXIT -> SignalCoralContainer
}

object PriceFormat {
    private val inrFormatter: NumberFormat = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    fun usd(amount: Double, decimals: Int = -1): String {
        val absAmt = abs(amount)
        val sign = if (amount < 0.0) "-" else ""
        val digits = when {
            decimals >= 0 -> decimals
            absAmt >= 1000.0 -> 0
            absAmt >= 100.0 -> 1
            absAmt >= 1.0 -> 2
            else -> 3
        }
        return "$sign$${String.format(Locale.US, "%,.${digits}f", absAmt)}"
    }

    fun signedUsd(amount: Double, decimals: Int = 2): String {
        val sign = if (amount >= 0.0) "+" else "-"
        return "$sign$${String.format(Locale.US, "%,.${decimals}f", abs(amount))}"
    }

    fun inr(usdAmount: Double, inrPerUsd: Double): String {
        val value = usdAmount * inrPerUsd
        val sign = if (value < 0.0) "-" else ""
        return "${sign}₹${inrFormatter.format(abs(value).toLong())}"
    }

    fun signedInr(usdAmount: Double, inrPerUsd: Double): String {
        val value = usdAmount * inrPerUsd
        val sign = if (value >= 0.0) "+" else "-"
        return "${sign}₹${inrFormatter.format(abs(value).toLong())}"
    }

    fun strike(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%,.0f", value)
        } else {
            String.format(Locale.US, "%,.1f", value)
        }
    }

    fun compactUsd(value: Double): String = when {
        value >= 1_000_000 -> String.format(Locale.US, "$%.2fM", value / 1_000_000.0)
        value >= 1_000 -> String.format(Locale.US, "$%.1fK", value / 1_000.0)
        else -> String.format(Locale.US, "$%.0f", value)
    }
}

@Composable
fun AssetBadge(
    asset: SupportedAsset,
    resolvedSymbol: String = asset.apiSymbol,
    modifier: Modifier = Modifier
) {
    val accent = asset.accentColor()
    val container = asset.containerColor()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = asset.shortCode,
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            fontWeight = FontWeight.Bold
        )
        if (resolvedSymbol != asset.shortCode) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = resolvedSymbol,
                style = MonoStyles.MetricMicro,
                color = accent.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
fun VerdictPill(
    verdict: SignalVerdict,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val fg = verdict.accentColor()
    val bg = verdict.containerColor()
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (compact) verdict.shortLabel else verdict.label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ScoreGauge(
    score: Int,
    accentColor: Color,
    size: Dp = 58.dp,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Theta timing score $clamped out of 100" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 5.5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = ObsidianBorder,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = 135f,
                sweepAngle = 270f * (clamped / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = clamped.toString(),
                style = MonoStyles.MetricMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "SCORE",
                style = MonoStyles.MetricMicro,
                color = TextMuted
            )
        }
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    subValue: String? = null,
    valueColor: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianSurfaceInset)
            .border(1.dp, ObsidianBorder.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = MonoStyles.MetricMicro,
            color = TextMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MonoStyles.MetricMedium,
            color = valueColor,
            maxLines = 1
        )
        if (!subValue.isNullOrBlank()) {
            Text(
                text = subValue,
                style = MonoStyles.MetricMicro,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}
