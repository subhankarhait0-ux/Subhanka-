package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AssetMarketSnapshot
import com.example.data.model.MonitoredStraddle
import com.example.data.model.MonitoredStraddleLiveState
import com.example.data.model.ScannerSettings
import com.example.data.model.StraddleEvaluation
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.data.preferences.ScannerPreferences
import com.example.data.remote.DeltaNetworkClient
import com.example.data.repository.DeltaMarketRepository
import com.example.domain.ThetaTimingEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab {
    SCANNER, PLAYBOOK, CHAIN, MONITOR
}

enum class ConnectionState {
    SYNCING, LIVE, PARTIAL, OFFLINE
}

data class ThetaDeskUiState(
    val activeTab: AppTab = AppTab.SCANNER,
    val connectionState: ConnectionState = ConnectionState.SYNCING,
    val isRefreshing: Boolean = false,
    val lastUpdatedMillis: Long = 0L,
    val nowMillis: Long = System.currentTimeMillis(),
    val globalError: String? = null,
    val scannerFilter: SupportedAsset? = null, // null = ALL (BTC + ETH + GOLD)
    val selectedAsset: SupportedAsset = SupportedAsset.BTC,
    val selectedExpiryCodeByAsset: Map<SupportedAsset, String> = emptyMap(),
    val snapshots: Map<SupportedAsset, AssetMarketSnapshot> = emptyMap(),
    val settings: ScannerSettings = ScannerSettings(),
    val monitoredPositions: List<MonitoredStraddle> = emptyList(),
    val inspectedEvaluation: StraddleEvaluation? = null,
    val userMessage: String? = null
) {
    fun selectedExpiryIndex(asset: SupportedAsset): Int {
        val snap = snapshots[asset] ?: return 0
        val code = selectedExpiryCodeByAsset[asset] ?: return 0
        return snap.expiries.indexOfFirst { it.expiryCodeDdMmYy == code }.coerceAtLeast(0)
    }

    fun evaluationFor(asset: SupportedAsset): StraddleEvaluation? {
        val snap = snapshots[asset] ?: return null
        val expiry = snap.expiries.getOrNull(selectedExpiryIndex(asset)) ?: return null
        val atm = expiry.atmPair ?: return null
        return ThetaTimingEngine.evaluate(atm, nowMillis, settings)
    }

    val monitoredLiveStates: List<MonitoredStraddleLiveState>
        get() = monitoredPositions.map { pos ->
            val snap = snapshots[pos.asset]
            val pair = snap?.expiries
                ?.firstOrNull { it.expiryCodeDdMmYy == pos.expiryCodeDdMmYy }
                ?.pairs
                ?.firstOrNull { kotlin.math.abs(it.strike - pos.strike) < 1e-6 }
            ThetaTimingEngine.evaluatePosition(pos, pair, nowMillis, settings)
        }
}

class ThetaDeskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DeltaMarketRepository(DeltaNetworkClient.api)
    private val preferences = ScannerPreferences(application.applicationContext)

    private val _uiState = MutableStateFlow(ThetaDeskUiState())
    val uiState: StateFlow<ThetaDeskUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var autoRefreshJob: Job? = null
    private var clockTickJob: Job? = null

    init {
        observePreferences()
        startClockTick()
        refreshNow()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { newSettings ->
                val intervalChanged = _uiState.value.settings.refreshIntervalSeconds != newSettings.refreshIntervalSeconds
                _uiState.update { it.copy(settings = newSettings) }
                if (intervalChanged || autoRefreshJob == null) {
                    restartAutoRefresh(newSettings.refreshIntervalSeconds)
                }
            }
        }
    }

    private fun startClockTick() {
        clockTickJob?.cancel()
        clockTickJob = viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _uiState.update { it.copy(nowMillis = System.currentTimeMillis()) }
            }
        }
    }

    private fun restartAutoRefresh(seconds: Int) {
        autoRefreshJob?.cancel()
        if (seconds <= 0) return
        autoRefreshJob = viewModelScope.launch {
            while (true) {
                delay(seconds * 1000L)
                fetchInternal(isManual = false)
            }
        }
    }

    fun refreshNow() {
        fetchInternal(isManual = true)
    }

    private fun fetchInternal(isManual: Boolean) {
        if (refreshJob?.isActive == true && !isManual) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRefreshing = true,
                    connectionState = if (it.snapshots.isEmpty()) ConnectionState.SYNCING else it.connectionState,
                    globalError = null
                )
            }
            try {
                val results = repository.fetchAllAssets()
                val now = System.currentTimeMillis()
                val availableCount = results.values.count { it.isAvailable }
                val connState = when {
                    availableCount == SupportedAsset.entries.size -> ConnectionState.LIVE
                    availableCount > 0 -> ConnectionState.PARTIAL
                    else -> ConnectionState.OFFLINE
                }
                val firstErr = results.values.firstNotNullOfOrNull { if (!it.isAvailable) it.errorMessage else null }

                _uiState.update { current ->
                    val updatedExpiryMap = current.selectedExpiryCodeByAsset.toMutableMap()
                    SupportedAsset.entries.forEach { asset ->
                        val snap = results[asset]
                        val existingCode = updatedExpiryMap[asset]
                        if (snap != null && snap.expiries.isNotEmpty()) {
                            val stillValid = existingCode != null && snap.expiries.any { it.expiryCodeDdMmYy == existingCode }
                            if (!stillValid) {
                                updatedExpiryMap[asset] = snap.expiries.first().expiryCodeDdMmYy
                            }
                        }
                    }
                    val mergedSnapshots = if (availableCount == 0 && current.snapshots.isNotEmpty()) {
                        current.snapshots
                    } else {
                        results
                    }
                    current.copy(
                        snapshots = mergedSnapshots,
                        selectedExpiryCodeByAsset = updatedExpiryMap,
                        connectionState = connState,
                        isRefreshing = false,
                        lastUpdatedMillis = if (availableCount > 0) now else current.lastUpdatedMillis,
                        nowMillis = now,
                        globalError = if (availableCount == 0) {
                            firstErr ?: "Unable to reach api.india.delta.exchange"
                        } else {
                            null
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        connectionState = if (it.snapshots.isEmpty()) ConnectionState.OFFLINE else ConnectionState.PARTIAL,
                        globalError = e.localizedMessage ?: "Connection failed"
                    )
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setScannerFilter(asset: SupportedAsset?) {
        _uiState.update {
            it.copy(
                scannerFilter = asset,
                selectedAsset = asset ?: it.selectedAsset
            )
        }
    }

    fun selectAsset(asset: SupportedAsset) {
        _uiState.update { it.copy(selectedAsset = asset) }
    }

    fun selectExpiry(asset: SupportedAsset, expiryCode: String) {
        _uiState.update { current ->
            current.copy(
                selectedExpiryCodeByAsset = current.selectedExpiryCodeByAsset + (asset to expiryCode)
            )
        }
    }

    fun openPlaybookFor(asset: SupportedAsset, expiryCode: String? = null) {
        _uiState.update { current ->
            val updatedMap = if (expiryCode != null) {
                current.selectedExpiryCodeByAsset + (asset to expiryCode)
            } else {
                current.selectedExpiryCodeByAsset
            }
            current.copy(
                selectedAsset = asset,
                selectedExpiryCodeByAsset = updatedMap,
                activeTab = AppTab.PLAYBOOK,
                inspectedEvaluation = null
            )
        }
    }

    fun openChainFor(asset: SupportedAsset, expiryCode: String? = null) {
        _uiState.update { current ->
            val updatedMap = if (expiryCode != null) {
                current.selectedExpiryCodeByAsset + (asset to expiryCode)
            } else {
                current.selectedExpiryCodeByAsset
            }
            current.copy(
                selectedAsset = asset,
                selectedExpiryCodeByAsset = updatedMap,
                activeTab = AppTab.CHAIN,
                inspectedEvaluation = null
            )
        }
    }

    fun inspectPair(pair: StraddlePair) {
        val state = _uiState.value
        val eval = ThetaTimingEngine.evaluate(pair, state.nowMillis, state.settings)
        _uiState.update { it.copy(inspectedEvaluation = eval) }
    }

    fun dismissSheet() {
        _uiState.update { it.copy(inspectedEvaluation = null) }
    }

    fun addMonitoredStraddle(pair: StraddlePair) {
        if (!pair.isComplete || pair.markCreditPerUnit <= 0.0) {
            _uiState.update { it.copy(userMessage = "Cannot monitor an incomplete strike quote.") }
            return
        }
        val state = _uiState.value
        val id = "${pair.asset.shortCode}-${pair.strike}-${pair.expiryCodeDdMmYy}-${System.currentTimeMillis()}"
        val position = MonitoredStraddle(
            id = id,
            asset = pair.asset,
            strike = pair.strike,
            expiryCodeDdMmYy = pair.expiryCodeDdMmYy,
            expiryLabel = pair.expiryLabel,
            expiryEpochMillis = pair.expiryEpochMillis,
            entrySpot = pair.spotPrice,
            entryCallMark = pair.call?.markPrice ?: 0.0,
            entryPutMark = pair.put?.markPrice ?: 0.0,
            entryCreditPerUnit = pair.markCreditPerUnit,
            contractValue = pair.contractValue,
            lots = state.settings.defaultLots,
            entryTimeMillis = System.currentTimeMillis(),
            targetDecayPct = state.settings.profitTargetPct,
            stopLossMultiplier = state.settings.stopLossMultiplier
        )
        _uiState.update { current ->
            current.copy(
                monitoredPositions = listOf(position) + current.monitoredPositions,
                inspectedEvaluation = null,
                userMessage = "Monitoring ${pair.asset.shortCode} ${pair.strike.toInt()} straddle (${pair.expiryLabel})"
            )
        }
    }

    fun removeMonitoredStraddle(id: String) {
        _uiState.update { current ->
            current.copy(
                monitoredPositions = current.monitoredPositions.filterNot { it.id == id }
            )
        }
    }

    fun updateSettings(newSettings: ScannerSettings) {
        viewModelScope.launch {
            preferences.updateSettings(newSettings)
            _uiState.update { it.copy(settings = newSettings) }
        }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }
}
