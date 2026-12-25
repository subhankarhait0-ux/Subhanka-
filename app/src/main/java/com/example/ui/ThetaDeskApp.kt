package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.StraddleDetailSheet
import com.example.ui.screens.ChainScreen
import com.example.ui.screens.MonitorRulesScreen
import com.example.ui.screens.PlaybookScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.state.AppTab
import com.example.ui.state.ThetaDeskViewModel
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandGoldContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(AppTab.SCANNER, R.string.nav_scanner, Icons.Filled.Radar, Icons.Outlined.Radar, "nav_scanner"),
    NavDestination(AppTab.PLAYBOOK, R.string.nav_playbook, Icons.Filled.ShowChart, Icons.Outlined.ShowChart, "nav_playbook"),
    NavDestination(AppTab.CHAIN, R.string.nav_chain, Icons.Filled.TableChart, Icons.Outlined.TableChart, "nav_chain"),
    NavDestination(AppTab.MONITOR, R.string.nav_rules, Icons.Filled.TrackChanges, Icons.Outlined.TrackChanges, "nav_monitor")
)

@Composable
fun ThetaDeskApp(
    viewModel: ThetaDeskViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Secondary tabs return cleanly to Scanner home on system back
    BackHandler(enabled = state.activeTab != AppTab.SCANNER) {
        viewModel.selectTab(AppTab.SCANNER)
    }

    LaunchedEffect(state.userMessage) {
        val msg = state.userMessage ?: return@LaunchedEffect
        val actionLabel = if (msg.startsWith("Monitoring ")) "View" else null
        val result = snackbarHostState.showSnackbar(
            message = msg,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.selectTab(AppTab.MONITOR)
        }
        viewModel.clearUserMessage()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val useRail = maxWidth >= 840.dp
        val trackedCount = state.monitoredPositions.size

        Scaffold(
            containerColor = ObsidianBg,
            contentColor = TextPrimary,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        Destinations.forEach { dest ->
                            val selected = state.activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    DestinationIcon(dest, selected, trackedCount)
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandGold,
                                    selectedTextColor = BrandGold,
                                    indicatorColor = BrandGoldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Destinations.forEach { dest ->
                            val selected = state.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    DestinationIcon(dest, selected, trackedCount)
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrandGold,
                                    selectedTextColor = BrandGold,
                                    indicatorColor = BrandGoldContainer,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = state.activeTab,
                        animationSpec = tween(durationMillis = 200),
                        label = "tab_crossfade",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) { tab ->
                        when (tab) {
                            AppTab.SCANNER -> ScannerScreen(
                                state = state,
                                onRefresh = viewModel::refreshNow,
                                onFilterChange = viewModel::setScannerFilter,
                                onSelectExpiry = viewModel::selectExpiry,
                                onOpenPlaybook = viewModel::openPlaybookFor,
                                onOpenChain = viewModel::openChainFor,
                                onMonitorStraddle = viewModel::addMonitoredStraddle,
                                onInspectPair = viewModel::inspectPair
                            )

                            AppTab.PLAYBOOK -> PlaybookScreen(
                                state = state,
                                onSelectAsset = viewModel::selectAsset,
                                onSelectExpiry = viewModel::selectExpiry,
                                onMonitorStraddle = viewModel::addMonitoredStraddle
                            )

                            AppTab.CHAIN -> ChainScreen(
                                state = state,
                                onSelectAsset = viewModel::selectAsset,
                                onSelectExpiry = viewModel::selectExpiry,
                                onInspectPair = viewModel::inspectPair,
                                onRefresh = viewModel::refreshNow
                            )

                            AppTab.MONITOR -> MonitorRulesScreen(
                                state = state,
                                onRemovePosition = viewModel::removeMonitoredStraddle,
                                onUpdateSettings = viewModel::updateSettings
                            )
                        }
                    }
                }
            }
        }

        state.inspectedEvaluation?.let { eval ->
            StraddleDetailSheet(
                evaluation = eval,
                settings = state.settings,
                onDismiss = viewModel::dismissSheet,
                onMonitorStraddle = { viewModel.addMonitoredStraddle(eval.pair) },
                onOpenPlaybook = { viewModel.openPlaybookFor(eval.pair.asset, eval.pair.expiryCodeDdMmYy) }
            )
        }
    }
}

@Composable
private fun DestinationIcon(
    dest: NavDestination,
    selected: Boolean,
    trackedCount: Int
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.tab == AppTab.MONITOR && trackedCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = SignalMint,
                    contentColor = ObsidianBg
                ) {
                    Text(trackedCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
