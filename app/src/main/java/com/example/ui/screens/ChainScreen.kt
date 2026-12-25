package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.ui.components.PriceFormat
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
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs

@Composable
fun ChainScreen(
    state: ThetaDeskUiState,
    onSelectAsset: (SupportedAsset) -> Unit,
    onSelectExpiry: (SupportedAsset, String) -> Unit,
    onInspectPair: (StraddlePair) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val asset = state.selectedAsset
    val snapshot = state.snapshots[asset]
    val expiry = snapshot?.expiries?.getOrNull(state.selectedExpiryIndex(asset))
    val accent = asset.accentColor()

    // Focus 19 strikes centered around ATM for crisp mobile scannability
    val focusedPairs = if (expiry != null) {
        val atmIdx = expiry.pairs.indexOfFirst { abs(it.strike - expiry.atmStrike) < 1e-6 }.coerceAtLeast(0)
        val start = (atmIdx - 9).coerceAtLeast(0)
        val end = (atmIdx + 10).coerceAtMost(expiry.pairs.size)
        expiry.pairs.subList(start, end)
    } else emptyList()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Option Chain & Straddles",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    val spotText = if (snapshot != null && snapshot.spotPrice > 0.0) {
                        "Spot ${PriceFormat.usd(snapshot.spotPrice)} • Tap any strike to inspect"
                    } else {
                        "BTC, ETH & Gold (XAUT) live quotes"
                    }
                    Text(
                        text = spotText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Asset chips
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
                        label = { Text(a.shortCode, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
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
                        modifier = Modifier.testTag("chain_asset_${a.shortCode.lowercase(Locale.US)}")
                    )
                }
            }

            // Expiry chips
            if (snapshot != null && snapshot.expiries.isNotEmpty()) {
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
                            label = { Text("${exp.dteTag} • ${exp.expiryLabel}", style = MonoStyles.MetricMicro) },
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
                            modifier = Modifier.testTag("chain_expiry_${exp.expiryCodeDdMmYy}")
                        )
                    }
                }
            }
        }

        if (focusedPairs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.empty_chain_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(R.string.empty_chain_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 14.dp)
                )
                Button(
                    onClick = onRefresh,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandGold, contentColor = OnBrandGold),
                    modifier = Modifier.testTag("chain_retry_button")
                ) {
                    Text(stringResource(R.string.action_refresh))
                }
            }
            return
        }

        // Column Headers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianSurfaceInset)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CALL (MARK / Θ / IV)",
                style = MonoStyles.MetricMicro,
                color = SignalMint,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "STRIKE / STRD",
                style = MonoStyles.MetricMicro,
                color = accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.95f)
            )
            Text(
                text = "PUT (MARK / Θ / IV)",
                style = MonoStyles.MetricMicro,
                color = SignalCoral,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(focusedPairs, key = { "${it.expiryCodeDdMmYy}_${it.strike}" }) { pair ->
                val isAtm = expiry != null && abs(pair.strike - expiry.atmStrike) < 1e-6
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isAtm) accent.copy(alpha = 0.13f) else ObsidianSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isAtm) accent.copy(alpha = 0.65f) else ObsidianBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chain_row_${pair.strike.toInt()}")
                        .clickable { onInspectPair(pair) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // CALL Side
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pair.call?.let { PriceFormat.usd(it.markPrice) } ?: "—",
                                style = MonoStyles.MetricSmall,
                                color = if (pair.call != null) TextPrimary else TextMuted
                            )
                            val cMeta = pair.call?.let {
                                String.format(Locale.US, "Θ+%.1f  %.0f%%", -it.thetaPerDay, it.impliedVol * 100.0)
                            } ?: "No quote"
                            Text(text = cMeta, style = MonoStyles.MetricMicro, color = TextSecondary, maxLines = 1)
                            pair.call?.takeIf { it.oiUsd > 0 }?.let {
                                Text(
                                    text = "OI ${PriceFormat.compactUsd(it.oiUsd)}",
                                    style = MonoStyles.MetricMicro,
                                    color = TextMuted
                                )
                            }
                        }

                        // CENTER STRIKE + STRADDLE
                        Column(
                            modifier = Modifier.weight(0.95f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = PriceFormat.strike(pair.strike),
                                style = MonoStyles.MetricMedium,
                                color = if (isAtm) accent else TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (pair.isComplete) PriceFormat.usd(pair.markCreditPerUnit) else "—",
                                style = MonoStyles.MetricMicro,
                                color = if (isAtm) BrandGold else TextSecondary
                            )
                            if (isAtm) {
                                Text(
                                    text = "ATM",
                                    style = MonoStyles.MetricMicro,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (pair.isComplete) {
                                Text(
                                    text = String.format(Locale.US, "%.1f%%", pair.impliedMovePct),
                                    style = MonoStyles.MetricMicro,
                                    color = TextMuted
                                )
                            }
                        }

                        // PUT Side
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = pair.put?.let { PriceFormat.usd(it.markPrice) } ?: "—",
                                style = MonoStyles.MetricSmall,
                                color = if (pair.put != null) TextPrimary else TextMuted
                            )
                            val pMeta = pair.put?.let {
                                String.format(Locale.US, "Θ+%.1f  %.0f%%", -it.thetaPerDay, it.impliedVol * 100.0)
                            } ?: "No quote"
                            Text(text = pMeta, style = MonoStyles.MetricMicro, color = TextSecondary, maxLines = 1)
                            pair.put?.takeIf { it.oiUsd > 0 }?.let {
                                Text(
                                    text = "OI ${PriceFormat.compactUsd(it.oiUsd)}",
                                    style = MonoStyles.MetricMicro,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
