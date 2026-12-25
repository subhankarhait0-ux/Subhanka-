package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MonitoredStraddleLiveState
import com.example.data.model.ScannerSettings
import com.example.domain.ThetaTimingEngine
import com.example.ui.components.AssetBadge
import com.example.ui.components.MetricTile
import com.example.ui.components.PriceFormat
import com.example.ui.components.accentColor
import com.example.ui.components.containerColor
import com.example.ui.state.ThetaDeskUiState
import com.example.ui.theme.BrandGold
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceInset
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MonitorRulesScreen(
    state: ThetaDeskUiState,
    onRemovePosition: (String) -> Unit,
    onUpdateSettings: (ScannerSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val livePositions = state.monitoredLiveStates
    val settings = state.settings

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Exit Guard & Rules",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
                Text(
                    text = "Live session tracker for short straddles + scanner thresholds",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // Section Header: Monitored Straddles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MONITORED STRADDLES (${livePositions.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandGold
                )
                if (livePositions.isNotEmpty()) {
                    val totalPnlUsd = livePositions.sumOf { it.totalPnlUsd }
                    Text(
                        text = PriceFormat.signedInr(totalPnlUsd, settings.inrPerUsd),
                        style = MonoStyles.MetricSmall,
                        color = if (totalPnlUsd >= 0.0) SignalMint else SignalCoral
                    )
                }
            }
        }

        if (livePositions.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianSurfaceInset),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TrackChanges,
                                contentDescription = null,
                                tint = BrandGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.empty_monitor_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.empty_monitor_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(livePositions, key = { it.position.id }) { live ->
                MonitoredPositionCard(
                    live = live,
                    inrPerUsd = settings.inrPerUsd,
                    onRemove = { onRemovePosition(live.position.id) }
                )
            }
        }

        // Scanner & Exit Threshold Settings (persisted via DataStore)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "SCANNER & RISK RULES",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        item {
            SettingsCard(settings = settings, onUpdateSettings = onUpdateSettings)
        }
    }
}

@Composable
private fun MonitoredPositionCard(
    live: MonitoredStraddleLiveState,
    inrPerUsd: Double,
    onRemove: () -> Unit
) {
    val pos = live.position
    val actionColor = live.action.accentColor()
    val pnlColor = if (live.totalPnlUsd >= 0.0) SignalMint else SignalCoral
    val progress = (live.decayCapturedPct / pos.targetDecayPct).coerceIn(0.0, 1.0).toFloat()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, actionColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("monitored_card_${pos.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssetBadge(pos.asset)
                    Column {
                        Text(
                            text = "${PriceFormat.strike(pos.strike)} • ${pos.lots} Lot${if (pos.lots > 1) "s" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${pos.expiryLabel} • ${ThetaTimingEngine.formatHoursMins(live.minutesToExpiry)} left",
                            style = MonoStyles.MetricMicro,
                            color = TextMuted
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_monitor_${pos.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_remove_position),
                        tint = TextMuted
                    )
                }
            }

            // Action Verdict strip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = live.action.containerColor(),
                border = BorderStroke(1.dp, actionColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = live.action.label,
                            style = MonoStyles.MetricSmall,
                            color = actionColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = live.actionReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = PriceFormat.signedInr(live.totalPnlUsd, inrPerUsd),
                        style = MonoStyles.MetricMedium,
                        color = pnlColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Decay progress bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Decay Captured: ${String.format(Locale.US, "%.1f%%", live.decayCapturedPct)}",
                        style = MonoStyles.MetricMicro,
                        color = pnlColor
                    )
                    Text(
                        text = "Target: ${pos.targetDecayPct.roundToInt()}%",
                        style = MonoStyles.MetricMicro,
                        color = TextMuted
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    color = pnlColor,
                    trackColor = ObsidianBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Entry → Live",
                    value = "${PriceFormat.usd(pos.entryCreditPerUnit)} → ${PriceFormat.usd(live.liveStraddleMark)}",
                    subValue = "PnL ${PriceFormat.signedUsd(live.totalPnlUsd)}",
                    valueColor = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Exit / SL Mark",
                    value = "${PriceFormat.usd(live.targetExitMark)} / ${PriceFormat.usd(live.stopLossMark)}",
                    subValue = "BE ${PriceFormat.strike(live.lowerBreakeven)}–${PriceFormat.strike(live.upperBreakeven)}",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    settings: ScannerSettings,
    onUpdateSettings: (ScannerSettings) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Auto-refresh interval chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Live Auto-Refresh",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Off", 15 to "15s", 30 to "30s", 60 to "60s").forEach { (sec, label) ->
                        val selected = settings.refreshIntervalSeconds == sec
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateSettings(settings.copy(refreshIntervalSeconds = sec)) },
                            label = { Text(label, style = MonoStyles.MetricSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandGold.copy(alpha = 0.2f),
                                selectedLabelColor = BrandGold,
                                containerColor = ObsidianSurfaceInset,
                                labelColor = TextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ObsidianBorder,
                                selectedBorderColor = BrandGold.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.testTag("refresh_chip_${sec}s")
                        )
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.7f))

            // Default Lot Multiplier Stepper
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Preview Lots (Multiplier)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Scales credit, theta & PnL displays",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onUpdateSettings(settings.copy(defaultLots = (settings.defaultLots - 1).coerceAtLeast(1)))
                        },
                        modifier = Modifier.testTag("lots_decrement_button")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease lots", tint = TextPrimary)
                    }
                    Text(
                        text = "${settings.defaultLots}",
                        style = MonoStyles.MetricMedium,
                        color = BrandGold,
                        modifier = Modifier.width(34.dp),
                        textAlign = TextAlign.Center
                    )
                    IconButton(
                        onClick = {
                            onUpdateSettings(settings.copy(defaultLots = (settings.defaultLots + 1).coerceAtMost(500)))
                        },
                        modifier = Modifier.testTag("lots_increment_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase lots", tint = TextPrimary)
                    }
                }
            }

            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.7f))

            // Profit Target % Slider
            RuleSliderRow(
                title = "Profit Target Decay",
                valueLabel = "${settings.profitTargetPct.roundToInt()}%",
                value = settings.profitTargetPct.toFloat(),
                range = 20f..85f,
                accentColor = SignalMint,
                onValueChange = { onUpdateSettings(settings.copy(profitTargetPct = it.roundToInt().toDouble())) }
            )

            // Stop Loss Multiplier Slider
            RuleSliderRow(
                title = "Stop-Loss Straddle Multiple",
                valueLabel = String.format(Locale.US, "%.2fx", settings.stopLossMultiplier),
                value = settings.stopLossMultiplier.toFloat(),
                range = 1.2f..3.0f,
                accentColor = SignalCoral,
                onValueChange = {
                    val snapped = ((it * 20).roundToInt() / 20.0)
                    onUpdateSettings(settings.copy(stopLossMultiplier = snapped))
                }
            )

            // Max Spread % Slider
            RuleSliderRow(
                title = "Max Combined Bid-Ask Spread",
                valueLabel = String.format(Locale.US, "%.1f%%", settings.maxSpreadPct),
                value = settings.maxSpreadPct.toFloat(),
                range = 2f..20f,
                accentColor = BrandGold,
                onValueChange = {
                    val snapped = ((it * 2).roundToInt() / 2.0)
                    onUpdateSettings(settings.copy(maxSpreadPct = snapped))
                }
            )

            // Min Exit Cutoff Slider
            RuleSliderRow(
                title = "Pre-Settlement Time-Stop",
                valueLabel = "${settings.minMinutesToExpiry} min",
                value = settings.minMinutesToExpiry.toFloat(),
                range = 30f..240f,
                accentColor = BrandGold,
                onValueChange = {
                    val snapped = (it / 15f).roundToInt() * 15
                    onUpdateSettings(settings.copy(minMinutesToExpiry = snapped.coerceIn(30, 240)))
                }
            )

            // INR Conversion Rate Slider
            RuleSliderRow(
                title = "USD → INR Settlement Rate",
                valueLabel = String.format(Locale.US, "₹%.1f", settings.inrPerUsd),
                value = settings.inrPerUsd.toFloat(),
                range = 80f..95f,
                accentColor = TextPrimary,
                onValueChange = {
                    val snapped = ((it * 2).roundToInt() / 2.0)
                    onUpdateSettings(settings.copy(inrPerUsd = snapped))
                }
            )
        }
    }
}

@Composable
private fun RuleSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentColor: androidx.compose.ui.graphics.Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = valueLabel, style = MonoStyles.MetricSmall, color = accentColor, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ObsidianBorder
            )
        )
    }
}
