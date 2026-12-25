package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ScannerSettings
import com.example.data.model.StraddleEvaluation
import com.example.domain.ThetaTimingEngine
import com.example.ui.theme.BrandGold
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnBrandGold
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StraddleDetailSheet(
    evaluation: StraddleEvaluation,
    settings: ScannerSettings,
    onDismiss: () -> Unit,
    onMonitorStraddle: () -> Unit,
    onOpenPlaybook: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pair = evaluation.pair
    val lotCreditUsd = pair.creditPerLotUsd(settings.defaultLots)
    val lotThetaDayUsd = pair.thetaPerDayPerLotUsd(settings.defaultLots)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AssetBadge(pair.asset, resolvedSymbol = pair.call?.rawUnderlyingSymbol ?: pair.asset.apiSymbol)
                    Column {
                        Text(
                            text = "Strike ${PriceFormat.strike(pair.strike)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${pair.expiryLabel} • ${ThetaTimingEngine.formatHoursMins(evaluation.minutesToExpiry)} left",
                            style = MonoStyles.MetricMicro,
                            color = TextMuted
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_sheet),
                        tint = TextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    VerdictPill(verdict = evaluation.verdict)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = evaluation.headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = evaluation.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                ScoreGauge(
                    score = evaluation.score,
                    accentColor = evaluation.verdict.accentColor()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Straddle Credit",
                    value = PriceFormat.usd(pair.markCreditPerUnit),
                    subValue = String.format(Locale.US, "%.2f%% of spot", pair.impliedMovePct),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "${settings.defaultLots} Lot Credit",
                    value = PriceFormat.usd(lotCreditUsd, 2),
                    subValue = PriceFormat.inr(lotCreditUsd, settings.inrPerUsd),
                    valueColor = BrandGold,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Net Short Θ / Day",
                    value = "+${PriceFormat.usd(pair.netShortThetaPerDay)}",
                    subValue = "${PriceFormat.usd(lotThetaDayUsd, 2)}/lot",
                    valueColor = SignalMint,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Spread / Net Δ",
                    value = String.format(Locale.US, "%.2f%%", pair.combinedSpreadPct),
                    subValue = String.format(Locale.US, "Δ %+.2f | IV %.1f%%", pair.netShortDelta, pair.avgIv * 100.0),
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = ObsidianBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LegBreakdownCol(
                    title = "SHORT CALL",
                    symbol = pair.call?.symbol ?: "—",
                    bid = pair.call?.bestBid ?: 0.0,
                    ask = pair.call?.bestAsk ?: 0.0,
                    mark = pair.call?.markPrice ?: 0.0,
                    iv = (pair.call?.impliedVol ?: 0.0) * 100.0,
                    theta = -(pair.call?.thetaPerDay ?: 0.0),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                LegBreakdownCol(
                    title = "SHORT PUT",
                    symbol = pair.put?.symbol ?: "—",
                    bid = pair.put?.bestBid ?: 0.0,
                    ask = pair.put?.bestAsk ?: 0.0,
                    mark = pair.put?.markPrice ?: 0.0,
                    iv = (pair.put?.impliedVol ?: 0.0) * 100.0,
                    theta = -(pair.put?.thetaPerDay ?: 0.0),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Profit Exit Mark",
                    value = PriceFormat.usd(evaluation.exitPlan.profitTargetCreditPerUnit),
                    subValue = "${settings.profitTargetPct.toInt()}% decay",
                    valueColor = SignalMint,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Stop-Loss Mark",
                    value = PriceFormat.usd(evaluation.exitPlan.stopLossCreditPerUnit),
                    subValue = String.format(Locale.US, "%.2fx credit", settings.stopLossMultiplier),
                    valueColor = SignalCoral,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenPlaybook,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_playbook_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShowChart,
                        contentDescription = null,
                        tint = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_open_playbook),
                        color = TextPrimary,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onMonitorStraddle,
                    enabled = pair.isComplete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandGold,
                        contentColor = OnBrandGold
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheet_monitor_button")
                ) {
                    Icon(imageVector = Icons.Filled.AddAlert, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_monitor_straddle),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LegBreakdownCol(
    title: String,
    symbol: String,
    bid: Double,
    ask: Double,
    mark: Double,
    iv: Double,
    theta: Double,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(text = title, style = MonoStyles.MetricMicro, color = TextMuted)
        Text(text = symbol, style = MonoStyles.MetricSmall, color = TextPrimary, maxLines = 1)
        Text(
            text = "Mark ${PriceFormat.usd(mark)} • IV ${String.format(Locale.US, "%.1f%%", iv)}",
            style = MonoStyles.MetricMicro,
            color = TextSecondary
        )
        Text(
            text = "B ${PriceFormat.usd(bid)} / A ${PriceFormat.usd(ask)}",
            style = MonoStyles.MetricMicro,
            color = TextSecondary
        )
        Text(
            text = "Short Θ +${PriceFormat.usd(theta)}/d",
            style = MonoStyles.MetricMicro,
            color = SignalMint
        )
    }
}
