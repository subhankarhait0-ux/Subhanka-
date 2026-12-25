package com.example

import com.example.data.model.MonitoredStraddle
import com.example.data.model.OptionContract
import com.example.data.model.OptionSide
import com.example.data.model.PositionAction
import com.example.data.model.ScannerSettings
import com.example.data.model.SignalVerdict
import com.example.data.model.StraddlePair
import com.example.data.model.SupportedAsset
import com.example.domain.BlackScholesEngine
import com.example.domain.ThetaTimingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThetaEngineUnitTest {

    @Test
    fun blackScholes_atmCallAndPutParityAndNegativeTheta() {
        val spot = 90_000.0
        val strike = 90_000.0
        val hours = 24.0
        val vol = 0.55

        val call = BlackScholesEngine.calculate(OptionSide.CALL, spot, strike, hours, vol)
        val put = BlackScholesEngine.calculate(OptionSide.PUT, spot, strike, hours, vol)

        assertEquals(call.price, put.price, 1e-3)
        assertTrue(call.delta in 0.45..0.55)
        assertTrue(put.delta in -0.55..-0.45)
        assertTrue(call.thetaPerDay < 0.0)
        assertTrue(put.thetaPerDay < 0.0)
    }

    @Test
    fun timingEngine_flagsGammaDangerNearExpiry() {
        val now = 1_766_680_000_000L
        val exp = now + 45L * 60_000L // 45m left (< 90m cutoff)
        val pair = samplePair(SupportedAsset.BTC, spot = 95_000.0, strike = 95_000.0, expiryMillis = exp)

        val eval = ThetaTimingEngine.evaluate(pair, now, ScannerSettings(minMinutesToExpiry = 90))
        assertEquals(SignalVerdict.AVOID_EXIT, eval.verdict)
    }

    @Test
    fun timingEngine_approvesPrimeWindowShortStraddle() {
        val now = 1_766_680_000_000L
        val exp = now + 18L * 3_600_000L // 18h left (sweet spot)
        val pair = samplePair(SupportedAsset.BTC, spot = 95_000.0, strike = 95_000.0, expiryMillis = exp)

        val eval = ThetaTimingEngine.evaluate(pair, now, ScannerSettings())
        assertEquals(SignalVerdict.STRONG_ENTRY, eval.verdict)
        assertTrue(eval.score >= 70)
        assertTrue(eval.thetaCurve.size >= 10)
        assertTrue(eval.payoffCurve.size >= 10)
    }

    @Test
    fun exitGuard_triggersBookProfitAndStopLoss() {
        val now = 1_766_680_000_000L
        val exp = now + 12L * 3_600_000L
        val pos = MonitoredStraddle(
            id = "test-1",
            asset = SupportedAsset.ETH,
            strike = 3_200.0,
            expiryCodeDdMmYy = "261226",
            expiryLabel = "26 Dec",
            expiryEpochMillis = exp,
            entrySpot = 3_200.0,
            entryCallMark = 60.0,
            entryPutMark = 60.0,
            entryCreditPerUnit = 120.0,
            contractValue = 0.01,
            lots = 1,
            entryTimeMillis = now - 3_600_000L,
            targetDecayPct = 50.0,
            stopLossMultiplier = 1.5
        )

        val profitPair = samplePair(SupportedAsset.ETH, 3_200.0, 3_200.0, exp, callMark = 25.0, putMark = 28.0)
        val profitState = ThetaTimingEngine.evaluatePosition(pos, profitPair, now, ScannerSettings())
        assertEquals(PositionAction.BOOK_PROFIT, profitState.action)

        val slPair = samplePair(SupportedAsset.ETH, 3_350.0, 3_200.0, exp, callMark = 175.0, putMark = 20.0)
        val slState = ThetaTimingEngine.evaluatePosition(pos, slPair, now, ScannerSettings())
        assertEquals(PositionAction.STOP_EXIT, slState.action)
    }

    private fun samplePair(
        asset: SupportedAsset,
        spot: Double,
        strike: Double,
        expiryMillis: Long,
        callMark: Double = 850.0,
        putMark: Double = 840.0
    ): StraddlePair {
        val call = OptionContract(
            productId = 1,
            symbol = "C-${asset.apiSymbol}-${strike.toInt()}-261226",
            asset = asset,
            rawUnderlyingSymbol = asset.apiSymbol,
            side = OptionSide.CALL,
            strike = strike,
            expiryCodeDdMmYy = "261226",
            expiryEpochMillis = expiryMillis,
            expiryLabel = "26 Dec",
            spotPrice = spot,
            markPrice = callMark,
            lastPrice = callMark,
            bestBid = callMark * 0.99,
            bestAsk = callMark * 1.01,
            bidSize = 10.0,
            askSize = 10.0,
            impliedVol = 0.56,
            delta = 0.50,
            gamma = 0.00018,
            thetaPerDay = -620.0,
            vega = 35.0,
            openInterest = 100.0,
            oiUsd = 200_000.0,
            volume = 50.0,
            contractValue = asset.defaultContractValue,
            isGreeksComputedFallback = false
        )
        val put = call.copy(
            productId = 2,
            symbol = "P-${asset.apiSymbol}-${strike.toInt()}-261226",
            side = OptionSide.PUT,
            markPrice = putMark,
            lastPrice = putMark,
            bestBid = putMark * 0.99,
            bestAsk = putMark * 1.01,
            delta = -0.50
        )
        return StraddlePair(
            asset = asset,
            strike = strike,
            expiryCodeDdMmYy = "261226",
            expiryEpochMillis = expiryMillis,
            expiryLabel = "26 Dec",
            spotPrice = spot,
            call = call,
            put = put
        )
    }
}
