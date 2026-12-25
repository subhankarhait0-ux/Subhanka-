package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EntryCheckItem
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.domain.ThetaTimingEngine
import com.example.ui.components.AssetBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.PriceFormat
import com.example.ui.components.ScoreGauge
import com.example.ui.components.StraddlePayoffChart
import com.example.ui.components.ThetaDecayCurveChart
import com.example.ui.components.VerdictPill
import com.example.ui.components.accentColor
import com.example.ui.state.ThetaDeskUiState
import com.example.ui.theme.BrandGold
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianSurfaceInset
import com.example.ui.theme.OnBrandGold
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SignalOchre
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun PlaybookScreen(
    state: ThetaDeskUiState,
    onSelectAsset: (SupportedAsset) -> Unit,
    onSelectExpiry: (SupportedAsset, String) -> Unit,
    onMonitorStraddle: (StraddlePair) -> Unit,
    modifier: Modifier = Modifier
) {
    val asset = state.selectedAsset
    val snapshot = state.snapshots[asset]
    val eval = state.evaluationFor(asset)
    val accent = asset.accentColor()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Entry / Exit Playbook",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "ATM short straddle decay timing, checklist & risk rules",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Asset switcher pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupportedAsset.entries.forEach { a ->
                    val selected = a == asset
                    val c = a.accentColor()
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectAsset(a) },
                        label = {
                            Text(
                                text = "${a.shortCode}${if (a == SupportedAsset.GOLD) " (XAUT)" else ""}",
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = c.copy(alpha = 0.2f),
                            selectedLabelColor = c,
                            containerColor = ObsidianSurface,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ObsidianBorder,
                            selectedBorderColor = c.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("playbook_asset_${a.shortCode.lowercase(Locale.US)}")
                    )
                }
            }
        }

        // Expiry switcher
        if (snapshot != null && snapshot.expiries.isNotEmpty()) {
            item {
                val activeIdx = state.selectedExpiryIndex(asset)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    snapshot.expiries.take(6).forEachIndexed { idx, exp ->
                        val selected = idx == activeIdx
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectExpiry(asset, exp.expiryCodeDdMmYy) },
                            label = {
                                Text(
                                    text = "${exp.dteTag} • ${exp.expiryLabel}",
                                    style = MonoStyles.MetricMicro
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianSurfaceElevated,
                                selectedLabelColor = TextPrimary,
                                containerColor = ObsidianSurfaceInset,
                                labelColor = TextMuted
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = accent.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.testTag("playbook_expiry_${exp.expiryCodeDdMmYy}")
                        )
                    }
                }
            }
        }

        if (eval == null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Waiting for ${asset.displayName} live quotes",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = snapshot?.errorMessage ?: "Pull live tickers on the Scanner tab to unlock the timing curve and exit rules.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
            return@LazyColumn
        }

        val pair = eval.pair

        // Signal summary hero card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, eval.verdict.accentColor().copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssetBadge(asset, resolvedSymbol = snapshot?.resolvedSymbol ?: asset.apiSymbol)
                                VerdictPill(verdict = eval.verdict, compact = true)
                            }
                            Text(
                                text = eval.headline,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "ATM Strike ${PriceFormat.strike(pair.strike)} • ${eval.timingPhase.label}",
                                style = MonoStyles.MetricSmall,
                                color = accent
                            )
                        }
                        ScoreGauge(
                            score = eval.score,
                            accentColor = eval.verdict.accentColor(),
                            size = 66.dp
                        )
                    }

                    Text(
                        text = eval.rationale,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Entry Window",
                            value = eval.recommendedEntryWindowIst.substringBefore(" IST"),
                            subValue = "Daily IST prime zone",
                            valueColor = SignalMint,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Time-Stop Exit",
                            value = eval.timeStopCutoffIst,
                            subValue = "${state.settings.minMinutesToExpiry}m pre-settle",
                            valueColor = SignalCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Button(
                        onClick = { onMonitorStraddle(pair) },
                        enabled = pair.isComplete,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = OnBrandGold
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playbook_monitor_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddAlert,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_monitor_straddle))
                    }
                }
            }
        }

        // Theta Decay Projection Chart
        item {
            ThetaDecayCurveChart(
                points = eval.thetaCurve,
                targetProfitCredit = eval.exitPlan.profitTargetCreditPerUnit,
                accentColor = accent
            )
        }

        // Short Straddle Payoff Chart
        item {
            StraddlePayoffChart(
                points = eval.payoffCurve,
                spotPrice = pair.spotPrice,
                lowerBreakeven = pair.lowerBreakeven,
                upperBreakeven = pair.upperBreakeven
            )
        }

        // Entry Checklist Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val passCount = eval.checks.count { it.passed }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ENTRY TIMING CHECKLIST",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "$passCount / ${eval.checks.size} PASSED",
                            style = MonoStyles.MetricMicro,
                            color = if (passCount >= 4) SignalMint else SignalOchre
                        )
                    }

                    eval.checks.forEachIndexed { idx, check ->
                        EntryCheckRow(item = check)
                        if (idx < eval.checks.lastIndex) {
                            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // Calculated Exit Blueprint Card
        item {
            val exit = eval.exitPlan
            val lots = state.settings.defaultLots
            val inr = state.settings.inrPerUsd
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "DISCIPLINED EXIT BLUEPRINT ($lots LOT${if (lots > 1) "S" else ""})",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandGold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Book Profit @",
                            value = PriceFormat.usd(exit.profitTargetCreditPerUnit),
                            subValue = "+${PriceFormat.inr(exit.profitTargetGainPerUnit * pair.contractValue * lots, inr)} gain",
                            valueColor = SignalMint,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Hard SL @",
                            value = PriceFormat.usd(exit.stopLossCreditPerUnit),
                            subValue = "-${PriceFormat.inr(exit.stopLossDrawdownPerUnit * pair.contractValue * lots, inr)} risk",
                            valueColor = SignalCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricTile(
                            label = "Lower Spot Guard",
                            value = PriceFormat.strike(exit.lowerGuardSpot),
                            subValue = "BE ${PriceFormat.strike(pair.lowerBreakeven)}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Upper Spot Guard",
                            value = PriceFormat.strike(exit.upperGuardSpot),
                            subValue = "BE ${PriceFormat.strike(pair.upperBreakeven)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Reward / Risk Ratio: ${String.format(Locale.US, "%.2f", exit.riskRewardRatio)}x",
                            style = MonoStyles.MetricSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "G/Θ ${String.format(Locale.US, "%.2fx", eval.gammaThetaRiskRatio)}",
                            style = MonoStyles.MetricSmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryCheckRow(item: EntryCheckItem) {
    val (icon, tint) = when {
        item.passed -> Icons.Filled.CheckCircle to SignalMint
        item.isWarning -> Icons.Filled.WarningAmber to SignalOchre
        else -> Icons.Filled.ErrorOutline to SignalCoral
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
        Text(
            text = item.valueText,
            style = MonoStyles.MetricSmall,
            color = tint,
            fontWeight = FontWeight.SemiBold
        )
    }
}
