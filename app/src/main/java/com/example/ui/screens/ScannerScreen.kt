package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AssetMarketSnapshot
import com.example.data.model.ScannerSettings
import com.example.data.model.StraddleEvaluation
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.domain.ThetaTimingEngine
import com.example.ui.components.AssetBadge
import com.example.ui.components.IstThetaClockCard
import com.example.ui.components.MetricTile
import com.example.ui.components.PriceFormat
import com.example.ui.components.ScoreGauge
import com.example.ui.components.VerdictPill
import com.example.ui.components.accentColor
import com.example.ui.state.ConnectionState
import com.example.ui.state.ThetaDeskUiState
import com.example.ui.theme.BrandGold
import com.example.ui.theme.MonoStyles
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.OnBrandGold
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalMint
import com.example.ui.theme.SignalOchre
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun ScannerScreen(
    state: ThetaDeskUiState,
    onRefresh: () -> Unit,
    onFilterChange: (SupportedAsset?) -> Unit,
    onSelectExpiry: (SupportedAsset, String) -> Unit,
    onOpenPlaybook: (SupportedAsset, String) -> Unit,
    onOpenChain: (SupportedAsset, String) -> Unit,
    onMonitorStraddle: (StraddlePair) -> Unit,
    onInspectPair: (StraddlePair) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleAssets = state.scannerFilter?.let { listOf(it) } ?: SupportedAsset.entries

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Editorial Dark Hero Banner with Generated Volatility Wave Art
        item {
            ScannerHeroHeader(
                connectionState = state.connectionState,
                isRefreshing = state.isRefreshing,
                lastUpdatedMillis = state.lastUpdatedMillis,
                onRefresh = onRefresh
            )
        }

        // Loading bar when refreshing existing quotes
        if (state.isRefreshing) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = BrandGold,
                    trackColor = ObsidianBorder
                )
            }
        }

        // Global Error Card (if all 3 assets fail)
        val err = state.globalError
        if (err != null && state.snapshots.values.none { it.isAvailable }) {
            item {
                OfflineBannerCard(message = err, onRetry = onRefresh)
            }
        }

        // Asset Filter Pills (BTC / ETH / GOLD Only)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssetFilterChip(
                    label = "ALL (3)",
                    selected = state.scannerFilter == null,
                    accent = BrandGold,
                    tag = "filter_all",
                    onClick = { onFilterChange(null) }
                )
                SupportedAsset.entries.forEach { asset ->
                    AssetFilterChip(
                        label = "${asset.shortCode}${if (asset == SupportedAsset.GOLD) " (XAUT)" else ""}",
                        selected = state.scannerFilter == asset,
                        accent = asset.accentColor(),
                        tag = "filter_${asset.shortCode.lowercase(Locale.US)}",
                        onClick = { onFilterChange(asset) }
                    )
                }
            }
        }

        // Live 24H IST Settlement & Theta Clock
        item {
            IstThetaClockCard(
                currentIstHour = ThetaTimingEngine.currentIstHourFloat(state.nowMillis)
            )
        }

        // Asset Signal Cards
        items(visibleAssets, key = { it.name }) { asset ->
            val snapshot = state.snapshots[asset]
            val eval = state.evaluationFor(asset)
            AssetStraddleCard(
                asset = asset,
                snapshot = snapshot,
                selectedExpiryIndex = state.selectedExpiryIndex(asset),
                evaluation = eval,
                settings = state.settings,
                isInitialLoading = state.isRefreshing && snapshot == null,
                onSelectExpiry = { code -> onSelectExpiry(asset, code) },
                onInspectCard = { pair -> onInspectPair(pair) },
                onOpenPlaybook = { code -> onOpenPlaybook(asset, code) },
                onOpenChain = { code -> onOpenChain(asset, code) },
                onMonitorStraddle = onMonitorStraddle,
                onRetry = onRefresh
            )
        }

        // Concise Data Source Disclaimer
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.disclaimer_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun ScannerHeroHeader(
    connectionState: ConnectionState,
    isRefreshing: Boolean,
    lastUpdatedMillis: Long,
    onRefresh: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_scanner_hero_1798217215878)
    } else {
        null
    }
    val (statusLabel, statusColor) = when (connectionState) {
        ConnectionState.LIVE -> stringResource(R.string.label_live) to SignalMint
        ConnectionState.PARTIAL -> stringResource(R.string.label_stale) to SignalOchre
        ConnectionState.SYNCING -> stringResource(R.string.label_connecting) to BrandGold
        ConnectionState.OFFLINE -> stringResource(R.string.label_offline) to SignalCoral
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
            .background(ObsidianSurface)
    ) {
        AsyncImage(
            model = R.drawable.img_scanner_hero_1798217215878,
            contentDescription = stringResource(R.string.cd_hero_banner),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = 0.88f),
                            ObsidianBg.copy(alpha = 0.56f),
                            ObsidianBg.copy(alpha = 0.25f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = statusLabel,
                            style = MonoStyles.MetricMicro,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("scanner_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = BrandGold,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh_market),
                            tint = TextPrimary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "ThetaDesk",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary
                )
                Text(
                    text = "Delta Exchange India • BTC, ETH & Gold Options",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SHORT STRADDLE TIMING SCANNER",
                    style = MonoStyles.MetricMicro,
                    color = BrandGold
                )
                val updatedText = if (lastUpdatedMillis > 0L) {
                    ThetaTimingEngine.formatIstTimestamp(lastUpdatedMillis)
                } else {
                    "Awaiting feed"
                }
                Text(
                    text = updatedText,
                    style = MonoStyles.MetricMicro,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun AssetFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.2f),
            selectedLabelColor = accent,
            containerColor = ObsidianSurface,
            labelColor = TextSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ObsidianBorder,
            selectedBorderColor = accent.copy(alpha = 0.55f)
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun OfflineBannerCard(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SignalCoral.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Delta Exchange India Feed Unavailable",
                style = MaterialTheme.typography.titleMedium,
                color = SignalCoral
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCoral,
                    contentColor = TextPrimary
                ),
                modifier = Modifier.testTag("retry_offline_button")
            ) {
                Text(stringResource(R.string.action_retry))
            }
        }
    }
}

@Composable
private fun AssetStraddleCard(
    asset: SupportedAsset,
    snapshot: AssetMarketSnapshot?,
    selectedExpiryIndex: Int,
    evaluation: StraddleEvaluation?,
    settings: ScannerSettings,
    isInitialLoading: Boolean,
    onSelectExpiry: (String) -> Unit,
    onInspectCard: (StraddlePair) -> Unit,
    onOpenPlaybook: (String) -> Unit,
    onOpenChain: (String) -> Unit,
    onMonitorStraddle: (StraddlePair) -> Unit,
    onRetry: () -> Unit
) {
    val accent = asset.accentColor()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("asset_card_${asset.shortCode.lowercase(Locale.US)}")
            .then(
                if (evaluation != null) {
                    Modifier.clickable { onInspectCard(evaluation.pair) }
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: Asset badge, live spot, score gauge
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
                        AssetBadge(
                            asset = asset,
                            resolvedSymbol = snapshot?.resolvedSymbol ?: asset.apiSymbol
                        )
                        if (evaluation != null) {
                            VerdictPill(verdict = evaluation.verdict, compact = true)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val spotText = if (snapshot != null && snapshot.spotPrice > 0.0) {
                            PriceFormat.usd(snapshot.spotPrice)
                        } else {
                            "—"
                        }
                        Text(
                            text = spotText,
                            style = MonoStyles.MetricLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "SPOT • ${asset.settlementLabelIst}",
                            style = MonoStyles.MetricMicro,
                            color = TextMuted,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }

                if (evaluation != null) {
                    ScoreGauge(
                        score = evaluation.score,
                        accentColor = evaluation.verdict.accentColor()
                    )
                }
            }

            // Loading / empty state inside card
            if (isInitialLoading) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = accent,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Loading ${asset.displayName} option chain from Delta India…",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                return@Column
            }

            if (snapshot == null || !snapshot.isAvailable || evaluation == null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = snapshot?.errorMessage ?: "No active ${asset.displayName} options returned.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        modifier = Modifier.testTag("retry_${asset.shortCode.lowercase(Locale.US)}")
                    ) {
                        Text(stringResource(R.string.action_retry), color = accent)
                    }
                }
                return@Column
            }

            // Expiry Selector Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                snapshot.expiries.take(5).forEachIndexed { index, exp ->
                    val selected = index == selectedExpiryIndex
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectExpiry(exp.expiryCodeDdMmYy) },
                        label = {
                            Text(
                                text = "${exp.dteTag} • ${exp.expiryLabel}",
                                style = MonoStyles.MetricMicro
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = accent,
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ObsidianBorder,
                            selectedBorderColor = accent.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.testTag("expiry_${asset.shortCode.lowercase(Locale.US)}_${exp.expiryCodeDdMmYy}")
                    )
                }
            }

            val pair = evaluation.pair
            val lotCredit = pair.creditPerLotUsd(settings.defaultLots)
            val lotThetaHr = pair.thetaPerHourPerLotUsd(settings.defaultLots)

            // Key Quantitative Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "ATM ${PriceFormat.strike(pair.strike)}",
                    value = PriceFormat.usd(pair.markCreditPerUnit),
                    subValue = String.format(Locale.US, "±%.2f%% imp move", pair.impliedMovePct),
                    valueColor = accent,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Short Θ / Hr",
                    value = "+${PriceFormat.usd(pair.netShortThetaPerHour)}",
                    subValue = "${PriceFormat.inr(lotThetaHr, settings.inrPerUsd)}/hr (${settings.defaultLots}L)",
                    valueColor = SignalMint,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "Time Left",
                    value = ThetaTimingEngine.formatHoursMins(evaluation.minutesToExpiry),
                    subValue = "Exit by ${evaluation.timeStopCutoffIst}",
                    valueColor = evaluation.verdict.accentColor(),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "IV / Spread",
                    value = String.format(Locale.US, "%.1f%%", pair.avgIv * 100.0),
                    subValue = String.format(Locale.US, "Spr %.1f%% • %s", pair.combinedSpreadPct, PriceFormat.inr(lotCredit, settings.inrPerUsd)),
                    modifier = Modifier.weight(1f)
                )
            }

            // Headline timing cue
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = evaluation.headline,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = evaluation.rationale,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2
                )
            }

            HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.8f))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenPlaybook(pair.expiryCodeDdMmYy) },
                    border = BorderStroke(1.dp, ObsidianBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("playbook_btn_${asset.shortCode.lowercase(Locale.US)}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ShowChart,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Playbook", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                }

                OutlinedButton(
                    onClick = { onOpenChain(pair.expiryCodeDdMmYy) },
                    border = BorderStroke(1.dp, ObsidianBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("chain_btn_${asset.shortCode.lowercase(Locale.US)}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.TableChart,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Chain", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
                }

                Button(
                    onClick = { onMonitorStraddle(pair) },
                    enabled = pair.isComplete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = OnBrandGold
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("monitor_btn_${asset.shortCode.lowercase(Locale.US)}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddAlert,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Track", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}
