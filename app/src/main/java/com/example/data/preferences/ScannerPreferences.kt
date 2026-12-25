package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ScannerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.thetaDeskDataStore by preferencesDataStore(name = "thetadesk_settings")

class ScannerPreferences(private val context: Context) {

    private object Keys {
        val INR_PER_USD = doublePreferencesKey("inr_per_usd")
        val REFRESH_SECONDS = intPreferencesKey("refresh_seconds")
        val DEFAULT_LOTS = intPreferencesKey("default_lots")
        val PROFIT_TARGET_PCT = doublePreferencesKey("profit_target_pct")
        val STOP_LOSS_MULTIPLIER = doublePreferencesKey("stop_loss_multiplier")
        val MAX_SPREAD_PCT = doublePreferencesKey("max_spread_pct")
        val MIN_MINUTES_TO_EXPIRY = intPreferencesKey("min_minutes_to_expiry")
    }

    val settingsFlow: Flow<ScannerSettings> = context.thetaDeskDataStore.data.map { prefs ->
        ScannerSettings(
            inrPerUsd = prefs[Keys.INR_PER_USD] ?: 85.0,
            refreshIntervalSeconds = prefs[Keys.REFRESH_SECONDS] ?: 30,
            defaultLots = prefs[Keys.DEFAULT_LOTS] ?: 1,
            profitTargetPct = prefs[Keys.PROFIT_TARGET_PCT] ?: 50.0,
            stopLossMultiplier = prefs[Keys.STOP_LOSS_MULTIPLIER] ?: 1.5,
            maxSpreadPct = prefs[Keys.MAX_SPREAD_PCT] ?: 8.0,
            minMinutesToExpiry = prefs[Keys.MIN_MINUTES_TO_EXPIRY] ?: 90
        )
    }

    suspend fun updateSettings(settings: ScannerSettings) {
        context.thetaDeskDataStore.edit { prefs ->
            prefs[Keys.INR_PER_USD] = settings.inrPerUsd.coerceIn(70.0, 120.0)
            prefs[Keys.REFRESH_SECONDS] = settings.refreshIntervalSeconds.coerceIn(0, 300)
            prefs[Keys.DEFAULT_LOTS] = settings.defaultLots.coerceIn(1, 500)
            prefs[Keys.PROFIT_TARGET_PCT] = settings.profitTargetPct.coerceIn(15.0, 90.0)
            prefs[Keys.STOP_LOSS_MULTIPLIER] = settings.stopLossMultiplier.coerceIn(1.15, 3.5)
            prefs[Keys.MAX_SPREAD_PCT] = settings.maxSpreadPct.coerceIn(1.0, 30.0)
            prefs[Keys.MIN_MINUTES_TO_EXPIRY] = settings.minMinutesToExpiry.coerceIn(15, 360)
        }
    }
}
